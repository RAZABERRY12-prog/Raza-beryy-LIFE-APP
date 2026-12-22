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
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.core.NotificationHelper
import com.example.core.QaAuditEngine
import com.example.data.ai.GeminiAiRepository
import com.example.data.ai.UnifiedAiService
import com.example.data.backup.BackupManager
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutUser
import com.example.data.model.HerRecord
import com.example.data.model.PostVisibility
import com.example.data.offline.LifeOsLocalDatabase
import com.example.data.offline.OfflineSyncEngine
import com.example.data.repository.LifeOsRepository
import com.example.data.repository.Phase3Repository
import com.example.data.repository.Phase4Repository
import com.example.data.repository.Phase6Repository
import com.example.data.repository.UnifiedScheduleRepository
import com.example.ui.LifeOsUiState
import com.example.ui.LifeOsViewModel
import com.example.ui.Phase3UiState
import com.example.ui.Phase3ViewModel
import com.example.ui.Phase4UiState
import com.example.ui.Phase4ViewModel
import com.example.ui.Phase6UiState
import com.example.ui.Phase6ViewModel
import com.example.ui.QuickCaptureUiState
import com.example.ui.QuickCaptureViewModel
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.UnifiedScheduleViewModel
import com.example.ui.screens.AiAssistantSheet
import com.example.ui.screens.AiMentorScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.AutomationLabScreen
import com.example.ui.screens.BackupRecoveryCard
import com.example.ui.screens.CommandCentreSection
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.ConnectGroupsSection
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DigitalWellbeingScreen
import com.example.ui.screens.ExamPrepAndInsightsScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.FocusStudioScreen
import com.example.ui.screens.FriendsConnectScreen
import com.example.ui.screens.HaradaHabitsScreen
import com.example.ui.screens.HerCycleScreen
import com.example.ui.screens.ImportConnectScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.KnowledgeVaultScreen
import com.example.ui.screens.LifeMapScreen
import com.example.ui.screens.NotificationInboxAndTasksScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.QuickCaptureBottomSheet
import com.example.ui.screens.RecoveryProtocolDialog
import com.example.ui.screens.ResolutionsScreen
import com.example.ui.screens.RoutineScreen
import com.example.ui.screens.SecurityCentreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatusPill
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.SyncStatusBanner
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.UnifiedMyDayScreen
import com.example.ui.screens.UniversalCalendarScreen
import com.example.ui.screens.WorkoutScreen
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.CycleAccentRose
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RazaberryTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

data class LifeOsNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val primaryBar: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize App Check strictly after super.onCreate and BEFORE setContent / Firebase / ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        NotificationHelper.ensureChannels(applicationContext)
        val fsDb = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
        val repo = LifeOsRepository(applicationContext)
        val aiRepo = GeminiAiRepository()
        val localDb = LifeOsLocalDatabase.getInstance(applicationContext)
        val syncEngine = OfflineSyncEngine(applicationContext, localDb.offlineDao())
        val phase3Repo = Phase3Repository(fsDb, syncEngine)
        val phase4Repo = Phase4Repository(fsDb, syncEngine)
        val phase6Repo = Phase6Repository(fsDb)
        val unifiedAi = UnifiedAiService()
        val unifiedRepo = UnifiedScheduleRepository(fsDb, syncEngine)

        val isOAuthCallback = intent?.action == Intent.ACTION_VIEW &&
            intent.data?.scheme == "razaberry" &&
            intent.data?.host == "oauth" &&
            intent.data?.path?.startsWith("/callback") == true
        val initialOAuthCallbackUri: Uri? = if (isOAuthCallback) intent.data else null

        val initialDeepLinkRoute = if (intent?.action == Intent.ACTION_VIEW && intent.data?.scheme == "razaberry" && !isOAuthCallback) {
            intent.data?.lastPathSegment?.lowercase()
        } else null
        val initialSharedText = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else null
        val initialSharedImageUri: Uri? = if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else null
        val initialSharedIcsUri: Uri? = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/calendar") {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else null
        val hasImportIntent = !initialSharedText.isNullOrBlank() ||
            initialSharedImageUri != null ||
            initialSharedIcsUri != null ||
            initialOAuthCallbackUri != null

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
                    val captureVm: QuickCaptureViewModel = viewModel(
                        key = "qc_${user.uid}",
                        factory = QuickCaptureViewModel.factory(
                            uid = user.uid,
                            lifeOsRepo = repo,
                            aiRepo = aiRepo,
                            dao = localDb.offlineDao(),
                            syncEngine = syncEngine
                        )
                    )
                    val p3Vm: Phase3ViewModel = viewModel(
                        key = "p3_${user.uid}",
                        factory = Phase3ViewModel.factory(user.uid, phase3Repo, repo, aiRepo)
                    )
                    val p4Vm: Phase4ViewModel = viewModel(
                        key = "p4_${user.uid}",
                        factory = Phase4ViewModel.factory(user.uid, phase4Repo)
                    )
                    val p6Vm: Phase6ViewModel = viewModel(
                        key = "p6_${user.uid}",
                        factory = Phase6ViewModel.factory(user.uid, phase6Repo)
                    )
                    val unifiedVm: UnifiedScheduleViewModel = viewModel(
                        key = "uni_${user.uid}",
                        factory = UnifiedScheduleViewModel.factory(user.uid, unifiedRepo, unifiedAi, applicationContext)
                    )
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    val captureState by captureVm.uiState.collectAsStateWithLifecycle()
                    val p3State by p3Vm.uiState.collectAsStateWithLifecycle()
                    val p4State by p4Vm.uiState.collectAsStateWithLifecycle()
                    val p6State by p6Vm.uiState.collectAsStateWithLifecycle()
                    val unifiedState by unifiedVm.uiState.collectAsStateWithLifecycle()

                    var handledIntentKey by rememberSaveable { mutableStateOf("") }
                    LaunchedEffect(initialSharedText, initialSharedImageUri, initialSharedIcsUri, initialOAuthCallbackUri) {
                        val key = listOf(
                            initialSharedText.orEmpty().hashCode(),
                            initialSharedImageUri?.toString().orEmpty(),
                            initialSharedIcsUri?.toString().orEmpty(),
                            initialOAuthCallbackUri?.toString().orEmpty()
                        ).joinToString("|")
                        if (key != handledIntentKey && hasImportIntent) {
                            handledIntentKey = key
                            if (!initialSharedText.isNullOrBlank()) {
                                unifiedVm.setPendingSharedText(initialSharedText)
                            }
                            if (initialSharedImageUri != null) {
                                unifiedVm.extractFromDocumentUri("WHATSAPP_IMAGE", initialSharedImageUri, uiState.selectedDate)
                            }
                            if (initialSharedIcsUri != null) {
                                unifiedVm.parseIcsUri(initialSharedIcsUri, uiState.selectedDate)
                            }
                            if (initialOAuthCallbackUri != null) {
                                val code = initialOAuthCallbackUri.getQueryParameter("code").orEmpty()
                                val oauthState = initialOAuthCallbackUri.getQueryParameter("state").orEmpty()
                                unifiedVm.handleOAuthCallback(code, oauthState, uiState.selectedDate)
                            }
                        }
                    }

                    LaunchedEffect(unifiedState.pendingOAuthLaunchUrl) {
                        val url = unifiedState.pendingOAuthLaunchUrl
                        if (!url.isNullOrBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                            unifiedVm.consumePendingOAuthLaunchUrl()
                        }
                    }

                    RazaberryTheme(darkTheme = uiState.profile.darkTheme) {
                        LifeOsAuthenticatedRoot(
                            state = uiState,
                            captureState = captureState,
                            p3State = p3State,
                            p4State = p4State,
                            p6State = p6State,
                            unifiedState = unifiedState,
                            vm = vm,
                            captureVm = captureVm,
                            p3Vm = p3Vm,
                            p4Vm = p4Vm,
                            p6Vm = p6Vm,
                            unifiedVm = unifiedVm,
                            exportJsonProvider = { repo.exportAllUserDataJson() },
                            userEmail = user.email.orEmpty(),
                            initialRoute = if (hasImportIntent) "import_connect" else initialDeepLinkRoute,
                            onSignOut = {
                                unifiedVm.clearLocalTokens()
                                captureVm.clearLocalUserData()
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
    captureState: QuickCaptureUiState,
    p3State: Phase3UiState,
    p4State: Phase4UiState,
    p6State: Phase6UiState,
    unifiedState: UnifiedScheduleUiState,
    vm: LifeOsViewModel,
    captureVm: QuickCaptureViewModel,
    p3Vm: Phase3ViewModel,
    p4Vm: Phase4ViewModel,
    p6Vm: Phase6ViewModel,
    unifiedVm: UnifiedScheduleViewModel,
    exportJsonProvider: suspend () -> Result<String>,
    userEmail: String,
    initialRoute: String? = null,
    onSignOut: () -> Unit
) {
    val validRoutes = remember {
        setOf(
            "dashboard", "my_day", "import_connect", "task_inbox", "exam_prep",
            "routine", "focus", "vault", "study", "workout", "habits",
            "timeline", "finance", "automation", "wellbeing", "lifemap", "friends",
            "community", "resolutions", "templates", "journal", "analytics", "mentor",
            "security", "her", "settings"
        )
    }
    var editingOnboarding by remember { mutableStateOf(false) }
    var currentRoute by remember {
        mutableStateOf(if (initialRoute != null && initialRoute in validRoutes) initialRoute else "dashboard")
    }
    var searchExpanded by remember { mutableStateOf(false) }
    var showQuickCapture by remember { mutableStateOf(false) }
    var showAiAssistant by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val optimizedPlan = remember(state.selectedDate, state.profile, state.scheduleBlocks, unifiedState.tasks, unifiedState.productivityPattern) {
        unifiedVm.computeOptimizedPlan(state.selectedDate, state.profile, state.scheduleBlocks)
    }

    LaunchedEffect(
        state.toastMessage, state.errorMessage,
        captureState.statusMessage, captureState.errorMessage,
        p3State.message, p3State.error,
        p4State.message, p4State.error,
        p6State.message, p6State.error,
        unifiedState.message, unifiedState.error
    ) {
        val msg = state.errorMessage ?: state.toastMessage
            ?: captureState.errorMessage ?: captureState.statusMessage
            ?: p3State.error ?: p3State.message
            ?: p4State.error ?: p4State.message
            ?: p6State.error ?: p6State.message
            ?: unifiedState.error ?: unifiedState.message
        if (!msg.isNullOrBlank()) {
            val isError = state.errorMessage != null || captureState.errorMessage != null ||
                p3State.error != null || p4State.error != null ||
                p6State.error != null || unifiedState.error != null
            snackbarHostState.showSnackbar(
                message = msg,
                duration = if (isError) SnackbarDuration.Long else SnackbarDuration.Short
            )
            vm.clearMessages()
            captureVm.clearMessages()
            p3Vm.clearMessages()
            p4Vm.clearMessages()
            p6Vm.clearMessages()
            unifiedVm.clearMessages()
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

    if (showQuickCapture) {
        QuickCaptureBottomSheet(
            state = captureState,
            defaultDate = state.selectedDate,
            onDismiss = { showQuickCapture = false },
            onTextChangedForRoute = captureVm::updateOfflineSuggestion,
            onRequestAiRoute = captureVm::requestAiRouteSuggestion,
            onConfirmSave = { type, text, module, category, date, amount, attach ->
                captureVm.saveCapture(
                    type = type,
                    rawText = text,
                    targetModule = module,
                    category = category,
                    suggestedDate = date,
                    amountInr = amount,
                    attachmentUri = attach,
                    onSaved = { showQuickCapture = false }
                )
            },
            onVoiceUnavailable = vm::showToast
        )
    }

    if (showAiAssistant) {
        AiAssistantSheet(
            history = unifiedState.assistantHistory,
            isThinking = unifiedState.isAssistantThinking,
            onSendCommand = { cmd -> unifiedVm.sendAssistantCommand(cmd, state.selectedDate, optimizedPlan) },
            onAcceptProposal = { prop -> unifiedVm.acceptAssistantProposal(prop, state.selectedDate) },
            onDismiss = { showAiAssistant = false }
        )
    }

    if (currentRoute != "dashboard") {
        BackHandler { currentRoute = "dashboard" }
    }

    val navItems = remember(state.isFemaleGenderSelected) {
        buildList {
            add(LifeOsNavItem("dashboard", "Overview", Icons.Default.Dashboard, primaryBar = true))
            add(LifeOsNavItem("my_day", "AI My Day", Icons.Default.AutoAwesome, primaryBar = true))
            add(LifeOsNavItem("import_connect", "Import & Connect", Icons.Default.UploadFile))
            add(LifeOsNavItem("task_inbox", "Tasks & Inbox", Icons.Default.NotificationsActive))
            add(LifeOsNavItem("exam_prep", "Exam Prep", Icons.Default.School))
            add(LifeOsNavItem("routine", "Routine", Icons.Default.Schedule, primaryBar = true))
            add(LifeOsNavItem("study", "Study", Icons.Default.School, primaryBar = true))
            add(LifeOsNavItem("workout", "Workout", Icons.Default.FitnessCenter, primaryBar = true))
            add(LifeOsNavItem("habits", "Harada 64", Icons.Default.GridView))
            add(LifeOsNavItem("timeline", "Calendar", Icons.Default.CalendarMonth))
            add(LifeOsNavItem("focus", "Focus Studio", Icons.Default.Timer))
            add(LifeOsNavItem("vault", "Knowledge Vault", Icons.Default.FolderSpecial))
            add(LifeOsNavItem("finance", "Finance", Icons.Default.AccountBalanceWallet))
            add(LifeOsNavItem("automation", "Automation Lab", Icons.Default.AutoFixHigh))
            add(LifeOsNavItem("wellbeing", "Wellbeing", Icons.Default.HourglassTop))
            add(LifeOsNavItem("lifemap", "Life Map", Icons.Default.AccountTree))
            add(LifeOsNavItem("friends", "Connect", Icons.Default.Group))
            add(LifeOsNavItem("community", "Community", Icons.Default.Leaderboard))
            add(LifeOsNavItem("resolutions", "My Year", Icons.Default.Flag))
            add(LifeOsNavItem("templates", "Templates", Icons.Default.DashboardCustomize))
            add(LifeOsNavItem("journal", "Journal", Icons.Default.Book))
            add(LifeOsNavItem("analytics", "Analytics", Icons.Default.Analytics))
            add(LifeOsNavItem("mentor", "AI Mentor", Icons.Default.Psychology))
            add(LifeOsNavItem("security", "Security Centre", Icons.Default.Security))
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
                            SyncStatusBanner(
                                status = captureState.syncStatus,
                                onRetrySync = captureVm::retrySyncNow
                            )
                        }
                    },
                    floatingActionButton = {
                        FloatingActionButton(
                            onClick = { showQuickCapture = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("quick_capture_fab")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Quick Capture")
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
                                },
                                commandCentreSlot = {
                                    CommandCentreSection(
                                        state = state,
                                        focusSessions = p3State.focusSessions,
                                        activeLayout = p3State.activeLayout,
                                        onNavigate = { dest -> currentRoute = dest },
                                        onSaveLayout = p3Vm::saveDashboardLayout
                                    )
                                }
                            )

                            "my_day" -> UnifiedMyDayScreen(
                                displayName = state.profile.displayName.ifBlank { "Builder" },
                                selectedDate = state.selectedDate,
                                state = unifiedState,
                                plan = optimizedPlan,
                                onAddTask = { t -> unifiedVm.addOrUpdateTask(t, state.selectedDate, state.profile) },
                                onNavigate = { dest -> currentRoute = dest },
                                onOpenAssistant = { showAiAssistant = true },
                                onRequestReplan = { label ->
                                    unifiedVm.triggerAdaptiveReplan(
                                        disruptionLabel = label,
                                        date = state.selectedDate,
                                        profile = state.profile,
                                        routineBlocks = state.scheduleBlocks,
                                        oldPlan = optimizedPlan
                                    )
                                },
                                onConfirmReplan = unifiedVm::confirmReplan,
                                onDismissReplan = unifiedVm::dismissReplan,
                                onRecoverMissed = { task ->
                                    unifiedVm.recoverMissedTask(task, state.selectedDate, optimizedPlan, state.profile.bedTimeMinutes)
                                },
                                onMarkTaskDone = { task ->
                                    unifiedVm.markTaskStatus(task, "COMPLETED", task.estimatedMinutes)
                                }
                            )

                            "import_connect" -> ImportConnectScreen(
                                state = unifiedState,
                                selectedDate = state.selectedDate,
                                onExtractText = unifiedVm::extractFromText,
                                onExtractDocumentUri = unifiedVm::extractFromDocumentUri,
                                onConfirmDraft = { d, ref -> unifiedVm.confirmDraft(d, ref) },
                                onConfirmAllValid = unifiedVm::confirmAllNonDuplicateDrafts,
                                onDismissDraft = unifiedVm::dismissDraft,
                                onClearPendingShared = unifiedVm::clearPendingSharedText,
                                onOpenVaultWithShared = {
                                    p3Vm.setPendingSharedVaultText(unifiedState.pendingSharedText)
                                    unifiedVm.clearPendingSharedText()
                                    currentRoute = "vault"
                                },
                                onUseAlternative = unifiedVm::markIntegrationAlternativeReady,
                                onDisconnectIntegration = unifiedVm::disconnectIntegration,
                                onSyncIcsUrl = unifiedVm::syncIcsFeedUrl,
                                onClearIcsUrl = unifiedVm::clearIcsFeed,
                                onStartOAuthConnect = unifiedVm::startOAuthConnect,
                                onSyncConnectedProvider = unifiedVm::syncConnectedProvider
                            )

                            "task_inbox" -> NotificationInboxAndTasksScreen(
                                state = unifiedState,
                                selectedDate = state.selectedDate,
                                onOverridePriority = { t, p -> unifiedVm.overridePriority(t, p, state.selectedDate) },
                                onMarkStatus = unifiedVm::markTaskStatus,
                                onRecoverMissed = { task ->
                                    unifiedVm.recoverMissedTask(task, state.selectedDate, optimizedPlan, state.profile.bedTimeMinutes)
                                },
                                onDeleteTask = unifiedVm::deleteTask,
                                onMarkNotifRead = unifiedVm::markNotificationRead,
                                onSnoozeNotif = { n -> unifiedVm.snoozeNotification(n, 1L) },
                                onDismissNotif = unifiedVm::dismissNotification
                            )

                            "exam_prep" -> {
                                val revisions = remember(unifiedState.examPlans, state.selectedDate) {
                                    unifiedVm.computeExamRevisions(state.selectedDate)
                                }
                                val prodSummary = remember(unifiedState.tasks, unifiedState.productivityPattern) {
                                    unifiedVm.computeProductivitySummary()
                                }
                                ExamPrepAndInsightsScreen(
                                    state = unifiedState,
                                    revisions = revisions,
                                    productivitySummary = prodSummary,
                                    defaultDate = state.selectedDate,
                                    onSaveExamPlan = unifiedVm::saveExamPlan,
                                    onDeleteExamPlan = unifiedVm::deleteExamPlan,
                                    onSaveProductivityPattern = unifiedVm::saveProductivityPattern
                                )
                            }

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

                            "timeline" -> UniversalCalendarScreen(
                                state = state,
                                focusSessions = p3State.focusSessions,
                                onSelectDate = { d -> vm.setSelectedDate(d) },
                                onShiftBlockToSlot = { blk, s, e ->
                                    vm.shiftScheduleBlock(blk, s, e)
                                }
                            )

                            "focus" -> FocusStudioScreen(
                                state = p3State,
                                selectedDate = state.selectedDate,
                                availableFreeMinutes = 90,
                                onStartSession = p3Vm::startFocusTimer,
                                onTogglePause = p3Vm::togglePauseFocus,
                                onExtend = { p3Vm.extendFocusMinutes(10) },
                                onUpdateNotes = p3Vm::updateFocusNotes,
                                onLogDistraction = p3Vm::logDistraction,
                                onStopToReview = p3Vm::stopAndOpenReview,
                                onSaveReview = { acc, rating, intr, imp, verified ->
                                    p3Vm.saveFocusSessionReview(
                                        date = state.selectedDate,
                                        accomplished = acc,
                                        rating = rating,
                                        interruptedSummary = intr,
                                        improveNote = imp,
                                        evidenceVerified = verified,
                                        currentStreakDays = state.profile.streakDays
                                    )
                                },
                                onDiscardTimer = p3Vm::discardActiveTimer
                            )

                            "vault" -> KnowledgeVaultScreen(
                                state = p3State,
                                selectedDate = state.selectedDate,
                                onCreateFolder = p3Vm::createVaultFolder,
                                onSaveNote = p3Vm::saveVaultNote,
                                onToggleFavorite = p3Vm::toggleVaultFavorite,
                                onDeleteNote = p3Vm::deleteVaultNote,
                                onToggleSelectForAi = p3Vm::toggleVaultSelection,
                                onAskAiAssistant = { mode, q -> p3Vm.askVaultAssistant(mode, q, p3State.vaultItems) },
                                onConvertFlashcard = { draft -> p3Vm.convertFlashcardToSm2(draft, state.selectedDate) }
                            )

                            "finance" -> FinanceScreen(
                                state = p4State,
                                selectedDate = state.selectedDate,
                                onSaveTransaction = p4Vm::saveTransaction,
                                onDeleteTransaction = p4Vm::deleteTransaction,
                                onSaveBudget = p4Vm::saveBudget,
                                onSaveGoal = p4Vm::saveSavingsGoal,
                                onDeleteGoal = p4Vm::deleteSavingsGoal
                            )

                            "automation" -> AutomationLabScreen(
                                state = p4State,
                                selectedDate = state.selectedDate,
                                onSaveRule = p4Vm::saveRule,
                                onDuplicateRule = p4Vm::duplicateRule,
                                onDeleteRule = p4Vm::deleteRule,
                                onTestEvaluate = p4Vm::runManualEvaluation,
                                onUpdateLogStatus = p4Vm::updateLogStatus
                            )

                            "wellbeing" -> DigitalWellbeingScreen(
                                settings = p6State.wellbeingSettings,
                                onSaveSettings = p6Vm::saveWellbeingSettings
                            )

                            "lifemap" -> LifeMapScreen(
                                state = state,
                                onNavigate = { dest -> currentRoute = dest }
                            )

                            "security" -> {
                                val ctx = LocalContext.current
                                var localSnapshotCount by remember { mutableStateOf(0) }
                                LaunchedEffect(ctx, p6State.securityEvents.size) {
                                    localSnapshotCount = runCatching {
                                        BackupManager(ctx).listLocalSnapshots().size
                                    }.getOrDefault(0)
                                }
                                SecurityCentreScreen(
                                    state = p6State,
                                    userEmail = userEmail,
                                    sharingEnabled = state.publicProfile?.sharingEnabled ?: true,
                                    connectedFriendsCount = state.friendships.size,
                                    onRevokeSession = p6Vm::revokeDeviceSession,
                                    onSaveAiMemory = p6Vm::saveAiMemorySettings,
                                    onResetAiMemory = p6Vm::resetAiMemory,
                                    onOpenSettings = { currentRoute = "settings" },
                                    onOpenConnectPrivacy = { currentRoute = "friends" },
                                    userScopeKey = state.profile.userId,
                                    onLockPreferenceChanged = p6Vm::logLockPreferenceChange,
                                    onRunQaAudit = {
                                        val isSecure = runCatching {
                                            (ctx.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true
                                        }.getOrDefault(false)
                                        QaAuditEngine.runAudit(
                                            lifeState = state,
                                            p3State = p3State,
                                            p4State = p4State,
                                            p6State = p6State,
                                            deviceLockSecure = isSecure,
                                            localSnapshotCount = localSnapshotCount
                                        )
                                    }
                                )
                            }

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
                                onToast = vm::showToast,
                                extraGroupsSlot = {
                                    ConnectGroupsSection(
                                        myUid = state.profile.userId,
                                        groups = p6State.connectGroups,
                                        blockedUsers = p6State.blockedUsers,
                                        onCreateGroup = p6Vm::createConnectGroup,
                                        onPostDiscussion = p6Vm::postGroupDiscussion,
                                        onLeaveGroup = p6Vm::leaveGroup,
                                        onReportTarget = p6Vm::reportTarget,
                                        onBlockUser = p6Vm::blockUser,
                                        onUnblockUser = p6Vm::unblockUser
                                    )
                                }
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
                                },
                                focusSessions = p3State.focusSessions,
                                transactions = p4State.transactions,
                                screenMinutesLogged = p6State.wellbeingSettings.manualTodayScreenMinutes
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
                                onSignOut = onSignOut,
                                backupSlot = {
                                    BackupRecoveryCard(
                                        userEmail = userEmail,
                                        exportJsonProvider = exportJsonProvider,
                                        onNotify = vm::showToast,
                                        onExportLogged = p6Vm::logExportEvent
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
