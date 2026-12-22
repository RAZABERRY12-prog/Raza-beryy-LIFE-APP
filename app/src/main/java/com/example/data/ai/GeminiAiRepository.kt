package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import com.example.data.firebase.formatFirebaseAiError
import com.example.data.firebase.isAppCheckError
import com.example.data.model.QuickCaptureRouteSuggestion
import com.example.data.model.QuickCaptureRouter
import com.example.data.model.QuickCaptureType
import com.example.data.model.VaultItem

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ParsedTimetableItem(
    val name: String,
    val code: String,
    val scheduleDays: String,
    val startTime: String,
    val endTime: String,
    val examDate: String,
    val difficulty: Int
)

data class AiMentorProposal(
    val id: String,
    val title: String,
    val category: String,
    val rationale: String,
    val actionHint: String
)

data class AiMentorResponse(
    val factsUsed: List<String>,
    val assumptions: List<String>,
    val reasoning: String,
    val proposals: List<AiMentorProposal>
)

data class AiResolutionSuggestion(
    val title: String,
    val category: String,
    val why: String,
    val targetOutcome: String,
    val weeklyAction: String
)

data class VaultFlashcardDraft(
    val front: String,
    val back: String,
    val sourceTitle: String
)

data class VaultAssistantResponse(
    val documentFacts: List<String>,
    val generatedExplanations: String,
    val sourceCitations: List<String>,
    val practiceQuestions: List<String>,
    val flashcards: List<VaultFlashcardDraft>
)

class GeminiAiRepository {

    private val timetableSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Subject or exam name"),
                        "code" to Schema.string("Course code if present"),
                        "scheduleDays" to Schema.string("Days e.g. Mon, Wed, Fri"),
                        "startTime" to Schema.string("HH:mm start time"),
                        "endTime" to Schema.string("HH:mm end time"),
                        "examDate" to Schema.string("YYYY-MM-DD exam date or empty"),
                        "difficulty" to Schema.integer("1 to 5 difficulty")
                    )
                )
            )
        )
    )

    private val mentorSchema = Schema.obj(
        properties = mapOf(
            "factsUsed" to Schema.array(Schema.string(), "Recorded user facts strictly observed"),
            "assumptions" to Schema.array(Schema.string(), "Explicit assumptions separated from facts"),
            "reasoning" to Schema.string("Calm, grounded reasoning without hype"),
            "proposals" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "category" to Schema.string(),
                        "rationale" to Schema.string(),
                        "actionHint" to Schema.string()
                    )
                )
            )
        )
    )

    private val resolutionSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "category" to Schema.string(),
                        "why" to Schema.string(),
                        "targetOutcome" to Schema.string(),
                        "weeklyAction" to Schema.string()
                    )
                )
            )
        )
    )

    private val quickCaptureSchema = Schema.obj(
        properties = mapOf(
            "captureType" to Schema.string("One of TASK, REMINDER, NOTE, IDEA, GOAL, EXPENSE, LEARNING, MILESTONE"),
            "targetModule" to Schema.string("Destination module name"),
            "category" to Schema.string("Short category label"),
            "suggestedDate" to Schema.string("YYYY-MM-DD"),
            "amountInr" to Schema.double("Amount in INR if expense, else 0")
        )
    )

    private val vaultAssistantSchema = Schema.obj(
        properties = mapOf(
            "documentFacts" to Schema.array(Schema.string(), "Facts explicitly present in user-selected documents"),
            "generatedExplanations" to Schema.string("Clear generated explanation separated from document facts"),
            "sourceCitations" to Schema.array(Schema.string(), "Titles of referenced user-selected notes"),
            "practiceQuestions" to Schema.array(Schema.string(), "Revision questions"),
            "flashcards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(),
                        "back" to Schema.string(),
                        "sourceTitle" to Schema.string()
                    )
                )
            )
        )
    )

    private fun jsonConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTimetableModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(timetableSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackTimetableModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(timetableSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryMentorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(mentorSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackMentorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(mentorSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryResolutionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(resolutionSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackResolutionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(resolutionSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCaptureModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(quickCaptureSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackCaptureModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(quickCaptureSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryVaultModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = jsonConfig(vaultAssistantSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackVaultModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = jsonConfig(vaultAssistantSchema, ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isAppCheckError(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun parseTimetable(
        rawText: String?,
        bitmap: Bitmap?,
        inlineBytes: ByteArray?,
        inlineMimeType: String?,
        targetDate: String
    ): Result<List<ParsedTimetableItem>> {
        return try {
            val promptContent = content {
                text(
                    "Extract every college class, lab, and exam from this timetable input. " +
                        "Target date context selected by user is $targetDate (preserve exact exam dates in YYYY-MM-DD, " +
                        "or assign targetDate if a single-day schedule is provided without explicit dates). " +
                        "Estimate difficulty 1-5 honestly."
                )
                if (!rawText.isNullOrBlank()) {
                    text("Raw file text:\n$rawText")
                }
                if (bitmap != null) {
                    image(bitmap)
                } else if (inlineBytes != null && inlineMimeType != null && inlineBytes.size < 18 * 1024 * 1024) {
                    inlineData(inlineBytes, inlineMimeType)
                }
            }
            val jsonStr = runWithFallback(primaryTimetableModel, fallbackTimetableModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            val obj = JSONObject(jsonStr)
            val arr = obj.optJSONArray("items") ?: org.json.JSONArray()
            val list = (0 until arr.length()).map { i ->
                val item = arr.getJSONObject(i)
                ParsedTimetableItem(
                    name = item.optString("name", "Course"),
                    code = item.optString("code", ""),
                    scheduleDays = item.optString("scheduleDays", "Mon, Wed, Fri"),
                    startTime = item.optString("startTime", "09:00"),
                    endTime = item.optString("endTime", "10:00"),
                    examDate = item.optString("examDate", targetDate),
                    difficulty = item.optInt("difficulty", 3).coerceIn(1, 5)
                )
            }
            Result.success(list)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Timetable parsing timed out", e)
            Result.failure(Exception("AI timetable parsing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Timetable parsing failed", e)
            Result.failure(Exception(formatFirebaseAiError(e), e))
        }
    }

    suspend fun askGroundedMentor(
        recordedSummary: String,
        question: String
    ): Result<AiMentorResponse> {
        return try {
            val prompt = """
                You are the grounded AI Mentor for RAZABERRY LIFEOS.
                STRICT SAFETY RULES:
                1. Use ONLY the recorded user data below. Never invent facts or metrics.
                2. Separate observed Facts from Assumptions clearly.
                3. Explain calm, practical reasoning with ZERO hype or hustle-culture pressure.
                4. Never suggest sleep loss (<7.5h), punitive exercise, or >4.5h weekend work.
                5. Put actionable schedule/goal changes into `proposals` requiring explicit user Accept/Edit/Reject.

                RECORDED USER DATA:
                $recordedSummary

                USER QUESTION:
                $question
            """.trimIndent()

            val jsonStr = runWithFallback(primaryMentorModel, fallbackMentorModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            val obj = JSONObject(jsonStr)
            val facts = obj.optJSONArray("factsUsed")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val assumptions = obj.optJSONArray("assumptions")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val reasoning = obj.optString("reasoning", "")
            val proposalsArr = obj.optJSONArray("proposals") ?: org.json.JSONArray()
            val proposals = (0 until proposalsArr.length()).map { idx ->
                val p = proposalsArr.getJSONObject(idx)
                AiMentorProposal(
                    id = "prop_${System.currentTimeMillis()}_$idx",
                    title = p.optString("title", "Suggested Adjustment"),
                    category = p.optString("category", "Schedule"),
                    rationale = p.optString("rationale", ""),
                    actionHint = p.optString("actionHint", "")
                )
            }
            Result.success(AiMentorResponse(facts, assumptions, reasoning, proposals))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Mentor timed out", e)
            Result.failure(Exception("AI Mentor timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Mentor failed", e)
            Result.failure(Exception(formatFirebaseAiError(e), e))
        }
    }

    suspend fun suggestAnnualResolutions(
        targetYear: Int,
        recordedContext: String
    ): Result<List<AiResolutionSuggestion>> {
        return try {
            val prompt = """
                Analyze this user's recorded goals, habits, and unfinished items and propose 3 realistic, concrete SMART resolution drafts for $targetYear.
                Keep suggestions grounded in recorded data only, realistic alongside college hours, and never auto-added.
                Recorded context:
                $recordedContext
            """.trimIndent()
            val jsonStr = runWithFallback(primaryResolutionModel, fallbackResolutionModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            val obj = JSONObject(jsonStr)
            val arr = obj.optJSONArray("suggestions") ?: org.json.JSONArray()
            val items = (0 until arr.length()).map { i ->
                val item = arr.getJSONObject(i)
                AiResolutionSuggestion(
                    title = item.optString("title", ""),
                    category = item.optString("category", "Academics"),
                    why = item.optString("why", ""),
                    targetOutcome = item.optString("targetOutcome", ""),
                    weeklyAction = item.optString("weeklyAction", "")
                )
            }
            Result.success(items)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Resolution suggestions timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Resolution suggestions failed", e)
            Result.failure(Exception(formatFirebaseAiError(e), e))
        }
    }

    suspend fun optimizeHerComfortPlan(
        cycleDay: Int,
        phase: String,
        cramps: Int,
        energy: Int,
        currentSummary: String
    ): Result<String> {
        return try {
            val prompt = """
                The user voluntarily requested an optional, cycle-aware day adjustment suggestion inside RAZABERRY HER.
                Rules: Not medical advice. Never diagnose. User's actual reported condition (cramps=$cramps/5, energy=$energy/5) overrides generic cycle day $cycleDay ($phase).
                Never postpone exams/deadlines automatically. Suggest gentle +15-20m recovery buffers or lighter workout options if uncomfortable, or normal plan if energetic.
                Current blocks: $currentSummary
                Respond concisely in 3-4 clear bullet points for user confirmation.
            """.trimIndent()
            val result = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            Result.success(result.ifBlank { "Keep normal schedule or add 15m recovery buffers between study blocks." })
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("AI optimization timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Her comfort optimization failed", e)
            Result.failure(Exception(formatFirebaseAiError(e), e))
        }
    }

    suspend fun suggestQuickCaptureRoute(
        rawText: String,
        defaultDate: String
    ): Result<QuickCaptureRouteSuggestion> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return Result.success(QuickCaptureRouter.suggestOffline("", defaultDate))
        }
        return try {
            val prompt = """
                Classify this short personal capture into ONE destination for RAZABERRY LIFEOS.
                Types: TASK, REMINDER, NOTE, IDEA, GOAL, EXPENSE, LEARNING, MILESTONE.
                Modules: My Day, Universal Calendar, Knowledge Vault, My Year, Finance, Analytics.
                Default date: $defaultDate. Never invent amounts.
                Capture text: $trimmed
            """.trimIndent()
            val jsonStr = runWithFallback(primaryCaptureModel, fallbackCaptureModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            val obj = JSONObject(jsonStr)
            val parsedType = QuickCaptureType.fromRaw(obj.optString("captureType", "NOTE"))
            val parsedAmount = obj.optDouble("amountInr", 0.0).takeIf { it > 0.0 && !it.isNaN() }
            Result.success(
                QuickCaptureRouteSuggestion(
                    captureType = parsedType,
                    targetModule = obj.optString("targetModule", parsedType.defaultModule).ifBlank { parsedType.defaultModule },
                    category = obj.optString("category", parsedType.defaultCategory).ifBlank { parsedType.defaultCategory },
                    suggestedDate = obj.optString("suggestedDate", defaultDate).ifBlank { defaultDate },
                    amountInr = parsedAmount,
                    source = "AI Suggestion"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isAppCheckError(e)) {
                Log.e(TAG, "Quick capture AI routing failed App Check attestation", e)
            } else {
                Log.w(TAG, "Quick capture AI routing fell back to offline rules", e)
            }
            Result.success(QuickCaptureRouter.suggestOffline(trimmed, defaultDate))
        }
    }

    suspend fun assistWithVaultSelection(
        selectedItems: List<VaultItem>,
        taskMode: String,
        userQuestion: String
    ): Result<VaultAssistantResponse> {
        if (selectedItems.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one Vault note to authorize AI access."))
        }
        return try {
            val corpus = selectedItems.take(6).joinToString("\n\n---\n\n") { item ->
                "TITLE: ${item.title}\nTYPE: ${item.itemType}\nTAGS: ${item.tags}\nCONTENT:\n${item.content.take(1500)}"
            }
            val prompt = """
                You are the private Knowledge Vault Assistant for RAZABERRY LIFEOS.
                PRIVACY & HONESTY RULES:
                1. Use ONLY the explicitly authorized notes provided below. Do NOT claim access to any other documents.
                2. Strictly separate documentFacts (directly from the text) from generatedExplanations (your teaching synthesis).
                3. Cite source titles in sourceCitations.
                4. Task requested: $taskMode.
                5. User question: ${userQuestion.ifBlank { "Summarize, find links between notes, and generate revision flashcards." }}

                AUTHORIZED NOTES:
                $corpus
            """.trimIndent()
            val jsonStr = runWithFallback(primaryVaultModel, fallbackVaultModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            val obj = JSONObject(jsonStr)
            val facts = obj.optJSONArray("documentFacts")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val explanations = obj.optString("generatedExplanations", "")
            val citations = obj.optJSONArray("sourceCitations")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val questions = obj.optJSONArray("practiceQuestions")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val cardsArr = obj.optJSONArray("flashcards") ?: org.json.JSONArray()
            val cards = (0 until cardsArr.length()).map { idx ->
                val c = cardsArr.getJSONObject(idx)
                VaultFlashcardDraft(
                    front = c.optString("front", ""),
                    back = c.optString("back", ""),
                    sourceTitle = c.optString("sourceTitle", selectedItems.first().title)
                )
            }.filter { it.front.isNotBlank() && it.back.isNotBlank() }

            Result.success(VaultAssistantResponse(facts, explanations, citations, questions, cards))
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Vault Assistant timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Vault AI assistant failed", e)
            Result.failure(Exception(formatFirebaseAiError(e), e))
        }
    }
}
