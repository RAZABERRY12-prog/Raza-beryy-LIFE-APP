package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.GeminiAiRepository
import com.example.data.model.QuickCaptureRouteSuggestion
import com.example.data.model.QuickCaptureRouter
import com.example.data.model.QuickCaptureType
import com.example.data.offline.LifeOsOfflineDao
import com.example.data.offline.LocalCaptureEntity
import com.example.data.offline.OfflineSyncEngine
import com.example.data.offline.SyncStatusSnapshot
import com.example.data.repository.LifeOsRepository
import com.example.data.repository.QuickCaptureRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class QuickCaptureUiState(
    val syncStatus: SyncStatusSnapshot = SyncStatusSnapshot(),
    val recentCaptures: List<LocalCaptureEntity> = emptyList(),
    val isClassifying: Boolean = false,
    val isSaving: Boolean = false,
    val suggestion: QuickCaptureRouteSuggestion = QuickCaptureRouter.suggestOffline("", LocalDate.now().toString()),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

private data class CaptureLocalTransient(
    val isClassifying: Boolean = false,
    val isSaving: Boolean = false,
    val suggestion: QuickCaptureRouteSuggestion = QuickCaptureRouter.suggestOffline("", LocalDate.now().toString()),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Modular ViewModel dedicated to Phase 2 Offline-First Sync status and
 * Universal Quick Capture (avoiding further growth in LifeOsViewModel).
 */
class QuickCaptureViewModel(
    private val uid: String,
    private val lifeOsRepo: LifeOsRepository,
    private val aiRepo: GeminiAiRepository,
    private val dao: LifeOsOfflineDao,
    private val syncEngine: OfflineSyncEngine,
    private val captureRepo: QuickCaptureRepository
) : ViewModel() {

    private val localTransient = MutableStateFlow(CaptureLocalTransient())

    val uiState: StateFlow<QuickCaptureUiState> = combine(
        syncEngine.status,
        dao.observeLocalCaptures(uid),
        localTransient
    ) { sync, captures, tr ->
        QuickCaptureUiState(
            syncStatus = sync,
            recentCaptures = captures,
            isClassifying = tr.isClassifying,
            isSaving = tr.isSaving,
            suggestion = tr.suggestion,
            statusMessage = tr.statusMessage,
            errorMessage = tr.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = QuickCaptureUiState()
    )

    init {
        syncEngine.startNetworkMonitoring {
            viewModelScope.launch {
                syncEngine.flushPendingOps(uid, lifeOsRepo, forceManualRetry = false)
            }
        }
        viewModelScope.launch {
            syncEngine.refreshCounts(uid)
            if (syncEngine.checkCurrentlyOnline()) {
                syncEngine.flushPendingOps(uid, lifeOsRepo, forceManualRetry = false)
            }
        }
    }

    override fun onCleared() {
        syncEngine.stopNetworkMonitoring()
        super.onCleared()
    }

    fun updateOfflineSuggestion(rawText: String, defaultDate: String) {
        val suggested = QuickCaptureRouter.suggestOffline(rawText, defaultDate)
        localTransient.value = localTransient.value.copy(suggestion = suggested)
    }

    fun requestAiRouteSuggestion(rawText: String, defaultDate: String) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            localTransient.value = localTransient.value.copy(isClassifying = true, errorMessage = null)
            val result = aiRepo.suggestQuickCaptureRoute(rawText, defaultDate)
            localTransient.value = localTransient.value.copy(
                isClassifying = false,
                suggestion = result.getOrElse { QuickCaptureRouter.suggestOffline(rawText, defaultDate) }
            )
        }
    }

    fun saveCapture(
        type: QuickCaptureType,
        rawText: String,
        targetModule: String,
        category: String,
        suggestedDate: String,
        amountInr: Double?,
        attachmentUri: String,
        onSaved: (String) -> Unit
    ) {
        viewModelScope.launch {
            localTransient.value = localTransient.value.copy(isSaving = true, errorMessage = null, statusMessage = null)
            val result = captureRepo.submitCapture(
                userId = uid,
                type = type,
                rawText = rawText,
                targetModule = targetModule,
                category = category,
                suggestedDate = suggestedDate,
                amountInr = amountInr,
                attachmentUri = attachmentUri
            )
            result.fold(
                onSuccess = { res ->
                    val msg = when {
                        res.duplicatePrevented -> "Already captured recently — duplicate prevented."
                        res.savedOffline -> "Saved offline to outbox -> ${res.routedModule} (syncs when online)."
                        else -> "Saved & synced to ${res.routedModule}."
                    }
                    localTransient.value = localTransient.value.copy(isSaving = false, statusMessage = msg)
                    onSaved(msg)
                },
                onFailure = { err ->
                    localTransient.value = localTransient.value.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Could not save capture."
                    )
                }
            )
        }
    }

    fun retrySyncNow() {
        viewModelScope.launch {
            val res = syncEngine.flushPendingOps(uid, lifeOsRepo, forceManualRetry = true)
            res.fold(
                onSuccess = { count ->
                    localTransient.value = localTransient.value.copy(
                        statusMessage = if (count > 0) "Synced $count pending item(s)." else "Sync check complete."
                    )
                },
                onFailure = { err ->
                    localTransient.value = localTransient.value.copy(
                        errorMessage = err.message ?: "Retry failed."
                    )
                }
            )
        }
    }

    fun clearLocalUserData() {
        viewModelScope.launch {
            syncEngine.clearAllUserLocalData(uid)
        }
    }

    fun clearMessages() {
        localTransient.value = localTransient.value.copy(statusMessage = null, errorMessage = null)
    }

    companion object {
        fun factory(
            uid: String,
            lifeOsRepo: LifeOsRepository,
            aiRepo: GeminiAiRepository,
            dao: LifeOsOfflineDao,
            syncEngine: OfflineSyncEngine
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                QuickCaptureViewModel(
                    uid = uid,
                    lifeOsRepo = lifeOsRepo,
                    aiRepo = aiRepo,
                    dao = dao,
                    syncEngine = syncEngine,
                    captureRepo = QuickCaptureRepository(lifeOsRepo, dao, syncEngine)
                )
            }
        }
    }
}
