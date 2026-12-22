package com.example.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AdaptiveReplannerEngine
import com.example.core.AiDailySchedulerEngine
import com.example.core.ExamPrepIntelligenceEngine
import com.example.core.MissedTaskRecoveryEngine
import com.example.core.OptimizedDayPlan
import com.example.core.PriorityEngine
import com.example.core.ProductivityPatternEngine
import com.example.core.ProductivitySummary
import com.example.core.ReplanProposal
import com.example.core.SmartReminderWorker
import com.example.data.ai.AssistantAiResponse
import com.example.data.ai.ExtractedTaskDraft
import com.example.data.ai.UnifiedAiService
import com.example.data.connectors.ConnectorTokenStore
import com.example.data.connectors.ExternalApiConnectors
import com.example.data.connectors.IcsCalendarConnector
import com.example.data.model.ExamPrepPlan
import com.example.data.model.IntegrationCatalog
import com.example.data.model.IntegrationState
import com.example.data.model.IntegrationStatus
import com.example.data.model.ProductivityPattern
import com.example.data.model.ScheduleBlock
import com.example.data.model.SmartNotification
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.UnifiedTask
import com.example.data.model.UserProfile
import com.example.data.repository.UnifiedScheduleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

data class AssistantMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val proposal: AssistantAiResponse? = null
)

data class UnifiedScheduleUiState(
    val tasks: List<UnifiedTask> = emptyList(),
    val integrations: List<IntegrationState> = emptyList(),
    val notifications: List<SmartNotification> = emptyList(),
    val examPlans: List<ExamPrepPlan> = emptyList(),
    val productivityPattern: ProductivityPattern = ProductivityPattern(),
    val pendingDrafts: List<ExtractedTaskDraft> = emptyList(),
    val pendingDraftSource: String = "DOCUMENT_IMPORT",
    val duplicateWarnings: Set<String> = emptySet(),
    val pendingSharedText: String = "",
    val activeReplan: ReplanProposal? = null,
    val assistantHistory: List<AssistantMessage> = emptyList(),
    val isExtracting: Boolean = false,
    val isAssistantThinking: Boolean = false,
    val savedIcsFeedUrl: String = "",
    val pendingOAuthLaunchUrl: String? = null,
    val message: String? = null,
    val error: String? = null
) {
    val unconfirmedCount: Int get() = tasks.count { !it.confirmed || it.status == "NEEDS_CONFIRMATION" }
    val unreadNotifications: Int get() = notifications.count { !it.read && !it.dismissed }
}

class UnifiedScheduleViewModel(
    private val uid: String,
    private val repo: UnifiedScheduleRepository,
    private val aiService: UnifiedAiService,
    private val appContext: Context
) : ViewModel() {

    private val draftsFlow = MutableStateFlow<List<ExtractedTaskDraft>>(emptyList())
    private val draftSourceFlow = MutableStateFlow("DOCUMENT_IMPORT")
    private val duplicateSetFlow = MutableStateFlow<Set<String>>(emptySet())
    private val sharedTextFlow = MutableStateFlow("")
    private val replanFlow = MutableStateFlow<ReplanProposal?>(null)
    private val assistantFlow = MutableStateFlow<List<AssistantMessage>>(
        listOf(
            AssistantMessage(
                id = "welcome",
                fromUser = false,
                text = "Tell me what needs to be done — e.g. \"Plan my day\", \"I have an exam next Monday\", \"Find two hours for studying tomorrow\", or \"What deadlines do I have this week?\""
            )
        )
    )
    private val tokenStore = ConnectorTokenStore(appContext)
    private val icsFeedUrlFlow = MutableStateFlow(tokenStore.getIcsFeedUrl(uid))
    private val pendingOAuthUrlFlow = MutableStateFlow<String?>(null)
    private val extractingFlow = MutableStateFlow(false)
    private val thinkingFlow = MutableStateFlow(false)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val dataPart = combine(
        repo.observeTasks(uid),
        repo.observeIntegrations(uid),
        repo.observeNotifications(uid),
        repo.observeExamPlans(uid),
        repo.observeProductivityPattern(uid)
    ) { tasks, integrations, notes, exams, pattern ->
        QuintupleData(tasks, integrations, notes, exams, pattern)
    }

    private val transientPart = combine(
        draftsFlow,
        draftSourceFlow,
        duplicateSetFlow,
        sharedTextFlow,
        replanFlow
    ) { drafts, source, dupes, shared, replan ->
        TransientPart(drafts, source, dupes, shared, replan)
    }

    private val statusPart = combine(
        assistantFlow,
        extractingFlow,
        thinkingFlow,
        messageFlow,
        errorFlow
    ) { hist, ext, think, msg, err ->
        StatusPart(hist, ext, think, msg, err)
    }

    private val connectorPart = combine(
        icsFeedUrlFlow,
        pendingOAuthUrlFlow
    ) { icsUrl, oauthUrl -> icsUrl to oauthUrl }

    val uiState: StateFlow<UnifiedScheduleUiState> = combine(
        dataPart,
        transientPart,
        statusPart,
        connectorPart
    ) { d, t, s, c ->
        val savedIcs = c.first
        val mergedIntegrations = IntegrationCatalog.providers.map { entry ->
            val stored = d.integrations.firstOrNull { it.providerKey == entry.providerKey }
            val hasLiveToken = tokenStore.hasAccessToken(uid, entry.providerKey)
            val isLiveIcs = entry.providerKey == "university_portal" && savedIcs.isNotBlank()
            val base = stored ?: IntegrationState(
                id = entry.providerKey,
                userId = uid,
                providerKey = entry.providerKey,
                displayName = entry.displayName,
                status = entry.defaultStatus.name,
                authMethod = entry.authMethod,
                statusDetail = entry.honestNote
            )
            when {
                isLiveIcs -> base.copy(status = IntegrationStatus.CONNECTED.name, enabled = true)
                hasLiveToken -> base.copy(status = IntegrationStatus.CONNECTED.name, enabled = true)
                base.status == IntegrationStatus.CONNECTED.name && entry.authMethod == "OAUTH_2" ->
                    base.copy(status = IntegrationStatus.DISCONNECTED.name, enabled = false, statusDetail = entry.honestNote)
                base.status == IntegrationStatus.CONNECTED.name && entry.providerKey == "university_portal" && savedIcs.isBlank() ->
                    base.copy(status = IntegrationStatus.UNAVAILABLE_ALTERNATIVE.name, enabled = false, statusDetail = entry.honestNote)
                else -> base
            }
        }
        val ranked = PriorityEngine.recalculateAll(d.tasks, LocalDate.now().toString())
        val nowIso = Instant.now().toString()
        UnifiedScheduleUiState(
            tasks = ranked,
            integrations = mergedIntegrations,
            notifications = d.notes
                .filterNot { it.dismissed || (it.snoozedUntilIso.isNotBlank() && it.snoozedUntilIso > nowIso) }
                .sortedByDescending { it.dateIso },
            examPlans = d.exams.sortedBy { it.examDate },
            productivityPattern = d.pattern,
            pendingDrafts = t.drafts,
            pendingDraftSource = t.source,
            duplicateWarnings = t.dupes,
            pendingSharedText = t.shared,
            activeReplan = t.replan,
            assistantHistory = s.history,
            isExtracting = s.extracting,
            isAssistantThinking = s.thinking,
            savedIcsFeedUrl = savedIcs,
            pendingOAuthLaunchUrl = c.second,
            message = s.message,
            error = s.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UnifiedScheduleUiState())

    private data class QuintupleData(
        val tasks: List<UnifiedTask>,
        val integrations: List<IntegrationState>,
        val notes: List<SmartNotification>,
        val exams: List<ExamPrepPlan>,
        val pattern: ProductivityPattern
    )

    private data class TransientPart(
        val drafts: List<ExtractedTaskDraft>,
        val source: String,
        val dupes: Set<String>,
        val shared: String,
        val replan: ReplanProposal?
    )

    private data class StatusPart(
        val history: List<AssistantMessage>,
        val extracting: Boolean,
        val thinking: Boolean,
        val message: String?,
        val error: String?
    )

    fun setPendingSharedText(text: String) {
        sharedTextFlow.value = text.take(4000)
    }

    fun clearPendingSharedText() {
        sharedTextFlow.value = ""
    }

    fun extractFromText(sourceApp: String, rawText: String, todayDate: String) {
        if (rawText.isBlank()) {
            errorFlow.value = "Paste announcement or timetable text first."
            return
        }
        viewModelScope.launch {
            extractingFlow.value = true
            aiService.extractTasksFromInput(
                sourceApp = sourceApp,
                rawText = rawText,
                bitmap = null,
                inlineBytes = null,
                inlineMimeType = null,
                todayDate = todayDate
            ).onSuccess { drafts ->
                publishDrafts(sourceApp, drafts)
            }.onFailure { errorFlow.value = it.message ?: "Extraction failed." }
            extractingFlow.value = false
        }
    }

    fun extractFromDocumentUri(sourceApp: String, uri: Uri, todayDate: String) {
        viewModelScope.launch {
            extractingFlow.value = true
            try {
                val resolver = appContext.contentResolver
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                val isIcs = mime.contains("calendar", ignoreCase = true) ||
                    uri.lastPathSegment.orEmpty().endsWith(".ics", ignoreCase = true)
                val bytes = withContext(Dispatchers.IO) {
                    val maxBytes = 12 * 1024 * 1024
                    resolver.openInputStream(uri)?.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalArgumentException("Selected file is too large (max 12 MB).")
                            }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    }
                } ?: throw IllegalStateException("Could not read selected file.")

                if (bytes.isEmpty()) {
                    throw IllegalArgumentException("Selected file is empty.")
                }

                if (isIcs) {
                    val icsText = String(bytes, Charsets.UTF_8)
                    val drafts = IcsCalendarConnector.parseIcsContent(icsText, "ICS_FILE", todayDate)
                    publishDrafts("ICS_FILE", drafts)
                    return@launch
                }

                val isImage = mime.startsWith("image/")
                val bitmap = if (isImage) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalArgumentException("Could not decode the selected image file.")
                } else null
                val rawText = if (mime.startsWith("text/") || mime.contains("csv") || mime.contains("json")) {
                    String(bytes, Charsets.UTF_8)
                } else null

                aiService.extractTasksFromInput(
                    sourceApp = sourceApp,
                    rawText = rawText,
                    bitmap = bitmap,
                    inlineBytes = if (bitmap == null && rawText == null) bytes else null,
                    inlineMimeType = mime,
                    todayDate = todayDate
                ).onSuccess { drafts ->
                    publishDrafts(sourceApp, drafts)
                }.onFailure { errorFlow.value = it.message ?: "Could not parse uploaded document." }
            } catch (e: Exception) {
                errorFlow.value = e.message ?: "File import failed."
            } finally {
                extractingFlow.value = false
            }
        }
    }

    fun parseIcsUri(uri: Uri, todayDate: String) {
        extractFromDocumentUri("ICS_FILE", uri, todayDate)
    }

    fun syncIcsFeedUrl(rawUrl: String, todayDate: String) {
        val url = rawUrl.trim()
        if (!IcsCalendarConnector.validateHttpsFeedUrl(url)) {
            errorFlow.value = "Enter a valid HTTPS (or webcal://) .ics calendar feed URL."
            return
        }
        viewModelScope.launch {
            extractingFlow.value = true
            val entry = IntegrationCatalog.providers.firstOrNull { it.providerKey == "university_portal" }
            IcsCalendarConnector.fetchLiveFeed(url, "ICS_FEED", todayDate)
                .onSuccess { drafts ->
                    val normalized = IcsCalendarConnector.normalizeFeedUrl(url)
                    tokenStore.saveIcsFeedUrl(uid, normalized)
                    icsFeedUrlFlow.value = normalized
                    repo.saveIntegration(
                        IntegrationState(
                            id = "university_portal",
                            userId = uid,
                            providerKey = "university_portal",
                            displayName = entry?.displayName ?: "University / College Portal",
                            status = IntegrationStatus.CONNECTED.name,
                            authMethod = "ICS_FEED",
                            lastSyncedIso = Instant.now().toString(),
                            statusDetail = "Live .ics feed synced (${drafts.size} event(s) found). Stored locally on this device.",
                            itemsImported = drafts.size,
                            enabled = true
                        )
                    )
                    publishDrafts("ICS_FEED", drafts)
                }
                .onFailure { err ->
                    repo.saveIntegration(
                        IntegrationState(
                            id = "university_portal",
                            userId = uid,
                            providerKey = "university_portal",
                            displayName = entry?.displayName ?: "University / College Portal",
                            status = IntegrationStatus.ERROR.name,
                            authMethod = "ICS_FEED",
                            statusDetail = err.message ?: "Failed to fetch .ics feed.",
                            enabled = false
                        )
                    )
                    errorFlow.value = err.message ?: "Failed to fetch live .ics feed."
                }
            extractingFlow.value = false
        }
    }

    fun clearIcsFeed() {
        tokenStore.clearIcsFeedUrl(uid)
        icsFeedUrlFlow.value = ""
        val entry = IntegrationCatalog.providers.firstOrNull { it.providerKey == "university_portal" }
        viewModelScope.launch {
            repo.saveIntegration(
                IntegrationState(
                    id = "university_portal",
                    userId = uid,
                    providerKey = "university_portal",
                    displayName = entry?.displayName ?: "University / College Portal",
                    status = IntegrationStatus.UNAVAILABLE_ALTERNATIVE.name,
                    authMethod = entry?.authMethod ?: "DOC_IMPORT",
                    statusDetail = entry?.honestNote.orEmpty(),
                    enabled = false
                )
            ).onSuccess { messageFlow.value = "Disconnected live .ics calendar feed." }
        }
    }

    fun startOAuthConnect(providerKey: String) {
        val config = ExternalApiConnectors.getOAuthConfig(providerKey)
        if (config == null) {
            messageFlow.value = "Use Live .ics Calendar Feed above or document/share import for this provider."
            return
        }
        if (config.clientId.isBlank()) {
            errorFlow.value = "${config.displayName} live OAuth requires ${config.secretNameHint} in AI Studio Secrets (redirect URI: ${ConnectorTokenStore.OAUTH_REDIRECT_URI})."
            return
        }
        val (state, verifier, challenge) = ConnectorTokenStore.generatePkcePair()
        tokenStore.savePendingPkce(uid, providerKey, state, verifier)
        pendingOAuthUrlFlow.value = ExternalApiConnectors.buildAuthorizeUrl(config, state, challenge)
    }

    fun consumePendingOAuthLaunchUrl() {
        pendingOAuthUrlFlow.value = null
    }

    fun handleOAuthCallback(code: String, state: String, todayDate: String) {
        if (code.isBlank() || state.isBlank()) {
            errorFlow.value = "OAuth authorization was cancelled or returned an invalid callback."
            return
        }
        val pending = tokenStore.consumePendingPkce(uid, state)
        if (pending == null) {
            errorFlow.value = "OAuth state mismatch or expired session. Please retry connecting."
            return
        }
        val (providerKey, verifier) = pending
        val config = ExternalApiConnectors.getOAuthConfig(providerKey) ?: return
        viewModelScope.launch {
            extractingFlow.value = true
            ExternalApiConnectors.exchangePkceCode(config, code, verifier)
                .onSuccess { accessToken ->
                    tokenStore.saveAccessToken(uid, providerKey, accessToken)
                    repo.saveIntegration(
                        IntegrationState(
                            id = providerKey,
                            userId = uid,
                            providerKey = providerKey,
                            displayName = config.displayName,
                            status = IntegrationStatus.CONNECTED.name,
                            authMethod = "OAUTH_2",
                            lastSyncedIso = Instant.now().toString(),
                            statusDetail = "Authorized via OAuth 2.0 PKCE. Syncing live events...",
                            enabled = true
                        )
                    )
                    extractingFlow.value = false
                    syncConnectedProvider(providerKey, todayDate)
                }
                .onFailure { err ->
                    extractingFlow.value = false
                    repo.saveIntegration(
                        IntegrationState(
                            id = providerKey,
                            userId = uid,
                            providerKey = providerKey,
                            displayName = config.displayName,
                            status = IntegrationStatus.ERROR.name,
                            authMethod = "OAUTH_2",
                            statusDetail = err.message ?: "OAuth token exchange failed.",
                            enabled = false
                        )
                    )
                    errorFlow.value = err.message ?: "OAuth token exchange failed."
                }
        }
    }

    fun syncConnectedProvider(providerKey: String, todayDate: String) {
        if (providerKey == "university_portal" || providerKey == "moodle") {
            val saved = tokenStore.getIcsFeedUrl(uid)
            if (saved.isNotBlank()) syncIcsFeedUrl(saved, todayDate)
            else errorFlow.value = "Paste your university/LMS .ics feed URL in the Live Feed card above."
            return
        }
        val token = tokenStore.getAccessToken(uid, providerKey)
        if (token.isBlank()) {
            errorFlow.value = "Not connected. Authorize this provider first."
            return
        }
        val entry = IntegrationCatalog.providers.firstOrNull { it.providerKey == providerKey }
        viewModelScope.launch {
            extractingFlow.value = true
            ExternalApiConnectors.syncProvider(providerKey, token, todayDate)
                .onSuccess { drafts ->
                    repo.saveIntegration(
                        IntegrationState(
                            id = providerKey,
                            userId = uid,
                            providerKey = providerKey,
                            displayName = entry?.displayName ?: providerKey,
                            status = IntegrationStatus.CONNECTED.name,
                            authMethod = "OAUTH_2",
                            lastSyncedIso = Instant.now().toString(),
                            statusDetail = "Live sync complete (${drafts.size} item(s) ready for review).",
                            itemsImported = drafts.size,
                            enabled = true
                        )
                    )
                    publishDrafts(providerKey.uppercase(), drafts)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Sync failed."
                    val unauthorized = msg.contains("HTTP 401")
                    if (unauthorized) {
                        tokenStore.clearAccessToken(uid, providerKey)
                    }
                    repo.saveIntegration(
                        IntegrationState(
                            id = providerKey,
                            userId = uid,
                            providerKey = providerKey,
                            displayName = entry?.displayName ?: providerKey,
                            status = if (unauthorized) IntegrationStatus.PERMISSION_DENIED.name else IntegrationStatus.ERROR.name,
                            authMethod = "OAUTH_2",
                            statusDetail = if (unauthorized) "Access token expired or revoked — reconnect via OAuth." else msg,
                            enabled = !unauthorized
                        )
                    )
                    errorFlow.value = msg
                }
            extractingFlow.value = false
        }
    }

    fun clearLocalTokens() {
        tokenStore.clearAllForUser(uid)
        icsFeedUrlFlow.value = ""
        pendingOAuthUrlFlow.value = null
    }

    private fun publishDrafts(sourceApp: String, drafts: List<ExtractedTaskDraft>) {
        draftSourceFlow.value = sourceApp
        draftsFlow.value = drafts
        val existing = uiState.value.tasks
        val dupes = drafts.filter { d ->
            val candidate = UnifiedTask(
                title = d.title,
                deadlineDate = d.deadlineDate,
                deadlineTime = d.deadlineTime
            )
            PriorityEngine.isDuplicate(existing, candidate)
        }.map { PriorityEngine.buildDuplicateKey(it.title, it.deadlineDate, it.deadlineTime) }.toSet()
        duplicateSetFlow.value = dupes
        messageFlow.value = if (drafts.isEmpty()) "No actionable items detected."
        else "Extracted ${drafts.size} item(s). Review & confirm before saving."
    }

    fun confirmDraft(draft: ExtractedTaskDraft, referenceDate: String, skipIfDuplicate: Boolean = true) {
        viewModelScope.launch {
            val dupKey = PriorityEngine.buildDuplicateKey(draft.title, draft.deadlineDate, draft.deadlineTime)
            val candidate = UnifiedTask(
                title = draft.title,
                deadlineDate = draft.deadlineDate,
                deadlineTime = draft.deadlineTime,
                duplicateKey = dupKey
            )
            if (skipIfDuplicate && PriorityEngine.isDuplicate(uiState.value.tasks, candidate)) {
                draftsFlow.value = draftsFlow.value.filterNot { it == draft }
                messageFlow.value = "Skipped duplicate item: ${draft.title}"
                return@launch
            }
            val rawTask = aiService.draftToTask(uid, uiState.value.pendingDraftSource, draft, dupKey)
                .copy(confirmed = true, status = "PENDING")
            val prioritized = PriorityEngine.recalculate(rawTask, referenceDate)
            repo.saveTask(prioritized).onSuccess { savedId ->
                draftsFlow.value = draftsFlow.value.filterNot { it == draft }
                recordNotificationForTask(prioritized.copy(id = savedId))
                messageFlow.value = "Confirmed & scheduled: ${draft.title}"
            }.onFailure { errorFlow.value = it.message }
        }
    }

    fun confirmAllNonDuplicateDrafts(referenceDate: String) {
        val current = uiState.value.pendingDrafts
        val dupes = uiState.value.duplicateWarnings
        val seenInBatch = mutableSetOf<String>()
        current.forEach { d ->
            val key = PriorityEngine.buildDuplicateKey(d.title, d.deadlineDate, d.deadlineTime)
            if (key !in dupes && !d.uncertain && seenInBatch.add(key)) {
                confirmDraft(d, referenceDate)
            }
        }
    }

    fun dismissDraft(draft: ExtractedTaskDraft) {
        draftsFlow.value = draftsFlow.value.filterNot { it == draft }
    }

    fun addOrUpdateTask(task: UnifiedTask, referenceDate: String, profile: UserProfile? = null) {
        if (task.title.isBlank()) {
            errorFlow.value = "Task title is required."
            return
        }
        viewModelScope.launch {
            val prioritized = PriorityEngine.recalculate(task.copy(userId = uid), referenceDate)
            repo.saveTask(prioritized).onSuccess { id ->
                val saved = prioritized.copy(id = id)
                recordNotificationForTask(saved)
                val delayMin = SmartReminderWorker.computeLeadDelayMinutes(
                    deadlineDate = saved.deadlineDate,
                    deadlineTime = saved.deadlineTime,
                    leadMinutes = saved.reminderLeadMinutes
                )
                if (delayMin != null && saved.status != "COMPLETED") {
                    SmartReminderWorker.schedule(
                        context = appContext,
                        taskId = id,
                        title = "${saved.priorityLevel}: ${saved.title}",
                        body = if (saved.subject.isNotBlank()) "${saved.subject} • Due ${saved.deadlineTime.ifBlank { saved.deadlineDate }}" else "Due ${saved.deadlineDate}",
                        delayMinutes = delayMin,
                        quietEnabled = profile?.quietHoursEnabled ?: false,
                        quietStart = profile?.quietHoursStart ?: "22:30",
                        quietEnd = profile?.quietHoursEnd ?: "06:30"
                    )
                }
                messageFlow.value = "Task saved (${saved.priorityLevel})."
            }.onFailure { errorFlow.value = it.message }
        }
    }

    fun overridePriority(task: UnifiedTask, priority: TaskPriority, referenceDate: String) {
        addOrUpdateTask(task.copy(priorityLevel = priority.name, priorityOverride = true), referenceDate)
    }

    fun markTaskStatus(task: UnifiedTask, status: String, actualMinutes: Int = 0) {
        viewModelScope.launch {
            val updated = task.copy(status = status, confirmed = true, actualMinutes = actualMinutes.coerceAtLeast(task.actualMinutes))
            repo.saveTask(updated).onSuccess {
                if (status == "COMPLETED") {
                    SmartReminderWorker.cancel(appContext, task.id)
                    updateProductivityAfterEvent(updated, postponed = false)
                } else if (status == "MISSED") {
                    updateProductivityAfterEvent(updated, postponed = true)
                }
                messageFlow.value = "Updated '${task.title}' → $status."
            }.onFailure { errorFlow.value = it.message }
        }
    }

    fun recoverMissedTask(task: UnifiedTask, todayDate: String, currentPlan: OptimizedDayPlan, bedMinutes: Int) {
        val slot = MissedTaskRecoveryEngine.suggestRecoverySlot(task, todayDate, currentPlan, bedMinutes) ?: return
        viewModelScope.launch {
            val recovered = task.copy(
                status = "PENDING",
                assignedDate = slot.first,
                assignedStartMinutes = slot.second,
                assignedEndMinutes = (slot.second + task.estimatedMinutes.coerceIn(15, 180)).coerceAtMost(1439)
            )
            repo.saveTask(recovered).onSuccess {
                repo.saveNotification(
                    SmartNotification(
                        userId = uid,
                        category = "SCHEDULE_CHANGES",
                        title = "Recovered: ${task.title}",
                        body = "Rescheduled to ${slot.first} at ${com.example.core.LifeOsFormulas.formatMinutes(slot.second)}",
                        linkedTaskId = task.id,
                        dueDate = slot.first,
                        priorityLevel = task.priorityLevel,
                        dateIso = Instant.now().toString()
                    )
                )
                messageFlow.value = "Recovery slot set on ${slot.first} at ${com.example.core.LifeOsFormulas.formatMinutes(slot.second)}."
            }.onFailure { errorFlow.value = it.message }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            SmartReminderWorker.cancel(appContext, taskId)
            repo.deleteTask(taskId)
                .onSuccess { messageFlow.value = "Task deleted." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun saveExamPlan(plan: ExamPrepPlan) {
        if (plan.subjectName.isBlank() || plan.examDate.isBlank()) {
            errorFlow.value = "Subject name and exam date (YYYY-MM-DD) are required."
            return
        }
        viewModelScope.launch {
            repo.saveExamPlan(plan.copy(userId = uid))
                .onSuccess { messageFlow.value = "Saved exam prep plan for ${plan.subjectName}." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun deleteExamPlan(id: String) {
        viewModelScope.launch {
            repo.deleteExamPlan(id)
                .onSuccess { messageFlow.value = "Exam plan deleted." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun saveProductivityPattern(pattern: ProductivityPattern) {
        viewModelScope.launch {
            repo.saveProductivityPattern(pattern.copy(userId = uid, lastUpdatedIso = Instant.now().toString()))
                .onSuccess { messageFlow.value = "Productivity preferences updated." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    private suspend fun updateProductivityAfterEvent(task: UnifiedTask, postponed: Boolean) {
        val current = uiState.value.productivityPattern
        if (!current.trackingEnabled) return
        val newRatio = if (!postponed && task.actualMinutes > 0 && task.estimatedMinutes > 0) {
            val sample = (task.actualMinutes.toDouble() / task.estimatedMinutes).coerceIn(0.6, 2.5)
            ((current.actualToEstimatedRatio * 0.7) + (sample * 0.3)).coerceIn(0.7, 2.2)
        } else current.actualToEstimatedRatio
        repo.saveProductivityPattern(
            current.copy(
                userId = uid,
                actualToEstimatedRatio = newRatio,
                totalCompletedCount = current.totalCompletedCount + if (!postponed) 1 else 0,
                totalPostponedCount = current.totalPostponedCount + if (postponed) 1 else 0,
                lastUpdatedIso = Instant.now().toString()
            )
        )
    }

    fun markIntegrationAlternativeReady(providerKey: String) {
        val entry = IntegrationCatalog.providers.firstOrNull { it.providerKey == providerKey } ?: return
        viewModelScope.launch {
            val nextStatus = if (entry.authMethod == "ANDROID_SHARE" || entry.authMethod == "DOC_IMPORT" || entry.authMethod == "ICS_FEED") {
                IntegrationStatus.UNAVAILABLE_ALTERNATIVE
            } else {
                IntegrationStatus.DISCONNECTED
            }
            repo.saveIntegration(
                IntegrationState(
                    id = providerKey,
                    userId = uid,
                    providerKey = providerKey,
                    displayName = entry.displayName,
                    status = nextStatus.name,
                    authMethod = entry.authMethod,
                    statusDetail = entry.honestNote,
                    enabled = false
                )
            )
            messageFlow.value = when (entry.authMethod) {
                "ANDROID_SHARE" -> "${entry.displayName}: Share any message text or screenshot directly into Razaberry."
                "DOC_IMPORT", "ICS_FEED" -> "${entry.displayName}: Paste your HTTPS .ics feed URL or upload a file above."
                else -> "${entry.displayName}: Tap Connect Live (after setting Client ID) or import/paste above."
            }
        }
    }

    fun disconnectIntegration(providerKey: String) {
        val entry = IntegrationCatalog.providers.firstOrNull { it.providerKey == providerKey } ?: return
        tokenStore.clearAccessToken(uid, providerKey)
        if (providerKey == "university_portal") {
            tokenStore.clearIcsFeedUrl(uid)
            icsFeedUrlFlow.value = ""
        }
        viewModelScope.launch {
            repo.saveIntegration(
                IntegrationState(
                    id = providerKey,
                    userId = uid,
                    providerKey = providerKey,
                    displayName = entry.displayName,
                    status = if (entry.authMethod == "OAUTH_2") IntegrationStatus.DISCONNECTED.name else IntegrationStatus.UNAVAILABLE_ALTERNATIVE.name,
                    authMethod = entry.authMethod,
                    statusDetail = "Disconnected by user. ${entry.honestNote}",
                    enabled = false
                )
            ).onSuccess { messageFlow.value = "Disconnected ${entry.displayName}." }
        }
    }

    fun markNotificationRead(item: SmartNotification) {
        viewModelScope.launch { repo.saveNotification(item.copy(read = true)) }
    }

    fun snoozeNotification(item: SmartNotification, hours: Long = 1L) {
        viewModelScope.launch {
            val until = Instant.now().plusSeconds(hours.coerceIn(1L, 24L) * 3600L).toString()
            repo.saveNotification(item.copy(snoozedUntilIso = until, read = true))
                .onSuccess { messageFlow.value = "Snoozed for ${hours}h." }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun dismissNotification(item: SmartNotification) {
        viewModelScope.launch { repo.saveNotification(item.copy(dismissed = true)) }
    }

    fun triggerAdaptiveReplan(
        disruptionLabel: String,
        date: String,
        profile: UserProfile,
        routineBlocks: List<ScheduleBlock>,
        oldPlan: OptimizedDayPlan
    ) {
        val proposal = AdaptiveReplannerEngine.proposeReplan(
            disruptionLabel = disruptionLabel,
            date = date,
            profile = profile,
            existingRoutineBlocks = routineBlocks,
            oldPlan = oldPlan,
            updatedTasks = uiState.value.tasks,
            pattern = uiState.value.productivityPattern
        )
        replanFlow.value = proposal
    }

    fun confirmReplan() {
        val prop = replanFlow.value ?: return
        viewModelScope.launch {
            prop.updatedPlan.slots
                .filter { !it.isFixed && it.linkedTaskId.isNotBlank() && !it.id.startsWith("prep_") }
                .forEach { slot ->
                    val orig = uiState.value.tasks.firstOrNull { it.id == slot.linkedTaskId } ?: return@forEach
                    repo.saveTask(
                        orig.copy(
                            assignedDate = prop.updatedPlan.date,
                            assignedStartMinutes = slot.startMinutes,
                            assignedEndMinutes = slot.endMinutes
                        )
                    )
                }
            repo.saveNotification(
                SmartNotification(
                    userId = uid,
                    category = "SCHEDULE_CHANGES",
                    title = "Day replanned (${prop.disruptionLabel})",
                    body = "${prop.diffs.size} flexible block(s) shifted; ${prop.fixedPreservedCount} fixed event(s) preserved.",
                    dueDate = prop.updatedPlan.date,
                    priorityLevel = TaskPriority.HIGH.name,
                    dateIso = Instant.now().toString()
                )
            )
            replanFlow.value = null
            messageFlow.value = "Revised schedule saved (${prop.fixedPreservedCount} fixed events untouched)."
        }
    }

    fun dismissReplan() {
        replanFlow.value = null
    }

    fun sendAssistantCommand(command: String, todayDate: String, currentPlan: OptimizedDayPlan) {
        if (command.isBlank()) return
        val userMsg = AssistantMessage("u_${System.currentTimeMillis()}", true, command.trim())
        assistantFlow.value = assistantFlow.value + userMsg
        viewModelScope.launch {
            thinkingFlow.value = true
            val contextSummary = buildString {
                append("Scheduled slots (${currentPlan.slots.size}): ")
                append(currentPlan.slots.take(8).joinToString("; ") { "${it.title} (${it.startMinutes / 60}:${"%02d".format(it.startMinutes % 60)})" })
                append(". Free minutes: ${currentPlan.totalFreeMinutes}. Pending tasks: ${uiState.value.tasks.count { it.status == "PENDING" }}.")
            }
            val res = aiService.interpretCommand(command.trim(), todayDate, contextSummary)
            assistantFlow.value = assistantFlow.value + AssistantMessage(
                id = "a_${System.currentTimeMillis()}",
                fromUser = false,
                text = res.reply,
                proposal = if (res.requiresConfirmation) res else null
            )
            thinkingFlow.value = false
        }
    }

    fun acceptAssistantProposal(proposal: AssistantAiResponse, referenceDate: String) {
        when (proposal.intentType) {
            "ADD_EXAM" -> addOrUpdateTask(
                UnifiedTask(
                    title = proposal.proposedTaskTitle.ifBlank { "Upcoming Exam" },
                    category = TaskCategory.EXAM.name,
                    sourceApp = "AI_ASSISTANT",
                    deadlineDate = proposal.proposedDate,
                    deadlineTime = proposal.proposedTime.ifBlank { "09:00" },
                    estimatedMinutes = proposal.proposedDurationMin.coerceIn(30, 240),
                    isFixed = true,
                    confirmed = true
                ),
                referenceDate
            )
            "FIND_FREE_SLOT", "MOVE_TASK" -> addOrUpdateTask(
                UnifiedTask(
                    title = proposal.proposedTaskTitle.ifBlank { "Focused Study Block" },
                    category = TaskCategory.STUDY.name,
                    sourceApp = "AI_ASSISTANT",
                    deadlineDate = proposal.proposedDate,
                    deadlineTime = proposal.proposedTime,
                    estimatedMinutes = proposal.proposedDurationMin.coerceIn(30, 180),
                    isFixed = false,
                    confirmed = true
                ),
                referenceDate
            )
            "MISS_TASK" -> {
                val pending = uiState.value.tasks.firstOrNull { it.status == "PENDING" && !it.isFixed }
                if (pending != null) markTaskStatus(pending, "MISSED")
            }
            "CANCEL_TASK" -> {
                val flexible = uiState.value.tasks.firstOrNull { !it.isFixed && it.title.contains(proposal.proposedTaskTitle.take(12), ignoreCase = true) }
                if (flexible != null) deleteTask(flexible.id)
                else messageFlow.value = "No matching flexible task found (fixed classes/exams are never auto-cancelled)."
            }
        }
    }

    private suspend fun recordNotificationForTask(task: UnifiedTask) {
        val cat = when (TaskCategory.fromRaw(task.category)) {
            TaskCategory.EXAM -> "EXAMINATION"
            TaskCategory.ASSIGNMENT -> "ASSIGNMENTS"
            TaskCategory.MEETING -> "MEETINGS"
            TaskCategory.CLASS -> "ACADEMIC"
            else -> "DEADLINES"
        }
        repo.saveNotification(
            SmartNotification(
                userId = uid,
                category = cat,
                title = "${task.priorityLevel}: ${task.title}",
                body = "${task.sourceApp} • Due ${task.deadlineDate.ifBlank { "Flexible" }} ${task.deadlineTime}",
                linkedTaskId = task.id,
                dueDate = task.deadlineDate,
                priorityLevel = task.priorityLevel,
                dateIso = Instant.now().toString()
            )
        )
    }

    fun computeProductivitySummary(): ProductivitySummary =
        ProductivityPatternEngine.summarize(uiState.value.tasks, uiState.value.productivityPattern)

    fun computeExamRevisions(todayDate: String) =
        ExamPrepIntelligenceEngine.generateRevisionSchedule(uiState.value.examPlans, todayDate)

    fun computeOptimizedPlan(date: String, profile: UserProfile, routineBlocks: List<ScheduleBlock>): OptimizedDayPlan =
        AiDailySchedulerEngine.buildOptimizedDay(date, profile, routineBlocks, uiState.value.tasks, uiState.value.productivityPattern)

    fun clearMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }

    companion object {
        fun factory(
            uid: String,
            repo: UnifiedScheduleRepository,
            aiService: UnifiedAiService,
            appContext: Context
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { UnifiedScheduleViewModel(uid, repo, aiService, appContext) }
        }
    }
}
