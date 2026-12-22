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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExamRevisionBlock
import com.example.core.ProductivitySummary
import com.example.data.model.ExamPrepPlan
import com.example.data.model.ProductivityPattern
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SkyInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamPrepAndInsightsScreen(
    state: UnifiedScheduleUiState,
    revisions: List<ExamRevisionBlock>,
    productivitySummary: ProductivitySummary,
    defaultDate: String,
    onSaveExamPlan: (ExamPrepPlan) -> Unit,
    onDeleteExamPlan: (String) -> Unit,
    onSaveProductivityPattern: (ProductivityPattern) -> Unit,
    modifier: Modifier = Modifier
) {
    var subject by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf(defaultDate) }
    var examTime by remember { mutableStateOf("09:00") }
    var location by remember { mutableStateOf("") }
    var chaptersCsv by remember { mutableStateOf("") }
    var importantQs by remember { mutableStateOf("") }
    var prepHours by remember { mutableStateOf("8") }
    var examFormError by remember { mutableStateOf<String?>(null) }

    var studyStartHour by remember(state.productivityPattern.preferredStudyStartMin) {
        mutableStateOf((state.productivityPattern.preferredStudyStartMin / 60).toString())
    }
    var studyEndHour by remember(state.productivityPattern.preferredStudyEndMin) {
        mutableStateOf((state.productivityPattern.preferredStudyEndMin / 60).toString())
    }
    var breakMin by remember(state.productivityPattern.preferredBreakMinutes) {
        mutableStateOf(state.productivityPattern.preferredBreakMinutes.toString())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("exam_prep_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            SectionCard(
                title = "Exam Preparation Intelligence",
                subtitle = "Add exam syllabus chapters to generate a 7-day revision plan",
                icon = Icons.Default.School,
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_subject_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = examDate,
                            onValueChange = { examDate = it },
                            label = { Text("Exam Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = examTime,
                            onValueChange = { examTime = it },
                            label = { Text("Time") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = location,
                            onValueChange = { location = it },
                            label = { Text("Room / Hall") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = prepHours,
                            onValueChange = { raw ->
                                val filtered = raw.filter { ch -> ch.isDigit() || ch == '.' }
                                val dotIdx = filtered.indexOf('.')
                                prepHours = (if (dotIdx >= 0) {
                                    filtered.substring(0, dotIdx + 1) + filtered.substring(dotIdx + 1).replace(".", "")
                                } else filtered).take(5)
                            },
                            label = { Text("Est. hrs") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    OutlinedTextField(
                        value = chaptersCsv,
                        onValueChange = { chaptersCsv = it },
                        label = { Text("Syllabus chapters (comma-separated)") },
                        placeholder = { Text("e.g. Normalization, Indexing, Transactions") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importantQs,
                        onValueChange = { importantQs = it },
                        label = { Text("Important questions / focus notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (examFormError != null) {
                        Text(
                            examFormError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = RedStatus,
                            modifier = Modifier.testTag("exam_form_error")
                        )
                    }
                    Button(
                        onClick = {
                            val d = examDate.trim()
                            val t = examTime.trim()
                            if (subject.isBlank()) {
                                examFormError = "Subject name is required."
                                return@Button
                            }
                            if (runCatching { java.time.LocalDate.parse(d) }.isFailure) {
                                examFormError = "Enter a valid exam date (YYYY-MM-DD)."
                                return@Button
                            }
                            if (t.isNotBlank() && !Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(t)) {
                                examFormError = "Enter a valid 24-hour time (HH:mm)."
                                return@Button
                            }
                            examFormError = null
                            onSaveExamPlan(
                                ExamPrepPlan(
                                    subjectName = subject.trim(),
                                    examDate = d,
                                    examTime = t,
                                    location = location.trim(),
                                    syllabusChaptersCsv = chaptersCsv.trim(),
                                    importantQuestions = importantQs.trim(),
                                    estimatedPrepHours = prepHours.toDoubleOrNull()?.coerceIn(0.5, 200.0) ?: 8.0
                                )
                            )
                            subject = ""
                            location = ""
                            chaptersCsv = ""
                            importantQs = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_exam_plan_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Exam & Build Revision Plan")
                    }
                }
            }
        }

        if (state.examPlans.isNotEmpty()) {
            items(state.examPlans, key = { it.id }) { plan ->
                val allChapters = remember(plan.syllabusChaptersCsv) {
                    plan.syllabusChaptersCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                }
                val doneChapters = remember(plan.completedChaptersCsv) {
                    plan.completedChaptersCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plan.subjectName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${plan.examDate} ${plan.examTime}${if (plan.location.isNotBlank()) " • ${plan.location}" else ""} • ${plan.estimatedPrepHours}h target",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteExamPlan(plan.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete exam plan", tint = RedStatus)
                            }
                        }
                        if (allChapters.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                allChapters.forEach { chapter ->
                                    val isDone = chapter in doneChapters
                                    FilterChip(
                                        selected = isDone,
                                        onClick = {
                                            val updated = if (isDone) doneChapters - chapter else doneChapters + chapter
                                            onSaveExamPlan(plan.copy(completedChaptersCsv = updated.joinToString(", ")))
                                        },
                                        label = { Text(chapter) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                        if (plan.importantQuestions.isNotBlank()) {
                            Text(
                                "Focus notes: ${plan.importantQuestions}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Auto-Generated 7-Day Revision Plan",
                subtitle = if (revisions.isEmpty()) "Add an upcoming exam above to generate daily revision blocks" else "${revisions.size} study block(s) prioritized by proximity",
                icon = Icons.Default.AutoAwesome,
                accentColor = SkyInfo
            ) {
                if (revisions.isEmpty()) {
                    Text("No active revision blocks yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        revisions.take(10).forEach { rev ->
                            val urgencyColor = when (rev.urgency.name) {
                                "CRITICAL" -> RedStatus
                                "HIGH" -> AmberStatus
                                else -> SkyInfo
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rev.suggestedDate}: ${rev.subjectName}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${rev.chapterFocus} • ${rev.durationMinutes}m • ${rev.daysRemaining}d left",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(rev.urgency.label, urgencyColor)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Productivity Intelligence (Opt-In)",
                subtitle = "Non-medical scheduling calibration based only on your completed task times",
                icon = Icons.Default.Analytics,
                accentColor = MintSuccess
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enable adaptive duration & window learning", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.productivityPattern.trackingEnabled,
                        onCheckedChange = { enabled ->
                            onSaveProductivityPattern(state.productivityPattern.copy(trackingEnabled = enabled))
                        },
                        modifier = Modifier.testTag("productivity_tracking_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = "Completion",
                        value = "${productivitySummary.completionRatePercent}%",
                        helper = "${productivitySummary.dailyTaskCount} tracked",
                        accent = MintSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Est. Ratio",
                        value = "${String.format("%.2f", productivitySummary.avgDurationRatio)}x",
                        helper = "actual / est",
                        accent = SkyInfo,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Preferred window: ${productivitySummary.preferredWindowLabel} • Most postponed: ${productivitySummary.mostPostponedCategory}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    productivitySummary.recommendation,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = studyStartHour,
                        onValueChange = { studyStartHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Start hr") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = studyEndHour,
                        onValueChange = { studyEndHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("End hr") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = breakMin,
                        onValueChange = { breakMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Break m") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val sH = studyStartHour.toIntOrNull()?.coerceIn(5, 22) ?: 18
                        val eH = studyEndHour.toIntOrNull()?.coerceIn(sH + 1, 23) ?: 22
                        val bM = breakMin.toIntOrNull()?.coerceIn(5, 60) ?: 15
                        onSaveProductivityPattern(
                            state.productivityPattern.copy(
                                preferredStudyStartMin = sH * 60,
                                preferredStudyEndMin = eH * 60,
                                preferredBreakMinutes = bM
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_productivity_prefs_button")
                ) { Text("Save Study Window & Break") }
            }
        }

        item { Spacer(Modifier.height(88.dp)) }
    }
}
