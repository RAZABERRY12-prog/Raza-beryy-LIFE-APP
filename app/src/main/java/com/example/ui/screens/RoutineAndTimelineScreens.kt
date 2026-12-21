package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LifeOsFormulas
import com.example.data.model.BlockStatus
import com.example.data.model.BlockTier
import com.example.data.model.OperationalMode
import com.example.data.model.ScheduleBlock
import com.example.ui.LifeOsUiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.GreenStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine
import kotlinx.coroutines.delay
import java.time.LocalDate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.Offset
import com.example.core.SpecialWeekMode
import com.example.ui.theme.FriendAccentBlue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineScreen(
    state: LifeOsUiState,
    onSwitchMode: (OperationalMode, Boolean) -> Unit,
    onSwitchSpecialWeek: (SpecialWeekMode) -> Unit = {},
    onToggleBlockDone: (ScheduleBlock) -> Unit,
    onRequestSkip: (ScheduleBlock) -> Unit,
    onToggleHideBlock: (ScheduleBlock) -> Unit = {},
    onSaveBreakfastMusts: (String) -> Unit = {},
    onMarkMinimumDay: () -> Unit,
    onTogglePlannedPause: (String) -> Unit,
    onAddCustomBlock: (String, String, BlockTier, Int, Int, String) -> Unit,
    onRegenerate: () -> Unit,
    onUpdateBreakDefaults: (Int, Int) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showPauseDialog by remember { mutableStateOf(false) }
    var timerRunning by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var studyBreakMin by remember(state.profile.studyBreakMinutes) { mutableIntStateOf(state.profile.studyBreakMinutes) }
    var recoveryBreakMin by remember(state.profile.recoveryBreakMinutes) { mutableIntStateOf(state.profile.recoveryBreakMinutes) }
    var mustTop3 by remember(state.todayLog?.mustTop3) { mutableStateOf(state.todayLog?.mustTop3.orEmpty()) }
    var selectedGapDays by remember { mutableIntStateOf(1) }

    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            delay(1000)
            elapsedSec++
        }
    }

    val blocks = state.todayBlocks
    val spotlight = blocks.firstOrNull { it.status == BlockStatus.PENDING.name } ?: blocks.firstOrNull()
    val query = state.globalSearchQuery.trim()
    val filteredBlocks = if (query.isBlank()) blocks else blocks.filter {
        it.title.contains(query, true) || it.category.contains(query, true) || it.doneMeans.contains(query, true)
    }

    if (showAddDialog) {
        AddScheduleBlockDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { t, c, tier, s, e, dm ->
                onAddCustomBlock(t, c, tier, s, e, dm)
                showAddDialog = false
            }
        )
    }

    if (showPauseDialog) {
        var reason by remember { mutableStateOf("Illness / Exam / Family") }
        AlertDialog(
            onDismissRequest = { showPauseDialog = false },
            title = { Text("Planned Pause (Zero Penalty)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paused days are excluded from ALL Day Score, Weekly Consistency, and 14-day Momentum formulas.")
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTogglePlannedPause(reason)
                        showPauseDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showPauseDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScoreBandBanner(
                score = state.todayScore,
                pausedDay = state.todayLog?.pausedDay ?: false,
                scoreBand = state.scoreBand,
                onTriggerMinimumDay = onMarkMinimumDay
            )
        }

        item {
            SectionCard("Operational Mode & Special Weeks", "Chosen at breakfast — adapts load cleanly") {
                val activeMode = OperationalMode.fromRaw(state.todayLog?.mode)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OperationalMode.entries.forEach { m ->
                        FilterChip(
                            selected = activeMode == m,
                            onClick = { onSwitchMode(m, state.examWeekMode) },
                            label = { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Special Week Overrides", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpecialWeekMode.entries.forEach { sw ->
                        FilterChip(
                            selected = state.specialWeekMode == sw,
                            onClick = { onSwitchSpecialWeek(sw) },
                            label = { Text(sw.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = mustTop3,
                    onValueChange = { mustTop3 = it },
                    label = { Text("Breakfast Check-in: Today's 3 MUSTs") },
                    placeholder = { Text("1. Recall Physics Ch3 | 2. 1 UMPIRE DSA | 3. 5PM Strength") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { onSaveBreakfastMusts(mustTop3) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Save Today's 3 MUSTs")
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showPauseDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PauseCircle, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.todayLog?.pausedDay == true) "Resume Day" else "Pause Day")
                    }
                    OutlinedButton(
                        onClick = onMarkMinimumDay,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(if (state.todayLog?.minDayCompleted == true) "Min Day ✓" else "Complete Min Day")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRegenerate,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Rebuild 17 Blocks")
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add block")
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        item {
            val gapPlan = LifeOsFormulas.computeGapRecoveryPlan(selectedGapDays)
            SectionCard("Multi-Day Gap Recovery Guide", "Non-punitive restart protocol") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "1d", 3 to "2-3d", 5 to "4-7d", 9 to ">7d").forEach { (days, lbl) ->
                        FilterChip(
                            selected = selectedGapDays == days,
                            onClick = { selectedGapDays = days },
                            label = { Text(lbl) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(gapPlan.title, style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                Text(gapPlan.prescription, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (spotlight != null) {
            item {
                SectionCard(
                    title = "Active Block Spotlight",
                    subtitle = "${LifeOsFormulas.formatMinutes(spotlight.startMinutes)} – ${LifeOsFormulas.formatMinutes(spotlight.endMinutes)}",
                    accentColor = SignatureTangerine
                ) {
                    Text(spotlight.title, style = MaterialTheme.typography.titleMedium)
                    Text("Done means: ${spotlight.doneMeans}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    val mins = elapsedSec / 60
                    val secs = elapsedSec % 60
                    Text("Focus Timer: %02d:%02d".format(mins, secs), style = MaterialTheme.typography.titleLarge, color = BrightAmber)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { timerRunning = !timerRunning }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (timerRunning) "Pause" else "Start Timer")
                        }
                        Button(onClick = { onToggleBlockDone(spotlight) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("Complete (+10 XP)")
                        }
                    }
                }
            }
        }

        item {
            SectionCard("Editable Break Defaults", "Study breaks (5–10m) & post-task recovery (15–30m)") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Study Break: ${studyBreakMin}m", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        studyBreakMin = (studyBreakMin - 1).coerceAtLeast(5)
                        onUpdateBreakDefaults(studyBreakMin, recoveryBreakMin)
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("-") }
                    OutlinedButton(onClick = {
                        studyBreakMin = (studyBreakMin + 1).coerceAtMost(15)
                        onUpdateBreakDefaults(studyBreakMin, recoveryBreakMin)
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+") }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recovery Break: ${recoveryBreakMin}m", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        recoveryBreakMin = (recoveryBreakMin - 5).coerceAtLeast(10)
                        onUpdateBreakDefaults(studyBreakMin, recoveryBreakMin)
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("-5") }
                    OutlinedButton(onClick = {
                        recoveryBreakMin = (recoveryBreakMin + 5).coerceAtMost(35)
                        onUpdateBreakDefaults(studyBreakMin, recoveryBreakMin)
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+5") }
                }
            }
        }

        items(filteredBlocks, key = { it.id }) { block ->
            val isDone = block.status == BlockStatus.DONE.name
            val tierColor = when (block.tier) {
                BlockTier.MUST.name -> SignatureTangerine
                BlockTier.SHOULD.name -> BrightAmber
                else -> MintSuccess
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (isDone) GreenStatus.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill("${block.tier} • ${block.category}", tierColor)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${LifeOsFormulas.formatMinutes(block.startMinutes)} – ${LifeOsFormulas.formatMinutes(block.endMinutes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { onToggleHideBlock(block) }) {
                                Icon(
                                    imageVector = if (block.hiddenFromFriends) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (block.hiddenFromFriends) "Hidden from Connect friends" else "Visible to Connect friends",
                                    tint = if (block.hiddenFromFriends) BrightAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(block.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Done means: ${block.doneMeans}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (block.hiddenFromFriends) {
                        Text("Hidden from Connect friend comparisons", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                    }
                    if (block.recoveryNote.isNotBlank()) {
                        Text(block.recoveryNote, style = MaterialTheme.typography.bodySmall, color = BrightAmber)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onToggleBlockDone(block) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("block_done_${block.id}")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isDone) "Completed (-XP)" else "Mark Done")
                        }
                        OutlinedButton(
                            onClick = { onRequestSkip(block) },
                            modifier = Modifier.weight(0.9f).heightIn(min = 48.dp).testTag("block_skip_${block.id}")
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Skip / Shift")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    state: LifeOsUiState,
    onSelectDate: (String) -> Unit
) {
    var horizon by remember { mutableStateOf("Week") }
    val today = runCatching { LocalDate.parse(state.selectedDate) }.getOrElse { LocalDate.now() }
    val daysCount = when (horizon) {
        "Quarter" -> 30
        "Month" -> 21
        else -> 7
    }
    val dateWindow = remember(today, daysCount) {
        (0 until daysCount).map { today.minusDays((daysCount - 1 - it).toLong()).toString() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard("Multi-Week, Month & Quarter Timeline", "Routine, Study, Workout density & exam markers") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Week", "Month", "Quarter").forEach { h ->
                    FilterChip(
                        selected = horizon == h,
                        onClick = { horizon = h },
                        label = { Text(h) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("$horizon Density Strip ($daysCount days)", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                val barW = (size.width / daysCount.coerceAtLeast(1)) * 0.72f
                dateWindow.forEachIndexed { idx, dStr ->
                    val log = state.dayLogs.firstOrNull { it.date == dStr }
                    val hasExam = state.subjects.any { it.examDate == dStr }
                    val hasWorkout = state.workouts.any { it.date == dStr }
                    val ratio = ((log?.computedScore ?: 0.0).coerceIn(10.0, 100.0) / 100.0).toFloat()
                    val x = idx * (size.width / daysCount) + barW * 0.5f
                    val color = when {
                        hasExam -> SignatureTangerine
                        log?.pausedDay == true -> FriendAccentBlue
                        (log?.computedScore ?: 0.0) >= 70.0 -> GreenStatus
                        (log?.computedScore ?: 0.0) >= 50.0 -> BrightAmber
                        hasWorkout -> MintSuccess
                        else -> BrightAmber.copy(alpha = 0.25f)
                    }
                    drawLine(
                        color = color,
                        start = Offset(x, size.height),
                        end = Offset(x, size.height * (1f - ratio)),
                        strokeWidth = barW.coerceAtLeast(4f)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusPill("Green ≥70", GreenStatus)
                StatusPill("Amber 50-69", BrightAmber)
                StatusPill("Exam", SignatureTangerine)
            }
        }

        dateWindow.forEach { dStr ->
            val log = state.dayLogs.firstOrNull { it.date == dStr }
            val examsOnDay = state.subjects.filter { it.examDate == dStr }
            val workoutsOnDay = state.workouts.filter { it.date == dStr }
            val blocksCount = state.scheduleBlocks.count { it.date == dStr }

            Card(
                onClick = { onSelectDate(dStr) },
                colors = CardDefaults.cardColors(
                    containerColor = if (dStr == state.selectedDate) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dStr, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$blocksCount schedule blocks • ${workoutsOnDay.size} workouts" +
                                if (examsOnDay.isNotEmpty()) " • EXAM: ${examsOnDay.joinToString { it.name }}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (examsOnDay.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = when {
                            log?.pausedDay == true -> "PAUSED"
                            log != null -> "Score ${log.computedScore.toInt()}"
                            else -> "Open"
                        },
                        color = when {
                            log?.pausedDay == true -> MaterialTheme.colorScheme.secondary
                            (log?.computedScore ?: 0.0) >= 70 -> GreenStatus
                            (log?.computedScore ?: 0.0) >= 50 -> BrightAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddScheduleBlockDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, BlockTier, Int, Int, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Study") }
    var tier by remember { mutableStateOf(BlockTier.SHOULD) }
    var startHr by remember { mutableStateOf("19") }
    var startMin by remember { mutableStateOf("30") }
    var durMin by remember { mutableStateOf("45") }
    var doneMeans by remember { mutableStateOf("Finish planned deliverable") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Schedule Block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Block Title") })
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (Study/Tech/Workout/Break)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockTier.entries.forEach { t ->
                        FilterChip(
                            selected = tier == t,
                            onClick = { tier = t },
                            label = { Text(t.name) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startHr, onValueChange = { startHr = it.filter(Char::isDigit) }, label = { Text("Hr (0-23)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = startMin, onValueChange = { startMin = it.filter(Char::isDigit) }, label = { Text("Min") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = durMin, onValueChange = { durMin = it.filter(Char::isDigit) }, label = { Text("Dur(m)") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = doneMeans, onValueChange = { doneMeans = it }, label = { Text("Done means...") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = ((startHr.toIntOrNull() ?: 19).coerceIn(0, 23) * 60) + (startMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val d = (durMin.toIntOrNull() ?: 30).coerceIn(10, 240)
                    onAdd(title.ifBlank { "Focused Block" }, category, tier, s, s + d, doneMeans)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        }
    )
}
