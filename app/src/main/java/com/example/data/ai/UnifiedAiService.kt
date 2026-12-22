package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AssistantIntentParser
import com.example.data.firebase.formatFirebaseAiError
import com.example.data.firebase.isAppCheckError
import com.example.data.model.TaskCategory
import com.example.data.model.UnifiedTask
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class ExtractedTaskDraft(
    val title: String,
    val description: String,
    val category: String,
    val subject: String,
    val deadlineDate: String,
    val deadlineTime: String,
    val estimatedMinutes: Int,
    val isFixed: Boolean,
    val uncertain: Boolean,
    val confidenceNote: String,
    val sourceRef: String
)

data class AssistantAiResponse(
    val reply: String,
    val intentType: String,
    val proposedTaskTitle: String,
    val proposedDate: String,
    val proposedTime: String,
    val proposedDurationMin: Int,
    val requiresConfirmation: Boolean
)

/**
 * Firebase AI Logic service for Unified Document/Message Task Extraction
 * and the conversational AI Scheduling Assistant.
 */
class UnifiedAiService {

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Clear actionable task, class, meeting, or exam title"),
                        "description" to Schema.string("Short details / location / instructions"),
                        "category" to Schema.string("CLASS, EXAM, ASSIGNMENT, MEETING, PROJECT, STUDY, PERSONAL, or BREAK"),
                        "subject" to Schema.string("Subject or course name if mentioned"),
                        "deadlineDate" to Schema.string("YYYY-MM-DD if known or empty"),
                        "deadlineTime" to Schema.string("HH:mm 24-hour time if known or empty"),
                        "estimatedMinutes" to Schema.integer("Realistic completion duration 15..240"),
                        "isFixed" to Schema.boolean("True for fixed classes, exams, or confirmed meetings"),
                        "uncertain" to Schema.boolean("True if date/time/requirement is ambiguous"),
                        "confidenceNote" to Schema.string("Brief explanation of any uncertainty")
                    )
                )
            )
        )
    )

    private val assistantSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string("Calm, concise scheduling assistant reply"),
            "intentType" to Schema.string("PLAN_DAY, LIST_DEADLINES, ADD_EXAM, MOVE_TASK, MISS_TASK, FIND_FREE_SLOT, CANCEL_TASK, TOMORROW_SUMMARY, EXAM_PLAN, or CHAT"),
            "proposedTaskTitle" to Schema.string("Task/exam title if applicable"),
            "proposedDate" to Schema.string("YYYY-MM-DD"),
            "proposedTime" to Schema.string("HH:mm or empty"),
            "proposedDurationMin" to Schema.integer("Minutes if applicable, else 0"),
            "requiresConfirmation" to Schema.boolean("True whenever schedule changes would be made")
        )
    )

    private val extractModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = extractionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val assistantModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = assistantSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    suspend fun extractTasksFromInput(
        sourceApp: String,
        rawText: String?,
        bitmap: Bitmap?,
        inlineBytes: ByteArray?,
        inlineMimeType: String?,
        todayDate: String
    ): Result<List<ExtractedTaskDraft>> {
        return try {
            val prompt = content {
                text(
                    "Extract every class, exam, assignment, meeting, deadline, project submission, or personal commitment. " +
                        "Source: $sourceApp. Today is $todayDate. " +
                        "Set uncertain=true whenever a date, time, or requirement is ambiguous or says 'tentative'/'maybe'/'probably'. " +
                        "Never invent missing dates or locations."
                )
                if (!rawText.isNullOrBlank()) {
                    text("Input text:\n${rawText.take(6000)}")
                }
                if (bitmap != null) {
                    image(bitmap)
                } else if (inlineBytes != null && inlineMimeType != null && inlineBytes.size < 18 * 1024 * 1024) {
                    inlineData(inlineBytes, inlineMimeType)
                }
            }
            val json = withTimeout(30_000L) {
                val sb = StringBuilder()
                extractModel.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString()
            }
            val obj = JSONObject(stripMarkdownFences(json))
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val drafts = (0 until arr.length()).mapNotNull { i ->
                val it = arr.getJSONObject(i)
                val title = it.optString("title", "").trim()
                if (title.isBlank()) null else ExtractedTaskDraft(
                    title = title,
                    description = it.optString("description", ""),
                    category = TaskCategory.fromRaw(it.optString("category", "ASSIGNMENT")).name,
                    subject = it.optString("subject", ""),
                    deadlineDate = it.optString("deadlineDate", ""),
                    deadlineTime = it.optString("deadlineTime", ""),
                    estimatedMinutes = it.optInt("estimatedMinutes", 45).coerceIn(15, 240),
                    isFixed = it.optBoolean("isFixed", false),
                    uncertain = it.optBoolean("uncertain", false),
                    confidenceNote = it.optString("confidenceNote", ""),
                    sourceRef = rawText?.take(120).orEmpty()
                )
            }
            Result.success(drafts)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("AI extraction timed out. Try a smaller file or shorter text."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckError(e)) {
                Log.e("UnifiedAiService", "App Check attestation failed during extraction", e)
                return Result.failure(Exception(formatFirebaseAiError(e), e))
            }
            Log.w("UnifiedAiService", "Falling back to offline heuristic extraction", e)
            val fallback = rawText?.takeIf { it.isNotBlank() }?.let { extractOfflineHeuristic(it, todayDate) }.orEmpty()
            if (fallback.isNotEmpty()) Result.success(fallback) else Result.failure(Exception(formatFirebaseAiError(e), e))
        }
    }

    suspend fun interpretCommand(
        command: String,
        todayDate: String,
        scheduleContext: String
    ): AssistantAiResponse {
        return try {
            val prompt = """
                You are the Razaberry AI Scheduling Assistant.
                Today is $todayDate.
                Rules:
                1. Be calm, clear, and concise.
                2. Never silently claim you already changed an external calendar or fixed exam.
                3. Set requiresConfirmation=true for any schedule change (ADD_EXAM, MOVE_TASK, CANCEL_TASK, MISS_TASK, FIND_FREE_SLOT).
                Current schedule context:
                $scheduleContext

                User command: $command
            """.trimIndent()
            val json = withTimeout(20_000L) {
                val sb = StringBuilder()
                assistantModel.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString()
            }
            val obj = JSONObject(stripMarkdownFences(json))
            AssistantAiResponse(
                reply = obj.optString("reply", "Let me help organize your schedule."),
                intentType = obj.optString("intentType", "CHAT"),
                proposedTaskTitle = obj.optString("proposedTaskTitle", ""),
                proposedDate = obj.optString("proposedDate", todayDate),
                proposedTime = obj.optString("proposedTime", ""),
                proposedDurationMin = obj.optInt("proposedDurationMin", 60),
                requiresConfirmation = obj.optBoolean("requiresConfirmation", false)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckError(e)) {
                Log.e("UnifiedAiService", "App Check attestation failed during command interpretation", e)
                return AssistantAiResponse(
                    reply = formatFirebaseAiError(e),
                    intentType = "ERROR",
                    proposedTaskTitle = "",
                    proposedDate = todayDate,
                    proposedTime = "",
                    proposedDurationMin = 0,
                    requiresConfirmation = false
                )
            }
            Log.w("UnifiedAiService", "Falling back to offline command parser", e)
            val offline = AssistantIntentParser.parseOffline(command, todayDate)
            AssistantAiResponse(
                reply = offline.summary,
                intentType = offline.intentType,
                proposedTaskTitle = offline.extractedTitle,
                proposedDate = offline.targetDate,
                proposedTime = offline.extractedTimeMinutes?.let { "%02d:%02d".format(it / 60, it % 60) }.orEmpty(),
                proposedDurationMin = offline.extractedDurationMinutes ?: 60,
                requiresConfirmation = offline.requiresConfirmation
            )
        }
    }

    fun extractOfflineHeuristic(text: String, todayDate: String): List<ExtractedTaskDraft> {
        val dateRegex = Regex("\\b(20\\d{2}-\\d{2}-\\d{2})\\b")
        val timeRegex = Regex("\\b(\\d{1,2}:\\d{2})\\b")
        return text.lines()
            .map { it.trim() }
            .filter { it.length >= 6 }
            .take(15)
            .map { line ->
                val lower = line.lowercase()
                val category = when {
                    "exam" in lower || "midsem" in lower || "endsem" in lower || "quiz" in lower -> TaskCategory.EXAM
                    "assignment" in lower || "submit" in lower || "submission" in lower -> TaskCategory.ASSIGNMENT
                    "meeting" in lower || "teams" in lower || "zoom" in lower -> TaskCategory.MEETING
                    "class" in lower || "lecture" in lower || "lab" in lower -> TaskCategory.CLASS
                    "project" in lower -> TaskCategory.PROJECT
                    else -> TaskCategory.PERSONAL
                }
                val date = dateRegex.find(line)?.groupValues?.get(1).orEmpty()
                val time = timeRegex.find(line)?.groupValues?.get(1).orEmpty()
                val uncertain = date.isBlank() || "maybe" in lower || "tentative" in lower || "cancelled" in lower
                ExtractedTaskDraft(
                    title = line.take(120),
                    description = "Parsed offline from shared/pasted text (review before confirming).",
                    category = category.name,
                    subject = "",
                    deadlineDate = date.ifBlank { todayDate },
                    deadlineTime = time,
                    estimatedMinutes = if (category == TaskCategory.EXAM) 120 else 45,
                    isFixed = category in setOf(TaskCategory.EXAM, TaskCategory.CLASS, TaskCategory.MEETING),
                    uncertain = uncertain,
                    confidenceNote = if (uncertain) "Offline heuristic parse — please verify date/time before confirming." else "Matched explicit date/time.",
                    sourceRef = line.take(120)
                )
            }
    }

    fun draftToTask(uid: String, sourceApp: String, draft: ExtractedTaskDraft, duplicateKey: String): UnifiedTask =
        UnifiedTask(
            userId = uid,
            title = draft.title,
            description = draft.description,
            sourceApp = sourceApp,
            sourceRef = draft.sourceRef,
            category = draft.category,
            subject = draft.subject,
            deadlineDate = draft.deadlineDate,
            deadlineTime = draft.deadlineTime,
            estimatedMinutes = draft.estimatedMinutes,
            isFixed = draft.isFixed,
            status = if (draft.uncertain) "NEEDS_CONFIRMATION" else "PENDING",
            confirmed = !draft.uncertain,
            duplicateKey = duplicateKey,
            confidenceNote = draft.confidenceNote
        )

    private fun stripMarkdownFences(raw: String): String =
        raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
}
