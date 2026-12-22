package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.FocusEngine
import com.example.data.ai.GeminiAiRepository
import com.example.data.ai.VaultAssistantResponse
import com.example.data.ai.VaultFlashcardDraft
import com.example.data.model.DashboardLayoutConfig
import com.example.data.model.FocusCategory
import com.example.data.model.FocusSession
import com.example.data.model.FocusTimerPreset
import com.example.data.model.RevisionItem
import com.example.data.model.VaultFolder
import com.example.data.model.VaultItem
import com.example.data.repository.LifeOsRepository
import com.example.data.repository.Phase3Repository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ActiveFocusTimerState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val title: String = "",
    val category: FocusCategory = FocusCategory.ACADEMIC,
    val preset: FocusTimerPreset = FocusTimerPreset.POMODORO,
    val targetMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val elapsedSeconds: Int = 0,
    val focusedSeconds: Int = 0,
    val interruptionCount: Int = 0,
    val distractionCauses: List<String> = emptyList(),
    val checklistText: String = "",
    val notesText: String = "",
    val completionCriteria: String = "",
    val awaitingReview: Boolean = false
)

data class Phase3UiState(
    val focusSessions: List<FocusSession> = emptyList(),
    val vaultFolders: List<VaultFolder> = emptyList(),
    val vaultItems: List<VaultItem> = emptyList(),
    val dashboardLayouts: List<DashboardLayoutConfig> = emptyList(),
    val activeTimer: ActiveFocusTimerState = ActiveFocusTimerState(),
    val selectedVaultIds: Set<String> = emptySet(),
    val vaultAiResponse: VaultAssistantResponse? = null,
    val isVaultAiLoading: Boolean = false,
    val pendingSharedVaultText: String? = null,
    val message: String? = null,
    val error: String? = null
) {
    val activeLayout: DashboardLayoutConfig
        get() = dashboardLayouts.firstOrNull { it.active }
            ?: dashboardLayouts.firstOrNull()
            ?: DashboardLayoutConfig()
}

private data class Phase3LocalState(
    val activeTimer: ActiveFocusTimerState = ActiveFocusTimerState(),
    val selectedVaultIds: Set<String> = emptySet(),
    val vaultAiResponse: VaultAssistantResponse? = null,
    val isVaultAiLoading: Boolean = false,
    val pendingSharedVaultText: String? = null,
    val message: String? = null,
    val error: String? = null
)

class Phase3ViewModel(
    private val uid: String,
    private val repo: Phase3Repository,
    private val lifeOsRepo: LifeOsRepository,
    private val aiRepo: GeminiAiRepository
) : ViewModel() {

    private val local = MutableStateFlow(Phase3LocalState())
    private var timerJob: Job? = null

    val uiState: StateFlow<Phase3UiState> = combine(
        repo.observeFocusSessions(uid),
        repo.observeVaultFolders(uid),
        repo.observeVaultItems(uid),
        repo.observeDashboardLayouts(uid),
        local
    ) { focus, folders, items, layouts, tr ->
        Phase3UiState(
            focusSessions = focus.sortedByDescending { it.date },
            vaultFolders = folders.sortedBy { it.name },
            vaultItems = items.sortedByDescending { it.date },
            dashboardLayouts = layouts,
            activeTimer = tr.activeTimer,
            selectedVaultIds = tr.selectedVaultIds,
            vaultAiResponse = tr.vaultAiResponse,
            isVaultAiLoading = tr.isVaultAiLoading,
            pendingSharedVaultText = tr.pendingSharedVaultText,
            message = tr.message,
            error = tr.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Phase3UiState())

    fun startFocusTimer(
        title: String,
        category: FocusCategory,
        preset: FocusTimerPreset,
        targetMinutes: Int,
        breakMinutes: Int,
        checklist: String,
        criteria: String
    ) {
        timerJob?.cancel()
        local.value = local.value.copy(
            activeTimer = ActiveFocusTimerState(
                running = true,
                paused = false,
                title = title.ifBlank { "${category.label} Session" },
                category = category,
                preset = preset,
                targetMinutes = targetMinutes.coerceIn(5, 180),
                breakMinutes = breakMinutes.coerceIn(0, 60),
                checklistText = checklist,
                completionCriteria = criteria
            )
        )
        startTicker()
    }

    private fun startTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (local.value.activeTimer.running) {
                delay(1000L)
                val t = local.value.activeTimer
                if (!t.paused && !t.awaitingReview) {
                    local.value = local.value.copy(
                        activeTimer = t.copy(
                            elapsedSeconds = t.elapsedSeconds + 1,
                            focusedSeconds = t.focusedSeconds + 1
                        )
                    )
                } else if (t.paused) {
                    local.value = local.value.copy(
                        activeTimer = t.copy(elapsedSeconds = t.elapsedSeconds + 1)
                    )
                }
            }
        }
    }

    fun togglePauseFocus() {
        val t = local.value.activeTimer
        if (!t.running) return
        local.value = local.value.copy(activeTimer = t.copy(paused = !t.paused))
    }

    fun extendFocusMinutes(extraMinutes: Int = 10) {
        val t = local.value.activeTimer
        local.value = local.value.copy(
            activeTimer = t.copy(targetMinutes = (t.targetMinutes + extraMinutes).coerceAtMost(180))
        )
    }

    fun updateFocusNotes(notes: String, checklist: String) {
        val t = local.value.activeTimer
        local.value = local.value.copy(activeTimer = t.copy(notesText = notes, checklistText = checklist))
    }

    fun logDistraction(cause: String) {
        val t = local.value.activeTimer
        val cleaned = cause.trim().ifBlank { "Unspecified interruption" }
        local.value = local.value.copy(
            activeTimer = t.copy(
                interruptionCount = t.interruptionCount + 1,
                distractionCauses = t.distractionCauses + cleaned
            ),
            message = "Interruption logged gently: $cleaned"
        )
    }

    fun stopAndOpenReview() {
        timerJob?.cancel()
        val t = local.value.activeTimer
        local.value = local.value.copy(
            activeTimer = t.copy(running = false, paused = true, awaitingReview = true)
        )
    }

    fun saveFocusSessionReview(
        date: String,
        accomplished: String,
        rating: Int,
        interruptedSummary: String,
        improveNote: String,
        evidenceVerified: Boolean,
        currentStreakDays: Int
    ) {
        val t = local.value.activeTimer
        viewModelScope.launch {
            val draft = FocusSession(
                userId = uid,
                category = t.category.name,
                title = t.title,
                preset = t.preset.name,
                targetMinutes = t.targetMinutes,
                breakMinutes = t.breakMinutes,
                elapsedSeconds = t.elapsedSeconds.coerceAtLeast(1),
                actualFocusedSeconds = t.focusedSeconds,
                interruptionCount = t.interruptionCount,
                distractionCauses = t.distractionCauses.joinToString(", "),
                checklistSummary = t.checklistText,
                notes = t.notesText,
                completionCriteria = t.completionCriteria,
                reflectionAccomplished = accomplished,
                focusRating = rating.coerceIn(1, 5),
                reflectionInterrupted = interruptedSummary,
                reflectionImprove = improveNote,
                evidenceVerified = evidenceVerified,
                completed = true,
                date = date
            )
            val xp = FocusEngine.computeEvidenceXp(draft)
            val res = repo.saveFocusSession(draft.copy(xpAwarded = xp))
            res.fold(
                onSuccess = {
                    if (xp > 0) {
                        lifeOsRepo.updateProfileStats(xp, currentStreakDays, "Completed Focus: ${t.title}")
                    }
                    local.value = local.value.copy(
                        activeTimer = ActiveFocusTimerState(),
                        message = if (xp > 0) "Focus session verified (+$xp XP)." else "Session saved (no timer-only XP awarded)."
                    )
                },
                onFailure = { e -> local.value = local.value.copy(error = e.message ?: "Failed to save session") }
            )
        }
    }

    fun discardActiveTimer() {
        timerJob?.cancel()
        local.value = local.value.copy(activeTimer = ActiveFocusTimerState())
    }

    // --- Knowledge Vault ---
    fun createVaultFolder(name: String, parentFolderId: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.saveVaultFolder(VaultFolder(userId = uid, name = name.trim(), parentFolderId = parentFolderId))
                .onSuccess { local.value = local.value.copy(message = "Folder created.") }
                .onFailure { local.value = local.value.copy(error = it.message) }
        }
    }

    fun saveVaultNote(item: VaultItem) {
        if (item.title.isBlank()) return
        viewModelScope.launch {
            repo.saveVaultItem(item.copy(userId = uid))
                .onSuccess { local.value = local.value.copy(message = "Saved privately in Vault.", pendingSharedVaultText = null) }
                .onFailure { local.value = local.value.copy(error = it.message) }
        }
    }

    fun toggleVaultFavorite(item: VaultItem) {
        viewModelScope.launch {
            repo.saveVaultItem(item.copy(favorite = !item.favorite))
        }
    }

    fun deleteVaultNote(itemId: String) {
        viewModelScope.launch {
            repo.deleteVaultItem(itemId)
                .onSuccess {
                    local.value = local.value.copy(
                        selectedVaultIds = local.value.selectedVaultIds - itemId,
                        message = "Vault item deleted."
                    )
                }
        }
    }

    fun toggleVaultSelection(itemId: String) {
        val current = local.value.selectedVaultIds
        local.value = local.value.copy(
            selectedVaultIds = if (itemId in current) current - itemId else current + itemId
        )
    }

    fun askVaultAssistant(taskMode: String, question: String, allItems: List<VaultItem>) {
        val selected = allItems.filter { it.id in local.value.selectedVaultIds }
        if (selected.isEmpty()) {
            local.value = local.value.copy(error = "Select at least one Vault note to authorize AI access.")
            return
        }
        viewModelScope.launch {
            local.value = local.value.copy(isVaultAiLoading = true, error = null)
            aiRepo.assistWithVaultSelection(selected, taskMode, question).fold(
                onSuccess = { resp ->
                    local.value = local.value.copy(isVaultAiLoading = false, vaultAiResponse = resp)
                },
                onFailure = { e ->
                    local.value = local.value.copy(isVaultAiLoading = false, error = e.message ?: "Vault AI failed")
                }
            )
        }
    }

    fun convertFlashcardToSm2(draft: VaultFlashcardDraft, dateStr: String) {
        viewModelScope.launch {
            val rev = RevisionItem(
                userId = uid,
                subjectName = draft.sourceTitle.take(60),
                topic = draft.front.take(140),
                lastScore = 3,
                intervalDays = 1,
                nextReviewDate = dateStr,
                errorCategory = "Vault Flashcard",
                errorNote = draft.back.take(480)
            )
            lifeOsRepo.saveRevision(rev)
                .onSuccess { local.value = local.value.copy(message = "Added to SM-2 spaced-review queue.") }
                .onFailure { local.value = local.value.copy(error = it.message) }
        }
    }

    fun setPendingSharedVaultText(text: String?) {
        local.value = local.value.copy(pendingSharedVaultText = text)
    }

    // --- Command Centre Layouts ---
    fun saveDashboardLayout(name: String, order: List<String>, hidden: Set<String>, compact: Set<String>) {
        viewModelScope.launch {
            val layout = DashboardLayoutConfig(
                id = "lay_${name.lowercase().replace(Regex("[^a-z0-9]"), "_").take(24)}",
                userId = uid,
                name = name.ifBlank { "Custom Layout" },
                widgetOrderCsv = order.joinToString(","),
                hiddenWidgetsCsv = hidden.joinToString(","),
                compactWidgetsCsv = compact.joinToString(","),
                active = true
            )
            repo.saveDashboardLayout(layout)
                .onSuccess { local.value = local.value.copy(message = "Saved layout '${layout.name}'.") }
                .onFailure { local.value = local.value.copy(error = it.message) }
        }
    }

    fun clearMessages() {
        local.value = local.value.copy(message = null, error = null)
    }

    companion object {
        fun factory(
            uid: String,
            repo: Phase3Repository,
            lifeOsRepo: LifeOsRepository,
            aiRepo: GeminiAiRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { Phase3ViewModel(uid, repo, lifeOsRepo, aiRepo) }
        }
    }
}
