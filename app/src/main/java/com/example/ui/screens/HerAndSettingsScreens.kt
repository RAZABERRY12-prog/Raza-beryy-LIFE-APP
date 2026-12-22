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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HandbookCatalog
import com.example.data.model.HerRecord
import com.example.data.model.TemplateMode
import com.example.ui.LifeOsUiState
import com.example.ui.theme.CycleAccentRose
import com.example.ui.theme.CycleAccentRoseDeep
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HerCycleScreen(
    state: LifeOsUiState,
    onSaveHerProfile: (HerRecord) -> Unit,
    onLogHerEntry: (HerRecord) -> Unit,
    onDeleteHerEntry: (String) -> Unit = {},
    onRequestAiComfort: (Int, String, Int, Int) -> Unit,
    onApplyConfirmedAdjustment: (String, String) -> Unit,
    onNavigateToRoutine: () -> Unit = {},
    onWipeAllHerData: () -> Unit
) {
    // Hard safety guard: never mount or render content if gender != FEMALE
    if (!state.isFemaleGenderSelected) return

    val profileRec = state.herRecords.firstOrNull { it.recordType == "PROFILE" }
    val periodLogs = remember(state.herRecords) {
        state.herRecords.filter { it.recordType == "PERIOD_LOG" }.sortedByDescending { it.date }
    }
    val latestPeriod = periodLogs.firstOrNull()

    var onboardingSkipped by remember { mutableStateOf(false) }
    var herEnabled by remember(profileRec) { mutableStateOf(profileRec?.herEnabled ?: true) }
    var currentlyMenstruating by remember(profileRec) { mutableStateOf(profileRec?.currentlyMenstruating ?: true) }
    var lastStartDate by remember(profileRec, latestPeriod) { mutableStateOf(latestPeriod?.date ?: profileRec?.date ?: state.selectedDate) }
    var cycleLengthText by remember(profileRec) { mutableStateOf((profileRec?.cycleLength ?: 28).toString()) }
    var periodDurText by remember(profileRec) { mutableStateOf((profileRec?.periodDuration ?: 5).toString()) }
    var regularCycle by remember(profileRec) { mutableStateOf(profileRec?.regularCycle ?: true) }
    var discreetReminders by remember(profileRec) { mutableStateOf(profileRec?.discreetReminders ?: true) }
    var selectedSymptoms by remember(profileRec) {
        mutableStateOf(
            profileRec?.symptoms.orEmpty().split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        )
    }
    var onbAgeText by remember(state.profile.age) { mutableStateOf(state.profile.age.toString()) }

    var flowLevel by remember { mutableStateOf("Medium") }
    var cramps by remember { mutableIntStateOf(2) }
    var energy by remember { mutableIntStateOf(3) }
    var mood by remember { mutableStateOf("Calm") }
    var stress by remember { mutableIntStateOf(2) }
    var sleepQuality by remember { mutableIntStateOf(4) }
    var notes by remember { mutableStateOf("") }

    var scheduleOption by remember { mutableStateOf("Keep normal schedule") }
    var workoutOption by remember { mutableStateOf("Normal workout") }
    var confirmWipe by remember { mutableStateOf(false) }

    val cycleLen = (cycleLengthText.toIntOrNull() ?: 28).coerceIn(18, 45)
    val periodDur = (periodDurText.toIntOrNull() ?: 5).coerceIn(2, 10)
    val startLocal = runCatching { LocalDate.parse(lastStartDate) }.getOrElse { LocalDate.now() }
    val todayLocal = runCatching { LocalDate.parse(state.selectedDate) }.getOrElse { LocalDate.now() }
    val dayInCycle = (ChronoUnit.DAYS.between(startLocal, todayLocal).toInt() + 1).coerceAtLeast(1)
    val phaseName = when {
        dayInCycle <= periodDur -> "Menstrual Phase"
        dayInCycle <= 13 -> "Follicular Phase"
        dayInCycle <= 16 -> "Ovulatory Window"
        else -> "Luteal Phase"
    }
    val nextPredicted = startLocal.plusDays(cycleLen.toLong())
    val daysUntilNext = ChronoUnit.DAYS.between(todayLocal, nextPredicted)

    // Compute recorded vs estimated date sets for monthly calendar view
    val recordedDates = remember(periodLogs) {
        buildSet {
            periodLogs.forEach { rec ->
                val d0 = runCatching { LocalDate.parse(rec.date) }.getOrNull() ?: return@forEach
                val dur = rec.periodDuration.coerceIn(2, 10)
                for (i in 0 until dur) add(d0.plusDays(i.toLong()))
            }
        }
    }
    val estimatedDates = remember(nextPredicted, periodDur, currentlyMenstruating, recordedDates) {
        if (!currentlyMenstruating) emptySet() else buildSet {
            for (i in 0 until periodDur) {
                val est = nextPredicted.plusDays(i.toLong())
                if (est !in recordedDates) add(est)
            }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Delete All RAZABERRY HER Data?") },
            text = { Text("This permanently deletes all recorded periods, symptoms, and cycle preferences.") },
            confirmButton = {
                Button(
                    onClick = { onWipeAllHerData(); confirmWipe = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Delete All HER Data") }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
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
        Surface(
            color = CycleAccentRose.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, CycleAccentRose.copy(alpha = 0.55f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = CycleAccentRose)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("RAZABERRY HER — 100% Isolated", style = MaterialTheme.typography.titleSmall, color = CycleAccentRose)
                    Text("${HandbookCatalog.herNonMedicalDisclaimer} Never shared with Connect or Community.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Skippable Menstrual Onboarding Wizard
        if (profileRec == null && !onboardingSkipped) {
            SectionCard("Menstrual Onboarding (Optional & Skippable)", "Never assume every female user menstruates — skip any question anytime", icon = Icons.Default.Favorite, accentColor = CycleAccentRose) {
                OutlinedTextField(value = onbAgeText, onValueChange = { onbAgeText = it.filter(Char::isDigit) }, label = { Text("Age (optional)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("Currently experiencing periods?", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = currentlyMenstruating, onClick = { currentlyMenstruating = true }, label = { Text("Yes") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = !currentlyMenstruating, onClick = { currentlyMenstruating = false }, label = { Text("No") }, modifier = Modifier.heightIn(min = 48.dp))
                    OutlinedButton(onClick = { onboardingSkipped = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip") }
                }
                if (currentlyMenstruating) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = lastStartDate, onValueChange = { lastStartDate = it }, label = { Text("Most Recent Start") }, modifier = Modifier.weight(1.2f))
                        OutlinedTextField(value = cycleLengthText, onValueChange = { cycleLengthText = it.filter(Char::isDigit) }, label = { Text("Cycle (28d)") }, modifier = Modifier.weight(0.8f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Common Symptoms:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cramps", "Fatigue", "Bloating", "Mood swings", "Headaches", "Low focus").forEach { sym ->
                            val sel = sym in selectedSymptoms
                            FilterChip(
                                selected = sel,
                                onClick = { selectedSymptoms = if (sel) selectedSymptoms - sym else selectedSymptoms + sym },
                                label = { Text(sym) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveHerProfile(
                                HerRecord(
                                    id = "her_profile",
                                    recordType = "PROFILE",
                                    date = lastStartDate,
                                    cycleLength = cycleLen,
                                    periodDuration = periodDur,
                                    regularCycle = regularCycle,
                                    currentlyMenstruating = currentlyMenstruating,
                                    herEnabled = herEnabled,
                                    symptoms = selectedSymptoms.joinToString(", "),
                                    discreetReminders = discreetReminders
                                )
                            )
                            onboardingSkipped = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CycleAccentRoseDeep),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Save Onboarding") }
                    OutlinedButton(
                        onClick = { onboardingSkipped = true },
                        modifier = Modifier.weight(0.7f).heightIn(min = 48.dp)
                    ) { Text("Skip Wizard") }
                }
            }
        }

        SectionCard("Independent Cycle Tracking Toggle", "Never assumes every female user menstruates", icon = Icons.Default.Favorite, accentColor = CycleAccentRose) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enable Cycle & Comfort Planner", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = herEnabled, onCheckedChange = {
                    herEnabled = it
                    onSaveHerProfile(
                        HerRecord(
                            id = "her_profile",
                            recordType = "PROFILE",
                            date = lastStartDate,
                            cycleLength = cycleLen,
                            periodDuration = periodDur,
                            regularCycle = regularCycle,
                            currentlyMenstruating = currentlyMenstruating,
                            herEnabled = it,
                            symptoms = selectedSymptoms.joinToString(", "),
                            discreetReminders = discreetReminders
                        )
                    )
                })
            }
        }

        if (herEnabled) {
            SectionCard("Period Tracker Calendar & Estimates", "Clearly separates Recorded Dates from AI Estimates", accentColor = CycleAccentRose) {
                if (currentlyMenstruating) {
                    Text("RECORDED Last Period Start: $lastStartDate (Cycle Day $dayInCycle • $phaseName)", style = MaterialTheme.typography.titleSmall, color = CycleAccentRose)
                    Text(
                        "ESTIMATE (non-medical): Next window ~$nextPredicted (${if (daysUntilNext >= 0) "in ${daysUntilNext}d" else "${-daysUntilNext}d past"})" +
                            if (!regularCycle) " • Irregular cycle note: wide date uncertainty." else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 7-column visual monthly period calendar grid
                val monthStart = todayLocal.withDayOfMonth(1)
                val daysInMonth = monthStart.lengthOfMonth()
                val leadingEmpty = (monthStart.dayOfWeek.value - 1).coerceIn(0, 6)
                val cells = List(leadingEmpty) { null } + (1..daysInMonth).map { monthStart.withDayOfMonth(it) }
                Spacer(Modifier.height(8.dp))
                Text("${todayLocal.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${todayLocal.year}", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                        Text(d, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                    }
                }
                cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 0 until 7) {
                            val cellDate = week.getOrNull(i)
                            if (cellDate == null) {
                                Spacer(modifier = Modifier.weight(1f).height(30.dp))
                            } else {
                                val isRecorded = cellDate in recordedDates
                                val isEstimated = cellDate in estimatedDates
                                val isToday = cellDate == todayLocal
                                Surface(
                                    color = when {
                                        isRecorded -> CycleAccentRose.copy(alpha = 0.35f)
                                        isEstimated -> CycleAccentRose.copy(alpha = 0.1f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    },
                                    border = when {
                                        isToday -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        isEstimated -> BorderStroke(1.dp, CycleAccentRose)
                                        else -> null
                                    },
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier.weight(1f).height(30.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${cellDate.dayOfMonth}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isRecorded || isToday) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isRecorded || isEstimated) CycleAccentRose else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Text("■ Recorded Period", style = MaterialTheme.typography.labelSmall, color = CycleAccentRose)
                    Text("□ Estimated Next", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = lastStartDate, onValueChange = { lastStartDate = it }, label = { Text("Period Start YYYY-MM-DD") }, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = cycleLengthText, onValueChange = { cycleLengthText = it.filter(Char::isDigit) }, label = { Text("Cycle (d)") }, modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = periodDurText, onValueChange = { periodDurText = it.filter(Char::isDigit) }, label = { Text("Dur (d)") }, modifier = Modifier.weight(0.7f))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = regularCycle, onClick = { regularCycle = true }, label = { Text("Regular") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = !regularCycle, onClick = { regularCycle = false }, label = { Text("Irregular") }, modifier = Modifier.heightIn(min = 48.dp))
                    FilterChip(selected = discreetReminders, onClick = { discreetReminders = !discreetReminders }, label = { Text("Discreet Reminders") }, modifier = Modifier.heightIn(min = 48.dp))
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onLogHerEntry(
                            HerRecord(
                                id = "period_$lastStartDate",
                                recordType = "PERIOD_LOG",
                                date = lastStartDate,
                                cycleLength = cycleLen,
                                periodDuration = periodDur,
                                regularCycle = regularCycle,
                                currentlyMenstruating = currentlyMenstruating,
                                herEnabled = true,
                                flowLevel = flowLevel,
                                cramps = cramps,
                                energy = energy,
                                mood = mood,
                                symptoms = selectedSymptoms.joinToString(", "),
                                discreetReminders = discreetReminders
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CycleAccentRoseDeep),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Record Period Start & Save Prefs") }
            }

            SectionCard("Daily Wellness & Comfort Log", "Actual reported condition always overrides cycle predictions", accentColor = CycleAccentRose) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Light", "Medium", "Heavy").forEach { f ->
                        FilterChip(selected = flowLevel == f, onClick = { flowLevel = f }, label = { Text(f) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Cramps (1–5):", style = MaterialTheme.typography.labelLarge)
                    (1..5).forEach { c ->
                        FilterChip(selected = cramps == c, onClick = { cramps = c }, label = { Text("$c") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Energy (1–5):", style = MaterialTheme.typography.labelLarge)
                    (1..5).forEach { e ->
                        FilterChip(selected = energy == e, onClick = { energy = e }, label = { Text("$e") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mood, onValueChange = { mood = it }, label = { Text("Mood") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = stress.toString(),
                        onValueChange = { stress = (it.toIntOrNull() ?: stress).coerceIn(1, 5) },
                        label = { Text("Stress 1-5") },
                        modifier = Modifier.weight(0.6f)
                    )
                    OutlinedTextField(
                        value = sleepQuality.toString(),
                        onValueChange = { sleepQuality = (it.toIntOrNull() ?: sleepQuality).coerceIn(1, 5) },
                        label = { Text("Sleep 1-5") },
                        modifier = Modifier.weight(0.6f)
                    )
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Symptoms or comfort notes") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        onLogHerEntry(
                            HerRecord(
                                recordType = "WELLNESS_LOG",
                                date = state.selectedDate,
                                flowLevel = flowLevel,
                                cramps = cramps,
                                energy = energy,
                                mood = mood,
                                stress = stress,
                                sleepQuality = sleepQuality,
                                symptoms = selectedSymptoms.joinToString(", "),
                                notes = notes,
                                workoutComfortMode = workoutOption
                            )
                        )
                        notes = ""
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Save Daily Wellness Log") }
            }

            SectionCard("Cycle History & Descriptive Insights", "Avg cycle length, duration, variability & per-entry edit/delete", accentColor = CycleAccentRose) {
                val avgCycle = if (periodLogs.size >= 2) {
                    val diffs = periodLogs.zipWithNext { newer, older ->
                        val dNew = runCatching { LocalDate.parse(newer.date) }.getOrNull()
                        val dOld = runCatching { LocalDate.parse(older.date) }.getOrNull()
                        if (dNew != null && dOld != null) ChronoUnit.DAYS.between(dOld, dNew).toInt().coerceIn(18, 60) else cycleLen
                    }
                    diffs.average()
                } else {
                    cycleLen.toDouble()
                }
                val avgDur = if (periodLogs.isNotEmpty()) periodLogs.map { it.periodDuration }.average() else periodDur.toDouble()
                Text(
                    "Avg Cycle: ${"%.1f".format(avgCycle)}d • Avg Duration: ${"%.1f".format(avgDur)}d • ${if (regularCycle) "Regular" else "Irregular"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = CycleAccentRose
                )
                if (periodLogs.size < 2) {
                    Text(
                        "Insufficient Data (<2 logged cycles): estimates use default cycle length; log 2+ starts for trend accuracy. Consult a healthcare professional for persistent discomfort.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val recentLogs = state.herRecords.filter { it.recordType == "PERIOD_LOG" || it.recordType == "WELLNESS_LOG" }
                    .sortedByDescending { it.date }
                    .take(8)
                recentLogs.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${entry.date} • ${entry.recordType.replace('_', ' ')}", style = MaterialTheme.typography.bodyMedium)
                            Text("Flow: ${entry.flowLevel} • Cramps ${entry.cramps}/5 • Energy ${entry.energy}/5 • ${entry.mood}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (entry.id.isNotBlank()) {
                            TextButton(onClick = { onDeleteHerEntry(entry.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            SectionCard("Confirmation-Gated Day & Workout Comfort", "Never auto-reduces schedule or postpones exams; skipped workouts during period never break streaks", accentColor = CycleAccentRose) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Keep normal schedule",
                        "Suggest lighter schedule (+15–20m buffers)",
                        "Let AI optimise day",
                        "Customise own schedule"
                    ).forEach { opt ->
                        FilterChip(selected = scheduleOption == opt, onClick = { scheduleOption = opt }, label = { Text(opt) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Normal workout", "Light workout", "Mobility & stretching", "Recovery day", "Rest day").forEach { w ->
                        FilterChip(selected = workoutOption == w, onClick = { workoutOption = w }, label = { Text(w) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onRequestAiComfort(dayInCycle, phaseName, cramps, energy) },
                        enabled = !state.isOptimizingHer,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        if (state.isOptimizingHer) CircularProgressIndicator(modifier = Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                        else Text("AI Comfort Suggest")
                    }
                    Button(
                        onClick = {
                            if (scheduleOption == "Customise own schedule") {
                                onApplyConfirmedAdjustment(scheduleOption, workoutOption)
                                onNavigateToRoutine()
                            } else {
                                onApplyConfirmedAdjustment(scheduleOption, workoutOption)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CycleAccentRoseDeep),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Confirm & Apply") }
                }
                state.herAiComfortSuggestion?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }

            SectionCard("Educational Phase Guide (Non-Medical)", "Individual patterns vary widely; consult a clinician for persistent concerns") {
                HandbookCatalog.herCyclePhases.forEach { ph ->
                    Text("${ph.name} (${ph.typicalDays})", style = MaterialTheme.typography.titleSmall, color = CycleAccentRose)
                    Text("${ph.summary} ${ph.gentleNote}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
        }

        OutlinedButton(
            onClick = { confirmWipe = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(6.dp))
            Text("Delete All HER Data", color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    state: LifeOsUiState,
    onSwitchTemplateMode: (TemplateMode) -> Unit,
    onSaveCustomSnapshot: (String) -> Unit
) {
    var templateTitle by remember { mutableStateOf("CIT Sem-1 Balanced Preset") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard("Template Studio", "Switch between AI, Premade, and Custom presets", icon = Icons.Default.DashboardCustomize) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TemplateMode.entries.forEach { tm ->
                    FilterChip(
                        selected = state.profile.templateMode == tm.name,
                        onClick = { onSwitchTemplateMode(tm) },
                        label = { Text(tm.label) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = templateTitle, onValueChange = { templateTitle = it }, label = { Text("Custom Template Name") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    onSaveCustomSnapshot(templateTitle)
                    onSwitchTemplateMode(TemplateMode.CUSTOM)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save Current Timetable, Split & Harada as Template") }
        }
    }
}

@Composable
fun SettingsScreen(
    state: LifeOsUiState,
    onEditOnboarding: () -> Unit,
    onResetSetup: () -> Unit = {},
    onToggleDarkTheme: (Boolean) -> Unit,
    onUpdateQuietHours: (Boolean, String, String) -> Unit,
    onExportJson: () -> Unit,
    onClearExport: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit,
    backupSlot: (@Composable () -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    var quietEnabled by remember(state.profile) { mutableStateOf(state.profile.quietHoursEnabled) }
    var quietStart by remember(state.profile) { mutableStateOf(state.profile.quietHoursStart) }
    var quietEnd by remember(state.profile) { mutableStateOf(state.profile.quietHoursEnd) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (state.exportedJson != null) {
        AlertDialog(
            onDismissRequest = onClearExport,
            title = { Text("Exported LifeOS JSON Backup") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(state.exportedJson.take(2500), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(state.exportedJson))
                        onClearExport()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Full JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = onClearExport, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Data?") },
            text = { Text("Deletes all your private Firestore collections, schedule blocks, resolutions, journal & profile.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDeleteAccount() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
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
        SectionCard("Appearance & Profile", "Default dark mode on mobile with full Light Mode support", icon = Icons.Default.Settings) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Dark Theme", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = state.profile.darkTheme, onCheckedChange = onToggleDarkTheme, modifier = Modifier.testTag("theme_switch"))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onEditOnboarding, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Edit Onboarding")
                }
                OutlinedButton(onClick = onResetSetup, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Reset Setup")
                }
            }
        }

        SectionCard("Smart Notifications & Quiet Hours", "Protect sleep & evening wind-down") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Quiet Hours Active", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = quietEnabled, onCheckedChange = { quietEnabled = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = quietStart, onValueChange = { quietStart = it }, label = { Text("Start") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it }, label = { Text("End") }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onUpdateQuietHours(quietEnabled, quietStart, quietEnd) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save Quiet Hours") }
        }

        backupSlot?.invoke()

        SectionCard("Data Portability & Account", "Acceptance Test 16: Clean Export & Account Deletion") {
            OutlinedButton(
                onClick = onExportJson,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_json_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Export All User Data (JSON)")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Sign Out (Google)")
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_account_button")
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Delete Account & Data")
            }
        }
    }
}
