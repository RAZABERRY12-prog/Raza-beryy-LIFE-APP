package com.example.ui

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AiMemorySettings
import com.example.data.model.BlockedUser
import com.example.data.model.ConnectGroup
import com.example.data.model.DeviceSession
import com.example.data.model.SecurityEvent
import com.example.data.model.WellbeingSettings
import com.example.data.repository.Phase6Repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

data class Phase6UiState(
    val deviceSessions: List<DeviceSession> = emptyList(),
    val securityEvents: List<SecurityEvent> = emptyList(),
    val blockedUsers: List<BlockedUser> = emptyList(),
    val aiMemorySettings: AiMemorySettings = AiMemorySettings(),
    val wellbeingSettings: WellbeingSettings = WellbeingSettings(),
    val connectGroups: List<ConnectGroup> = emptyList(),
    val message: String? = null,
    val error: String? = null
)

class Phase6ViewModel(
    private val uid: String,
    private val repo: Phase6Repository
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val securityPart = combine(
        repo.observeDeviceSessions(uid),
        repo.observeSecurityEvents(uid),
        repo.observeBlockedUsers(uid)
    ) { sessions, events, blocked -> Triple(sessions, events, blocked) }

    private val settingsPart = combine(
        repo.observeAiMemorySettings(uid),
        repo.observeWellbeingSettings(uid),
        repo.observeMyConnectGroups(uid)
    ) { aiMem, wb, groups -> Triple(aiMem, wb, groups) }

    val uiState: StateFlow<Phase6UiState> = combine(
        securityPart,
        settingsPart,
        messageFlow,
        errorFlow
    ) { (sessions, events, blocked), (aiMem, wb, groups), msg, err ->
        Phase6UiState(
            deviceSessions = sessions.sortedByDescending { it.lastActiveIso },
            securityEvents = events.sortedByDescending { it.dateIso },
            blockedUsers = blocked,
            aiMemorySettings = aiMem,
            wellbeingSettings = wb,
            connectGroups = groups.sortedBy { it.name },
            message = msg,
            error = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Phase6UiState())

    init {
        viewModelScope.launch {
            val deviceId = "dev_${Build.MODEL.replace(Regex("[^a-zA-Z0-9]"), "_").take(24)}"
            repo.saveDeviceSession(
                DeviceSession(
                    id = deviceId,
                    userId = uid,
                    deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Device" },
                    platform = "Android ${Build.VERSION.RELEASE}",
                    lastActiveIso = Instant.now().toString(),
                    revoked = false
                )
            )
        }
    }

    fun revokeDeviceSession(session: DeviceSession) {
        viewModelScope.launch {
            repo.saveDeviceSession(session.copy(revoked = true))
                .onSuccess {
                    repo.logSecurityEvent("SESSION_REVOKED", "Marked session revoked: ${session.deviceLabel}")
                    messageFlow.value = "Session flagged as revoked."
                }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun saveAiMemorySettings(settings: AiMemorySettings) {
        viewModelScope.launch {
            repo.saveAiMemorySettings(settings.copy(userId = uid))
                .onSuccess { messageFlow.value = "AI memory preferences updated." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun resetAiMemory() {
        val cleared = AiMemorySettings(
            userId = uid,
            allowScheduleContext = false,
            allowStudyContext = false,
            allowWorkoutContext = false,
            allowVaultOnSelectionOnly = true,
            allowFinanceContext = false,
            allowHerContext = false,
            lastResetIso = Instant.now().toString()
        )
        viewModelScope.launch {
            repo.saveAiMemorySettings(cleared)
                .onSuccess {
                    repo.logSecurityEvent("AI_MEMORY_RESET", "Disabled optional AI context sharing and reset preferences")
                    messageFlow.value = "AI memory context reset."
                }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun saveWellbeingSettings(settings: WellbeingSettings) {
        viewModelScope.launch {
            repo.saveWellbeingSettings(settings.copy(userId = uid))
                .onSuccess { messageFlow.value = "Wellbeing preferences saved." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun createConnectGroup(name: String, groupType: String, description: String) {
        viewModelScope.launch {
            repo.createConnectGroup(name, groupType, description)
                .onSuccess { messageFlow.value = "Created private group '$name'." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun postGroupDiscussion(group: ConnectGroup, note: String) {
        viewModelScope.launch {
            repo.updateGroupDiscussion(group, note)
                .onSuccess { messageFlow.value = "Posted note to ${group.name}." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun leaveGroup(group: ConnectGroup) {
        viewModelScope.launch {
            repo.leaveConnectGroup(group)
                .onSuccess { messageFlow.value = "Left ${group.name} and revoked group access." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun blockUser(blockedUid: String, blockedName: String, reason: String) {
        viewModelScope.launch {
            repo.blockUser(blockedUid, blockedName, reason)
                .onSuccess { messageFlow.value = "Blocked $blockedName." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun unblockUser(blocked: BlockedUser) {
        val docId = blocked.id.ifBlank {
            blocked.blockedUid.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
        }
        viewModelScope.launch {
            repo.unblockUser(docId)
                .onSuccess { messageFlow.value = "Unblocked ${blocked.blockedName}." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun logLockPreferenceChange(moduleLabel: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.logSecurityEvent(
                "VAULT_LOCK_TOGGLED",
                "$moduleLabel lock preference set to ${if (enabled) "ON" else "OFF"}"
            )
        }
    }

    fun reportTarget(targetUid: String, targetType: String, reason: String) {
        viewModelScope.launch {
            repo.fileModerationReport(targetUid, targetType, reason)
                .onSuccess { messageFlow.value = "Moderation report submitted." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun logExportEvent() {
        viewModelScope.launch {
            repo.logSecurityEvent("EXPORT", "User initiated encrypted/portable backup export")
        }
    }

    fun clearMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }

    companion object {
        fun factory(uid: String, repo: Phase6Repository): ViewModelProvider.Factory = viewModelFactory {
            initializer { Phase6ViewModel(uid, repo) }
        }
    }
}
