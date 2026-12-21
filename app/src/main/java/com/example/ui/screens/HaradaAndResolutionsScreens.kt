package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.HandbookCatalog
import com.example.data.ai.AiResolutionSuggestion
import com.example.data.model.AnnualResolution
import com.example.data.model.HaradaCell
import com.example.ui.LifeOsUiState
import com.example.ui.LifeOsViewModel
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.GreenStatus
import com.example.ui.theme.MintSuccess
import java.time.LocalDate

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HaradaHabitsScreen(
    state: LifeOsUiState,
    onSeedStarterChart: () -> Unit,
    onSaveCell: (HaradaCell) -> Unit,
    onCycleMatrixCheck: (HaradaCell, String) -> Unit
) {
    var selectedPillar by remember { mutableIntStateOf(1) }
    var editingCell by remember { mutableStateOf<HaradaCell?>(null) }
    var showFull30DayMatrix by remember { mutableStateOf(true) }

    val centerGoal = state.haradaCells.firstOrNull { it.pillarIndex == 0 && it.cellIndex == 0 }
    val activeHabits = state.haradaCells
        .filter { it.pillarIndex == selectedPillar && it.cellIndex > 0 }
        .sortedBy { it.cellIndex }

    val matrixDates = remember(state.selectedDate, showFull30DayMatrix) {
        val base = runCatching { LocalDate.parse(state.selectedDate) }.getOrElse { LocalDate.now() }
        val count = if (showFull30DayMatrix) 30 else 7
        (0 until count).map { base.minusDays(it.toLong()).toString() }.reversed()
    }

    if (editingCell != null) {
        val target = editingCell!!
        var title by remember(target) { mutableStateOf(target.title) }
        var fallback by remember(target) { mutableStateOf(target.fallback2Min) }
        AlertDialog(
            onDismissRequest = { editingCell = null },
            title = { Text("Edit Harada Cell (P${target.pillarIndex})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Habit / Goal Title") })
                    OutlinedTextField(value = fallback, onValueChange = { fallback = it }, label = { Text("2-Min Fallback Version") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCell(target.copy(title = title, fallback2Min = fallback))
                        editingCell = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingCell = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard(
            title = "Harada Open Window 64 & 30-Day Matrix",
            subtitle = "1 Central Goal + 8 Pillars × 8 Micro-Habits • ✓ (+10 XP), △ (+5 XP), × (Miss), P (Pause)",
            icon = Icons.Default.GridView
        ) {
            if (state.haradaCells.isEmpty()) {
                Button(onClick = onSeedStarterChart, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Load Starter CIT CSE 64-Chart")
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CENTER GOAL", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                            Text(centerGoal?.title ?: "Verified Builder", style = MaterialTheme.typography.titleMedium)
                        }
                        if (centerGoal != null) {
                            OutlinedButton(onClick = { editingCell = centerGoal }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit goal")
                            }
                        }
                    }
                }
            }
        }

        if (state.haradaCells.isNotEmpty()) {
            // Interactive 3x3 Open Window Pillar Map (Center Goal surrounded by P1..P8)
            SectionCard("Open Window 3×3 Pillar Map (9×9 Core)", "Tap any surrounding pillar to inspect & edit its 8 micro-habits") {
                val rows = listOf(listOf(1, 2, 3), listOf(4, 0, 5), listOf(6, 7, 8))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { rowIndices ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowIndices.forEach { p ->
                                if (p == 0) {
                                    Surface(
                                        color = BrightAmber.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, BrightAmber),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(6.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("GOAL", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                                            Text(centerGoal?.title ?: "Core", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                } else {
                                    val header = state.haradaCells.firstOrNull { it.pillarIndex == p && it.cellIndex == 0 }
                                    FilterChip(
                                        selected = selectedPillar == p,
                                        onClick = { selectedPillar = p },
                                        label = {
                                            Text(
                                                "P$p ${header?.title?.removePrefix("P$p ") ?: ""}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = showFull30DayMatrix,
                        onClick = { showFull30DayMatrix = true },
                        label = { Text("30-Day Check Matrix") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = !showFull30DayMatrix,
                        onClick = { showFull30DayMatrix = false },
                        label = { Text("7-Day Compact") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                }
            }

            activeHabits.forEach { cell ->
                val checks = LifeOsViewModel.parseChecksMap(cell.checksSummary)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cell.title, style = MaterialTheme.typography.titleSmall)
                                Text("2-min fallback: ${cell.fallback2Min} • ${cell.dimension}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { editingCell = cell }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Edit")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            matrixDates.forEach { dStr ->
                                val st = checks[dStr] ?: "NONE"
                                val sym = when (st) {
                                    "DONE" -> "✓"
                                    "PARTIAL" -> "△"
                                    "MISSED" -> "×"
                                    "PAUSED" -> "P"
                                    else -> "·"
                                }
                                FilterChip(
                                    selected = st == "DONE" || st == "PARTIAL",
                                    onClick = { onCycleMatrixCheck(cell, dStr) },
                                    label = { Text("${dStr.takeLast(2)}\n$sym") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        SectionCard("Starter 16 Soft-Skill Micro-Habits", "Daily character, warmth, communication & environment checklist", collapsible = true, initiallyExpanded = false) {
            Text("Environment & Order:", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
            Text("• Pick up 1 stray item crossing rooms • Align shoes/bag at door • Wipe phone/keyboard daily • Clear 1 digital clutter item while loading", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            Text("Micro-Manners / Social Warmth:", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
            Text("• Greet service staff • Close doors quietly • Pass the spotlight when someone is interrupted • Send zero-ask appreciations", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            Text("Communication:", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
            Text("• Cut filler openers • Name the feeling not the accusation • 3-second pause before replying • Verbally confirm takeaways", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(6.dp))
            Text("Character & Poise:", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
            Text("• Pick up 1 piece of litter daily • Doorway posture check • Arrive 5 min early • Nightly 1 'small win' + 1 'tiny leak'", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResolutionsScreen(
    state: LifeOsUiState,
    onSaveResolution: (AnnualResolution, Boolean) -> Unit,
    onRequestAiDrafts: (Int) -> Unit,
    onAcceptDraft: (AiResolutionSuggestion, Int) -> Unit,
    onRejectDraft: (AiResolutionSuggestion) -> Unit,
    onSaveYearReflection: (String, String) -> Unit
) {
    var activeYear by remember { mutableIntStateOf(2027) }
    val isPastReadOnly = activeYear < 2026

    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(HandbookCatalog.fourteenResolutionCategories.first()) }
    var why by remember { mutableStateOf("") }
    var baseline by remember { mutableStateOf("") }
    var targetOutcome by remember { mutableStateOf("") }
    var monthlyMilestones by remember { mutableStateOf("") }
    var weeklyAction by remember { mutableStateOf("") }
    var yearReflection by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard("My Year Annual Resolutions (2027–2030+)", "Year-isolated planning cycles", icon = Icons.Default.Flag) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2026, 2027, 2028, 2029, 2030).forEach { yr ->
                    FilterChip(
                        selected = activeYear == yr,
                        onClick = { activeYear = yr },
                        label = { Text("$yr") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onRequestAiDrafts(activeYear) },
                enabled = !state.isSuggestingResolutions && !isPastReadOnly,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (state.isSuggestingResolutions) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Generating Grounded AI Drafts...")
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate AI Suggestions (Requires Accept/Reject)")
                }
            }
        }

        if (state.aiResolutionDrafts.isNotEmpty()) {
            SectionCard("AI Draft Proposals (Never Auto-Added)", "Accept, Edit, or Reject explicitly", accentColor = BrightAmber) {
                state.aiResolutionDrafts.forEach { d ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${d.title} [${d.category}]", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                            Text("Why: ${d.why}", style = MaterialTheme.typography.bodySmall)
                            Text("Target: ${d.targetOutcome} • Weekly: ${d.weeklyAction}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onAcceptDraft(d, activeYear) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Accept")
                                }
                                OutlinedButton(onClick = {
                                    title = d.title; category = d.category; why = d.why; targetOutcome = d.targetOutcome; weeklyAction = d.weeklyAction
                                    onRejectDraft(d)
                                }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Edit")
                                }
                                TextButton(onClick = { onRejectDraft(d) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                    Text("Reject")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isPastReadOnly) {
            SectionCard("Add SMART Annual Goal ($activeYear)", "All 14 Categories • Max 6 Annual Objectives & Max 3 Quarterly OKRs") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HandbookCatalog.fourteenResolutionCategories.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = why, onValueChange = { why = it }, label = { Text("Why this matters") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = baseline, onValueChange = { baseline = it }, label = { Text("Baseline") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = targetOutcome, onValueChange = { targetOutcome = it }, label = { Text("Target Outcome") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = monthlyMilestones,
                    onValueChange = { monthlyMilestones = it },
                    label = { Text("Monthly Milestones & Quarterly OKRs (Max 3 OKRs)") },
                    placeholder = { Text("Q1 OKR: Foundation | M1: 45m/day | M2: Mock Drills") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = weeklyAction, onValueChange = { weeklyAction = it }, label = { Text("Weekly Action") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSaveResolution(
                                AnnualResolution(
                                    year = activeYear,
                                    category = category,
                                    title = title,
                                    description = targetOutcome,
                                    why = why,
                                    baseline = baseline,
                                    targetOutcome = targetOutcome,
                                    deadline = "$activeYear-12-31",
                                    monthlyMilestones = monthlyMilestones,
                                    weeklyActions = weeklyAction,
                                    progressPercent = 0,
                                    status = "ACTIVE"
                                ),
                                category == "Fitness & Health"
                            )
                            title = ""; why = ""; baseline = ""; targetOutcome = ""; monthlyMilestones = ""; weeklyAction = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Save $activeYear SMART Goal") }
            }
        }

        val yearGoals = state.resolutions.filter { it.year == activeYear }
        SectionCard("$activeYear Resolutions (${yearGoals.size})", if (isPastReadOnly) "Archived Read-Only Cycle" else "Tap +10% to log milestone progress") {
            if (yearGoals.isEmpty()) {
                Text("No goals saved for $activeYear yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                yearGoals.forEach { res ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(res.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                StatusPill("${res.progressPercent}%", if (res.progressPercent >= 70) GreenStatus else BrightAmber)
                            }
                            Text("${res.category} • Why: ${res.why}", style = MaterialTheme.typography.bodySmall)
                            if (res.monthlyMilestones.isNotBlank()) {
                                Text("Milestones / OKRs: ${res.monthlyMilestones}", style = MaterialTheme.typography.bodySmall, color = BrightAmber)
                            }
                            Text("Weekly: ${res.weeklyActions}", style = MaterialTheme.typography.bodySmall, color = MintSuccess)
                            LinearProgressIndicator(progress = { res.progressPercent / 100f }, modifier = Modifier.fillMaxWidth())
                            if (!isPastReadOnly) {
                                OutlinedButton(
                                    onClick = {
                                        val next = (res.progressPercent + 10).coerceAtMost(100)
                                        onSaveResolution(res.copy(progressPercent = next, status = if (next == 100) "COMPLETED" else "ACTIVE"), false)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("+10% Milestone Progress") }
                            }
                        }
                    }
                }
            }
        }

        SectionCard("Year-End Reflection Report ($activeYear)", "What did I accomplish, learn, improve, miss & change?") {
            OutlinedTextField(
                value = yearReflection,
                onValueChange = { yearReflection = it },
                label = { Text("Accomplishments, Lessons, Habits Improved, Changes") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (yearReflection.isNotBlank()) {
                        onSaveYearReflection("Year-End Reflection ($activeYear)", yearReflection)
                        yearReflection = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save Year-End Report") }
        }
    }
}
