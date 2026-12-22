package com.example.data.repository

import com.example.data.model.DayLog
import com.example.data.model.ScheduleBlock
import com.example.data.offline.OfflineSyncEngine
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/**
 * Domain-scoped schedule repository initiating the modular split of LifeOsRepository.
 * Mirrors schedule block updates into the offline cache/outbox when connectivity drops.
 */
class CoreScheduleRepository(
    private val lifeOsRepo: LifeOsRepository,
    private val syncEngine: OfflineSyncEngine
) {
    fun observeBlocks(uid: String): Flow<List<ScheduleBlock>> = lifeOsRepo.observeScheduleBlocks(uid)
    fun observeDayLogs(uid: String): Flow<List<DayLog>> = lifeOsRepo.observeDayLogs(uid)

    suspend fun saveBlockOfflineSafe(userId: String, block: ScheduleBlock): Result<Boolean> {
        val docId = block.id.ifBlank { "blk_${System.currentTimeMillis()}" }
        val normalized = block.copy(id = docId, userId = userId)
        val payloadJson = JSONObject().apply {
            put("userId", userId)
            put("date", normalized.date)
            put("title", normalized.title)
            put("category", normalized.category)
            put("tier", normalized.tier)
            put("startMinutes", normalized.startMinutes)
            put("endMinutes", normalized.endMinutes)
            put("doneMeans", normalized.doneMeans)
            put("status", normalized.status)
            put("xpAwarded", normalized.xpAwarded)
            put("hiddenFromFriends", normalized.hiddenFromFriends)
        }.toString()

        if (syncEngine.checkCurrentlyOnline()) {
            val res = lifeOsRepo.upsertScheduleBlock(normalized)
            if (res.isSuccess) {
                syncEngine.cacheRecord(userId, "schedule_blocks", docId, payloadJson, "SYNCED")
                return Result.success(false)
            }
        }
        syncEngine.enqueueOutboxOp(
            userId = userId,
            opId = "op_blk_${docId}_${normalized.status}",
            collectionName = "schedule_blocks",
            docId = docId,
            operation = "UPSERT",
            payloadJson = payloadJson
        )
        return Result.success(true)
    }
}
