package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    SAVING("Saving");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = TransactionType.EXPENSE.name,
    val amountInr: Double = 0.0,
    val category: String = "General",
    val note: String = "",
    val date: String = "",
    val recurring: Boolean = false,
    val receiptUriRef: String = "",
    val source: String = "REAL_LOG", // REAL_LOG | SANDBOX_LAB
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("txType", txType.take(20))
        put("amountInr", amountInr.coerceAtLeast(0.0))
        put("category", category.take(40))
        put("note", note.take(300))
        put("date", date.take(20))
        put("recurring", recurring)
        put("receiptUriRef", receiptUriRef.take(300))
        put("source", source.take(24))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class FinanceBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "", // YYYY-MM
    val category: String = "",
    val limitInr: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("monthKey", monthKey.take(10))
        put("category", category.take(40))
        put("limitInr", limitInr.coerceAtLeast(0.0))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetInr: Double = 0.0,
    val savedInr: Double = 0.0,
    val deadline: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("title", title.take(120))
        put("targetInr", targetInr.coerceAtLeast(1.0))
        put("savedInr", savedInr.coerceAtLeast(0.0))
        put("deadline", deadline.take(20))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val triggerType: String = "HABIT_MISSED", // HABIT_MISSED | EXAM_SOON | BUDGET_EXCEEDED | FOCUS_COMPLETE | WORKOUT_FATIGUE
    val conditionKey: String = "ANY",
    val actionType: String = "DRAFT_REMINDER", // DRAFT_REMINDER | DRAFT_RESCHEDULE | DRAFT_REST_DAY | DRAFT_REVIEW
    val actionPayload: String = "",
    val enabled: Boolean = true,
    val requiresApproval: Boolean = true,
    val isDraft: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("name", name.take(120))
        put("triggerType", triggerType.take(40))
        put("conditionKey", conditionKey.take(60))
        put("actionType", actionType.take(40))
        put("actionPayload", actionPayload.take(300))
        put("enabled", enabled)
        put("requiresApproval", requiresApproval)
        put("isDraft", isDraft)
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class AutomationLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ruleId: String = "",
    val ruleName: String = "",
    val eventKey: String = "", // idempotency key to prevent duplicate execution / loops
    val status: String = "PROPOSED", // PROPOSED | APPLIED | UNDONE | SKIPPED_GUARD
    val summary: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("ruleId", ruleId.take(128))
        put("ruleName", ruleName.take(120))
        put("eventKey", eventKey.take(128))
        put("status", status.take(24))
        put("summary", summary.take(400))
        put("timestampMs", timestampMs)
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}
