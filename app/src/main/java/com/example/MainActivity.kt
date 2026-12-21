package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.GeminiAiRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutUser
import com.example.data.model.HerRecord
import com.example.data.model.PostVisibility
import com.example.data.repository.LifeOsRepository
import com.example.ui.LifeOsUiState
import com.example.ui.LifeOsViewModel
import com.example.ui.screens.AiMentorScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FriendsConnectScreen
import com.example.ui.screens.HaradaHabitsScreen
import com.example.ui.screens.HerCycleScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RecoveryProtocolDialog
import com.example.ui.screens.ResolutionsScreen
import com.example.ui.screens.RoutineScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatusPill
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.WorkoutScreen
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.CycleAccentRose
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RazaberryTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

data class LifeOsNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val primaryBar: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Initialize App Check BEFORE setContent or any Firebase AI / ViewModel creation
        configureAppCheck(this, intent)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repo = LifeOsRepository(applicationContext)
        val aiRepo = GeminiAiRepository()

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var authError by remember { mutableStateOf<String?>(null) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            LaunchedEffect(Unit) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                    onUnauthenticated = { /* Stay on Google Sign-In gate */ },
                    scope = scope
                )
            }

            val user: FirebaseUser? = currentUser
            if (user == null) {
                RazaberryTheme(darkTheme = true) {
                    AuthGateScreen(
                        errorMessage = authError,
                        onAuthSuccess = {
                            authError = null
                            currentUser = Firebase.auth.currentUser
                        },
                        onAuthError = { authError = it }
                    )
                }
            } else {
                // Scope ViewModel strictly to current signed-in user UID
                key(user.uid) {
                    val vm: LifeOsViewModel = viewModel(
                        key = user.uid,
                        factory = LifeOsViewModel.factory(
                            repo = repo,
                            aiRepo = aiRepo,
                            uid = user.uid,
                            displayName = user.displayName ?: "CIT Builder"
                        )
                    )
                    val uiState by vm.uiState.collectAsStateWithLifecycle()

                    RazaberryTheme(darkTheme = uiState.profile.darkTheme) {
                        LifeOsAuthenticatedRoot(
                            state = uiState,
                            vm = vm,
                            onSignOut = {
                                signOutUser(credentialManager, scope) {
                                    currentUser = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeOsAuthenticatedRoot(
    state: LifeOsUiState,
    vm: LifeOsViewModel,
    onSignOut: () -> Unit
) {
    var editingOnboarding by remember { mutableStateOf(false) }
    var currentRoute by remember { mutableStateOf("dashboard") }
    var searchExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.toastMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessages()
        }
    }

    // Never allow navigation to "her" unless gender == FEMALE
    LaunchedEffect(state.isFemaleGenderSelected, currentRoute) {
        if (currentRoute == "her" && !state.isFemaleGenderSelected) {
            currentRoute = "dashboard"
        }
    }

    if (!state.profile.onboardingComplete || editingOnboarding) {
        if (editingOnboarding) {
            BackHandler { editingOnboarding = false }
        }
        OnboardingScreen(
            initialProfile = state.profile,
            isEditingExisting = state.profile.onboardingComplete,
            onComplete = { updated, seedStarter ->
                if (state.profile.onboardingComplete) {
                    vm.updateProfileAndResyncSchedule(updated)
                    editingOnboarding = false
                } else {
                    vm.completeOnboarding(updated, seedStarter)
                }
            },
            onCancelEdit = if (state.profile.onboardingComplete) {
                { editingOnboarding = false }
            } else null
        )
        return
    }

    if (state.recoveryPrompt != null) {
        RecoveryProtocolDialog(
            state = state.recoveryPrompt,
            onDismiss = vm::dismissRecoveryPrompt,
            onSubmit = { cause, classification, action, prevent ->
                vm.submitSkipAndRecovery(
                    block = state.recoveryPrompt.block,
                    exactCause = cause,
                    classification = classification,
                    actionChoice = action,
                    woopPrevent = prevent,
                    suggestedSlot = state.recoveryPrompt.suggestedSlot
                )
            }
        )
    }

    if (currentRoute != "dashboard") {
        BackHandler { currentRoute = "dashboard" }
    }

    val navItems = remember(state.isFemaleGenderSelected) {
        buildList {
            add(LifeOsNavItem("dashboard", "Overview", Icons.Default.Dashboard, primaryBar = true))
            add(LifeOsNavItem("routine", "My Day", Icons.Default.Schedule, primaryBar = true))
            add(LifeOsNavItem("study", "Study", Icons.Default.School, primaryBar = true))
            add(LifeOsNavItem("workout", "Workout", Icons.Default.FitnessCenter, primaryBar = true))
            add(LifeOsNavItem("habits", "Harada 64", Icons.Default.GridView, primaryBar = true))
            add(LifeOsNavItem("timeline", "Timeline", Icons.Default.CalendarMonth))
            add(LifeOsNavItem("friends", "Connect", Icons.Default.Group))
            add(LifeOsNavItem("community", "Community", Icons.Default.Leaderboard))
            add(LifeOsNavItem("resolutions", "My Year", Icons.Default.Flag))
            add(LifeOsNavItem("templates", "Templates", Icons.Default.DashboardCustomize))
            add(LifeOsNavItem("journal", "Journal", Icons.Default.Book))
            add(LifeOsNavItem("analytics", "Analytics", Icons.Default.Analytics))
            add(LifeOsNavItem("mentor", "AI Mentor", Icons.Default.Psychology))
            if (state.isFemaleGenderSelected) {
                add(LifeOsNavItem("her", "RAZABERRY HER", Icons.Default.Favorite))
            }
            add(LifeOsNavItem("settings", "Settings", Icons.Default.Settings))
        }
    }

    val currentTitle = navItems.firstOrNull { it.route == currentRoute }?.label ?: "RAZABERRY LIFEOS"

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        "RAZABERRY LIFEOS",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp)
                    )
                    navItems.forEach { item ->
                        NavigationDrawerItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                currentRoute = item.route
                                scope.launch { drawerState.close() }
                            },
                            icon = {
                                Icon(
                                    item.icon,
                                    contentDescription = item.label,
                                    tint = if (item.route == "her") CycleAccentRose else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            label = { Text(item.label) },
                            modifier = Modifier.testTag("drawer_nav_${item.route}")
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { currentRoute = item.route },
                                icon = {
                                    Icon(
                                        item.icon,
                                        contentDescription = item.label,
                                        tint = if (item.route == "her") CycleAccentRose else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Column {
                            TopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Default.Menu, contentDescription = "Open modules menu")
                                    }
                                },
                                title = { Text(currentTitle, maxLines = 1) },
                                actions = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(end = 4.dp)
                                    ) {
                                        StatusPill("${state.profile.streakDays}d", MintSuccess)
                                        StatusPill("${state.profile.xpTotal} XP", BrightAmber)
                                        IconButton(onClick = { searchExpanded = !searchExpanded }) {
                                            Icon(
                                                if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                                                contentDescription = "Global Search"
                                            )
                                        }
                                    }
                                }
                            )
                            if (searchExpanded) {
                                OutlinedTextField(
                                    value = state.globalSearchQuery,
                                    onValueChange = vm::setGlobalSearchQuery,
                                    placeholder = { Text("Filter routine blocks, exercises, study...") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar {
                                navItems.filter { it.primaryBar }.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentRoute == item.route,
                                        onClick = { currentRoute = item.route },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag("bottom_nav_${item.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentRoute) {
                            "dashboard" -> DashboardScreen(
                                state = state,
                                onNavigate = { dest -> currentRoute = dest },
                                onEditOnboarding = { editingOnboarding = true },
                                onSwitchTemplateMode = vm::switchTemplateMode,
                                onToggleBlockDone = vm::toggleBlockDone,
                                onRequestSkip = vm::requestSkipWithRecovery,
                                onMarkMinimumDay = vm::markMinimumDayCompleted,
                                onLogQuickWorkout = {
                                    vm.logWorkoutSession(
                                        state.activeSplitName,
                                        "Quick Logged Split",
                                        state.profile.workoutDurationMinutes,
                                        7,
                                        "Logged via Dashboard",
                                        ""
                                    )
                                },
                                onCycleHaradaCheck = { cell -> vm.cycleHaradaMatrixDayCheck(cell, state.selectedDate) },
                                onAcceptResolutionDraft = vm::acceptAiResolutionDraft,
                                onRejectResolutionDraft = vm::rejectAiResolutionDraft,
                                onSaveWinAndLeak = vm::saveWinAndLeak,
                                onPublishSharePost = { note ->
                                    vm.publishCommunityStatus(PostVisibility.FRIENDS, "Schedule Shared", note, "")
                                },
                                onToggleFriendView = vm::toggleFriendViewOnDashboard,
                                onCopyInvite = vm::showToast,
                                onLogHerQuick = {
                                    vm.logHerEntry(
                                        HerRecord(
                                            recordType = "WELLNESS_LOG",
                                            date = state.selectedDate,
                                            workoutComfortMode = "Light workout"
                                        )
                                    )
                                }
                            )

                            "routine" -> RoutineScreen(
                                state = state,
                                onSwitchMode = vm::switchOperationalMode,
                                onSwitchSpecialWeek = vm::switchSpecialWeekMode,
                                onToggleBlockDone = vm::toggleBlockDone,
                                onRequestSkip = vm::requestSkipWithRecovery,
                                onToggleHideBlock = vm::toggleBlockHiddenFromFriends,
                                onSaveBreakfastMusts = vm::saveBreakfast3Musts,
                                onMarkMinimumDay = vm::markMinimumDayCompleted,
                                onTogglePlannedPause = vm::togglePlannedPauseToday,
                                onAddCustomBlock = vm::addCustomScheduleBlock,
                                onRegenerate = vm::regenerateTodaySchedule,
                                onUpdateBreakDefaults = { s, r ->
                                    vm.updateProfileAndResyncSchedule(
                                        state.profile.copy(studyBreakMinutes = s, recoveryBreakMinutes = r)
                                    )
                                }
                            )

                            "timeline" -> TimelineScreen(
                                state = state,
                                onSelectDate = { d ->
                                    vm.setSelectedDate(d)
                                    currentRoute = "routine"
                                }
                            )

                            "study" -> StudyScreen(
                                state = state,
                                onUploadTimetableUri = vm::ingestTimetableFromUri,
                                onParseTimetableText = vm::parseTimetableFromText,
                                onConfirmParsedItems = vm::confirmParsedTimetableItems,
                                onDismissDrafts = vm::dismissTimetableDrafts,
                                onAddManualSubject = vm::addManualSubject,
                                onAddRevisionError = vm::addRevisionOrError,
                                onScoreReview = vm::scoreSpacedReview,
                                onLogUmpire = vm::logUmpireSession
                            )

                            "workout" -> WorkoutScreen(
                                state = state,
                                onSelectSplit = vm::selectWorkoutSplit,
                                onSelectGeneratorMode = vm::selectWorkoutGeneratorMode,
                                onLogWorkout = vm::logWorkoutSession
                            )

                            "habits" -> HaradaHabitsScreen(
                                state = state,
                                onSeedStarterChart = vm::seedStarterHarada,
                                onSaveCell = vm::saveHaradaCellEdit,
                                onCycleMatrixCheck = vm::cycleHaradaMatrixDayCheck
                            )

                            "friends" -> FriendsConnectScreen(
                                state = state,
                                onSendRequest = vm::sendFriendRequestTo,
                                onRespondRequest = vm::respondFriendRequest,
                                onRemoveFriend = vm::removeFriend,
                                onSelectCompareFriend = vm::selectFriendForCompare,
                                onUpdatePrivacy = vm::updateSharingPrivacy,
                                onProposeActivity = vm::proposeSharedActivity,
                                onRespondSharedActivity = vm::respondSharedActivity,
                                onToast = vm::showToast
                            )

                            "community" -> CommunityScreen(
                                state = state,
                                onPublishPost = vm::publishCommunityStatus,
                                onReact = vm::reactToPost
                            )

                            "resolutions" -> ResolutionsScreen(
                                state = state,
                                onSaveResolution = vm::saveResolution,
                                onRequestAiDrafts = vm::requestAiResolutionSuggestions,
                                onAcceptDraft = vm::acceptAiResolutionDraft,
                                onRejectDraft = vm::rejectAiResolutionDraft,
                                onSaveYearReflection = { t, body ->
                                    vm.saveJournalRecord("YEAR_REVIEW", t, body, 0)
                                }
                            )

                            "templates" -> TemplatesScreen(
                                state = state,
                                onSwitchTemplateMode = vm::switchTemplateMode,
                                onSaveCustomSnapshot = { name ->
                                    vm.saveJournalRecord("TEMPLATE", name, "Active Split: ${state.activeSplitName} | Mode: ${state.profile.templateMode}", 0)
                                }
                            )

                            "journal" -> JournalScreen(
                                state = state,
                                onSaveWinLeak = vm::saveWinAndLeak,
                                onSaveJournal = vm::saveJournalRecord
                            )

                            "analytics" -> AnalyticsScreen(
                                state = state,
                                onRecordEvidence = vm::recordSkillEvidence,
                                onSaveWorksheet = { type, title, body ->
                                    vm.saveJournalRecord(type, title, body, 0)
                                }
                            )

                            "mentor" -> AiMentorScreen(
                                state = state,
                                onAskMentor = vm::askAiMentor,
                                onAcceptProposal = vm::acceptMentorProposal,
                                onSaveLabEntry = vm::saveJournalRecord
                            )

                            "her" -> {
                                if (state.isFemaleGenderSelected) {
                                    HerCycleScreen(
                                        state = state,
                                        onSaveHerProfile = vm::saveHerOnboardingAndPrefs,
                                        onLogHerEntry = vm::logHerEntry,
                                        onDeleteHerEntry = vm::deleteHerEntry,
                                        onRequestAiComfort = vm::requestHerAiComfortSuggestion,
                                        onApplyConfirmedAdjustment = vm::applyHerConfirmedLightDay,
                                        onNavigateToRoutine = { currentRoute = "routine" },
                                        onWipeAllHerData = vm::wipeAllHerData
                                    )
                                }
                            }

                            "settings" -> SettingsScreen(
                                state = state,
                                onEditOnboarding = { editingOnboarding = true },
                                onResetSetup = vm::resetOnboardingSetup,
                                onToggleDarkTheme = vm::toggleDarkTheme,
                                onUpdateQuietHours = { en, s, e ->
                                    vm.updateProfileAndResyncSchedule(
                                        state.profile.copy(quietHoursEnabled = en, quietHoursStart = s, quietHoursEnd = e)
                                    )
                                },
                                onExportJson = vm::exportJsonBackup,
                                onClearExport = vm::clearExportedJson,
                                onDeleteAccount = { vm.deleteAccountData(onSignOut) },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
