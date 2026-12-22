package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HandbookCatalog
import com.example.core.LifeOsFormulas
import com.example.ui.LifeOsUiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.GreenStatus
import com.example.ui.theme.MintSuccess
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    state: LifeOsUiState,
    onSaveWinLeak: (String, String) -> Unit,
    onSaveJournal: (String, String, String, Int) -> Unit
) {
    var win by remember(state.todayLog) { mutableStateOf(state.todayLog?.smallWin.orEmpty()) }
    var leak by remember(state.todayLog) { mutableStateOf(state.todayLog?.tinyLeak.orEmpty()) }
    val charAnswers = remember { mutableStateMapOf<Int, String>() }
    var monthlyVirtue by remember { mutableStateOf("Intellectual Honesty & Calm Poise") }
    var dilemmaSituation by remember { mutableStateOf("") }
    var dilemmaStakeholders by remember { mutableStateOf("") }
    var dilemmaFactsVsAssumptions by remember { mutableStateOf("") }
    var dilemmaOptions by remember { mutableStateOf("") }
    var dilemmaSteelman by remember { mutableStateOf("") }
    var dilemmaPrinciple by remember { mutableStateOf("") }
    var dilemmaDecision by remember { mutableStateOf("") }
    var dilemmaReviewTrigger by remember { mutableStateOf("") }
    var bookTitle by remember { mutableStateOf("") }
    var bookNotes by remember { mutableStateOf("") }

    var pauseSeconds by remember { mutableIntStateOf(90) }
    var pauseRunning by remember { mutableStateOf(false) }

    LaunchedEffect(pauseRunning) {
        while (pauseRunning && pauseSeconds > 0) {
            delay(1000)
            pauseSeconds--
        }
        if (pauseSeconds == 0) pauseRunning = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Tele-MANAS Crisis Support Card
        Surface(
            color = MintSuccess.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, MintSuccess.copy(alpha = 0.4f)),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PhoneInTalk, contentDescription = null, tint = MintSuccess)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("90-Second Emotional Pause & Support", style = MaterialTheme.typography.titleSmall, color = MintSuccess)
                    Text("Tele-MANAS Helpline: 14416 (India, free 24/7)", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = {
                        if (pauseSeconds == 0) pauseSeconds = 90
                        pauseRunning = !pauseRunning
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (pauseRunning) "${pauseSeconds}s" else "Pause 90s")
                }
            }
        }

        SectionCard("Nightly 1 Small Win + 1 Tiny Leak", "Private owner-only record", icon = Icons.Default.Book) {
            OutlinedTextField(value = win, onValueChange = { win = it }, label = { Text("1 Small Win today") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = leak, onValueChange = { leak = it }, label = { Text("1 Tiny Leak to plug gently") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(onClick = { onSaveWinLeak(win, leak) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Save Nightly Win & Leak")
            }
        }

        SectionCard("Daily 5 Character Questions (Y / P / N — No Moral Scores)", "Monthly Virtue: $monthlyVirtue") {
            OutlinedTextField(value = monthlyVirtue, onValueChange = { monthlyVirtue = it }, label = { Text("Monthly Virtue Practice") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            HandbookCatalog.daily5CharacterQuestions.forEachIndexed { idx, q ->
                Text(q, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("Y", "P", "N").forEach { ans ->
                        FilterChip(
                            selected = charAnswers[idx] == ans,
                            onClick = { charAnswers[idx] = ans },
                            label = { Text(ans) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    val summary = HandbookCatalog.daily5CharacterQuestions.indices.joinToString("; ") { i ->
                        "Q${i + 1}:${charAnswers[i] ?: "-"}"
                    }
                    onSaveJournal("CHARACTER_QS", "5 Character Qs ($monthlyVirtue)", summary, 0)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save Character Reflection Privately") }
        }

        SectionCard("Saturday Ethical Dilemma & Steelman Protocol", "All 8 structured critical-thinking fields") {
            OutlinedTextField(value = dilemmaSituation, onValueChange = { dilemmaSituation = it }, label = { Text("1. Dilemma / Situation") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaStakeholders, onValueChange = { dilemmaStakeholders = it }, label = { Text("2. Stakeholders Affected & Rights") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaFactsVsAssumptions, onValueChange = { dilemmaFactsVsAssumptions = it }, label = { Text("3. Verified Facts vs Assumptions") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaOptions, onValueChange = { dilemmaOptions = it }, label = { Text("4. Options Considered") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaSteelman, onValueChange = { dilemmaSteelman = it }, label = { Text("5. Strongest Steelman of Opposing View") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaPrinciple, onValueChange = { dilemmaPrinciple = it }, label = { Text("6. Core Principle Applied") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaDecision, onValueChange = { dilemmaDecision = it }, label = { Text("7. Decision Taken") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = dilemmaReviewTrigger, onValueChange = { dilemmaReviewTrigger = it }, label = { Text("8. Review / Reversibility Trigger") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (dilemmaSituation.isNotBlank()) {
                        onSaveJournal(
                            "DILEMMA",
                            dilemmaSituation.take(80),
                            "1. Situation: $dilemmaSituation\n2. Stakeholders: $dilemmaStakeholders\n3. Facts vs Assumptions: $dilemmaFactsVsAssumptions\n4. Options: $dilemmaOptions\n5. Steelman: $dilemmaSteelman\n6. Principle: $dilemmaPrinciple\n7. Decision: $dilemmaDecision\n8. Review Trigger: $dilemmaReviewTrigger",
                            0
                        )
                        dilemmaSituation = ""; dilemmaStakeholders = ""; dilemmaFactsVsAssumptions = ""
                        dilemmaOptions = ""; dilemmaSteelman = ""; dilemmaPrinciple = ""
                        dilemmaDecision = ""; dilemmaReviewTrigger = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save 8-Field Ethical & Steelman Entry") }
        }

        SectionCard("Reading & Knowledge Journal", "Non-textbook synthesis & key takeaways", icon = Icons.AutoMirrored.Filled.MenuBook) {
            OutlinedTextField(value = bookTitle, onValueChange = { bookTitle = it }, label = { Text("Book / Essay Title") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bookNotes, onValueChange = { bookNotes = it }, label = { Text("Cornell takeaways & action link") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (bookTitle.isNotBlank()) {
                        onSaveJournal("READING", bookTitle, bookNotes, 0)
                        bookTitle = ""; bookNotes = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Log Reading Entry") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    state: LifeOsUiState,
    onRecordEvidence: (String, String, String, Int, Boolean, String) -> Unit,
    onSaveWorksheet: (String, String, String) -> Unit,
    focusSessions: List<com.example.data.model.FocusSession> = emptyList(),
    transactions: List<com.example.data.model.FinanceTransaction> = emptyList(),
    screenMinutesLogged: Int = 0
) {
    var selectedDim by remember { mutableStateOf(HandbookCatalog.twelveDimensions.first()) }
    var skillName by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf("P") }
    var targetLevel by remember { mutableIntStateOf(2) }
    var provisional by remember { mutableStateOf(false) }
    var evidenceDesc by remember { mutableStateOf("") }

    var activeWs by remember { mutableStateOf(HandbookCatalog.printableWorksheets.first()) }
    var wsResponse by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        var windowDays by remember { mutableIntStateOf(7) }
        val nineMetrics = remember(state.scheduleBlocks, state.workouts, state.revisions, focusSessions, state.haradaCells, state.resolutions, transactions, state.skillEvidence, screenMinutesLogged, state.selectedDate, windowDays) {
            com.example.core.InsightsEngine.buildNineCategoryMetrics(
                blocks = state.scheduleBlocks,
                workouts = state.workouts,
                revisions = state.revisions,
                focusSessions = focusSessions,
                haradaCells = state.haradaCells,
                resolutions = state.resolutions,
                transactions = transactions,
                skillEvidence = state.skillEvidence,
                screenMinutesLogged = screenMinutesLogged,
                anchorDate = state.selectedDate,
                daysWindow = windowDays,
                haradaCheckParser = com.example.ui.LifeOsViewModel::parseChecksMap
            )
        }
        SectionCard(
            title = "9-Category Traceable Insights",
            subtitle = "Zero fabricated data — each metric shows its exact source collection"
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "1d", 7 to "7d", 30 to "30d", 365 to "1y").forEach { (days, lbl) ->
                    FilterChip(
                        selected = windowDays == days,
                        onClick = { windowDays = days },
                        label = { Text(lbl) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            nineMetrics.forEach { m ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.category, style = MaterialTheme.typography.bodySmall)
                        Text("Source: ${m.evidenceSource}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(m.valueLabel, style = MaterialTheme.typography.labelSmall, color = if (m.sufficientData) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionCard(
            title = "12 Development Dimensions (No Single 'Life Score')",
            subtitle = "Momentum 14d: ${"%.1f".format(state.momentum14Day)} • Weekly Consistency: ${(state.weeklyConsistency * 100).toInt()}%",
            icon = Icons.Default.Analytics
        ) {
            val recent = state.dayLogs.sortedByDescending { it.date }.take(7).reversed()
            if (recent.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxWidth().height(90.dp).padding(vertical = 8.dp)) {
                    val w = size.width / (recent.size * 2f)
                    recent.forEachIndexed { idx, log ->
                        val ratio = (log.computedScore.coerceIn(0.0, 100.0) / 100.0).toFloat()
                        val x = idx * (size.width / recent.size) + w * 0.6f
                        drawLine(
                            color = if (log.pausedDay) Color.Gray else BrightAmber,
                            start = Offset(x, size.height),
                            end = Offset(x, size.height * (1f - ratio)),
                            strokeWidth = w
                        )
                    }
                }
            }

            HandbookCatalog.twelveDimensions.forEach { dim ->
                val dimEvidence = state.skillEvidence.filter { it.dimension == dim }.sortedByDescending { it.recordedDate }
                val latest = dimEvidence.firstOrNull()
                val level = latest?.level ?: 0
                val isStale = latest != null && LifeOsFormulas.isSkillStale(latest.recordedDate, state.selectedDate)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dim, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            latest?.let { "Tier ${it.tier} • Last: ${it.recordedDate}" } ?: "No verified evidence yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (latest?.provisional == true) StatusPill("Provisional (P)", BrightAmber)
                        if (isStale) StatusPill("Stale 60d+", MaterialTheme.colorScheme.error)
                        StatusPill("L$level/5", if (level >= 3) GreenStatus else MintSuccess)
                    }
                }
            }
        }

        SectionCard("Record Evidence ('No Evidence, No Level-Up')", "5 Tiers: A (Activity), P (Practice), Ap (Application), C (Competence), M (Mastery)") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HandbookCatalog.twelveDimensions.forEach { d ->
                    FilterChip(selected = selectedDim == d, onClick = { selectedDim = d }, label = { Text(d) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("A", "P", "Ap", "C", "M").forEach { t ->
                    FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Level:", style = MaterialTheme.typography.labelLarge)
                (1..5).forEach { lvl ->
                    FilterChip(selected = targetLevel == lvl, onClick = { targetLevel = lvl }, label = { Text("L$lvl") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            FilterChip(
                selected = provisional,
                onClick = { provisional = !provisional },
                label = { Text("Mark Provisional (P)") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            OutlinedTextField(value = skillName, onValueChange = { skillName = it }, label = { Text("Skill / Artifact Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = evidenceDesc, onValueChange = { evidenceDesc = it }, label = { Text("Verified Proof (commit, score, problem, session)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    onRecordEvidence(selectedDim, skillName.ifBlank { selectedDim }, tier, targetLevel, provisional, evidenceDesc)
                    skillName = ""; evidenceDesc = ""
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save Verified Evidence (WS 24)") }
        }

        val last30Logs = state.dayLogs.sortedByDescending { it.date }.take(30)
        val nonPaused30 = last30Logs.filterNot { it.pausedDay }
        val valid30Count = nonPaused30.count { it.validDay }
        val avg30Score = if (nonPaused30.isNotEmpty()) nonPaused30.map { it.computedScore }.average() else 0.0
        val staleSkillsCount = HandbookCatalog.twelveDimensions.count { dim ->
            val latest = state.skillEvidence.filter { it.dimension == dim }.maxByOrNull { it.recordedDate }
            latest != null && LifeOsFormulas.isSkillStale(latest.recordedDate, state.selectedDate)
        }
        SectionCard("WS 22 Weekly & WS 23 Monthly Performance Reviews", "Computed strictly from recorded DayLogs, Workouts & Evidence") {
            Text(
                "WS 22 Weekly Snapshot: Consistency ${(state.weeklyConsistency * 100).toInt()}% • Momentum 14d ${"%.1f".format(state.momentum14Day)} • Workouts ${state.workouts.size}",
                style = MaterialTheme.typography.bodyMedium,
                color = BrightAmber
            )
            Text(
                "WS 23 Monthly Snapshot: $valid30Count/${nonPaused30.size} Valid Non-Paused Days • Avg Score ${"%.1f".format(avg30Score)} • Evidence Logged ${state.skillEvidence.size} • Stale Skills (60d+): $staleSkillsCount",
                style = MaterialTheme.typography.bodySmall,
                color = MintSuccess
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onSaveWorksheet(
                            "WEEKLY_REVIEW",
                            "WS 22 Weekly Review (${state.selectedDate})",
                            "Weekly Consistency: ${(state.weeklyConsistency * 100).toInt()}%, Momentum 14d: ${"%.1f".format(state.momentum14Day)}, Band: ${state.scoreBand.label}"
                        )
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Save WS 22 Weekly") }
                OutlinedButton(
                    onClick = {
                        onSaveWorksheet(
                            "MONTHLY_REVIEW",
                            "WS 23 Monthly Review (${state.selectedDate})",
                            "Valid Days: $valid30Count/${nonPaused30.size}, Avg Score: ${"%.1f".format(avg30Score)}, Evidence Count: ${state.skillEvidence.size}, Stale: $staleSkillsCount"
                        )
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Save WS 23 Monthly") }
            }
        }

        SectionCard("Digital Worksheets (WS 1–WS 24)", "Interactive structured self-assessment") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HandbookCatalog.printableWorksheets.take(12).forEach { ws ->
                    FilterChip(selected = activeWs.code == ws.code, onClick = { activeWs = ws }, label = { Text(ws.code) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HandbookCatalog.printableWorksheets.drop(12).forEach { ws ->
                    FilterChip(selected = activeWs.code == ws.code, onClick = { activeWs = ws }, label = { Text(ws.code) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("${activeWs.code}: ${activeWs.title}", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
            Text(activeWs.prompt, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = wsResponse, onValueChange = { wsResponse = it }, label = { Text("Worksheet Response") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (wsResponse.isNotBlank()) {
                        onSaveWorksheet("WORKSHEET", "${activeWs.code}: ${activeWs.title}", wsResponse)
                        wsResponse = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Save ${activeWs.code}") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiMentorScreen(
    state: LifeOsUiState,
    onAskMentor: (String) -> Unit,
    onAcceptProposal: (String, String, String) -> Unit,
    onSaveLabEntry: (String, String, String, Int) -> Unit
) {
    var selectedSection by remember { mutableStateOf("AI Mentor") }
    var question by remember { mutableStateOf("Based on my recorded scores and exams, how should I structure tonight?") }

    // Fintech calculator state
    var calcPrincipal by remember { mutableStateOf("10000") }
    var calcRate by remember { mutableStateOf("10") }
    var calcYears by remember { mutableStateOf("5") }
    var burnCash by remember { mutableStateOf("150000") }
    var burnMonthly by remember { mutableStateOf("25000") }
    var unitPrice by remember { mutableStateOf("500") }
    var unitVarCost by remember { mutableStateOf("180") }
    var ltvText by remember { mutableStateOf("2400") }
    var cacText by remember { mutableStateOf("400") }

    // Communication drill state
    var commDay by remember { mutableStateOf("Mon") }
    var commWpm by remember { mutableStateOf("138") }
    var commFillers by remember { mutableStateOf("1") }
    var commRubricScore by remember { mutableIntStateOf(5) }
    var commNotes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("AI Mentor", "Fintech & JTBD", "Comm & Ladder").forEach { sec ->
                FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text(sec) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
            }
        }

        when (selectedSection) {
            "AI Mentor" -> {
                SectionCard(
                    title = "Grounded AI Mentor",
                    subtitle = "Uses ONLY recorded user data • Separates Facts vs Assumptions • Proposals require approval",
                    icon = Icons.Default.Psychology
                ) {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("Ask your grounded mentor") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { if (question.isNotBlank()) onAskMentor(question) },
                        enabled = !state.isAskingMentor,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        if (state.isAskingMentor) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing Recorded Data...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Ask Grounded AI Mentor")
                        }
                    }

                    state.aiMentorResponse?.let { resp ->
                        Spacer(Modifier.height(12.dp))
                        Text("Observed Facts:", style = MaterialTheme.typography.titleSmall, color = MintSuccess)
                        resp.factsUsed.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        Spacer(Modifier.height(6.dp))
                        Text("Assumptions:", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                        resp.assumptions.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        Spacer(Modifier.height(6.dp))
                        Text("Reasoning:", style = MaterialTheme.typography.titleSmall)
                        Text(resp.reasoning, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        resp.proposals.forEach { p ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Proposal [${p.category}]: ${p.title}", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                                    Text(p.rationale, style = MaterialTheme.typography.bodySmall)
                                    Text("Action: ${p.actionHint}", style = MaterialTheme.typography.bodySmall)
                                    Button(onClick = { onAcceptProposal(p.title, p.category, p.actionHint) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("Accept & Apply")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "Fintech & JTBD" -> {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(HandbookCatalog.fintechSafetyBanner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
                SectionCard("Hypothetical Financial Calculators (Educational Only)", "Compound Interest, Rule of 72, Loan EMI, Runway, Margin & LTV/CAC", icon = Icons.Default.Calculate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = calcPrincipal, onValueChange = { calcPrincipal = it }, label = { Text("Principal (₹)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = calcRate, onValueChange = { calcRate = it }, label = { Text("Rate %/yr") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = calcYears, onValueChange = { calcYears = it }, label = { Text("Years") }, modifier = Modifier.weight(1f))
                    }
                    val p = calcPrincipal.toDoubleOrNull() ?: 0.0
                    val r = calcRate.toDoubleOrNull() ?: 0.0
                    val y = calcYears.toDoubleOrNull() ?: 1.0
                    val fv = LifeOsFormulas.compoundInterestFutureValue(p, r, y)
                    val r72 = LifeOsFormulas.ruleOf72Years(r)
                    val emi = LifeOsFormulas.loanEmi(p, r, (y * 12).toInt().coerceAtLeast(1))
                    Text("Hypothetical Future Value: ₹${"%.0f".format(fv)} | Rule of 72 Doubling: ${"%.1f".format(r72)} yrs | Hypothetical EMI: ₹${"%.0f".format(emi)}/mo", style = MaterialTheme.typography.bodySmall, color = MintSuccess)

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = burnCash, onValueChange = { burnCash = it }, label = { Text("Cash ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = burnMonthly, onValueChange = { burnMonthly = it }, label = { Text("Monthly Burn ₹") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = it }, label = { Text("Price ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unitVarCost, onValueChange = { unitVarCost = it }, label = { Text("Var Cost ₹") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = ltvText, onValueChange = { ltvText = it }, label = { Text("LTV ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = cacText, onValueChange = { cacText = it }, label = { Text("CAC ₹") }, modifier = Modifier.weight(1f))
                    }
                    val runway = LifeOsFormulas.startupRunwayMonths(burnCash.toDoubleOrNull() ?: 0.0, burnMonthly.toDoubleOrNull() ?: 1.0)
                    val margin = LifeOsFormulas.contributionMarginPercent(unitPrice.toDoubleOrNull() ?: 0.0, unitVarCost.toDoubleOrNull() ?: 0.0)
                    val ltvCac = LifeOsFormulas.ltvToCacRatio(ltvText.toDoubleOrNull() ?: 0.0, cacText.toDoubleOrNull() ?: 1.0)
                    Text("Hypothetical Runway: ${"%.1f".format(runway)} mo | Contribution Margin: ${"%.1f".format(margin)}% | LTV:CAC = ${"%.1f".format(ltvCac)}x", style = MaterialTheme.typography.bodySmall, color = BrightAmber)
                }

                SectionCard("Entrepreneurship 7-Stage Gates & RBI/DPDP Compliance", "JTBD ('The Mom Test'), Pre-Mortem Risk, UPI/NPCI flows") {
                    HandbookCatalog.entrepreneurship7Gates.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(6.dp))
                    Text("Key Rules: RBI Digital Lending Guidelines (explicit consent & KFS transparency), DPDP Act 2023 (purpose-limited data consent), Pre-Mortem before launch.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            else -> {
                SectionCard("Communication 15m Drills & 7-Point Rubric", "SCQA & Monroe's Motivated Sequence • Pace 120–160 WPM", icon = Icons.Default.RecordVoiceOver) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HandbookCatalog.commDailyDrills.keys.forEach { d ->
                            FilterChip(selected = commDay == d, onClick = { commDay = d }, label = { Text(d) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    Text(HandbookCatalog.commDailyDrills[commDay].orEmpty(), style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = commWpm, onValueChange = { commWpm = it.filter(Char::isDigit) }, label = { Text("WPM (120–160)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = commFillers, onValueChange = { commFillers = it.filter(Char::isDigit) }, label = { Text("Fillers/min") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("7-Pt Rubric:", style = MaterialTheme.typography.labelLarge)
                        (1..7).forEach { s ->
                            FilterChip(selected = commRubricScore == s, onClick = { commRubricScore = s }, label = { Text("$s") }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    OutlinedTextField(value = commNotes, onValueChange = { commNotes = it }, label = { Text("Clarity, Structure, Vocab, Delivery note") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveLabEntry("SPEAKING", "$commDay Drill ($commWpm WPM)", "$commFillers fillers/min | $commNotes", commRubricScore)
                            commNotes = ""
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Log Speaking Session") }
                }

                SectionCard("7-Step Graded Social Confidence Ladder", "Advance after 3× comfortable repetitions") {
                    HandbookCatalog.socialConfidenceLadder.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
