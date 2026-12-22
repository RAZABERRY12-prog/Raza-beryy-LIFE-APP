package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskCategory(val label: String) {
    CLASS("Class"),
    EXAM("Exam"),
    ASSIGNMENT("Assignment"),
    MEETING("Meeting"),
    PROJECT("Project"),
    STUDY("Study"),
    PERSONAL("Personal"),
    BREAK("Break");

    companion object {
        fun fromRaw(raw: String): TaskCategory =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: PERSONAL
    }
}

enum class TaskPriority(val label: String, val rank: Int) {
    CRITICAL("Critical", 4),
    HIGH("High", 3),
    MEDIUM("Medium", 2),
    LOW("Low", 1);

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class IntegrationStatus(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    PERMISSION_DENIED("Permission Denied"),
    UNAVAILABLE_ALTERNATIVE("Use Import / Share"),
    ERROR("Sync Error")
}

@Keep
@IgnoreExtraProperties
data class UnifiedTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val sourceApp: String = "MANUAL",
    val sourceRef: String = "",
    val category: String = TaskCategory.PERSONAL.name,
    val subject: String = "",
    val deadlineDate: String = "", // YYYY-MM-DD
    val deadlineTime: String = "", // HH:mm
    val estimatedMinutes: Int = 45,
    val actualMinutes: Int = 0,
    val priorityLevel: String = TaskPriority.MEDIUM.name,
    val priorityScore: Int = 50,
    val priorityOverride: Boolean = false,
    val userImportance: Int = 3, // 1..5
    val isFixed: Boolean = false,
    val status: String = "PENDING", // PENDING | IN_PROGRESS | COMPLETED | MISSED | NEEDS_CONFIRMATION
    val confirmed: Boolean = true,
    val reminderLeadMinutes: Int = 60,
    val attachmentUriRef: String = "",
    val duplicateKey: String = "",
    val assignedDate: String = "",
    val assignedStartMinutes: Int = -1,
    val assignedEndMinutes: Int = -1,
    val dependsOnTaskId: String = "",
    val confidenceNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("title", title.take(160))
        put("description", description.take(600))
        put("sourceApp", sourceApp.take(40))
        put("sourceRef", sourceRef.take(300))
        put("category", category.take(24))
        put("subject", subject.take(80))
        put("deadlineDate", deadlineDate.take(20))
        put("deadlineTime", deadlineTime.take(10))
        put("estimatedMinutes", estimatedMinutes.coerceIn(5, 600))
        put("actualMinutes", actualMinutes.coerceIn(0, 1440))
        put("priorityLevel", priorityLevel.take(16))
        put("priorityScore", priorityScore.coerceIn(0, 100))
        put("priorityOverride", priorityOverride)
        put("userImportance", userImportance.coerceIn(1, 5))
        put("isFixed", isFixed)
        put("status", status.take(24))
        put("confirmed", confirmed)
        put("reminderLeadMinutes", reminderLeadMinutes.coerceIn(0, 10080))
        put("attachmentUriRef", attachmentUriRef.take(300))
        put("duplicateKey", duplicateKey.take(128))
        put("assignedDate", assignedDate.take(20))
        put("assignedStartMinutes", assignedStartMinutes.coerceIn(-1, 1439))
        put("assignedEndMinutes", assignedEndMinutes.coerceIn(-1, 1440))
        put("dependsOnTaskId", dependsOnTaskId.take(128))
        put("confidenceNote", confidenceNote.take(200))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class IntegrationState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val providerKey: String = "",
    val displayName: String = "",
    val status: String = IntegrationStatus.DISCONNECTED.name,
    val authMethod: String = "ANDROID_SHARE",
    val lastSyncedIso: String = "",
    val statusDetail: String = "",
    val itemsImported: Int = 0,
    val enabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("providerKey", providerKey.take(40))
        put("displayName", displayName.take(80))
        put("status", status.take(32))
        put("authMethod", authMethod.take(32))
        put("lastSyncedIso", lastSyncedIso.take(40))
        put("statusDetail", statusDetail.take(260))
        put("itemsImported", itemsImported.coerceAtLeast(0))
        put("enabled", enabled)
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class SmartNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "DEADLINES", // ACADEMIC | EXAMINATION | ASSIGNMENTS | MEETINGS | PERSONAL | DEADLINES | SCHEDULE_CHANGES
    val title: String = "",
    val body: String = "",
    val linkedTaskId: String = "",
    val dueDate: String = "",
    val priorityLevel: String = TaskPriority.MEDIUM.name,
    val read: Boolean = false,
    val dismissed: Boolean = false,
    val snoozedUntilIso: String = "",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("category", category.take(24))
        put("title", title.take(140))
        put("body", body.take(400))
        put("linkedTaskId", linkedTaskId.take(128))
        put("dueDate", dueDate.take(20))
        put("priorityLevel", priorityLevel.take(16))
        put("read", read)
        put("dismissed", dismissed)
        put("snoozedUntilIso", snoozedUntilIso.take(40))
        put("dateIso", dateIso.take(40))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ExamPrepPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val examDate: String = "",
    val examTime: String = "",
    val location: String = "",
    val syllabusChaptersCsv: String = "",
    val completedChaptersCsv: String = "",
    val importantQuestions: String = "",
    val studyMaterialsRef: String = "",
    val estimatedPrepHours: Double = 8.0,
    val practiceSessionsDone: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("subjectName", subjectName.take(120))
        put("examDate", examDate.take(20))
        put("examTime", examTime.take(16))
        put("location", location.take(100))
        put("syllabusChaptersCsv", syllabusChaptersCsv.take(1000))
        put("completedChaptersCsv", completedChaptersCsv.take(1000))
        put("importantQuestions", importantQuestions.take(1000))
        put("studyMaterialsRef", studyMaterialsRef.take(300))
        put("estimatedPrepHours", estimatedPrepHours.coerceIn(0.5, 200.0))
        put("practiceSessionsDone", practiceSessionsDone.coerceIn(0, 200))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ProductivityPattern(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val trackingEnabled: Boolean = true,
    val preferredStudyStartMin: Int = 18 * 60,
    val preferredStudyEndMin: Int = 22 * 60,
    val preferredBreakMinutes: Int = 15,
    val actualToEstimatedRatio: Double = 1.0,
    val totalCompletedCount: Int = 0,
    val totalPostponedCount: Int = 0,
    val defaultReminderLeadMinutes: Int = 60,
    val lastUpdatedIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("trackingEnabled", trackingEnabled)
        put("preferredStudyStartMin", preferredStudyStartMin.coerceIn(0, 1439))
        put("preferredStudyEndMin", preferredStudyEndMin.coerceIn(0, 1440))
        put("preferredBreakMinutes", preferredBreakMinutes.coerceIn(5, 60))
        put("actualToEstimatedRatio", actualToEstimatedRatio.coerceIn(0.5, 3.0))
        put("totalCompletedCount", totalCompletedCount.coerceAtLeast(0))
        put("totalPostponedCount", totalPostponedCount.coerceAtLeast(0))
        put("defaultReminderLeadMinutes", defaultReminderLeadMinutes.coerceIn(5, 1440))
        put("lastUpdatedIso", lastUpdatedIso.take(40))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

data class IntegrationCatalogEntry(
    val providerKey: String,
    val displayName: String,
    val subtitle: String,
    val authMethod: String,
    val defaultStatus: IntegrationStatus,
    val honestNote: String
)

object IntegrationCatalog {
    val providers: List<IntegrationCatalogEntry> = listOf(
        IntegrationCatalogEntry(
            providerKey = "whatsapp",
            displayName = "WhatsApp (Authorized Share)",
            subtitle = "Share class announcements, screenshots & deadlines via Android Share sheet",
            authMethod = "ANDROID_SHARE",
            defaultStatus = IntegrationStatus.UNAVAILABLE_ALTERNATIVE,
            honestNote = "Does not bypass encryption or scrape private chats. Share any WhatsApp message text OR screenshot directly into Razaberry to extract tasks."
        ),
        IntegrationCatalogEntry(
            providerKey = "google_calendar",
            displayName = "Google Calendar",
            subtitle = "OAuth 2.0 PKCE live sync or secret .ics calendar URL",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set GOOGLE_OAUTH_CLIENT_ID in AI Studio Secrets for live OAuth 2.0 PKCE (redirect: razaberry://oauth/callback), or paste your Google Calendar secret .ics URL above."
        ),
        IntegrationCatalogEntry(
            providerKey = "google_classroom",
            displayName = "Google Classroom",
            subtitle = "Coursework deadlines, upcoming assignments & class announcements",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set GOOGLE_OAUTH_CLIENT_ID in AI Studio Secrets for live Classroom API sync, or paste announcements/upload screenshots above."
        ),
        IntegrationCatalogEntry(
            providerKey = "microsoft_outlook",
            displayName = "Microsoft Outlook",
            subtitle = "Emails with deadlines, calendar events & meeting invites",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set MICROSOFT_CLIENT_ID in AI Studio Secrets for live Graph OAuth 2.0 PKCE, or paste your Outlook published .ics URL above."
        ),
        IntegrationCatalogEntry(
            providerKey = "microsoft_teams",
            displayName = "Microsoft Teams",
            subtitle = "Online meeting sync, recurring classes & invites",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set MICROSOFT_CLIENT_ID in AI Studio Secrets for live Teams online meeting sync via Microsoft Graph, or share invite text/ics above."
        ),
        IntegrationCatalogEntry(
            providerKey = "university_portal",
            displayName = "University / College Portal",
            subtitle = "Live .ics calendar feed + PDF, exam dates, lab timetables & screenshots",
            authMethod = "DOC_IMPORT",
            defaultStatus = IntegrationStatus.UNAVAILABLE_ALTERNATIVE,
            honestNote = "Works immediately with ANY university portal, ERP, or timetable .ics link (https:// or webcal://) in the Live Feed card above, plus PDF/CSV/photo upload."
        ),
        IntegrationCatalogEntry(
            providerKey = "gmail",
            displayName = "Gmail",
            subtitle = "Actionable assignment & exam deadline detection",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set GOOGLE_OAUTH_CLIENT_ID in AI Studio Secrets for read-only Gmail deadline sync, or paste email text above."
        ),
        IntegrationCatalogEntry(
            providerKey = "zoom",
            displayName = "Zoom",
            subtitle = "Scheduled lectures & meeting timings",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set ZOOM_CLIENT_ID in AI Studio Secrets for live Zoom meeting sync (PKCE), or share invite text/.ics above."
        ),
        IntegrationCatalogEntry(
            providerKey = "notion",
            displayName = "Notion",
            subtitle = "Sync study databases & project trackers",
            authMethod = "OAUTH_2",
            defaultStatus = IntegrationStatus.DISCONNECTED,
            honestNote = "Set NOTION_CLIENT_ID in AI Studio Secrets to launch Notion OAuth (public PKCE may require confidential backend); CSV/JSON export also supported."
        ),
        IntegrationCatalogEntry(
            providerKey = "moodle",
            displayName = "Moodle / Canvas LMS",
            subtitle = "Assignments, quizzes & syllabus deadlines via live .ics feed",
            authMethod = "ICS_FEED",
            defaultStatus = IntegrationStatus.UNAVAILABLE_ALTERNATIVE,
            honestNote = "Copy your Canvas or Moodle Calendar Export (.ics) HTTPS URL and paste it into Live University & Calendar Sync above — zero OAuth setup required."
        )
    )
}
