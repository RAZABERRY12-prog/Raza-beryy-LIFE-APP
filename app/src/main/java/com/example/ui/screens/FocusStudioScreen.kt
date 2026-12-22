package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.FocusEngine
import com.example.data.model.FocusCategory
import com.example.data.model.FocusTimerPreset
import com.example.ui.Phase3UiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine

@Composable
fun FocusStudioScreen(
    state: Phase3UiState,
    selectedDate: String,
    availableFreeMinutes: Int,
    onStartSession: (String, FocusCategory, FocusTimerPreset, Int, Int, String, String) -> Unit,
    onTogglePause: () -> Unit,
    onExtend: () -> Unit,
    onUpdateNotes: (String, String) -> Unit,
    onLogDistraction: (String) -> Unit,
    onStopToReview: () -> Unit,
    onSaveReview: (String, Int, String, String, Boolean) -> Unit,
    onDiscardTimer: () -> Unit
) {
    val timer = state.activeTimer
    var historyWindow by remember { mutableStateOf("Week") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (timer.awaitingReview) {
            FocusPostReviewCard(
                title = timer.title,
                focusedSeconds = timer.focusedSeconds,
                elapsedSeconds = timer.elapsedSeconds,
                interruptions = timer.interruptionCount,
                causes = timer.distractionCauses.joinToString(", "),
                onSaveReview = onSaveReview,
                onDiscard = onDiscardTimer
            )
        } else if (timer.running) {
            ActiveFocusWorkspaceCard(
                state = state,
                onTogglePause = onTogglePause,
                onExtend = onExtend,
                onUpdateNotes = onUpdateNotes,
                onLogDistraction = onLogDistraction,
                onStopToReview = onStopToReview
            )
        } else {
            FocusSessionCreatorCard(
                availableFreeMinutes = availableFreeMinutes,
                onStartSession = onStartSession
            )
        }

        // Focus History distinguishing actual focused time vs elapsed time
        SectionCard(
            title = "Focus History & Concentration Metrics",
            subtitle = "Actual focused time vs elapsed timer • No sleep compromise",
            icon = Icons.Default.Timer,
            accentColor = BrightAmber
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Day" to 1, "Week" to 7, "Month" to 30).forEach { (lbl, _) ->
                    FilterChip(
                        selected = historyWindow == lbl,
                        onClick = { historyWindow = lbl },
                        label = { Text(lbl) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            val days = when (historyWindow) {
                "Day" -> 1
                "Month" -> 30
                else -> 7
            }
            val summary = remember(state.focusSessions, selectedDate, days, historyWindow) {
                FocusEngine.aggregateHistory(state.focusSessions, selectedDate, days, historyWindow)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiTile(
                    label = "Actual Focused",
                    value = "${summary.actualFocusedMinutes}m",
                    helper = "of ${summary.elapsedMinutes}m elapsed",
                    accent = MintSuccess,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = "Completion",
                    value = "${summary.completionRatePercent}%",
                    helper = "${summary.completedCount}/${summary.sessionCount} sessions",
                    accent = SignatureTangerine,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Interruptions: ${summary.totalInterruptions} • Top cause: ${summary.topDistractionCause}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.focusSessions.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                state.focusSessions.take(5).forEach { fs ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fs.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "${fs.date} • ${fs.actualFocusedSeconds / 60}m focused / ${fs.elapsedSeconds / 60}m elapsed • ${fs.interruptionCount} intr.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (fs.xpAwarded > 0) "+${fs.xpAwarded} XP" else "Logged",
                                color = if (fs.xpAwarded > 0) MintSuccess else BrightAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusSessionCreatorCard(
    availableFreeMinutes: Int,
    onStartSession: (String, FocusCategory, FocusTimerPreset, Int, Int, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FocusCategory.ACADEMIC) }
    var preset by remember { mutableStateOf(FocusTimerPreset.POMODORO) }
    var customMinutes by remember { mutableStateOf("40") }
    var customBreak by remember { mutableStateOf("10") }
    var checklist by remember { mutableStateOf("") }
    var criteria by remember { mutableStateOf("") }

    val aiSuggestedMins = FocusEngine.suggestSafeDurationMinutes(category, availableFreeMinutes)

    SectionCard(
        title = "Focus Studio — Deep Work Engine",
        subtitle = "No timer-only XP: verified reflection required after completion",
        icon = Icons.Default.Timer,
        accentColor = SignatureTangerine
    ) {
        Text("Category:", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocusCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Session Objective") },
            placeholder = { Text("e.g. Revise OS Virtual Memory Paging") },
            modifier = Modifier.fillMaxWidth().testTag("focus_objective_input")
        )
        Spacer(Modifier.height(8.dp))
        Text("Timer Preset (Safe AI Hint: ${aiSuggestedMins}m):", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocusTimerPreset.entries.forEach { p ->
                FilterChip(
                    selected = preset == p,
                    onClick = { preset = p },
                    label = { Text(p.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        if (preset == FocusTimerPreset.CUSTOM) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { customMinutes = it },
                    label = { Text("Focus (m)") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customBreak,
                    onValueChange = { customBreak = it },
                    label = { Text("Break (m)") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = checklist,
            onValueChange = { checklist = it },
            label = { Text("Session Checklist (optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = criteria,
            onValueChange = { criteria = it },
            label = { Text("Completion Criteria (what counts as done?)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                val mins = if (preset == FocusTimerPreset.CUSTOM) customMinutes.toIntOrNull() ?: 40 else preset.focusMinutes
                val brk = if (preset == FocusTimerPreset.CUSTOM) customBreak.toIntOrNull() ?: 10 else preset.breakMinutes
                onStartSession(title, category, preset, mins, brk, checklist, criteria)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("focus_start_button")
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Start Focus Session")
        }
    }
}

@Composable
private fun ActiveFocusWorkspaceCard(
    state: Phase3UiState,
    onTogglePause: () -> Unit,
    onExtend: () -> Unit,
    onUpdateNotes: (String, String) -> Unit,
    onLogDistraction: (String) -> Unit,
    onStopToReview: () -> Unit
) {
    val t = state.activeTimer
    val targetSec = (t.targetMinutes * 60).coerceAtLeast(1)
    val remaining = (targetSec - t.focusedSeconds).coerceAtLeast(0)
    val progress = (t.focusedSeconds.toFloat() / targetSec.toFloat()).coerceIn(0f, 1f)
    var causeInput by remember { mutableStateOf("") }

    SectionCard(
        title = t.title,
        subtitle = "${t.category.label} • ${if (t.paused) "Paused" else "Deep Focus Active"}",
        icon = Icons.Default.Timer,
        accentColor = if (t.paused) AmberStatus else MintSuccess
    ) {
        Text(
            text = "%02d:%02d".format(remaining / 60, remaining % 60),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
            color = if (t.paused) AmberStatus else SignatureTangerine
        )
        Text(
            "Focused: ${t.focusedSeconds / 60}m ${t.focusedSeconds % 60}s • Elapsed: ${t.elapsedSeconds / 60}m ${t.elapsedSeconds % 60}s • Interruptions: ${t.interruptionCount}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        if (t.completionCriteria.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("Done criteria: ${t.completionCriteria}", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onTogglePause,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(if (t.paused) Icons.Default.PlayArrow else Icons.Default.Pause, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (t.paused) "Resume" else "Pause")
            }
            OutlinedButton(
                onClick = onExtend,
                modifier = Modifier.weight(0.8f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("10m")
            }
            OutlinedButton(
                onClick = onStopToReview,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("focus_stop_review_button")
            ) {
                Icon(Icons.Default.Stop, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Finish")
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = t.notesText,
            onValueChange = { onUpdateNotes(it, t.checklistText) },
            label = { Text("Live Workspace Notes") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = causeInput,
                onValueChange = { causeInput = it },
                label = { Text("Log Interruption (non-punitive)") },
                placeholder = { Text("Phone, noise, fatigue...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    onLogDistraction(causeInput)
                    causeInput = ""
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Log")
            }
        }
    }
}

@Composable
private fun FocusPostReviewCard(
    title: String,
    focusedSeconds: Int,
    elapsedSeconds: Int,
    interruptions: Int,
    causes: String,
    onSaveReview: (String, Int, String, String, Boolean) -> Unit,
    onDiscard: () -> Unit
) {
    var accomplished by remember { mutableStateOf("") }
    var rating by remember { mutableIntStateOf(4) }
    var interrupted by remember { mutableStateOf(causes) }
    var improve by remember { mutableStateOf("") }
    var evidenceVerified by remember { mutableStateOf(false) }

    SectionCard(
        title = "Post-Session Review: $title",
        subtitle = "Actual focused: ${focusedSeconds / 60}m • Elapsed: ${elapsedSeconds / 60}m • $interruptions interruption(s)",
        icon = Icons.Default.CheckCircle,
        accentColor = MintSuccess
    ) {
        OutlinedTextField(
            value = accomplished,
            onValueChange = { accomplished = it },
            label = { Text("1. What did you accomplish?") },
            modifier = Modifier.fillMaxWidth().testTag("focus_review_accomplished")
        )
        Spacer(Modifier.height(8.dp))
        Text("2. How focused were you? ($rating/5)", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { score ->
                FilterChip(
                    selected = rating == score,
                    onClick = { rating = score },
                    label = { Text("$score") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = interrupted,
            onValueChange = { interrupted = it },
            label = { Text("3. What interrupted you?") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = improve,
            onValueChange = { improve = it },
            label = { Text("4. What should you improve next time?") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = evidenceVerified, onCheckedChange = { evidenceVerified = it })
                Text(
                    "I have tangible completion evidence (notes, commit, solved problems). Required for XP.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(0.8f).heightIn(min = 48.dp)) {
                Text("Discard")
            }
            Button(
                onClick = { onSaveReview(accomplished, rating, interrupted, improve, evidenceVerified) },
                modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("focus_save_review_button")
            ) {
                Text("Save Review")
            }
        }
    }
}
