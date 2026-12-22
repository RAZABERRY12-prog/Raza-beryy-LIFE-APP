package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FocusCategory(val label: String) {
    ACADEMIC("Academic Revision"),
    PROGRAMMING("Programming & Tech"),
    READING("Reading"),
    PROJECT("Project Development"),
    LEARNING("Personal Learning"),
    CUSTOM("Custom Activity");

    companion object {
        fun fromRaw(raw: String?): FocusCategory =
            entries.firstOrNull { it.name == raw } ?: ACADEMIC
    }
}

enum class FocusTimerPreset(val label: String, val focusMinutes: Int, val breakMinutes: Int) {
    POMODORO("Pomodoro 25/5", 25, 5),
    EXTENDED("Extended 50/10", 50, 10),
    DEEP_WORK("Deep Work 90m", 90, 15),
    CUSTOM("Custom", 40, 10);

    companion object {
        fun fromRaw(raw: String?): FocusTimerPreset =
            entries.firstOrNull { it.name == raw } ?: POMODORO
    }
}

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = FocusCategory.ACADEMIC.name,
    val title: String = "",
    val preset: String = FocusTimerPreset.POMODORO.name,
    val targetMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val elapsedSeconds: Int = 0,
    val actualFocusedSeconds: Int = 0,
    val interruptionCount: Int = 0,
    val distractionCauses: String = "",
    val checklistSummary: String = "",
    val notes: String = "",
    val completionCriteria: String = "",
    val reflectionAccomplished: String = "",
    val focusRating: Int = 3,
    val reflectionInterrupted: String = "",
    val reflectionImprove: String = "",
    val linkedEntityType: String = "NONE",
    val linkedEntityId: String = "",
    val evidenceVerified: Boolean = false,
    val completed: Boolean = false,
    val xpAwarded: Int = 0,
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("category", category.take(30))
        put("title", title.take(160))
        put("preset", preset.take(24))
        put("targetMinutes", targetMinutes.coerceIn(1, 180))
        put("breakMinutes", breakMinutes.coerceIn(0, 60))
        put("elapsedSeconds", elapsedSeconds.coerceAtLeast(0))
        put("actualFocusedSeconds", actualFocusedSeconds.coerceAtLeast(0))
        put("interruptionCount", interruptionCount.coerceAtLeast(0))
        put("distractionCauses", distractionCauses.take(400))
        put("checklistSummary", checklistSummary.take(500))
        put("notes", notes.take(1500))
        put("completionCriteria", completionCriteria.take(240))
        put("reflectionAccomplished", reflectionAccomplished.take(500))
        put("focusRating", focusRating.coerceIn(1, 5))
        put("reflectionInterrupted", reflectionInterrupted.take(400))
        put("reflectionImprove", reflectionImprove.take(400))
        put("linkedEntityType", linkedEntityType.take(30))
        put("linkedEntityId", linkedEntityId.take(128))
        put("evidenceVerified", evidenceVerified)
        put("completed", completed)
        put("xpAwarded", xpAwarded.coerceIn(0, 60))
        put("date", date.take(20))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class VaultFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val parentFolderId: String = "",
    val colorTag: String = "orange",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("name", name.take(80))
        put("parentFolderId", parentFolderId.take(128))
        put("colorTag", colorTag.take(24))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

enum class VaultItemType(val label: String) {
    NOTE("Note"),
    ACADEMIC("Academic Concept"),
    PROGRAMMING("Programming Guide"),
    RESEARCH("Research"),
    FINANCE("Finance Knowledge"),
    BUSINESS_IDEA("Business Idea"),
    READING("Reading Note"),
    OBSERVATION("Observation"),
    PDF("PDF Doc"),
    DOCX("DOCX Doc"),
    TXT("TXT Doc"),
    CSV("CSV Data"),
    IMAGE("Image Ref");

    companion object {
        fun fromRaw(raw: String?): VaultItemType =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class VaultItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val folderId: String = "",
    val title: String = "",
    val itemType: String = VaultItemType.NOTE.name,
    val content: String = "",
    val localUriRef: String = "",
    val mimeType: String = "text/plain",
    val tags: String = "",
    val favorite: Boolean = false,
    val linkedDomain: String = "NONE", // NONE | SUBJECT | SKILL | PROJECT | RESOLUTION | HABIT | EXPERIMENT | READING
    val linkedEntityId: String = "",
    val aiSummary: String = "",
    val aiFactsUsed: String = "",
    val aiCitations: String = "",
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("folderId", folderId.take(128))
        put("title", title.take(160))
        put("itemType", itemType.take(24))
        put("content", content.take(4000))
        put("localUriRef", localUriRef.take(300))
        put("mimeType", mimeType.take(80))
        put("tags", tags.take(240))
        put("favorite", favorite)
        put("linkedDomain", linkedDomain.take(30))
        put("linkedEntityId", linkedEntityId.take(128))
        put("aiSummary", aiSummary.take(1000))
        put("aiFactsUsed", aiFactsUsed.take(1000))
        put("aiCitations", aiCitations.take(400))
        put("date", date.take(20))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class DashboardLayoutConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Default Layout",
    val widgetOrderCsv: String = DEFAULT_WIDGET_ORDER,
    val hiddenWidgetsCsv: String = "",
    val compactWidgetsCsv: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("name", name.take(60))
        put("widgetOrderCsv", widgetOrderCsv.take(300))
        put("hiddenWidgetsCsv", hiddenWidgetsCsv.take(300))
        put("compactWidgetsCsv", compactWidgetsCsv.take(300))
        put("active", active)
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    companion object {
        const val DEFAULT_WIDGET_ORDER = "PRIORITIES,DOMAIN_PROGRESS,BRIEFING,SUMMARY,OUTLETS"
    }
}
