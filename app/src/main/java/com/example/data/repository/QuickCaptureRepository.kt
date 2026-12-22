package com.example.data.repository

import com.example.data.model.AnnualResolution
import com.example.data.model.BlockStatus
import com.example.data.model.BlockTier
import com.example.data.model.EvidenceTier
import com.example.data.model.JournalEntry
import com.example.data.model.QuickCaptureItem
import com.example.data.model.QuickCaptureType
import com.example.data.model.ScheduleBlock
import com.example.data.model.SkillEvidence
import com.example.data.offline.ConflictResolver
import com.example.data.offline.LifeOsOfflineDao
import com.example.data.offline.LocalCaptureEntity
import com.example.data.offline.OfflineSyncEngine
import org.json.JSONObject

data class CaptureSubmissionResult(
    val captureId: String,
    val duplicatePrevented: Boolean,
    val savedOffline: Boolean,
    val routedModule: String
)

/**
 * Modular domain repository for Universal Quick Capture (Module 11).
 * Handles idempotent deduplication, offline-first queueing, and routing
 * confirmed captures into the owning user-isolated collections.
 */
class QuickCaptureRepository(
    private val lifeOsRepo: LifeOsRepository,
    private val dao: LifeOsOfflineDao,
    private val syncEngine: OfflineSyncEngine
) {

    suspend fun submitCapture(
        userId: String,
        type: QuickCaptureType,
        rawText: String,
        targetModule: String,
        category: String,
        suggestedDate: String,
        amountInr: Double?,
        attachmentUri: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<CaptureSubmissionResult> {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter text or record a note first."))
        }

        val captureId = ConflictResolver.computeCaptureIdempotencyKey(
            userId = userId,
            captureType = type.name,
            rawText = cleaned,
            timeBucketEpochMs = nowMs
        )

        val localEntity = LocalCaptureEntity(
            captureId = captureId,
            userId = userId,
            captureType = type.name,
            rawText = cleaned,
            targetModule = targetModule,
            category = category,
            suggestedDate = suggestedDate,
            amountInr = amountInr,
            attachmentUri = attachmentUri,
            syncState = "PENDING_LOCAL",
            createdAtMs = nowMs
        )

        val insertedRowId = dao.insertLocalCaptureIfNew(localEntity)
        if (insertedRowId == -1L) {
            return Result.success(
                CaptureSubmissionResult(
                    captureId = captureId,
                    duplicatePrevented = true,
                    savedOffline = false,
                    routedModule = targetModule
                )
            )
        }

        val (destCollection, destDocId, destJson) = buildDestinationPayload(
            userId = userId,
            captureId = captureId,
            type = type,
            text = cleaned,
            category = category,
            date = suggestedDate,
            amountInr = amountInr ?: 0.0
        )

        val captureItem = QuickCaptureItem(
            id = captureId,
            userId = userId,
            captureType = type.name,
            rawText = cleaned,
            targetModule = targetModule,
            category = category,
            suggestedDate = suggestedDate,
            amountInr = amountInr ?: 0.0,
            attachmentUri = attachmentUri,
            syncedToCollection = destCollection,
            syncedToDocId = destDocId,
            idempotencyKey = captureId
        )

        val isOnline = syncEngine.checkCurrentlyOnline()
        val captureJson = JSONObject().apply {
            put("userId", userId)
            put("captureType", type.name)
            put("rawText", cleaned.take(1000))
            put("targetModule", targetModule.take(40))
            put("category", category.take(40))
            put("suggestedDate", suggestedDate.take(20))
            if ((amountInr ?: 0.0) > 0.0) put("amountInr", amountInr)
            if (attachmentUri.isNotBlank()) put("attachmentUri", attachmentUri.take(300))
            put("syncedToCollection", destCollection)
            put("syncedToDocId", destDocId)
            put("idempotencyKey", captureId)
        }.toString()

        if (isOnline) {
            val intakeRes = lifeOsRepo.saveQuickCapture(captureItem)
            val routeRes = routeOnline(
                userId = userId,
                destCollection = destCollection,
                destDocId = destDocId,
                type = type,
                text = cleaned,
                category = category,
                date = suggestedDate,
                amountInr = amountInr ?: 0.0
            )
            if (intakeRes.isSuccess && routeRes.isSuccess) {
                dao.updateLocalCaptureSyncState(captureId, "SYNCED")
                syncEngine.cacheRecord(userId, "quick_captures", captureId, captureJson, "SYNCED")
                syncEngine.cacheRecord(userId, destCollection, destDocId, destJson, "SYNCED")
                syncEngine.refreshCounts(userId)
                return Result.success(
                    CaptureSubmissionResult(
                        captureId = captureId,
                        duplicatePrevented = false,
                        savedOffline = false,
                        routedModule = targetModule
                    )
                )
            }
        }

        // Offline or transient cloud failure -> queue safely in encrypted Room outbox
        syncEngine.enqueueOutboxOp(
            userId = userId,
            opId = "op_intake_$captureId",
            collectionName = "quick_captures",
            docId = captureId,
            operation = "UPSERT",
            payloadJson = captureJson
        )
        syncEngine.enqueueOutboxOp(
            userId = userId,
            opId = "op_dest_$captureId",
            collectionName = destCollection,
            docId = destDocId,
            operation = "UPSERT",
            payloadJson = destJson
        )
        return Result.success(
            CaptureSubmissionResult(
                captureId = captureId,
                duplicatePrevented = false,
                savedOffline = true,
                routedModule = targetModule
            )
        )
    }

    private suspend fun routeOnline(
        userId: String,
        destCollection: String,
        destDocId: String,
        type: QuickCaptureType,
        text: String,
        category: String,
        date: String,
        amountInr: Double
    ): Result<Unit> {
        return when (destCollection) {
            "schedule_blocks" -> lifeOsRepo.upsertScheduleBlock(
                ScheduleBlock(
                    id = destDocId,
                    userId = userId,
                    date = date,
                    title = text.take(120),
                    category = if (type == QuickCaptureType.REMINDER) "Reminder" else "Study",
                    tier = BlockTier.SHOULD.name,
                    startMinutes = 18 * 60 + 30,
                    endMinutes = 19 * 60,
                    doneMeans = "Captured via Quick Capture",
                    status = BlockStatus.PENDING.name
                )
            )
            "resolutions" -> {
                val year = date.take(4).toIntOrNull() ?: 2027
                lifeOsRepo.saveResolution(
                    AnnualResolution(
                        id = destDocId,
                        userId = userId,
                        year = year.coerceIn(2024, 2100),
                        category = category.take(50),
                        title = text.take(140),
                        description = if (type == QuickCaptureType.MILESTONE) "Project milestone captured" else "Captured goal",
                        status = if (type == QuickCaptureType.MILESTONE) "COMPLETED" else "ACTIVE",
                        progressPercent = if (type == QuickCaptureType.MILESTONE) 100 else 0
                    )
                )
            }
            "skill_evidence" -> lifeOsRepo.saveSkillEvidence(
                SkillEvidence(
                    id = destDocId,
                    userId = userId,
                    dimension = "Academic Mastery",
                    skillName = category.ifBlank { "Learning Observation" },
                    tier = EvidenceTier.P.name,
                    level = 1,
                    provisional = true,
                    description = text.take(480),
                    recordedDate = date
                )
            )
            else -> {
                val entryType = when (type) {
                    QuickCaptureType.EXPENSE -> "EXPENSE_CAPTURE"
                    QuickCaptureType.IDEA -> "VAULT_IDEA"
                    else -> "VAULT_NOTE"
                }
                val content = if (type == QuickCaptureType.EXPENSE && amountInr > 0.0) {
                    "₹%.2f | %s | %s".format(amountInr, category, text)
                } else {
                    text
                }
                lifeOsRepo.saveJournalEntry(
                    JournalEntry(
                        id = destDocId,
                        userId = userId,
                        entryType = entryType,
                        title = text.take(120),
                        content = content.take(3900),
                        date = date,
                        score = 0
                    )
                )
            }
        }
    }

    private fun buildDestinationPayload(
        userId: String,
        captureId: String,
        type: QuickCaptureType,
        text: String,
        category: String,
        date: String,
        amountInr: Double
    ): Triple<String, String, String> {
        return when (type) {
            QuickCaptureType.TASK, QuickCaptureType.REMINDER -> {
                val id = "qc_blk_${captureId.takeLast(12)}"
                val json = JSONObject().apply {
                    put("userId", userId)
                    put("date", date)
                    put("title", text.take(120))
                    put("category", if (type == QuickCaptureType.REMINDER) "Reminder" else "Study")
                    put("tier", "SHOULD")
                    put("startMinutes", 18 * 60 + 30)
                    put("endMinutes", 19 * 60)
                    put("doneMeans", "Captured via Quick Capture")
                    put("status", "PENDING")
                    put("xpAwarded", 0)
                }.toString()
                Triple("schedule_blocks", id, json)
            }
            QuickCaptureType.GOAL, QuickCaptureType.MILESTONE -> {
                val id = "qc_res_${captureId.takeLast(12)}"
                val year = date.take(4).toIntOrNull()?.coerceIn(2024, 2100) ?: 2027
                val json = JSONObject().apply {
                    put("userId", userId)
                    put("year", year)
                    put("category", category.take(50))
                    put("title", text.take(140))
                    put("description", if (type == QuickCaptureType.MILESTONE) "Project milestone captured" else "Captured goal")
                    put("status", if (type == QuickCaptureType.MILESTONE) "COMPLETED" else "ACTIVE")
                    put("progressPercent", if (type == QuickCaptureType.MILESTONE) 100 else 0)
                }.toString()
                Triple("resolutions", id, json)
            }
            QuickCaptureType.LEARNING -> {
                val id = "qc_ev_${captureId.takeLast(12)}"
                val json = JSONObject().apply {
                    put("userId", userId)
                    put("dimension", "Academic Mastery")
                    put("skillName", category.ifBlank { "Learning Observation" }.take(100))
                    put("tier", "P")
                    put("level", 1)
                    put("provisional", true)
                    put("description", text.take(480))
                    put("recordedDate", date)
                }.toString()
                Triple("skill_evidence", id, json)
            }
            QuickCaptureType.NOTE, QuickCaptureType.IDEA, QuickCaptureType.EXPENSE -> {
                val id = "qc_j_${captureId.takeLast(12)}"
                val entryType = when (type) {
                    QuickCaptureType.EXPENSE -> "EXPENSE_CAPTURE"
                    QuickCaptureType.IDEA -> "VAULT_IDEA"
                    else -> "VAULT_NOTE"
                }
                val content = if (type == QuickCaptureType.EXPENSE && amountInr > 0.0) {
                    "₹%.2f | %s | %s".format(amountInr, category, text)
                } else {
                    text
                }
                val json = JSONObject().apply {
                    put("userId", userId)
                    put("entryType", entryType)
                    put("title", text.take(120))
                    put("content", content.take(3900))
                    put("date", date)
                    put("score", 0)
                }.toString()
                Triple("journal_entries", id, json)
            }
        }
    }
}
