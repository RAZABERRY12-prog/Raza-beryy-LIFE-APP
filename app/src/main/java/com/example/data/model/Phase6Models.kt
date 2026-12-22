package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ConnectGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val groupType: String = "STUDY_GROUP", // STUDY_GROUP | PROJECT | CHALLENGE | EVENT
    val description: String = "",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val discussionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("name", name.take(100))
        put("groupType", groupType.take(24))
        put("description", description.take(400))
        put("adminUid", adminUid)
        put("memberUids", memberUids.distinct().take(50))
        put("inviteCode", inviteCode.take(24))
        put("discussionNote", discussionNote.take(600))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUid: String = "",
    val blockedName: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("blockedUid", blockedUid.take(128))
        put("blockedName", blockedName.take(80))
        put("reason", reason.take(240))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetUid: String = "",
    val targetType: String = "USER", // USER | POST | GROUP
    val reason: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("reporterUid", reporterUid)
        put("targetUid", targetUid.take(128))
        put("targetType", targetType.take(24))
        put("reason", reason.take(400))
        put("status", status.take(20))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class DeviceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceLabel: String = "",
    val platform: String = "Android",
    val lastActiveIso: String = "",
    val revoked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("deviceLabel", deviceLabel.take(80))
        put("platform", platform.take(24))
        put("lastActiveIso", lastActiveIso.take(40))
        put("revoked", revoked)
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "SIGN_IN", // SIGN_IN | SESSION_REVOKED | EXPORT | VAULT_LOCK_TOGGLED | AI_MEMORY_RESET | REPORT_FILED
    val summary: String = "",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("eventType", eventType.take(32))
        put("summary", summary.take(240))
        put("dateIso", dateIso.take(40))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class AiMemorySettings(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val allowScheduleContext: Boolean = true,
    val allowStudyContext: Boolean = true,
    val allowWorkoutContext: Boolean = true,
    val allowVaultOnSelectionOnly: Boolean = true,
    val allowFinanceContext: Boolean = false,
    val allowHerContext: Boolean = false,
    val lastResetIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("allowScheduleContext", allowScheduleContext)
        put("allowStudyContext", allowStudyContext)
        put("allowWorkoutContext", allowWorkoutContext)
        put("allowVaultOnSelectionOnly", allowVaultOnSelectionOnly)
        put("allowFinanceContext", allowFinanceContext)
        put("allowHerContext", allowHerContext)
        put("lastResetIso", lastResetIso.take(40))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class WellbeingSettings(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val enabled: Boolean = false,
    val dailyScreenGoalMinutes: Int = 180,
    val focusGoalMinutes: Int = 90,
    val offlineBreakMinutes: Int = 30,
    val distractingAppsCsv: String = "",
    val manualTodayScreenMinutes: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> = buildMap {
        put("userId", userId)
        put("enabled", enabled)
        put("dailyScreenGoalMinutes", dailyScreenGoalMinutes.coerceIn(15, 960))
        put("focusGoalMinutes", focusGoalMinutes.coerceIn(10, 480))
        put("offlineBreakMinutes", offlineBreakMinutes.coerceIn(5, 240))
        put("distractingAppsCsv", distractingAppsCsv.take(300))
        put("manualTodayScreenMinutes", manualTodayScreenMinutes.coerceIn(0, 1440))
        if (isCreate) put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}
