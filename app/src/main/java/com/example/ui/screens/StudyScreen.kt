package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.core.AcademicIntelligenceEngine
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HandbookCatalog
import com.example.data.model.RevisionItem
import com.example.ui.LifeOsUiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.GreenStatus
import com.example.ui.theme.MintSuccess
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    state: LifeOsUiState,
    onUploadTimetableUri: (android.content.Context, android.net.Uri, String) -> Unit,
    onParseTimetableText: (String, String) -> Unit,
    onConfirmParsedItems: (String) -> Unit,
    onDismissDrafts: () -> Unit,
    onAddManualSubject: (String, String, String, Int) -> Unit,
    onAddRevisionError: (String, String, Int, String, String) -> Unit,
    onScoreReview: (RevisionItem, Int) -> Unit,
    onLogUmpire: (String, String, Boolean, String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf("Timetable & Exams") }
    var targetDate by remember(state.selectedDate) { mutableStateOf(state.selectedDate) }
    var rawTimetableText by remember { mutableStateOf("") }

    var subName by remember { mutableStateOf("") }
    var subCode by remember { mutableStateOf("") }
    var subExamDate by remember { mutableStateOf(state.selectedDate) }
    var subDiff by remember { mutableIntStateOf(3) }

    var revSubject by remember { mutableStateOf("") }
    var revTopic by remember { mutableStateOf("") }
    var revScore by remember { mutableIntStateOf(3) }
    var revErrorCat by remember { mutableStateOf("Concept Gap") }
    var revNote by remember { mutableStateOf("") }

    var umpireProblem by remember { mutableStateOf("") }
    var umpirePattern by remember { mutableStateOf("Two Pointers") }
    var umpireHintUsed by remember { mutableStateOf(false) }
    var umpireNotes by remember { mutableStateOf("") }
    var struggleSecLeft by remember { mutableIntStateOf(20 * 60) }
    var struggleRunning by remember { mutableStateOf(false) }

    LaunchedEffect(struggleRunning) {
        while (struggleRunning && struggleSecLeft > 0) {
            delay(1000)
            struggleSecLeft--
        }
        if (struggleSecLeft == 0) struggleRunning = false
    }

    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onUploadTimetableUri(context, uri, targetDate)
    }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUploadTimetableUri(context, uri, targetDate)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Timetable & Exams", "SM-2 & Errors", "UMPIRE & CSE").forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }
        }

        when (selectedTab) {
            "Timetable & Exams" -> {
                SectionCard(
                    title = "AI Timetable & Exam Ingestion",
                    subtitle = "Upload PDF, CSV, JSON, TXT or timetable photo — lands on exact selected date",
                    icon = Icons.Default.UploadFile
                ) {
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { targetDate = it },
                        label = { Text("Exact Target Plan Date (YYYY-MM-DD)") },
                        modifier = Modifier.fillMaxWidth().testTag("timetable_target_date_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                docLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "text/csv",
                                        "text/plain",
                                        "application/json",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("File / PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Image")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rawTimetableText,
                        onValueChange = { rawTimetableText = it },
                        label = { Text("Or paste CSV / JSON / schedule text directly") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { if (rawTimetableText.isNotBlank()) onParseTimetableText(rawTimetableText, targetDate) },
                        enabled = !state.isParsingTimetable && rawTimetableText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        if (state.isParsingTimetable) {
                            CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Gemini AI Parsing Timetable...")
                        } else {
                            Text("Parse Text with Gemini AI")
                        }
                    }

                    if (state.parsedTimetableDrafts.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Review Extracted Items (Target: $targetDate)", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                                state.parsedTimetableDrafts.forEach { d ->
                                    Text("• ${d.name} (${d.code}) — ${d.scheduleDays} ${d.startTime}-${d.endTime} • Exam: ${d.examDate} • Diff ${d.difficulty}/5", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onConfirmParsedItems(targetDate) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                        Text("Confirm & Inject")
                                    }
                                    OutlinedButton(onClick = onDismissDrafts, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("Discard")
                                    }
                                }
                            }
                        }
                    }
                }

                SectionCard("Add Subject & Exam Countdown", "Prioritizes subjects by exam proximity & difficulty") {
                    OutlinedTextField(value = subName, onValueChange = { subName = it }, label = { Text("Subject Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = subCode, onValueChange = { subCode = it }, label = { Text("Course Code") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = subExamDate, onValueChange = { subExamDate = it }, label = { Text("Exam YYYY-MM-DD") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Difficulty:", style = MaterialTheme.typography.labelLarge)
                        (1..5).forEach { lvl ->
                            FilterChip(selected = subDiff == lvl, onClick = { subDiff = lvl }, label = { Text("$lvl") }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (subName.isNotBlank()) {
                                onAddManualSubject(subName, subCode, subExamDate, subDiff)
                                subName = ""
                                subCode = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save Subject") }
                }

                if (state.subjects.isNotEmpty()) {
                    val ranked = remember(state.subjects, state.revisions, state.selectedDate) {
                        AcademicIntelligenceEngine.rankStudyPriorities(state.subjects, state.revisions, state.selectedDate)
                    }
                    SectionCard("Academic Priority Intelligence", "Ranked strictly from logged exams, difficulty & due SM-2 cards (no fabricated marks)") {
                        ranked.take(5).forEach { adv ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(adv.subjectName, style = MaterialTheme.typography.bodyMedium)
                                    Text(adv.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(adv.urgencyLabel, if (adv.urgencyLabel == "High Priority") MaterialTheme.colorScheme.error else BrightAmber)
                            }
                        }
                    }
                }

                SectionCard("Confirmed Subjects & Countdowns", "${state.subjects.size} enrolled") {
                    if (state.subjects.isEmpty()) {
                        Text("No subjects added yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.subjects.sortedBy { it.examDate.ifBlank { "9999-12-31" } }.forEach { s ->
                            val daysLeft = runCatching {
                                ChronoUnit.DAYS.between(LocalDate.parse(state.selectedDate), LocalDate.parse(s.examDate))
                            }.getOrNull()
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${s.name} ${if (s.code.isNotBlank()) "(${s.code})" else ""}", style = MaterialTheme.typography.titleSmall)
                                        Text("${s.scheduleDays} • ${s.startTime}-${s.endTime} • Diff ${s.difficulty}/5", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusPill(
                                        text = daysLeft?.let { "T-${it}d" } ?: s.examDate.ifBlank { "Active" },
                                        color = if ((daysLeft ?: 99L) <= 21L) BrightAmber else MintSuccess
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "SM-2 & Errors" -> {
                SectionCard("Academic 8-Step Protocol", "From 5m preview to T-21 Exam Rehearsal", icon = Icons.AutoMirrored.Filled.MenuBook) {
                    HandbookCatalog.academic8StepProtocol.forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }

                SectionCard("3m Error Notebook & SM-2 Scheduler", "Pass (≥4) advances D1→D3→D7→D14→D30; Fail (≤3) resets to D1") {
                    OutlinedTextField(value = revSubject, onValueChange = { revSubject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = revTopic, onValueChange = { revTopic = it }, label = { Text("Topic / Problem") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Concept Gap", "Careless", "Time", "Memory").forEach { cat ->
                            FilterChip(selected = revErrorCat == cat, onClick = { revErrorCat = cat }, label = { Text(cat) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Score:", style = MaterialTheme.typography.labelLarge)
                        (1..5).forEach { sc ->
                            FilterChip(selected = revScore == sc, onClick = { revScore = sc }, label = { Text("$sc") }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                    OutlinedTextField(value = revNote, onValueChange = { revNote = it }, label = { Text("Root mistake & fix") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (revTopic.isNotBlank()) {
                                onAddRevisionError(revSubject.ifBlank { "General" }, revTopic, revScore, revErrorCat, revNote)
                                revTopic = ""
                                revNote = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Log Error & Schedule SM-2") }
                }

                SectionCard("Spaced Review Queue", "${state.revisions.size} tracked items") {
                    if (state.revisions.isEmpty()) {
                        Text("No spaced review topics yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.revisions.sortedBy { it.nextReviewDate }.forEach { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${item.subjectName}: ${item.topic}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill("D${item.intervalDays} → ${item.nextReviewDate}", if (item.nextReviewDate <= state.selectedDate) BrightAmber else GreenStatus)
                                    }
                                    if (item.errorNote.isNotBlank()) {
                                        Text("[${item.errorCategory}] ${item.errorNote}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { onScoreReview(item, 2) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                            Text("Fail ≤3 (Reset D1)")
                                        }
                                        Button(onClick = { onScoreReview(item, 5) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                            Text("Pass ≥4 (Advance)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                SectionCard("UMPIRE Technical Protocol & 20m Struggle Timer", "Max 2 active tech tracks & 1 active project", icon = Icons.Default.Code) {
                    HandbookCatalog.umpireProtocolSteps.forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    val m = struggleSecLeft / 60
                    val s = struggleSecLeft % 60
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Struggle Timer: %02d:%02d".format(m, s), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = BrightAmber)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { struggleRunning = !struggleRunning }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (struggleRunning) "Pause" else "Start 20m")
                            }
                            OutlinedButton(onClick = { struggleRunning = false; struggleSecLeft = 20 * 60 }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Reset")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = umpireProblem, onValueChange = { umpireProblem = it }, label = { Text("Problem / Feature Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = umpirePattern, onValueChange = { umpirePattern = it }, label = { Text("Pattern (e.g. Sliding Window, Binary Search)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    FilterChip(
                        selected = umpireHintUsed,
                        onClick = { umpireHintUsed = !umpireHintUsed },
                        label = { Text("Used Hint (Auto-schedules D+1 & D+7 Redo)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    OutlinedTextField(value = umpireNotes, onValueChange = { umpireNotes = it }, label = { Text("Edge cases, Big-O & Commit Ref") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (umpireProblem.isNotBlank()) {
                                onLogUmpire(umpireProblem, umpirePattern, umpireHintUsed, umpireNotes)
                                umpireProblem = ""
                                umpireNotes = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Log UMPIRE Session (+20 XP)") }
                }

                SectionCard("4-Year CSE Roadmap & Projects (P1–P8)", "CIT Year 1 to Launch") {
                    HandbookCatalog.cse4YearRoadmap.forEach { (yr, desc) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(yr, style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                                Text(desc, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
