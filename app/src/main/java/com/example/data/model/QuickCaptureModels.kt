package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class QuickCaptureType(
    val label: String,
    val defaultModule: String,
    val defaultCategory: String
) {
    TASK("Task", "My Day", "Personal"),
    REMINDER("Reminder", "Universal Calendar", "Reminder"),
    NOTE("Note", "Knowledge Vault", "Note"),
    IDEA("Idea", "Knowledge Vault", "Idea"),
    GOAL("Goal", "My Year", "Personal Development"),
    EXPENSE("Expense", "Finance", "Personal"),
    LEARNING("Learning", "Analytics", "Academics"),
    MILESTONE("Milestone", "My Year", "Project");

    companion object {
        fun fromRaw(raw: String?): QuickCaptureType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class QuickCaptureItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val captureType: String = QuickCaptureType.NOTE.name,
    val rawText: String = "",
    val targetModule: String = "Knowledge Vault",
    val category: String = "Note",
    val suggestedDate: String = "",
    val amountInr: Double = 0.0,
    val attachmentUri: String = "",
    val syncedToCollection: String = "",
    val syncedToDocId: String = "",
    val idempotencyKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("captureType", captureType.take(24))
        put("rawText", rawText.take(1000))
        put("targetModule", targetModule.take(40))
        put("category", category.take(40))
        if (suggestedDate.isNotBlank()) put("suggestedDate", suggestedDate.take(20))
        if (amountInr > 0.0) put("amountInr", amountInr)
        if (attachmentUri.isNotBlank()) put("attachmentUri", attachmentUri.take(300))
        if (syncedToCollection.isNotBlank()) put("syncedToCollection", syncedToCollection.take(40))
        if (syncedToDocId.isNotBlank()) put("syncedToDocId", syncedToDocId.take(128))
        if (idempotencyKey.isNotBlank()) put("idempotencyKey", idempotencyKey.take(64))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

data class QuickCaptureRouteSuggestion(
    val captureType: QuickCaptureType,
    val targetModule: String,
    val category: String,
    val suggestedDate: String,
    val amountInr: Double? = null,
    val source: String = "Offline Rule"
)

/**
 * Instant (<5ms) deterministic offline classifier for Universal Quick Capture.
 * Used immediately when typing and as a reliable fallback when offline or AI times out.
 */
object QuickCaptureRouter {

    private val rupeeAmountRegex = Regex("(?:₹|rs\\.?|inr)\\s*([0-9]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
    private val plainSpendRegex = Regex("\\b(?:spent|paid|bought|cost)\\s+(?:₹|rs\\.?|inr)?\\s*([0-9]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)

    fun suggestOffline(rawText: String, defaultDate: String): QuickCaptureRouteSuggestion {
        val text = rawText.trim()
        val lower = text.lowercase()

        val amountMatch = rupeeAmountRegex.find(text) ?: plainSpendRegex.find(text)
        val parsedAmount = amountMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()

        return when {
            parsedAmount != null || listOf("spent", "paid", "expense", "bought", "₹", "rs.").any { it in lower } -> {
                val cat = when {
                    listOf("food", "lunch", "dinner", "coffee", "snack", "tea", "mess").any { it in lower } -> "Food"
                    listOf("bus", "auto", "metro", "cab", "uber", "fuel", "petrol", "train").any { it in lower } -> "Transportation"
                    listOf("book", "fee", "tuition", "exam", "course", "pen", "college").any { it in lower } -> "Education"
                    listOf("gym", "protein", "fitness", "workout").any { it in lower } -> "Fitness"
                    listOf("netflix", "spotify", "subscription", "plan").any { it in lower } -> "Subscriptions"
                    listOf("movie", "game", "entertainment").any { it in lower } -> "Entertainment"
                    listOf("shirt", "shoe", "amazon", "shop").any { it in lower } -> "Shopping"
                    else -> "Personal"
                }
                QuickCaptureRouteSuggestion(
                    captureType = QuickCaptureType.EXPENSE,
                    targetModule = "Finance",
                    category = cat,
                    suggestedDate = defaultDate,
                    amountInr = parsedAmount
                )
            }
            listOf("remind", "reminder", "alarm", "notify", "due", "deadline", "submit").any { it in lower } ->
                QuickCaptureRouteSuggestion(QuickCaptureType.REMINDER, "Universal Calendar", "Reminder", defaultDate)
            listOf("milestone", "shipped", "finished feature", "deployed", "completed v1", "pr merged").any { it in lower } ->
                QuickCaptureRouteSuggestion(QuickCaptureType.MILESTONE, "My Year", "Project", defaultDate)
            listOf("goal", "resolution", "target", "aim to", "this year").any { it in lower } ->
                QuickCaptureRouteSuggestion(QuickCaptureType.GOAL, "My Year", "Personal Development", defaultDate)
            listOf("idea", "startup", "concept", "what if", "app idea", "feature idea").any { it in lower } ->
                QuickCaptureRouteSuggestion(QuickCaptureType.IDEA, "Knowledge Vault", "Idea", defaultDate)
            listOf("learned", "insight", "realised", "realized", "revision", "mistake", "concept:", "umpire").any { it in lower } ->
                QuickCaptureRouteSuggestion(QuickCaptureType.LEARNING, "Analytics", "Academics", defaultDate)
            listOf("todo", "task", "complete", "finish", "study", "call", "email", "practice", "workout").any { it in lower } ->
                QuickCaptureRouteSuggestion(QuickCaptureType.TASK, "My Day", "Personal", defaultDate)
            else ->
                QuickCaptureRouteSuggestion(QuickCaptureType.NOTE, "Knowledge Vault", "Note", defaultDate)
        }
    }
}
