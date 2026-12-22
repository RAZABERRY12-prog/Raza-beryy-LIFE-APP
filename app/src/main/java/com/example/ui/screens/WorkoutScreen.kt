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
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.FitnessIntelligenceEngine
import com.example.core.HandbookCatalog
import com.example.core.LifeOsFormulas
import com.example.ui.LifeOsUiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    state: LifeOsUiState,
    onSelectSplit: (String, Boolean) -> Unit,
    onSelectGeneratorMode: (String) -> Unit = {},
    onLogWorkout: (String, String, Int, Int, String, String) -> Unit
) {
    var selectedSection by remember { mutableStateOf("Planner") }
    var selectedGroup by remember { mutableStateOf("All") }
    var logFocus by remember { mutableStateOf("Strength A / Upper") }
    var logDuration by remember { mutableStateOf(state.profile.workoutDurationMinutes.toString()) }
    var logRpe by remember { mutableIntStateOf(7) }
    var logNotes by remember { mutableStateOf("") }

    val weeklyPlan = remember(state.activeSplitName, state.isDeloadWeek) {
        HandbookCatalog.generateWeeklySplit(state.activeSplitName, state.isDeloadWeek)
    }
    val generatorModes = listOf(
        "Smart Week Analyzer",
        "Custom + Recovery Calculator",
        "Premade Split",
        "Aesthetic Muscle Focus"
    )
    val lastWorkout = state.workouts.maxByOrNull { it.date }
    val daysSinceWorkout = remember(lastWorkout, state.selectedDate) {
        lastWorkout?.let { w ->
            runCatching {
                java.time.temporal.ChronoUnit.DAYS.between(
                    java.time.LocalDate.parse(w.date),
                    java.time.LocalDate.parse(state.selectedDate)
                ).toInt()
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    Icons.Default.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(10.dp))
                Text(HandbookCatalog.fitnessSafetyRule, style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Planner", "Exercise Library", "Log & Retest").forEach { sec ->
                FilterChip(
                    selected = selectedSection == sec,
                    onClick = { selectedSection = sec },
                    label = { Text(sec) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }
        }

        when (selectedSection) {
            "Planner" -> {
                SectionCard(
                    title = "Generator Mode & Recovery Calculator",
                    subtitle = "Tailored to ${state.profile.fitnessLevel}, ${state.profile.workoutLocation}, and evening ${LifeOsFormulas.formatMinutes(state.profile.workoutStartMinutes)}",
                    icon = Icons.Default.FitnessCenter
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        generatorModes.forEach { gm ->
                            FilterChip(
                                selected = state.workoutGeneratorMode == gm,
                                onClick = {
                                    onSelectGeneratorMode(gm)
                                    if (gm == "Aesthetic Muscle Focus") {
                                        onSelectSplit("Balanced 4-Day Aesthetic", state.isDeloadWeek)
                                    } else if (gm == "Premade Split" && state.profile.fitnessLevel == "BEGINNER") {
                                        onSelectSplit("Beginner 3-Day (A/B Home)", state.isDeloadWeek)
                                    }
                                },
                                label = { Text(gm) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val recoveryMsg = when {
                        daysSinceWorkout == null -> "Recovery Window: Fresh Baseline — ready for RPE 7–8"
                        daysSinceWorkout <= 0 -> "Recovery Window: Trained today (<24h) — prioritize sleep, hydration & 8m mobility"
                        daysSinceWorkout == 1 -> "Recovery Window: ~24h post-session — alternate muscle groups or active recovery"
                        else -> "Recovery Window: ${daysSinceWorkout * 24}h+ recovered — cleared for full target sets"
                    }
                    Text(recoveryMsg, style = MaterialTheme.typography.bodySmall, color = MintSuccess)
                    if (state.profile.avoidedExercises.isNotBlank() || state.profile.physicalLimitations.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Respecting constraints: Avoid [${state.profile.avoidedExercises.ifBlank { "None" }}] • Notes [${state.profile.physicalLimitations.ifBlank { "None" }}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightAmber
                        )
                    }
                }

                var painReported by remember { mutableStateOf(false) }
                var fatigueLevel by remember { mutableIntStateOf(2) }
                val overload = remember(state.workouts, painReported, fatigueLevel) {
                    FitnessIntelligenceEngine.evaluateProgressiveOverload(state.workouts, painReported, fatigueLevel)
                }
                SectionCard(
                    title = "Progressive Overload Safety Gate",
                    subtitle = "Never increases load automatically when pain or high fatigue is logged",
                    icon = Icons.Default.HealthAndSafety
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Any joint/muscle pain today?", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = painReported, onCheckedChange = { painReported = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Fatigue (1–5):", style = MaterialTheme.typography.labelLarge)
                        (1..5).forEach { lvl ->
                            FilterChip(selected = fatigueLevel == lvl, onClick = { fatigueLevel = lvl }, label = { Text("$lvl") }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(overload.recommendedAction, style = MaterialTheme.typography.titleSmall, color = if (overload.allowIntensityIncrease) MintSuccess else BrightAmber)
                    Text(overload.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                SectionCard(
                    title = "7-Day Split Generator",
                    subtitle = "Default ${LifeOsFormulas.formatMinutes(state.profile.workoutStartMinutes)} (${state.profile.workoutDurationMinutes}m, ${state.profile.workoutLocation})",
                    icon = Icons.Default.FitnessCenter
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HandbookCatalog.splitNames.forEach { sp ->
                            FilterChip(
                                selected = state.activeSplitName == sp,
                                onClick = { onSelectSplit(sp, state.isDeloadWeek) },
                                label = { Text(sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Week 4 Deload Mode (Half Sets)", style = MaterialTheme.typography.titleSmall)
                            Text("RPE 6 recovery week every 4th week", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.isDeloadWeek,
                            onCheckedChange = { onSelectSplit(state.activeSplitName, it) }
                        )
                    }
                }

                weeklyPlan.forEach { day ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (day.restDay) MintSuccess.copy(alpha = 0.4f) else SignatureTangerine.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${day.dayLabel} — ${day.focus}", style = MaterialTheme.typography.titleSmall, color = if (day.restDay) MintSuccess else BrightAmber)
                                StatusPill("${day.estimatedMinutes}m", if (day.restDay) MintSuccess else SignatureTangerine)
                            }
                            Text("Muscles: ${day.muscleGroups}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Warm-up: 5m dynamic mobility • Cool-down: 5m stretch + nasal breathing", style = MaterialTheme.typography.labelSmall)
                            day.exercises.forEach { ex ->
                                Text("• $ex", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                SectionCard("12-Week Cardio & 8-Min Daily Mobility", "WHO 2020 aerobic progression", icon = Icons.Default.SelfImprovement) {
                    HandbookCatalog.cardio12WeekProgression.forEach { c ->
                        Text("• $c", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("8-Min Daily Mobility:", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                    HandbookCatalog.dailyMobility8Min.forEach { m ->
                        Text("• $m", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            "Exercise Library" -> {
                SectionCard("7-Group Exercise Library", "Plain cues, mistakes, beginner mods & safety") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HandbookCatalog.exerciseLibraryGroups.forEach { grp ->
                            FilterChip(
                                selected = selectedGroup == grp,
                                onClick = { selectedGroup = grp },
                                label = { Text(grp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                val filtered = HandbookCatalog.exerciseLibrary.filter {
                    (selectedGroup == "All" || it.muscleGroup == selectedGroup) &&
                        (state.globalSearchQuery.isBlank() || it.name.contains(state.globalSearchQuery, true))
                }
                filtered.forEach { ex ->
                    val isAvoided = state.profile.avoidedExercises.isNotBlank() &&
                        state.profile.avoidedExercises.split(",").any { tok ->
                            tok.trim().isNotBlank() && ex.name.contains(tok.trim(), ignoreCase = true)
                        }
                    val isEnjoyed = state.profile.enjoyedExercises.isNotBlank() &&
                        state.profile.enjoyedExercises.split(",").any { tok ->
                            tok.trim().isNotBlank() && ex.name.contains(tok.trim(), ignoreCase = true)
                        }
                    SectionCard(title = ex.name, subtitle = "${ex.muscleGroup} • ${ex.equipment}") {
                        if (isAvoided) {
                            StatusPill("Restricted / Avoided in Intake", MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(4.dp))
                        } else if (isEnjoyed) {
                            StatusPill("Enjoyed Exercise", MintSuccess)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(ex.plainExplanation, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text("Form Cues: ${ex.formCues}", style = MaterialTheme.typography.bodySmall, color = MintSuccess)
                        Text("Common Mistakes: ${ex.commonMistakes}", style = MaterialTheme.typography.bodySmall, color = BrightAmber)
                        Text("Beginner Modification: ${ex.beginnerModification}", style = MaterialTheme.typography.bodySmall)
                        Text("Safety Note: ${ex.safetyNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            else -> {
                SectionCard("Start / Log Workout Session (+25 XP)", "Double progression: hit top of rep range for 2 consecutive sessions before progressing") {
                    OutlinedTextField(value = logFocus, onValueChange = { logFocus = it }, label = { Text("Today's Focus") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = logDuration, onValueChange = { logDuration = it.filter(Char::isDigit) }, label = { Text("Duration (minutes)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("RPE Autoregulation (Target 7–8 = 2–3 reps in tank): $logRpe/10", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6, 7, 8, 9).forEach { r ->
                            FilterChip(selected = logRpe == r, onClick = { logRpe = r }, label = { Text("RPE $r") }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    OutlinedTextField(
                        value = logNotes,
                        onValueChange = { logNotes = it },
                        label = { Text("Sets / Reps / 4-Wk Baseline Retest notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onLogWorkout(
                                state.activeSplitName,
                                logFocus,
                                logDuration.toIntOrNull() ?: 50,
                                logRpe,
                                "Logged at RPE $logRpe (${if (state.isDeloadWeek) "Deload" else "Normal"})",
                                logNotes
                            )
                            logNotes = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save Workout & Sync Streak (+25 XP)") }
                }

                SectionCard("Recent Workout History & 4-Wk Retests", "${state.workouts.size} logged sessions") {
                    if (state.workouts.isEmpty()) {
                        Text("No workouts logged yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.workouts.sortedByDescending { it.date }.take(10).forEach { w ->
                            Text("• ${w.date}: ${w.focus} (${w.splitName}, ${w.durationMinutes}m, RPE ${w.rpe}) ${w.notes}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
            }
        }
    }
}
