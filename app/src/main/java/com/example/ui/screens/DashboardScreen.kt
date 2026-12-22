package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.HandbookCatalog
import com.example.core.LifeOsFormulas
import com.example.data.model.BlockStatus
import com.example.data.model.OperationalMode
import com.example.data.model.PostVisibility
import com.example.data.model.ScheduleBlock
import com.example.data.model.TemplateMode
import com.example.ui.LifeOsUiState
import com.example.ui.LifeOsViewModel
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.CycleAccentRose
import com.example.ui.theme.FriendAccentBlue
import com.example.ui.theme.GreenStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: LifeOsUiState,
    onNavigate: (String) -> Unit,
    onEditOnboarding: () -> Unit,
    onSwitchTemplateMode: (TemplateMode) -> Unit,
    onToggleBlockDone: (ScheduleBlock) -> Unit,
    onRequestSkip: (ScheduleBlock) -> Unit,
    onMarkMinimumDay: () -> Unit,
    onLogQuickWorkout: () -> Unit,
    onCycleHaradaCheck: (com.example.data.model.HaradaCell) -> Unit,
    onAcceptResolutionDraft: (com.example.data.ai.AiResolutionSuggestion, Int) -> Unit,
    onRejectResolutionDraft: (com.example.data.ai.AiResolutionSuggestion) -> Unit,
    onSaveWinAndLeak: (String, String) -> Unit,
    onPublishSharePost: (String) -> Unit,
    onToggleFriendView: (Boolean) -> Unit,
    onCopyInvite: (String) -> Unit,
    onLogHerQuick: () -> Unit,
    commandCentreSlot: (@Composable () -> Unit)? = null
) {
    var showShareModal by remember { mutableStateOf(false) }

    val blocks = state.todayBlocks
    val doneCount = blocks.count { it.status == BlockStatus.DONE.name }
    val routinePercent = if (blocks.isEmpty()) 0 else (doneCount * 100) / blocks.size
    val workoutLoggedToday = state.workouts.any { it.date == state.selectedDate }
    val haradaHabits = state.haradaCells.filter { it.pillarIndex > 0 && it.cellIndex > 0 }
    val haradaCheckedToday = haradaHabits.count { cell ->
        val map = LifeOsViewModel.parseChecksMap(cell.checksSummary)
        map[state.selectedDate] == "DONE" || map[state.selectedDate] == "PARTIAL"
    }
    val activeResolutions = state.resolutions.filter { it.status == "ACTIVE" }
    val avgResProgress = if (activeResolutions.isEmpty()) 0 else activeResolutions.map { it.progressPercent }.average().toInt()
    val rankLabel = when {
        state.profile.xpTotal >= 1500 -> "Master Builder"
        state.profile.xpTotal >= 750 -> "Vanguard"
        state.profile.xpTotal >= 250 -> "Focused Explorer"
        else -> "Seedling"
    }

    if (showShareModal) {
        ShareScheduleModal(
            razaberryId = state.profile.razaberryId,
            doingNow = state.publicProfile?.doingNow ?: "Studying CSE Foundations",
            onCopyInvite = { onCopyInvite("Copied invite: $it") },
            onPublishPost = onPublishSharePost,
            onDismiss = { showShareModal = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Universal Command Centre (when mounted by MainActivity)
        commandCentreSlot?.invoke()

        // Global Dashboard Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(MaterialTheme.shapes.medium)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_dashboard_1797876466094),
                        contentDescription = "Razaberry dashboard banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            Text(
                                text = "Hello, ${state.profile.displayName}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.selectedDate} • ${state.profile.collegeCourse}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Live XP, Streak & Rank Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill("Streak: ${state.profile.streakDays}d", MintSuccess)
                    StatusPill("${state.profile.xpTotal} XP", BrightAmber)
                    StatusPill(rankLabel, MaterialTheme.colorScheme.secondary)
                }

                // Template Mode Switcher (AI / Premade / Custom)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemplateMode.entries.forEach { tm ->
                        val active = state.profile.templateMode == tm.name
                        FilterChip(
                            selected = active,
                            onClick = { onSwitchTemplateMode(tm) },
                            label = { Text(tm.label) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }

                // Header Action Buttons (Edit Onboarding, Share Schedule, Friend View Toggle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEditOnboarding,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_onboarding_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Intake", maxLines = 1)
                    }
                    Button(
                        onClick = { showShareModal = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_schedule_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Switch Friend View (${state.friendships.size} connected)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = state.showFriendViewToggle,
                        onCheckedChange = onToggleFriendView
                    )
                }

                if (state.showFriendViewToggle) {
                    val firstFriend = state.friendSharedSchedules.firstOrNull()
                    Surface(
                        color = FriendAccentBlue.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = firstFriend?.let { "Friend Live View: ${it.doingNow} (${it.blocks.size} shared blocks)" }
                                    ?: "No friend schedules shared yet. Connect via RAZABERRY CONNECT.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FriendAccentBlue
                            )
                        }
                    }
                }
            }
        }

        ScoreBandBanner(
            score = state.todayScore,
            pausedDay = state.todayLog?.pausedDay ?: false,
            scoreBand = state.scoreBand,
            onTriggerMinimumDay = onMarkMinimumDay
        )

        // Top 4-Card KPI Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiTile(
                label = "Today's Routine",
                value = "$routinePercent%",
                helper = "$doneCount/${blocks.size} blocks • Score ${state.todayScore?.let { "%.0f".format(it) } ?: "Paused"}",
                accent = BrightAmber,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("routine") }
            )
            KpiTile(
                label = "Workout Status",
                value = if (workoutLoggedToday) "Done" else "5:00 PM",
                helper = if (state.isDeloadWeek) "Wk 4 Deload" else "RPE 7–8",
                accent = SignatureTangerine,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("workout") }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiTile(
                label = "Harada Check-ins",
                value = "$haradaCheckedToday/${haradaHabits.size.coerceAtLeast(1)}",
                helper = "14d Mom: ${"%.0f".format(state.momentum14Day)}",
                accent = MintSuccess,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("habits") }
            )
            KpiTile(
                label = "Annual Goals",
                value = "$avgResProgress%",
                helper = "${activeResolutions.size} active • ${(state.weeklyConsistency * 100).toInt()}% wk",
                accent = FriendAccentBlue,
                modifier = Modifier.weight(1f),
                onClick = { onNavigate("resolutions") }
            )
        }

        // Responsive 2-column asymmetric on tablet/desktop (>= 840.dp) vs 1-column stacked on mobile
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 840.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1.15f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Outlet1Routine(state, collapsible = false, onNavigate, onToggleBlockDone, onRequestSkip)
                        Outlet2Timeline(state, collapsible = false, onNavigate)
                        Outlet3Study(state, collapsible = false, onNavigate)
                        Outlet4Workout(state, workoutLoggedToday, collapsible = false, onNavigate, onLogQuickWorkout)
                    }
                    Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Outlet5Harada(state, haradaHabits, collapsible = false, onNavigate, onCycleHaradaCheck)
                        Outlet6Connect(state, collapsible = false, onNavigate, onCopyInvite)
                        Outlet7Community(state, collapsible = false, onNavigate)
                        Outlet8Resolutions(state, collapsible = false, onNavigate, onAcceptResolutionDraft, onRejectResolutionDraft)
                        Outlet9Templates(state, collapsible = false, onNavigate, onSwitchTemplateMode)
                        Outlet10ReflectionAnalytics(state, collapsible = false, onNavigate, onSaveWinAndLeak)
                        if (state.isFemaleGenderSelected) {
                            Outlet11Her(state, collapsible = false, onNavigate, onLogHerQuick)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Outlet1Routine(state, collapsible = true, onNavigate, onToggleBlockDone, onRequestSkip)
                    Outlet2Timeline(state, collapsible = true, onNavigate)
                    Outlet3Study(state, collapsible = true, onNavigate)
                    Outlet4Workout(state, workoutLoggedToday, collapsible = true, onNavigate, onLogQuickWorkout)
                    Outlet5Harada(state, haradaHabits, collapsible = true, onNavigate, onCycleHaradaCheck)
                    Outlet6Connect(state, collapsible = true, onNavigate, onCopyInvite)
                    Outlet7Community(state, collapsible = true, onNavigate)
                    Outlet8Resolutions(state, collapsible = true, onNavigate, onAcceptResolutionDraft, onRejectResolutionDraft)
                    Outlet9Templates(state, collapsible = true, onNavigate, onSwitchTemplateMode)
                    Outlet10ReflectionAnalytics(state, collapsible = true, onNavigate, onSaveWinAndLeak)
                    if (state.isFemaleGenderSelected) {
                        Outlet11Her(state, collapsible = true, onNavigate, onLogHerQuick)
                    }
                }
            }
        }
    }
}

@Composable
private fun Outlet1Routine(
    state: LifeOsUiState,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onToggleDone: (ScheduleBlock) -> Unit,
    onRequestSkip: (ScheduleBlock) -> Unit
) {
    val nextPending = state.todayBlocks.firstOrNull { it.status == BlockStatus.PENDING.name }
        ?: state.todayBlocks.firstOrNull()
    SectionCard(
        title = "1. Daily Life & Dynamic Scheduler",
        subtitle = "17 A-to-Z blocks • ${OperationalMode.fromRaw(state.todayLog?.mode).label}",
        icon = Icons.Default.Schedule,
        actionLabel = "View all",
        onActionClick = { onNavigate("routine") },
        collapsible = collapsible
    ) {
        if (nextPending == null) {
            Text("No schedule blocks for ${state.selectedDate} yet.", style = MaterialTheme.typography.bodySmall)
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Spotlight: ${nextPending.title}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "${LifeOsFormulas.formatMinutes(nextPending.startMinutes)} – ${LifeOsFormulas.formatMinutes(nextPending.endMinutes)} • ${nextPending.doneMeans}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onToggleDone(nextPending) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (nextPending.status == BlockStatus.DONE.name) "Undo Done" else "Complete (+10 XP)")
                        }
                        OutlinedButton(
                            onClick = { onRequestSkip(nextPending) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Skip / Recover")
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onNavigate("friends") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Compare Side-by-Side with Friend")
            }
        }
    }
}

@Composable
private fun Outlet2Timeline(state: LifeOsUiState, collapsible: Boolean, onNavigate: (String) -> Unit) {
    SectionCard(
        title = "2. Multi-Week & Month Timeline",
        subtitle = "7-day Routine, Study, Workout density & exam markers",
        icon = Icons.Default.CalendarMonth,
        actionLabel = "View all",
        onActionClick = { onNavigate("timeline") },
        collapsible = collapsible
    ) {
        val last7 = state.dayLogs.sortedByDescending { it.date }.take(7).reversed()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (last7.isEmpty()) {
                Text("Complete daily blocks to populate Week/Month timeline density.", style = MaterialTheme.typography.bodySmall)
            } else {
                last7.forEach { d ->
                    val bandColor = when {
                        d.pausedDay -> MaterialTheme.colorScheme.secondary
                        d.computedScore >= 70.0 -> GreenStatus
                        d.computedScore >= 50.0 -> BrightAmber
                        else -> MaterialTheme.colorScheme.error
                    }
                    Surface(
                        color = bandColor.copy(alpha = 0.2f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(d.date.takeLast(5), style = MaterialTheme.typography.labelSmall)
                            Text(
                                if (d.pausedDay) "P" else "${d.computedScore.toInt()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = bandColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Outlet3Study(state: LifeOsUiState, collapsible: Boolean, onNavigate: (String) -> Unit) {
    val nextExam = state.subjects.filter { it.examDate.isNotBlank() }.minByOrNull { it.examDate }
    val dueReviews = state.revisions.count { it.nextReviewDate <= state.selectedDate }
    SectionCard(
        title = "3. Study & Timetable Hub",
        subtitle = "${state.subjects.size} subjects • $dueReviews SM-2 reviews due",
        icon = Icons.Default.School,
        actionLabel = "View all",
        onActionClick = { onNavigate("study") },
        collapsible = collapsible
    ) {
        Text(
            text = nextExam?.let { "Next Exam: ${it.name} on ${it.examDate} (Diff ${it.difficulty}/5)" }
                ?: "Upload PDF/CSV/JSON/TXT/Image timetable in Study Hub to prioritize exam prep.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { onNavigate("study") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Re-upload Timetable / Exam Dates")
        }
    }
}

@Composable
private fun Outlet4Workout(
    state: LifeOsUiState,
    loggedToday: Boolean,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onQuickLog: () -> Unit
) {
    val dayOfWeek = runCatching { java.time.LocalDate.parse(state.selectedDate).dayOfWeek.name.take(3) }.getOrElse { "MON" }
    val plan = HandbookCatalog.generateWeeklySplit(state.activeSplitName, state.isDeloadWeek)
    val todayPlan = plan.firstOrNull { it.dayLabel.equals(dayOfWeek, ignoreCase = true) } ?: plan.first()
    val lastWorkoutDate = state.workouts.maxByOrNull { it.date }?.date
    val recoveryStatus = lastWorkoutDate?.let { "Last logged: $it (24–48h recovery window)" } ?: "Ready (Fresh baseline)"
    SectionCard(
        title = "4. Fitness Centre & Split",
        subtitle = "${state.activeSplitName} • ${todayPlan.focus}",
        icon = Icons.Default.FitnessCenter,
        actionLabel = "View all",
        onActionClick = { onNavigate("workout") },
        collapsible = collapsible
    ) {
        StatusPill("Mode: ${state.workoutGeneratorMode}", SignatureTangerine)
        Spacer(Modifier.height(6.dp))
        Text(
            "Muscles: ${todayPlan.muscleGroups} • ${todayPlan.estimatedMinutes}m • Warm-up 5m + Cool-down",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(recoveryStatus, style = MaterialTheme.typography.bodySmall, color = MintSuccess)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onQuickLog,
                enabled = !loggedToday,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(if (loggedToday) "Logged (+25 XP)" else "Log (+25 XP)")
            }
            OutlinedButton(
                onClick = { onNavigate("workout") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Exercise Library")
            }
        }
    }
}

@Composable
private fun Outlet5Harada(
    state: LifeOsUiState,
    habits: List<com.example.data.model.HaradaCell>,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onCycleCheck: (com.example.data.model.HaradaCell) -> Unit
) {
    SectionCard(
        title = "5. Harada Open Window 64",
        subtitle = "Central goal + 8 pillars • Tap to toggle ✓+10 / △+5 / × / P",
        icon = Icons.Default.GridView,
        actionLabel = "View all",
        onActionClick = { onNavigate("habits") },
        collapsible = collapsible
    ) {
        if (habits.isEmpty()) {
            Text("Tap 'View all' to load or customize your 64-Chart micro-habits.", style = MaterialTheme.typography.bodySmall)
        } else {
            habits.take(3).forEach { cell ->
                val status = LifeOsViewModel.parseChecksMap(cell.checksSummary)[state.selectedDate] ?: "NONE"
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cell.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("2-min fallback: ${cell.fallback2Min}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    OutlinedButton(onClick = { onCycleCheck(cell) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            when (status) {
                                "DONE" -> "✓ Done"
                                "PARTIAL" -> "△ 2m"
                                "MISSED" -> "×"
                                "PAUSED" -> "P"
                                else -> "Check"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Outlet6Connect(
    state: LifeOsUiState,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onCopyInvite: (String) -> Unit
) {
    val pending = state.friendRequests.count { it.status == "PENDING" }
    SectionCard(
        title = "6. RAZABERRY CONNECT",
        subtitle = "${state.friendships.size} friends • $pending pending requests",
        icon = Icons.Default.Group,
        accentColor = FriendAccentBlue,
        actionLabel = "View all",
        onActionClick = { onNavigate("friends") },
        collapsible = collapsible
    ) {
        Text(
            "ID: ${state.profile.razaberryId} • Side-by-side compare & Mutual Free Time overlaps.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = { onCopyInvite("Invite link copied: razaberry.app/invite/${state.profile.razaberryId}") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Copy Invite Code (${state.profile.razaberryId})")
        }
    }
}

@Composable
private fun Outlet7Community(state: LifeOsUiState, collapsible: Boolean, onNavigate: (String) -> Unit) {
    val top3 = state.publicProfiles.sortedByDescending { it.xpTotal }.take(3)
    SectionCard(
        title = "7. Community Feed & Leaderboard",
        subtitle = "Top builders & ${PostVisibility.fromRaw(state.selectedPostVisibility.name).label} status feed",
        icon = Icons.Default.Leaderboard,
        actionLabel = "View all",
        onActionClick = { onNavigate("community") },
        collapsible = collapsible
    ) {
        if (top3.isEmpty()) {
            Text("Sign in & complete onboarding to join the live leaderboard.", style = MaterialTheme.typography.bodySmall)
        } else {
            top3.forEachIndexed { idx, p ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("#${idx + 1} ${p.displayName}", style = MaterialTheme.typography.bodyMedium)
                    Text("${p.xpTotal} XP • ${p.streakDays}d", style = MaterialTheme.typography.labelLarge, color = BrightAmber)
                }
            }
        }
    }
}

@Composable
private fun Outlet8Resolutions(
    state: LifeOsUiState,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onAcceptDraft: (com.example.data.ai.AiResolutionSuggestion, Int) -> Unit,
    onRejectDraft: (com.example.data.ai.AiResolutionSuggestion) -> Unit
) {
    SectionCard(
        title = "8. My Year Resolutions (2027+)",
        subtitle = "${state.resolutions.size} goals • ${state.aiResolutionDrafts.size} AI drafts awaiting approval",
        icon = Icons.Default.Flag,
        actionLabel = "View all",
        onActionClick = { onNavigate("resolutions") },
        collapsible = collapsible
    ) {
        state.resolutions.take(2).forEach { r ->
            Text("${r.year} • ${r.title} (${r.progressPercent}%)", style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(
                progress = { r.progressPercent / 100f },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }
        state.aiResolutionDrafts.firstOrNull()?.let { draft ->
            Spacer(Modifier.height(6.dp))
            Text("AI Draft: ${draft.title}", style = MaterialTheme.typography.labelLarge, color = BrightAmber)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onAcceptDraft(draft, 2027) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Accept")
                }
                TextButton(onClick = { onRejectDraft(draft) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Reject")
                }
            }
        }
    }
}

@Composable
private fun Outlet9Templates(
    state: LifeOsUiState,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onSwitchMode: (TemplateMode) -> Unit
) {
    SectionCard(
        title = "9. Template Studio",
        subtitle = "Active mode: ${TemplateMode.fromRaw(state.profile.templateMode).label}",
        icon = Icons.Default.DashboardCustomize,
        actionLabel = "View all",
        onActionClick = { onNavigate("templates") },
        collapsible = collapsible
    ) {
        Text(
            "Quick-switch Timetable, Workout & Harada presets or save your current setup as a custom template.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun Outlet10ReflectionAnalytics(
    state: LifeOsUiState,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onSaveWinLeak: (String, String) -> Unit
) {
    var win by remember(state.todayLog) { mutableStateOf(state.todayLog?.smallWin.orEmpty()) }
    var leak by remember(state.todayLog) { mutableStateOf(state.todayLog?.tinyLeak.orEmpty()) }
    val chartPoints = state.dayLogs.sortedByDescending { it.date }.take(7).reversed()
    val weekXp = chartPoints.sumOf { it.xpEarned }

    SectionCard(
        title = "10. Reflection & Weekly Analytics",
        subtitle = "7-Day Score & XP Trend (+$weekXp XP) + Win/Leak",
        icon = Icons.Default.Analytics,
        actionLabel = "View all",
        onActionClick = { onNavigate("analytics") },
        collapsible = collapsible
    ) {
        if (chartPoints.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .padding(vertical = 6.dp)
            ) {
                val barWidth = size.width / (chartPoints.size * 2f)
                chartPoints.forEachIndexed { idx, log ->
                    val ratio = ((log.computedScore).coerceIn(0.0, 100.0) / 100.0).toFloat()
                    val x = idx * (size.width / chartPoints.size) + barWidth * 0.5f
                    val topY = size.height * (1f - ratio)
                    drawLine(
                        color = if (log.pausedDay) Color.Gray else BrightAmber,
                        start = Offset(x, size.height),
                        end = Offset(x, topY),
                        strokeWidth = barWidth
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                chartPoints.forEach { d ->
                    Text("+${d.xpEarned}", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        OutlinedTextField(
            value = win,
            onValueChange = { win = it },
            label = { Text("Nightly 1 Small Win") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = leak,
            onValueChange = { leak = it },
            label = { Text("Nightly 1 Tiny Leak") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = { onSaveWinLeak(win, leak) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Save Nightly Win & Leak")
        }
    }
}

@Composable
private fun Outlet11Her(
    state: LifeOsUiState,
    collapsible: Boolean,
    onNavigate: (String) -> Unit,
    onQuickLog: () -> Unit
) {
    val latest = state.herRecords.firstOrNull { it.recordType == "WELLNESS_LOG" || it.recordType == "PERIOD_LOG" }
    SectionCard(
        title = "11. RAZABERRY HER (Private)",
        subtitle = "For personal tracking & planning only—not medical advice.",
        icon = Icons.Default.Favorite,
        accentColor = CycleAccentRose,
        actionLabel = "Open HER",
        onActionClick = { onNavigate("her") },
        collapsible = collapsible
    ) {
        Text(
            text = latest?.let { "Latest: ${it.date} • Comfort: ${it.workoutComfortMode} • Cramps ${it.cramps}/5, Energy ${it.energy}/5" }
                ?: "Private cycle & comfort planning active (100% isolated from Connect & Community).",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onQuickLog,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Quick Log Comfort Today")
        }
    }
}
