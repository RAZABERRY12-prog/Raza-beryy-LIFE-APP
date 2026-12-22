package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.HandbookCatalog
import com.example.core.LifeOsFormulas
import com.example.core.ScoreBand
import com.example.core.SlotSuggestion
import com.example.core.SpecialWeekMode
import com.example.core.XpActionType
import com.example.data.ai.AiMentorResponse
import com.example.data.ai.AiResolutionSuggestion
import com.example.data.ai.GeminiAiRepository
import com.example.data.ai.ParsedTimetableItem
import com.example.data.model.AcademicSubject
import com.example.data.model.AnnualResolution
import com.example.data.model.BlockStatus
import com.example.data.model.BlockTier
import com.example.data.model.CommunityPost
import com.example.data.model.DayLog
import com.example.data.model.FriendRequest
import com.example.data.model.Friendship
import com.example.data.model.GenderOption
import com.example.data.model.HaradaCell
import com.example.data.model.HerRecord
import com.example.data.model.JournalEntry
import com.example.data.model.OperationalMode
import com.example.data.model.PostVisibility
import com.example.data.model.PublicProfile
import com.example.data.model.RevisionItem
import com.example.data.model.ScheduleBlock
import com.example.data.model.SharedActivity
import com.example.data.model.SharedSchedule
import com.example.data.model.SkillEvidence
import com.example.data.model.TemplateMode
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutLog
import com.example.data.repository.LifeOsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class RecoveryPromptState(
    val block: ScheduleBlock,
    val suggestedSlot: SlotSuggestion?
)

data class LifeOsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val selectedDate: String = LocalDate.now().toString(),
    val globalSearchQuery: String = "",
    val profile: UserProfile = UserProfile(),
    val publicProfile: PublicProfile? = null,
    val scheduleBlocks: List<ScheduleBlock> = emptyList(),
    val dayLogs: List<DayLog> = emptyList(),
    val subjects: List<AcademicSubject> = emptyList(),
    val revisions: List<RevisionItem> = emptyList(),
    val workouts: List<WorkoutLog> = emptyList(),
    val haradaCells: List<HaradaCell> = emptyList(),
    val resolutions: List<AnnualResolution> = emptyList(),
    val skillEvidence: List<SkillEvidence> = emptyList(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val herRecords: List<HerRecord> = emptyList(),
    val publicProfiles: List<PublicProfile> = emptyList(),
    val friendRequests: List<FriendRequest> = emptyList(),
    val friendships: List<Friendship> = emptyList(),
    val friendSharedSchedules: List<SharedSchedule> = emptyList(),
    val sharedActivities: List<SharedActivity> = emptyList(),
    val communityPosts: List<CommunityPost> = emptyList(),
    val parsedTimetableDrafts: List<ParsedTimetableItem> = emptyList(),
    val isParsingTimetable: Boolean = false,
    val aiMentorResponse: AiMentorResponse? = null,
    val isAskingMentor: Boolean = false,
    val aiResolutionDrafts: List<AiResolutionSuggestion> = emptyList(),
    val isSuggestingResolutions: Boolean = false,
    val herAiComfortSuggestion: String? = null,
    val isOptimizingHer: Boolean = false,
    val activeSplitName: String = HandbookCatalog.splitNames.first(),
    val workoutGeneratorMode: String = "Smart Week Analyzer",
    val isDeloadWeek: Boolean = false,
    val examWeekMode: Boolean = false,
    val specialWeekMode: SpecialWeekMode = SpecialWeekMode.NONE,
    val selectedPostVisibility: PostVisibility = PostVisibility.FRIENDS,
    val selectedFriendCompareUid: String? = null,
    val showFriendViewToggle: Boolean = false,
    val recoveryPrompt: RecoveryPromptState? = null,
    val exportedJson: String? = null,
    val accountDeleted: Boolean = false
) {
    val todayBlocks: List<ScheduleBlock>
        get() = scheduleBlocks
            .filter { it.date == selectedDate }
            .sortedBy { it.startMinutes }

    val todayLog: DayLog?
        get() = dayLogs.firstOrNull { it.date == selectedDate }

    val todayScore: Double?
        get() {
            val log = todayLog
            if (log?.pausedDay == true) return null
            val blocks = todayBlocks
            val mustTotal = blocks.count { it.tier == BlockTier.MUST.name }
            val mustDone = blocks.count { it.tier == BlockTier.MUST.name && it.status == BlockStatus.DONE.name }
            val shouldTotal = blocks.count { it.tier == BlockTier.SHOULD.name }
            val shouldDone = blocks.count { it.tier == BlockTier.SHOULD.name && it.status == BlockStatus.DONE.name }
            val optTotal = blocks.count { it.tier == BlockTier.OPT.name }
            val optDone = blocks.count { it.tier == BlockTier.OPT.name && it.status == BlockStatus.DONE.name }
            return LifeOsFormulas.computeDayScore(
                mustDone = mustDone,
                mustTotal = mustTotal,
                shouldDone = shouldDone,
                shouldTotal = shouldTotal,
                optDone = optDone,
                optTotal = optTotal,
                minDayCompleted = log?.minDayCompleted ?: false,
                pausedDay = log?.pausedDay ?: false
            )
        }

    val weeklyConsistency: Double
        get() {
            val today = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
            val last7Dates = (0..6).map { today.minusDays(it.toLong()).toString() }.toSet()
            val logs = dayLogs.filter { it.date in last7Dates }
            return LifeOsFormulas.computeWeeklyConsistency(logs)
        }

    val momentum14Day: Double
        get() {
            val today = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
            val last14Dates = (0..13).map { today.minusDays(it.toLong()).toString() }.toSet()
            val logs = dayLogs.filter { it.date in last14Dates }
            return LifeOsFormulas.computeMomentum(logs, windowSize = 14)
        }

    val scoreBand: ScoreBand
        get() = LifeOsFormulas.scoreBand(todayScore ?: momentum14Day)

    val isFemaleGenderSelected: Boolean
        get() = GenderOption.fromRaw(profile.gender) == GenderOption.FEMALE

    val connectedFriendUids: List<String>
        get() = friendships.mapNotNull { f ->
            when (profile.userId) {
                f.uidA -> f.uidB
                f.uidB -> f.uidA
                else -> null
            }
        }.distinct()
}

private data class LocalUiTransient(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val selectedDate: String = LocalDate.now().toString(),
    val globalSearchQuery: String = "",
    val parsedTimetableDrafts: List<ParsedTimetableItem> = emptyList(),
    val isParsingTimetable: Boolean = false,
    val aiMentorResponse: AiMentorResponse? = null,
    val isAskingMentor: Boolean = false,
    val aiResolutionDrafts: List<AiResolutionSuggestion> = emptyList(),
    val isSuggestingResolutions: Boolean = false,
    val herAiComfortSuggestion: String? = null,
    val isOptimizingHer: Boolean = false,
    val activeSplitName: String = HandbookCatalog.splitNames.first(),
    val workoutGeneratorMode: String = "Smart Week Analyzer",
    val isDeloadWeek: Boolean = false,
    val examWeekMode: Boolean = false,
    val specialWeekMode: SpecialWeekMode = SpecialWeekMode.NONE,
    val selectedPostVisibility: PostVisibility = PostVisibility.FRIENDS,
    val selectedFriendCompareUid: String? = null,
    val showFriendViewToggle: Boolean = false,
    val recoveryPrompt: RecoveryPromptState? = null,
    val exportedJson: String? = null,
    val accountDeleted: Boolean = false
)

class LifeOsViewModel(
    private val repo: LifeOsRepository,
    private val aiRepo: GeminiAiRepository,
    private val uid: String,
    private val defaultDisplayName: String
) : ViewModel() {

    private val transient = MutableStateFlow(LocalUiTransient())

    private val personalCoreFlow = combine(
        repo.observeProfile(uid),
        repo.observeScheduleBlocks(uid),
        repo.observeDayLogs(uid),
        repo.observeSubjects(uid),
        repo.observeRevisions(uid)
    ) { profile, blocks, logs, subjects, revisions ->
        PersonalCoreBundle(profile, blocks, logs, subjects, revisions)
    }

    private val growthFlow = combine(
        repo.observeWorkouts(uid),
        repo.observeHaradaCells(uid),
        repo.observeResolutions(uid),
        repo.observeSkillEvidence(uid),
        repo.observeJournalEntries(uid)
    ) { workouts, harada, resolutions, evidence, journal ->
        GrowthBundle(workouts, harada, resolutions, evidence, journal)
    }

    private val socialFlow = combine(
        repo.observePublicProfiles(),
        repo.observeFriendRequests(uid),
        repo.observeFriendships(uid),
        repo.observeSharedSchedulesForFriend(uid),
        repo.observeSharedActivities(uid)
    ) { pubProfiles, requests, friendships, sharedScheds, sharedActs ->
        SocialBundle(pubProfiles, requests, friendships, sharedScheds, sharedActs)
    }

    private val postsCombinedFlow = combine(
        repo.observeVisibleCommunityPosts(uid),
        repo.observeOwnCommunityPosts(uid)
    ) { pubPosts, ownPosts ->
        (pubPosts + ownPosts).distinctBy { it.id }.sortedByDescending { it.id }
    }

    val uiState: StateFlow<LifeOsUiState> = combine(
        personalCoreFlow,
        growthFlow,
        repo.observeHerRecords(uid),
        socialFlow,
        combine(postsCombinedFlow, transient) { posts, tr -> posts to tr }
    ) { core, growth, her, social, postsAndTr ->
        val (posts, tr) = postsAndTr
        val resolvedProfile = core.profile ?: UserProfile(
            userId = uid,
            razaberryId = "USER-${uid.take(6).uppercase()}",
            username = "user_${uid.take(5).lowercase()}",
            displayName = defaultDisplayName.ifBlank { "CIT Builder" }
        )
        val myPublic = social.publicProfiles.firstOrNull { it.userId == uid }
        val friendUids = social.friendships.mapNotNull { f ->
            when (uid) {
                f.uidA -> f.uidB
                f.uidB -> f.uidA
                else -> null
            }
        }
        val visiblePosts = posts.filter { post ->
            post.userId == uid ||
                post.visibility == PostVisibility.PUBLIC.name ||
                (post.visibility == PostVisibility.FRIENDS.name && post.userId in friendUids)
        }
        LifeOsUiState(
            isLoading = false,
            errorMessage = tr.errorMessage,
            toastMessage = tr.toastMessage,
            selectedDate = tr.selectedDate,
            globalSearchQuery = tr.globalSearchQuery,
            profile = resolvedProfile,
            publicProfile = myPublic,
            scheduleBlocks = core.blocks,
            dayLogs = core.logs,
            subjects = core.subjects,
            revisions = core.revisions,
            workouts = growth.workouts,
            haradaCells = growth.harada,
            resolutions = growth.resolutions,
            skillEvidence = growth.evidence,
            journalEntries = growth.journal,
            herRecords = her,
            publicProfiles = social.publicProfiles,
            friendRequests = social.requests,
            friendships = social.friendships,
            friendSharedSchedules = social.sharedSchedules,
            sharedActivities = social.sharedActivities,
            communityPosts = visiblePosts,
            parsedTimetableDrafts = tr.parsedTimetableDrafts,
            isParsingTimetable = tr.isParsingTimetable,
            aiMentorResponse = tr.aiMentorResponse,
            isAskingMentor = tr.isAskingMentor,
            aiResolutionDrafts = tr.aiResolutionDrafts,
            isSuggestingResolutions = tr.isSuggestingResolutions,
            herAiComfortSuggestion = tr.herAiComfortSuggestion,
            isOptimizingHer = tr.isOptimizingHer,
            activeSplitName = tr.activeSplitName,
            workoutGeneratorMode = tr.workoutGeneratorMode,
            isDeloadWeek = tr.isDeloadWeek,
            examWeekMode = tr.examWeekMode,
            specialWeekMode = tr.specialWeekMode,
            selectedPostVisibility = tr.selectedPostVisibility,
            selectedFriendCompareUid = tr.selectedFriendCompareUid ?: friendUids.firstOrNull(),
            showFriendViewToggle = tr.showFriendViewToggle,
            recoveryPrompt = tr.recoveryPrompt,
            exportedJson = tr.exportedJson,
            accountDeleted = tr.accountDeleted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LifeOsUiState(isLoading = true)
    )

    init {
        transient.value = transient.value.copy(isLoading = false)
    }

    private fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val fsErr = generateSequence(e) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                val msg = fsErr?.localizedMessage ?: e.localizedMessage ?: "Operation failed"
                transient.value = transient.value.copy(errorMessage = msg)
            }
        }
    }

    fun clearMessages() {
        transient.value = transient.value.copy(errorMessage = null, toastMessage = null)
    }

    fun showToast(msg: String) {
        transient.value = transient.value.copy(toastMessage = msg)
    }

    fun setSelectedDate(dateStr: String) {
        transient.value = transient.value.copy(selectedDate = dateStr)
    }

    fun setGlobalSearchQuery(query: String) {
        transient.value = transient.value.copy(globalSearchQuery = query)
    }

    fun toggleFriendViewOnDashboard(enabled: Boolean) {
        transient.value = transient.value.copy(showFriendViewToggle = enabled)
    }

    fun selectFriendForCompare(friendUid: String) {
        transient.value = transient.value.copy(selectedFriendCompareUid = friendUid)
    }

    // --- Module 1: Onboarding & Settings (Sync Rules 2, 3, 8) ---
    fun completeOnboarding(updated: UserProfile, seedStarterData: Boolean) {
        launchSafe {
            val finalProfile = updated.copy(userId = uid, onboardingComplete = true)
            repo.saveProfile(finalProfile, doingNow = "Plan Ready").getOrThrow()

            // Parse optional intake subjects from onboarding
            val intakeSubjects = finalProfile.currentSubjectsInput
                .split(",", ";", "\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(8)
            var currentSubjects = uiState.value.subjects
            if (intakeSubjects.isNotEmpty() && currentSubjects.isEmpty()) {
                val created = intakeSubjects.mapIndexed { idx, sName ->
                    val sub = AcademicSubject(
                        id = "sub_onb_${System.currentTimeMillis()}_$idx",
                        userId = uid,
                        name = sName.take(100),
                        code = "CSE${101 + idx}",
                        difficulty = 3,
                        confirmed = true
                    )
                    repo.saveSubject(sub)
                    sub
                }
                currentSubjects = created
            }

            val dateStr = transient.value.selectedDate
            val blocks = LifeOsFormulas.generateDailySchedule(
                userId = uid,
                dateStr = dateStr,
                profile = finalProfile,
                subjects = currentSubjects,
                mode = OperationalMode.STANDARD,
                herLightMode = false,
                examWeekMode = transient.value.examWeekMode,
                specialWeekMode = transient.value.specialWeekMode
            )
            repo.saveScheduleBlocks(blocks).getOrThrow()
            recomputeAndSaveDayLog(dateStr, blocks, uiState.value.todayLog)

            if (seedStarterData && uiState.value.haradaCells.isEmpty()) {
                repo.seedStarterHaradaChart(finalProfile.primaryGoals).getOrThrow()
            }
            if (seedStarterData && uiState.value.resolutions.isEmpty()) {
                repo.saveResolution(
                    AnnualResolution(
                        id = "res_seed_2027_1",
                        userId = uid,
                        year = 2027,
                        category = "Academics",
                        title = "Master Core CSE Year 1 Foundations",
                        description = "8-step protocol daily + maintain error notebook & 8.5+ CGPA target.",
                        why = "Build rock-solid CS fundamentals without sleep sacrifice.",
                        baseline = "Sem 1 baseline ${finalProfile.sem1Cgpa}",
                        targetOutcome = "Zero backlogs, 15+ SM-2 mastered topics",
                        deadline = "2027-05-15",
                        monthlyMilestones = "Month 1: Clean notes | Month 2: PYQ drills | Month 3: Rehearsal",
                        weeklyActions = "45m daily academic study + Saturday interleaving",
                        progressPercent = 15,
                        priority = "High",
                        status = "ACTIVE"
                    )
                )
            }
            syncSharedScheduleSnapshot(dateStr, blocks, finalProfile)
            showToast("Onboarding saved & conflict-free daily schedule generated")
        }
    }

    fun resetOnboardingSetup() {
        launchSafe {
            val reset = uiState.value.profile.copy(onboardingComplete = false)
            repo.saveProfile(reset, doingNow = "Reconfiguring LifeOS").getOrThrow()
            showToast("Onboarding reopened — adjust your schedule preferences")
        }
    }

    fun updateProfileAndResyncSchedule(updated: UserProfile) {
        launchSafe {
            repo.saveProfile(updated).getOrThrow()
            val dateStr = transient.value.selectedDate
            val existing = uiState.value.todayBlocks
            val mode = OperationalMode.fromRaw(uiState.value.todayLog?.mode)
            val regenerated = LifeOsFormulas.generateDailySchedule(
                userId = uid,
                dateStr = dateStr,
                profile = updated,
                subjects = uiState.value.subjects,
                mode = mode,
                examWeekMode = transient.value.examWeekMode,
                specialWeekMode = transient.value.specialWeekMode
            )
            // Preserve completion & privacy statuses for matching block titles if already logged today
            val merged = regenerated.map { blk ->
                val prev = existing.firstOrNull { it.id == blk.id || it.title == blk.title }
                if (prev != null) blk.copy(status = prev.status, xpAwarded = prev.xpAwarded, hiddenFromFriends = prev.hiddenFromFriends) else blk
            }
            repo.saveScheduleBlocks(merged).getOrThrow()
            recomputeAndSaveDayLog(dateStr, merged, uiState.value.todayLog)
            syncSharedScheduleSnapshot(dateStr, merged, updated)
            showToast("Profile updated & schedule synced")
        }
    }

    fun toggleDarkTheme(dark: Boolean) {
        launchSafe {
            val updated = uiState.value.profile.copy(darkTheme = dark)
            repo.saveProfile(updated).getOrThrow()
        }
    }

    fun switchTemplateMode(mode: TemplateMode) {
        launchSafe {
            val updated = uiState.value.profile.copy(templateMode = mode.name)
            repo.saveProfile(updated).getOrThrow()
            showToast("Template mode switched to ${mode.label}")
        }
    }

    fun switchOperationalMode(
        mode: OperationalMode,
        examWeek: Boolean = transient.value.examWeekMode,
        specialWeek: SpecialWeekMode = if (examWeek) SpecialWeekMode.EXAM_WEEK else transient.value.specialWeekMode
    ) {
        transient.value = transient.value.copy(
            examWeekMode = specialWeek == SpecialWeekMode.EXAM_WEEK || examWeek,
            specialWeekMode = specialWeek
        )
        launchSafe {
            val dateStr = transient.value.selectedDate
            val profile = uiState.value.profile
            val blocks = LifeOsFormulas.generateDailySchedule(
                userId = uid,
                dateStr = dateStr,
                profile = profile,
                subjects = uiState.value.subjects,
                mode = mode,
                examWeekMode = specialWeek == SpecialWeekMode.EXAM_WEEK || examWeek,
                specialWeekMode = specialWeek
            )
            repo.saveScheduleBlocks(blocks).getOrThrow()
            val curLog = (uiState.value.todayLog ?: DayLog(userId = uid, date = dateStr)).copy(mode = mode.name)
            recomputeAndSaveDayLog(dateStr, blocks, curLog)
            syncSharedScheduleSnapshot(dateStr, blocks, profile)
            showToast("Switched to ${mode.label}${if (specialWeek != SpecialWeekMode.NONE) " (${specialWeek.label})" else ""}")
        }
    }

    fun switchSpecialWeekMode(specialWeek: SpecialWeekMode) {
        switchOperationalMode(
            mode = OperationalMode.fromRaw(uiState.value.todayLog?.mode),
            examWeek = specialWeek == SpecialWeekMode.EXAM_WEEK,
            specialWeek = specialWeek
        )
    }

    fun regenerateTodaySchedule() {
        switchOperationalMode(
            OperationalMode.fromRaw(uiState.value.todayLog?.mode),
            transient.value.examWeekMode,
            transient.value.specialWeekMode
        )
    }

    // --- Module 2: Schedule Completion, Anti-Farming XP, Skip & 5-Step Recovery ---
    fun toggleBlockDone(block: ScheduleBlock) {
        launchSafe {
            val dateStr = block.date.ifBlank { transient.value.selectedDate }
            val currentBlocks = uiState.value.scheduleBlocks.filter { it.date == dateStr }
            val currentlyDone = block.status == BlockStatus.DONE.name
            val action = when (block.category) {
                "Study", "Tech" -> XpActionType.STUDY_TECH_SESSION
                "Workout" -> XpActionType.WORKOUT_COMPLETED
                else -> XpActionType.DAILY_ROUTINE_BLOCK
            }
            val prevDoneCount = currentBlocks.count { it.status == BlockStatus.DONE.name }
            val newDoneCount = if (currentlyDone) (prevDoneCount - 1).coerceAtLeast(0) else prevDoneCount + 1
            val currentLog = uiState.value.dayLogs.firstOrNull { it.date == dateStr }
                ?: DayLog(userId = uid, date = dateStr)

            val (xpDelta, newStreakBonusGranted) = LifeOsFormulas.computeXpAdjustment(
                action = action,
                checking = !currentlyDone,
                previousDoneCount = prevDoneCount,
                newDoneCount = newDoneCount,
                streakBonusAlreadyGranted = currentLog.streakBonusGranted
            )

            val updatedBlock = block.copy(
                status = if (currentlyDone) BlockStatus.PENDING.name else BlockStatus.DONE.name,
                xpAwarded = if (currentlyDone) 0 else action.delta
            )
            repo.upsertScheduleBlock(updatedBlock).getOrThrow()

            val updatedBlocks = currentBlocks.map { if (it.id == block.id) updatedBlock else it }
            val nextLog = currentLog.copy(
                streakBonusGranted = newStreakBonusGranted,
                xpEarned = (currentLog.xpEarned + xpDelta).coerceAtLeast(0)
            )
            val savedLog = recomputeAndSaveDayLog(dateStr, updatedBlocks, nextLog)
            val nextStreak = computeCurrentStreak(uiState.value.dayLogs, savedLog)
            val doingNow = if (!currentlyDone) "Completed: ${block.title}" else "Planning ${block.title}"
            repo.updateProfileStats(xpDelta, nextStreak, doingNow).getOrThrow()
            syncSharedScheduleSnapshot(dateStr, updatedBlocks, uiState.value.profile)
            showToast(if (xpDelta >= 0) "+$xpDelta XP earned" else "$xpDelta XP reversed")
        }
    }

    fun markMinimumDayCompleted() {
        launchSafe {
            val dateStr = transient.value.selectedDate
            val currentLog = uiState.value.dayLogs.firstOrNull { it.date == dateStr }
                ?: DayLog(userId = uid, date = dateStr)
            val nextLog = currentLog.copy(minDayCompleted = !currentLog.minDayCompleted)
            val saved = recomputeAndSaveDayLog(dateStr, uiState.value.todayBlocks, nextLog)
            val streak = computeCurrentStreak(uiState.value.dayLogs, saved)
            repo.updateProfileStats(0, streak).getOrThrow()
            showToast(if (saved.minDayCompleted) "Minimum Day marked (~55m Valid Day ≥50)" else "Minimum Day unchecked")
        }
    }

    fun togglePlannedPauseToday(reason: String) {
        launchSafe {
            val dateStr = transient.value.selectedDate
            val currentLog = uiState.value.dayLogs.firstOrNull { it.date == dateStr }
                ?: DayLog(userId = uid, date = dateStr)
            val nextPaused = !currentLog.pausedDay
            val nextLog = currentLog.copy(pausedDay = nextPaused, pauseReason = reason)
            recomputeAndSaveDayLog(dateStr, uiState.value.todayBlocks, nextLog)
            showToast(if (nextPaused) "Planned Pause active ($reason) — excluded from score calculations" else "Planned Pause cleared")
        }
    }

    fun requestSkipWithRecovery(block: ScheduleBlock) {
        val blocks = uiState.value.scheduleBlocks.filter { it.date == block.date }
        val suggestion = LifeOsFormulas.suggestNextOpenSlot(blocks, block, uiState.value.profile.bedTimeMinutes)
        transient.value = transient.value.copy(
            recoveryPrompt = RecoveryPromptState(block = block, suggestedSlot = suggestion)
        )
    }

    fun dismissRecoveryPrompt() {
        transient.value = transient.value.copy(recoveryPrompt = null)
    }

    fun submitSkipAndRecovery(
        block: ScheduleBlock,
        exactCause: String,
        classification: String,
        actionChoice: String, // RESCHEDULE, DEFER, DELETE
        woopPrevent: String,
        suggestedSlot: SlotSuggestion?
    ) {
        launchSafe {
            val note = "Cause: $exactCause | $classification | Action: $actionChoice | Prevent: $woopPrevent"
            when (actionChoice) {
                "RESCHEDULE" -> {
                    val slot = suggestedSlot ?: LifeOsFormulas.suggestNextOpenSlot(
                        uiState.value.todayBlocks, block, uiState.value.profile.bedTimeMinutes
                    )
                    if (slot != null) {
                        repo.upsertScheduleBlock(
                            block.copy(
                                startMinutes = slot.startMinutes,
                                endMinutes = slot.endMinutes,
                                status = BlockStatus.PENDING.name,
                                recoveryNote = note
                            )
                        ).getOrThrow()
                    } else {
                        repo.upsertScheduleBlock(block.copy(status = BlockStatus.SKIPPED.name, recoveryNote = note)).getOrThrow()
                    }
                }
                "DELETE" -> {
                    repo.deleteScheduleBlock(block.id).getOrThrow()
                }
                else -> {
                    repo.upsertScheduleBlock(block.copy(status = BlockStatus.SKIPPED.name, recoveryNote = note)).getOrThrow()
                }
            }
            repo.saveJournalEntry(
                JournalEntry(
                    userId = uid,
                    entryType = "RECOVERY",
                    title = "5-Step Recovery: ${block.title}",
                    content = note,
                    date = block.date.ifBlank { transient.value.selectedDate }
                )
            )
            transient.value = transient.value.copy(recoveryPrompt = null)
            showToast("Non-punitive recovery saved")
        }
    }

    fun addCustomScheduleBlock(
        title: String,
        category: String,
        tier: BlockTier,
        startMinutes: Int,
        endMinutes: Int,
        doneMeans: String
    ) {
        launchSafe {
            val dateStr = transient.value.selectedDate
            val block = ScheduleBlock(
                id = "${dateStr}_custom_${System.currentTimeMillis()}",
                userId = uid,
                date = dateStr,
                title = title,
                category = category,
                tier = tier.name,
                startMinutes = startMinutes,
                endMinutes = endMinutes.coerceAtLeast(startMinutes + 10),
                doneMeans = doneMeans
            )
            repo.upsertScheduleBlock(block).getOrThrow()
            val updated = (uiState.value.todayBlocks + block).sortedBy { it.startMinutes }
            recomputeAndSaveDayLog(dateStr, updated, uiState.value.todayLog)
            syncSharedScheduleSnapshot(dateStr, updated, uiState.value.profile)
            showToast("Schedule block added")
        }
    }

    fun shiftScheduleBlock(block: ScheduleBlock, newStartMinutes: Int, newEndMinutes: Int) {
        launchSafe {
            val shifted = block.copy(
                startMinutes = newStartMinutes.coerceIn(0, 1439),
                endMinutes = newEndMinutes.coerceIn(newStartMinutes + 10, 1440)
            )
            repo.upsertScheduleBlock(shifted).getOrThrow()
            val updated = (uiState.value.todayBlocks.filter { it.id != block.id } + shifted).sortedBy { it.startMinutes }
            recomputeAndSaveDayLog(block.date, updated, uiState.value.todayLog)
            syncSharedScheduleSnapshot(block.date, updated, uiState.value.profile)
            showToast("Moved '${block.title}'")
        }
    }

    fun toggleBlockHiddenFromFriends(block: ScheduleBlock) {
        launchSafe {
            val updatedBlock = block.copy(hiddenFromFriends = !block.hiddenFromFriends)
            repo.upsertScheduleBlock(updatedBlock).getOrThrow()
            val dateStr = block.date.ifBlank { transient.value.selectedDate }
            val updatedBlocks = uiState.value.todayBlocks.map { if (it.id == block.id) updatedBlock else it }
            syncSharedScheduleSnapshot(dateStr, updatedBlocks, uiState.value.profile)
            showToast(if (updatedBlock.hiddenFromFriends) "Activity hidden from Connect friends" else "Activity visible to Connect friends")
        }
    }

    fun saveBreakfast3Musts(must3: String) {
        launchSafe {
            val dateStr = transient.value.selectedDate
            val current = uiState.value.dayLogs.firstOrNull { it.date == dateStr } ?: DayLog(userId = uid, date = dateStr)
            recomputeAndSaveDayLog(dateStr, uiState.value.todayBlocks, current.copy(mustTop3 = must3.take(500)))
            showToast("Today's 3 MUSTs saved")
        }
    }

    // --- Module 2C & 13: Study, Timetable AI Ingestion, SM-2 & UMPIRE ---
    fun ingestTimetableFromUri(context: Context, uri: Uri, targetDate: String) {
        viewModelScope.launch {
            transient.value = transient.value.copy(isParsingTimetable = true)
            try {
                val mime = context.contentResolver.getType(uri) ?: ""
                val name = queryFileName(context, uri)
                var rawText: String? = null
                var bitmap: Bitmap? = null
                var inlineBytes: ByteArray? = null
                var inlineMime: String? = null

                val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val maxBytes = 12 * 1024 * 1024
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = stream.read(buf)
                        if (read == -1) break
                        total += read
                        if (total > maxBytes) {
                            throw IllegalArgumentException("Selected file is too large (max 12 MB).")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: throw IllegalStateException("Unable to open selected file.")

                if (bytes.isEmpty()) {
                    throw IllegalArgumentException("Selected file is empty.")
                }

                if (mime.startsWith("image/") || name.endsWith(".png", true) || name.endsWith(".jpg", true) || name.endsWith(".jpeg", true)) {
                    bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalArgumentException("Could not decode the selected image file.")
                } else if (mime == "application/pdf" || name.endsWith(".pdf", true)) {
                    inlineBytes = bytes
                    inlineMime = "application/pdf"
                } else {
                    rawText = String(bytes, Charsets.UTF_8).take(30_000)
                }

                val res = aiRepo.parseTimetable(rawText, bitmap, inlineBytes, inlineMime, targetDate)
                res.onSuccess { items ->
                    transient.value = transient.value.copy(
                        isParsingTimetable = false,
                        parsedTimetableDrafts = items,
                        toastMessage = "Extracted ${items.size} classes/exams for $targetDate — review and confirm below"
                    )
                }.onFailure { err ->
                    transient.value = transient.value.copy(
                        isParsingTimetable = false,
                        errorMessage = err.localizedMessage ?: "Failed to parse timetable"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                transient.value = transient.value.copy(
                    isParsingTimetable = false,
                    errorMessage = e.localizedMessage ?: "Unable to read selected file"
                )
            }
        }
    }

    fun parseTimetableFromText(rawText: String, targetDate: String) {
        viewModelScope.launch {
            transient.value = transient.value.copy(isParsingTimetable = true)
            val res = aiRepo.parseTimetable(rawText, null, null, null, targetDate)
            res.onSuccess { items ->
                transient.value = transient.value.copy(
                    isParsingTimetable = false,
                    parsedTimetableDrafts = items,
                    toastMessage = "Parsed ${items.size} items for $targetDate — confirm to save"
                )
            }.onFailure { err ->
                transient.value = transient.value.copy(
                    isParsingTimetable = false,
                    errorMessage = err.localizedMessage ?: "AI timetable parser failed"
                )
            }
        }
    }

    fun confirmParsedTimetableItems(targetDate: String) {
        launchSafe {
            val drafts = transient.value.parsedTimetableDrafts
            if (drafts.isEmpty()) return@launchSafe
            drafts.forEachIndexed { idx, item ->
                repo.saveSubject(
                    AcademicSubject(
                        id = "sub_${System.currentTimeMillis()}_$idx",
                        userId = uid,
                        name = item.name,
                        code = item.code,
                        scheduleDays = item.scheduleDays,
                        startTime = item.startTime,
                        endTime = item.endTime,
                        examDate = item.examDate.ifBlank { targetDate },
                        difficulty = item.difficulty,
                        confirmed = true
                    )
                ).getOrThrow()

                // Inject study/revision block directly on exact targetDate
                val studyBlock = ScheduleBlock(
                    id = "${targetDate}_study_ingested_$idx",
                    userId = uid,
                    date = targetDate,
                    title = "Targeted Study: ${item.name}",
                    category = "Study",
                    tier = BlockTier.MUST.name,
                    startMinutes = (18 * 60 + 20 + idx * 50).coerceAtMost(21 * 60),
                    endMinutes = (19 * 60 + 5 + idx * 50).coerceAtMost(21 * 60 + 45),
                    doneMeans = "15m blank-page recall + error log for ${item.name}"
                )
                repo.upsertScheduleBlock(studyBlock).getOrThrow()
            }
            transient.value = transient.value.copy(
                parsedTimetableDrafts = emptyList(),
                selectedDate = targetDate
            )
            showToast("Confirmed ${drafts.size} items & injected study blocks on $targetDate")
        }
    }

    fun dismissTimetableDrafts() {
        transient.value = transient.value.copy(parsedTimetableDrafts = emptyList())
    }

    fun addManualSubject(name: String, code: String, examDate: String, difficulty: Int) {
        launchSafe {
            repo.saveSubject(
                AcademicSubject(
                    userId = uid,
                    name = name,
                    code = code,
                    examDate = examDate,
                    difficulty = difficulty,
                    confirmed = true
                )
            ).getOrThrow()
            showToast("Subject saved")
        }
    }

    fun addRevisionOrError(subjectName: String, topic: String, score: Int, errorCategory: String, errorNote: String) {
        launchSafe {
            val nextInterval = LifeOsFormulas.nextSpacedInterval(1, score)
            val nextDate = runCatching { LocalDate.parse(transient.value.selectedDate).plusDays(nextInterval.toLong()).toString() }
                .getOrElse { LocalDate.now().plusDays(nextInterval.toLong()).toString() }
            repo.saveRevision(
                RevisionItem(
                    userId = uid,
                    subjectName = subjectName,
                    topic = topic,
                    lastScore = score,
                    intervalDays = nextInterval,
                    nextReviewDate = nextDate,
                    errorCategory = errorCategory,
                    errorNote = errorNote
                )
            ).getOrThrow()
            showToast("Error & SM-2 review scheduled for +${nextInterval}d ($nextDate)")
        }
    }

    fun scoreSpacedReview(item: RevisionItem, score: Int) {
        launchSafe {
            val nextInterval = LifeOsFormulas.nextSpacedInterval(item.intervalDays, score)
            val nextDate = runCatching { LocalDate.parse(transient.value.selectedDate).plusDays(nextInterval.toLong()).toString() }
                .getOrElse { LocalDate.now().plusDays(nextInterval.toLong()).toString() }
            repo.saveRevision(
                item.copy(
                    lastScore = score,
                    intervalDays = nextInterval,
                    nextReviewDate = nextDate
                )
            ).getOrThrow()
            showToast(if (score <= 3) "Score ≤3: Reset to Day 1 ($nextDate)" else "Pass! Next review in ${nextInterval}d ($nextDate)")
        }
    }

    fun logUmpireSession(problemName: String, pattern: String, usedHint: Boolean, notes: String) {
        launchSafe {
            val today = transient.value.selectedDate
            repo.saveJournalEntry(
                JournalEntry(
                    userId = uid,
                    entryType = "UMPIRE",
                    title = "$problemName ($pattern)",
                    content = notes + if (usedHint) "\n[Hint used: scheduled D+1 & D+7 redo]" else "\n[Solved cleanly without hints]",
                    date = today
                )
            ).getOrThrow()
            if (usedHint) {
                repo.saveRevision(
                    RevisionItem(
                        userId = uid,
                        subjectName = "DSA / UMPIRE",
                        topic = "Redo: $problemName ($pattern)",
                        lastScore = 3,
                        intervalDays = 1,
                        nextReviewDate = LocalDate.parse(today).plusDays(1).toString(),
                        errorCategory = "Concept Gap",
                        errorNote = "Hint used during 20m struggle timer — redo cleanly D+1 and D+7"
                    )
                )
            }
            // Evidence-gated skill update + Sync Rule 5
            repo.saveSkillEvidence(
                SkillEvidence(
                    userId = uid,
                    dimension = "Technical & DSA",
                    skillName = problemName,
                    tier = if (usedHint) "P" else "Ap",
                    level = 2,
                    provisional = usedHint,
                    description = "UMPIRE logged ($pattern): $notes",
                    recordedDate = today
                )
            )
            repo.updateProfileStats(XpActionType.STUDY_TECH_SESSION.delta, uiState.value.profile.streakDays, "Completed UMPIRE: $problemName")
            showToast("UMPIRE logged (+20 XP) & Technical Skills updated")
        }
    }

    // --- Module 3: Workout Split, RPE/Deload & Sync Rule 4 ---
    fun selectWorkoutSplit(splitName: String, isDeload: Boolean) {
        transient.value = transient.value.copy(activeSplitName = splitName, isDeloadWeek = isDeload)
    }

    fun selectWorkoutGeneratorMode(mode: String) {
        transient.value = transient.value.copy(workoutGeneratorMode = mode)
    }

    fun logWorkoutSession(splitName: String, focus: String, duration: Int, rpe: Int, summary: String, notes: String) {
        launchSafe {
            val today = transient.value.selectedDate
            repo.saveWorkoutLog(
                WorkoutLog(
                    userId = uid,
                    date = today,
                    splitName = splitName,
                    focus = focus,
                    durationMinutes = duration,
                    rpe = rpe,
                    deloadWeek = transient.value.isDeloadWeek,
                    exercisesSummary = summary,
                    xpAwarded = XpActionType.WORKOUT_COMPLETED.delta,
                    notes = notes
                )
            ).getOrThrow()
            repo.saveSkillEvidence(
                SkillEvidence(
                    userId = uid,
                    dimension = "Physical Fitness",
                    skillName = focus,
                    tier = "P",
                    level = 2,
                    provisional = false,
                    description = "$splitName ($duration min, RPE $rpe)",
                    recordedDate = today
                )
            )
            // Sync Rule 4: update fitness annual goals progress & streak XP
            uiState.value.resolutions
                .filter { it.category == "Fitness & Health" && it.status == "ACTIVE" }
                .forEach { res ->
                    repo.saveResolution(res.copy(progressPercent = (res.progressPercent + 5).coerceAtMost(100)))
                }
            repo.updateProfileStats(XpActionType.WORKOUT_COMPLETED.delta, uiState.value.profile.streakDays + 1, "Completed Workout: $focus")
            showToast("Workout logged (+25 XP) & Fitness streak synced")
        }
    }

    // --- Module 4: Harada Open Window 64 & 30-Day Check Matrix ---
    fun seedStarterHarada() {
        launchSafe {
            repo.seedStarterHaradaChart(uiState.value.profile.primaryGoals).getOrThrow()
            showToast("Starter Harada 64-Chart loaded")
        }
    }

    fun saveHaradaCellEdit(cell: HaradaCell) {
        launchSafe {
            repo.saveHaradaCell(cell).getOrThrow()
            showToast("Harada cell updated")
        }
    }

    fun cycleHaradaMatrixDayCheck(cell: HaradaCell, dateStr: String) {
        launchSafe {
            val map = parseChecksMap(cell.checksSummary).toMutableMap()
            val prev = map[dateStr] ?: "NONE"
            val next = when (prev) {
                "NONE" -> "DONE"
                "DONE" -> "PARTIAL"
                "PARTIAL" -> "MISSED"
                "MISSED" -> "PAUSED"
                else -> "NONE"
            }
            val prevXp = when (prev) {
                "DONE" -> XpActionType.HARADA_DONE.delta
                "PARTIAL" -> XpActionType.HARADA_PARTIAL.delta
                else -> 0
            }
            val nextXp = when (next) {
                "DONE" -> XpActionType.HARADA_DONE.delta
                "PARTIAL" -> XpActionType.HARADA_PARTIAL.delta
                else -> 0
            }
            if (next == "NONE") map.remove(dateStr) else map[dateStr] = next
            val encoded = map.entries.sortedByDescending { it.key }.take(35).joinToString("|") { "${it.key}:${it.value}" }
            repo.saveHaradaCell(cell.copy(checksSummary = encoded)).getOrThrow()
            val xpDiff = nextXp - prevXp
            if (xpDiff != 0) {
                repo.updateProfileStats(xpDiff, uiState.value.profile.streakDays).getOrThrow()
            }
            showToast("Habit $dateStr: $next (${if (xpDiff >= 0) "+$xpDiff" else "$xpDiff"} XP)")
        }
    }

    // --- Module 5: Annual Resolutions (2027-2030+) & AI Drafts ---
    fun saveResolution(res: AnnualResolution, autoGenerateFitnessSplitIfApplicable: Boolean = false) {
        launchSafe {
            repo.saveResolution(res).getOrThrow()
            if (autoGenerateFitnessSplitIfApplicable && res.category == "Fitness & Health") {
                transient.value = transient.value.copy(activeSplitName = HandbookCatalog.splitNames.first())
                showToast("Resolution saved & weekly fitness split synced")
            } else {
                showToast("Annual resolution saved")
            }
        }
    }

    fun requestAiResolutionSuggestions(year: Int) {
        viewModelScope.launch {
            transient.value = transient.value.copy(isSuggestingResolutions = true)
            val contextSummary = buildRecordedContextSummary()
            aiRepo.suggestAnnualResolutions(year, contextSummary)
                .onSuccess { list ->
                    transient.value = transient.value.copy(
                        isSuggestingResolutions = false,
                        aiResolutionDrafts = list,
                        toastMessage = "AI drafted ${list.size} proposals — Accept, Edit, or Reject"
                    )
                }.onFailure { err ->
                    transient.value = transient.value.copy(
                        isSuggestingResolutions = false,
                        errorMessage = err.localizedMessage ?: "Failed to generate resolution drafts"
                    )
                }
        }
    }

    fun acceptAiResolutionDraft(draft: AiResolutionSuggestion, year: Int) {
        launchSafe {
            repo.saveResolution(
                AnnualResolution(
                    userId = uid,
                    year = year,
                    category = draft.category,
                    title = draft.title,
                    description = draft.targetOutcome,
                    why = draft.why,
                    targetOutcome = draft.targetOutcome,
                    weeklyActions = draft.weeklyAction,
                    deadline = "$year-12-31",
                    status = "ACTIVE"
                )
            ).getOrThrow()
            transient.value = transient.value.copy(
                aiResolutionDrafts = transient.value.aiResolutionDrafts.filterNot { it == draft }
            )
            showToast("Draft accepted into $year Resolutions")
        }
    }

    fun rejectAiResolutionDraft(draft: AiResolutionSuggestion) {
        transient.value = transient.value.copy(
            aiResolutionDrafts = transient.value.aiResolutionDrafts.filterNot { it == draft }
        )
    }

    // --- Analytics: Evidence Log (No evidence, no level-up) ---
    fun recordSkillEvidence(dimension: String, skillName: String, tier: String, newLevel: Int, provisional: Boolean, description: String) {
        if (description.isBlank()) {
            transient.value = transient.value.copy(errorMessage = "Verified evidence description is required to level up.")
            return
        }
        launchSafe {
            repo.saveSkillEvidence(
                SkillEvidence(
                    userId = uid,
                    dimension = dimension,
                    skillName = skillName,
                    tier = tier,
                    level = newLevel.coerceIn(0, 5),
                    provisional = provisional,
                    description = description,
                    recordedDate = transient.value.selectedDate
                )
            ).getOrThrow()
            showToast("Evidence recorded ($tier, Level $newLevel)")
        }
    }

    // --- Journal, Character Qs, Dilemma, Reading, Speaking, Fintech, Worksheets ---
    fun saveJournalRecord(entryType: String, title: String, content: String, score: Int = 0) {
        launchSafe {
            repo.saveJournalEntry(
                JournalEntry(
                    userId = uid,
                    entryType = entryType,
                    title = title,
                    content = content,
                    date = transient.value.selectedDate,
                    score = score
                )
            ).getOrThrow()
            showToast("Saved $entryType entry privately")
        }
    }

    fun saveWinAndLeak(smallWin: String, tinyLeak: String) {
        launchSafe {
            val dateStr = transient.value.selectedDate
            val current = uiState.value.dayLogs.firstOrNull { it.date == dateStr }
                ?: DayLog(userId = uid, date = dateStr)
            recomputeAndSaveDayLog(
                dateStr,
                uiState.value.todayBlocks,
                current.copy(smallWin = smallWin, tinyLeak = tinyLeak)
            )
            showToast("Saved nightly Win & Tiny Leak")
        }
    }

    // --- AI Mentor (Grounded strictly in recorded data) ---
    fun askAiMentor(question: String) {
        viewModelScope.launch {
            transient.value = transient.value.copy(isAskingMentor = true)
            val summary = buildRecordedContextSummary()
            aiRepo.askGroundedMentor(summary, question)
                .onSuccess { response ->
                    transient.value = transient.value.copy(
                        isAskingMentor = false,
                        aiMentorResponse = response
                    )
                }.onFailure { err ->
                    transient.value = transient.value.copy(
                        isAskingMentor = false,
                        errorMessage = err.localizedMessage ?: "AI Mentor unavailable"
                    )
                }
        }
    }

    fun acceptMentorProposal(proposalTitle: String, proposalCategory: String, actionHint: String) {
        launchSafe {
            if (proposalCategory.contains("Goal", true) || proposalCategory.contains("Resolution", true)) {
                repo.saveResolution(
                    AnnualResolution(
                        userId = uid,
                        year = 2027,
                        category = "Discipline & Consistency",
                        title = proposalTitle,
                        description = actionHint,
                        status = "ACTIVE"
                    )
                ).getOrThrow()
            } else {
                addCustomScheduleBlock(
                    title = proposalTitle,
                    category = "Study",
                    tier = BlockTier.SHOULD,
                    startMinutes = 20 * 60,
                    endMinutes = 20 * 60 + 30,
                    doneMeans = actionHint
                )
            }
            showToast("Proposal accepted and applied")
        }
    }

    // --- RAZABERRY CONNECT & Community ---
    fun sendFriendRequestTo(target: PublicProfile) {
        launchSafe {
            repo.sendFriendRequest(uiState.value.profile, target).getOrThrow()
            showToast("Friend request sent to ${target.displayName}")
        }
    }

    fun respondFriendRequest(req: FriendRequest, accept: Boolean) {
        launchSafe {
            repo.respondToFriendRequest(req, accept).getOrThrow()
            showToast(if (accept) "Connected with ${req.fromName}" else "Request updated")
        }
    }

    fun removeFriend(friendship: Friendship) {
        launchSafe {
            val friendUid = if (friendship.uidA == uid) friendship.uidB else friendship.uidA
            val remaining = uiState.value.connectedFriendUids.filterNot { it == friendUid }
            repo.removeFriend(friendship, remaining).getOrThrow()
            showToast("Friend removed & schedule access revoked")
        }
    }

    fun updateSharingPrivacy(
        shareAcademic: Boolean,
        shareWorkout: Boolean,
        shareStudy: Boolean,
        shareExams: Boolean,
        shareFreeTime: Boolean,
        shareBusyOnly: Boolean,
        shareMeals: Boolean,
        sharingEnabled: Boolean = true,
        sharedDays: String = "Mon,Tue,Wed,Thu,Fri,Sat,Sun",
        connectNotificationsEnabled: Boolean = true
    ) {
        launchSafe {
            repo.updateSharingPrivacy(
                shareAcademic, shareWorkout, shareStudy, shareExams, shareFreeTime, shareBusyOnly, shareMeals,
                sharingEnabled, sharedDays, connectNotificationsEnabled
            ).getOrThrow()
            val updatedPub = (uiState.value.publicProfile ?: PublicProfile(userId = uid)).copy(
                shareAcademic = shareAcademic,
                shareWorkout = shareWorkout,
                shareStudy = shareStudy,
                shareExams = shareExams,
                shareFreeTime = shareFreeTime,
                shareBusyOnly = shareBusyOnly,
                shareMeals = shareMeals,
                sharingEnabled = sharingEnabled,
                sharedDays = sharedDays,
                connectNotificationsEnabled = connectNotificationsEnabled
            )
            repo.publishSharedSchedule(
                transient.value.selectedDate,
                uiState.value.todayBlocks,
                uiState.value.connectedFriendUids,
                updatedPub,
                updatedPub.doingNow
            ).getOrThrow()
            showToast("Privacy controls updated")
        }
    }

    fun proposeSharedActivity(
        title: String,
        activityType: String,
        dateStr: String,
        startMinutes: Int,
        endMinutes: Int,
        description: String,
        location: String,
        partnerUid: String
    ) {
        launchSafe {
            repo.proposeSharedActivity(
                title, activityType, dateStr, startMinutes, endMinutes, description, location, partnerUid
            ).getOrThrow()
            showToast("Shared activity proposed — awaiting mutual approval")
        }
    }

    fun respondSharedActivity(activity: SharedActivity, approve: Boolean) {
        launchSafe {
            repo.respondSharedActivity(activity, approve).getOrThrow()
            showToast(if (approve) "Approved & synced to schedule if mutually confirmed" else "Shared activity declined/cancelled")
        }
    }

    fun publishCommunityStatus(visibility: PostVisibility, activityTitle: String, doingNow: String, milestoneNote: String) {
        transient.value = transient.value.copy(selectedPostVisibility = visibility)
        launchSafe {
            repo.publishCommunityPost(
                profile = uiState.value.profile,
                visibility = visibility,
                friendUids = uiState.value.connectedFriendUids,
                activityTitle = activityTitle,
                doingNow = doingNow,
                milestoneNote = milestoneNote
            ).getOrThrow()
            showToast("Shared to ${visibility.label} feed")
        }
    }

    fun reactToPost(post: CommunityPost, reactionField: String) {
        launchSafe {
            repo.reactToPost(post, reactionField).getOrThrow()
        }
    }

    // --- RAZABERRY HER (Strictly gender == FEMALE) ---
    fun saveHerOnboardingAndPrefs(
        record: HerRecord
    ) {
        if (!uiState.value.isFemaleGenderSelected) return
        launchSafe {
            repo.saveHerRecord(record.copy(userId = uid)).getOrThrow()
            showToast("RAZABERRY HER settings saved privately")
        }
    }

    fun logHerEntry(record: HerRecord) {
        if (!uiState.value.isFemaleGenderSelected) return
        launchSafe {
            repo.saveHerRecord(record.copy(userId = uid)).getOrThrow()
            showToast("Cycle / wellness log saved privately")
        }
    }

    fun requestHerAiComfortSuggestion(cycleDay: Int, phase: String, cramps: Int, energy: Int) {
        if (!uiState.value.isFemaleGenderSelected) return
        viewModelScope.launch {
            transient.value = transient.value.copy(isOptimizingHer = true)
            val blocksSummary = uiState.value.todayBlocks.joinToString("; ") { "${it.title} (${LifeOsFormulas.formatMinutes(it.startMinutes)})" }
            aiRepo.optimizeHerComfortPlan(cycleDay, phase, cramps, energy, blocksSummary)
                .onSuccess { text ->
                    transient.value = transient.value.copy(
                        isOptimizingHer = false,
                        herAiComfortSuggestion = text
                    )
                }.onFailure { err ->
                    transient.value = transient.value.copy(
                        isOptimizingHer = false,
                        errorMessage = err.localizedMessage ?: "Comfort optimization failed"
                    )
                }
        }
    }

    fun applyHerConfirmedLightDay(scheduleOption: String, workoutOption: String) {
        if (!uiState.value.isFemaleGenderSelected) return
        launchSafe {
            val profile = uiState.value.profile
            val dateStr = transient.value.selectedDate
            val light = scheduleOption.contains("lighter", true) || scheduleOption.contains("optimise", true)
            val blocks = LifeOsFormulas.generateDailySchedule(
                userId = uid,
                dateStr = dateStr,
                profile = profile,
                subjects = uiState.value.subjects,
                mode = if (light) OperationalMode.MINIMUM else OperationalMode.STANDARD,
                herLightMode = light,
                examWeekMode = transient.value.examWeekMode
            )
            repo.saveScheduleBlocks(blocks).getOrThrow()
            repo.saveHerRecord(
                HerRecord(
                    id = "her_prefs",
                    userId = uid,
                    recordType = "PREFS",
                    date = dateStr,
                    autoAdjustMode = scheduleOption,
                    workoutComfortMode = workoutOption
                )
            )
            transient.value = transient.value.copy(herAiComfortSuggestion = null)
            showToast("Confirmed gentle adjustment applied ($workoutOption)")
        }
    }

    fun wipeAllHerData() {
        launchSafe {
            repo.wipeAllHerData().getOrThrow()
            showToast("All RAZABERRY HER cycle data permanently deleted")
        }
    }

    fun deleteHerEntry(recordId: String) {
        if (!uiState.value.isFemaleGenderSelected) return
        launchSafe {
            repo.deleteHerRecord(recordId).getOrThrow()
            showToast("Cycle / wellness log removed")
        }
    }

    // --- Export JSON & Delete Account ---
    fun exportJsonBackup() {
        launchSafe {
            val json = repo.exportAllUserDataJson().getOrThrow()
            transient.value = transient.value.copy(exportedJson = json, toastMessage = "Export JSON ready")
        }
    }

    fun clearExportedJson() {
        transient.value = transient.value.copy(exportedJson = null)
    }

    fun deleteAccountData(onComplete: () -> Unit) {
        launchSafe {
            repo.deleteAllUserData().getOrThrow()
            transient.value = transient.value.copy(accountDeleted = true)
            onComplete()
        }
    }

    // --- Helpers ---
    private suspend fun recomputeAndSaveDayLog(
        dateStr: String,
        blocks: List<ScheduleBlock>,
        existing: DayLog?
    ): DayLog {
        val mustTotal = blocks.count { it.tier == BlockTier.MUST.name }
        val mustDone = blocks.count { it.tier == BlockTier.MUST.name && it.status == BlockStatus.DONE.name }
        val shouldTotal = blocks.count { it.tier == BlockTier.SHOULD.name }
        val shouldDone = blocks.count { it.tier == BlockTier.SHOULD.name && it.status == BlockStatus.DONE.name }
        val optTotal = blocks.count { it.tier == BlockTier.OPT.name }
        val optDone = blocks.count { it.tier == BlockTier.OPT.name && it.status == BlockStatus.DONE.name }
        val minCompleted = existing?.minDayCompleted ?: false
        val paused = existing?.pausedDay ?: false
        val score = LifeOsFormulas.computeDayScore(
            mustDone, mustTotal, shouldDone, shouldTotal, optDone, optTotal, minCompleted, paused
        ) ?: 0.0
        val valid = LifeOsFormulas.isValidDay(mustDone, mustTotal, minCompleted, paused)

        val log = (existing ?: DayLog(userId = uid, date = dateStr)).copy(
            userId = uid,
            date = dateStr,
            mustDone = mustDone,
            mustTotal = mustTotal,
            shouldDone = shouldDone,
            shouldTotal = shouldTotal,
            optDone = optDone,
            optTotal = optTotal,
            computedScore = score,
            validDay = valid
        )
        repo.saveDayLog(log).getOrThrow()
        return log
    }

    private suspend fun syncSharedScheduleSnapshot(dateStr: String, blocks: List<ScheduleBlock>, profile: UserProfile) {
        val pub = uiState.value.publicProfile ?: PublicProfile(
            userId = uid,
            razaberryId = profile.razaberryId,
            username = profile.username,
            displayName = profile.displayName
        )
        val friendUids = uiState.value.connectedFriendUids
        if (friendUids.isNotEmpty()) {
            repo.publishSharedSchedule(dateStr, blocks, friendUids, pub, pub.doingNow)
        }
    }

    private fun computeCurrentStreak(logs: List<DayLog>, latestLog: DayLog): Int {
        return LifeOsFormulas.computeProtectedStreak(logs, latestLog, uiState.value.herRecords)
    }

    private fun buildRecordedContextSummary(): String {
        val s = uiState.value
        val scoreText = s.todayScore?.let { "%.1f".format(it) } ?: "Paused"
        return """
            Profile: ${s.profile.displayName}, ${s.profile.collegeCourse} (${s.profile.academicYear}), Fitness: ${s.profile.fitnessLevel}, Wake ${LifeOsFormulas.formatMinutes(s.profile.wakeTimeMinutes)}, Bed ${LifeOsFormulas.formatMinutes(s.profile.bedTimeMinutes)}, College ${LifeOsFormulas.formatMinutes(s.profile.collegeStartMinutes)}-${LifeOsFormulas.formatMinutes(s.profile.collegeEndMinutes)}, Workout ${LifeOsFormulas.formatMinutes(s.profile.workoutStartMinutes)} (${s.profile.workoutDurationMinutes}m).
            Today ($selectedDateReadable): Score=$scoreText, Momentum14d=${"%.1f".format(s.momentum14Day)}, WeeklyConsistency=${(s.weeklyConsistency * 100).toInt()}%, XP=${s.profile.xpTotal}, Streak=${s.profile.streakDays}d.
            Today Blocks Completed: ${s.todayBlocks.count { it.status == BlockStatus.DONE.name }}/${s.todayBlocks.size}.
            Academic Subjects (${s.subjects.size}): ${s.subjects.joinToString("; ") { "${it.name} (Exam ${it.examDate}, Diff ${it.difficulty})" }.ifBlank { "None recorded yet" }}.
            Due/Logged Revisions (${s.revisions.size}): ${s.revisions.take(5).joinToString("; ") { "${it.topic} [D${it.intervalDays} -> ${it.nextReviewDate}, score ${it.lastScore}]" }.ifBlank { "None" }}.
            Recent Workouts (${s.workouts.size}): ${s.workouts.take(3).joinToString("; ") { "${it.date} ${it.focus} RPE ${it.rpe}" }.ifBlank { "None" }}.
            Active Resolutions (${s.resolutions.size}): ${s.resolutions.take(5).joinToString("; ") { "${it.year} ${it.title} (${it.progressPercent}%)" }.ifBlank { "None" }}.
            Skill Evidence Logs (${s.skillEvidence.size}): ${s.skillEvidence.take(5).joinToString("; ") { "${it.dimension}: L${it.level} [${it.tier}] on ${it.recordedDate}" }.ifBlank { "None" }}.
        """.trimIndent()
    }

    private val selectedDateReadable: String
        get() = transient.value.selectedDate

    private fun queryFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: ""
        }
        return uri.lastPathSegment.orEmpty()
    }

    companion object {
        fun parseChecksMap(raw: String): Map<String, String> {
            if (raw.isBlank()) return emptyMap()
            return raw.split("|").mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
            }.toMap()
        }

        fun factory(
            repo: LifeOsRepository,
            aiRepo: GeminiAiRepository,
            uid: String,
            displayName: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LifeOsViewModel(repo, aiRepo, uid, displayName)
            }
        }
    }
}

private data class PersonalCoreBundle(
    val profile: UserProfile?,
    val blocks: List<ScheduleBlock>,
    val logs: List<DayLog>,
    val subjects: List<AcademicSubject>,
    val revisions: List<RevisionItem>
)

private data class GrowthBundle(
    val workouts: List<WorkoutLog>,
    val harada: List<HaradaCell>,
    val resolutions: List<AnnualResolution>,
    val evidence: List<SkillEvidence>,
    val journal: List<JournalEntry>
)

private data class SocialBundle(
    val publicProfiles: List<PublicProfile>,
    val requests: List<FriendRequest>,
    val friendships: List<Friendship>,
    val sharedSchedules: List<SharedSchedule>,
    val sharedActivities: List<SharedActivity>
)
