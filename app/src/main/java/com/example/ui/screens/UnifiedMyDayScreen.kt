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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.core.LifeOsFormulas
import com.example.core.OptimizedDayPlan
import com.example.core.PlannedTimeSlot
import com.example.core.ReplanProposal
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.UnifiedTask
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SkyInfo
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedMyDayScreen(
    displayName: String,
    selectedDate: String,
    state: UnifiedScheduleUiState,
    plan: OptimizedDayPlan,
    onAddTask: (UnifiedTask) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenAssistant: () -> Unit,
    onRequestReplan: (String) -> Unit,
    onConfirmReplan: () -> Unit,
    onDismissReplan: () -> Unit,
    onRecoverMissed: (UnifiedTask) -> Unit,
    onMarkTaskDone: (UnifiedTask) -> Unit,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf("DAY") } // DAY | WEEK | MONTH | ACADEMIC
    var showAddDialog by remember { mutableStateOf(false) }
    var showReplanPicker by remember { mutableStateOf(false) }

    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val highCriticalPending = remember(state.tasks) {
        state.tasks.count { it.status == "PENDING" && it.priorityLevel in listOf("CRITICAL", "HIGH") }
    }
    val missedTasks = remember(state.tasks) {
        state.tasks.filter { it.status == "MISSED" }
    }
    val nextSlot = remember(plan.slots) {
        plan.slots.firstOrNull { !it.isBreak }
    }

    if (showAddDialog) {
        QuickAddUnifiedTaskDialog(
            defaultDate = selectedDate,
            onDismiss = { showAddDialog = false },
            onSave = { task ->
                onAddTask(task)
                showAddDialog = false
            }
        )
    }

    if (showReplanPicker) {
        DisruptionPickerDialog(
            onDismiss = { showReplanPicker = false },
            onPick = { label ->
                showReplanPicker = false
                onRequestReplan(label)
            }
        )
    }

    state.activeReplan?.let { proposal ->
        ReplanDiffConfirmDialog(
            proposal = proposal,
            onConfirm = onConfirmReplan,
            onDismiss = onDismissReplan
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("unified_my_day_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            SectionCard(
                title = "$greeting, ${displayName.substringBefore(" ")}",
                subtitle = "$selectedDate • AI-optimized around fixed classes, exams & meetings",
                icon = Icons.Default.AutoAwesome,
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiTile(
                        label = "Scheduled",
                        value = "${plan.totalScheduledMinutes / 60}h ${plan.totalScheduledMinutes % 60}m",
                        helper = "${plan.slots.count { !it.isBreak }} blocks",
                        accent = SkyInfo,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Free Time",
                        value = "${plan.totalFreeMinutes / 60}h ${plan.totalFreeMinutes % 60}m",
                        helper = "open gaps",
                        accent = MintSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiTile(
                        label = "Completion",
                        value = "${plan.completionPercent}%",
                        helper = "today's tasks",
                        accent = BrightAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Priority Queue",
                        value = "$highCriticalPending",
                        helper = "High/Critical",
                        accent = if (highCriticalPending > 0) RedStatus else MintSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate("task_inbox") }
                    )
                }
            }
        }

        if (nextSlot != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "NEXT UP • ${LifeOsFormulas.formatMinutes(nextSlot.startMinutes)}–${LifeOsFormulas.formatMinutes(nextSlot.endMinutes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(nextSlot.title, style = MaterialTheme.typography.titleMedium)
                            Text(nextSlot.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (nextSlot.isFixed) {
                            StatusPill("FIXED", RedStatus)
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Quick Actions",
                subtitle = "Manage imports, AI replanning & focus in one tap",
                icon = Icons.Default.Schedule,
                accentColor = SkyInfo
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_add_task_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Task")
                    }
                    OutlinedButton(
                        onClick = { onNavigate("import_connect") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_import_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import & Connect")
                    }
                    OutlinedButton(
                        onClick = onOpenAssistant,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_assistant_button")
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Assistant")
                    }
                    OutlinedButton(
                        onClick = { showReplanPicker = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_replan_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Replan Day")
                    }
                    OutlinedButton(
                        onClick = { onNavigate("exam_prep") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_exam_prep_button")
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Exam Prep")
                    }
                    OutlinedButton(
                        onClick = { onNavigate("task_inbox") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_inbox_button")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Inbox (${state.unreadNotifications})")
                    }
                    OutlinedButton(
                        onClick = { onNavigate("focus") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Focus")
                    }
                }
            }
        }

        if (missedTasks.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Missed-Task Recovery (${missedTasks.size})",
                    subtitle = "Tap Recover to schedule into the next available open slot",
                    icon = Icons.Default.Warning,
                    accentColor = AmberStatus
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        missedTasks.take(4).forEach { task ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${task.priorityLevel} • ${task.estimatedMinutes}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onRecoverMissed(task) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("recover_task_${task.id}")
                                ) {
                                    Text("Recover")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (plan.warnings.isNotEmpty()) {
            item {
                Surface(
                    color = AmberStatus.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.5f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        plan.warnings.forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("DAY" to "Day", "WEEK" to "Week", "MONTH" to "Month", "ACADEMIC" to "Academic").forEach { (k, lbl) ->
                    FilterChip(
                        selected = viewMode == k,
                        onClick = { viewMode = k },
                        label = { Text(lbl) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("my_day_view_$k")
                    )
                }
            }
        }

        when (viewMode) {
            "DAY" -> {
                if (plan.slots.isEmpty()) {
                    item {
                        SectionCard(
                            title = "Your Day Is Wide Open",
                            subtitle = "Add tasks or upload a timetable to generate an optimized plan",
                            icon = Icons.Default.CalendarMonth
                        ) {
                            Text(
                                "Fixed commitments (lectures, exams, confirmed meetings) are always locked first; flexible study tasks fill the remaining windows with rest breaks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(plan.slots, key = { it.id }) { slot ->
                        val linked = state.tasks.firstOrNull { it.id == slot.linkedTaskId }
                        TimelineSlotCard(
                            slot = slot,
                            canComplete = linked != null && linked.status != "COMPLETED" && !slot.isBreak,
                            onMarkDone = { if (linked != null) onMarkTaskDone(linked) }
                        )
                    }
                }
            }

            "WEEK" -> {
                val baseDate = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
                val days = (0L..6L).map { baseDate.plusDays(it).toString() }
                items(days, key = { it }) { day ->
                    val dayTasks = state.tasks.filter { it.deadlineDate == day || it.assignedDate == day }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(day, style = MaterialTheme.typography.titleSmall)
                                StatusPill("${dayTasks.size} item(s)", if (dayTasks.isEmpty()) MintSuccess else SkyInfo)
                            }
                            if (dayTasks.isEmpty()) {
                                Text("Open day — ideal for revision or rest.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                dayTasks.forEach { t ->
                                    Text(
                                        "• ${t.title} (${t.priorityLevel}${if (t.isFixed) ", Fixed" else ""})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "MONTH" -> {
                val grouped = state.tasks
                    .filter { it.deadlineDate.isNotBlank() }
                    .groupBy { it.deadlineDate.take(7) }
                if (grouped.isEmpty()) {
                    item {
                        SectionCard(title = "Monthly Overview", subtitle = "No dated tasks yet") {
                            Text("Add deadlines or import your academic calendar to populate monthly milestones.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    items(grouped.entries.toList().sortedBy { it.key }, key = { it.key }) { (ym, list) ->
                        SectionCard(title = ym, subtitle = "${list.size} commitment(s) • ${list.count { it.category == "EXAM" }} exam(s)") {
                            list.sortedBy { it.deadlineDate }.take(10).forEach { t ->
                                Text("• ${t.deadlineDate}: ${t.title} (${t.category})", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            "ACADEMIC" -> {
                val academic = state.tasks.filter {
                    it.category in listOf("CLASS", "EXAM", "ASSIGNMENT", "PROJECT", "STUDY")
                }
                if (academic.isEmpty()) {
                    item {
                        SectionCard(title = "Academic Schedule", subtitle = "No classes, labs, exams or assignments yet") {
                            OutlinedButton(
                                onClick = { onNavigate("import_connect") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Upload Timetable") }
                        }
                    }
                } else {
                    items(academic, key = { it.id }) { task ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${task.subject.ifBlank { task.category }} • ${task.deadlineDate.ifBlank { "Flexible" }} ${task.deadlineTime}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    if (task.isFixed) "FIXED" else task.priorityLevel,
                                    if (task.isFixed || task.priorityLevel == "CRITICAL") RedStatus else SkyInfo
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
private fun TimelineSlotCard(
    slot: PlannedTimeSlot,
    canComplete: Boolean,
    onMarkDone: () -> Unit
) {
    val accent = when {
        slot.isBreak -> MintSuccess
        slot.isFixed -> RedStatus
        slot.priorityLevel == "CRITICAL" -> RedStatus
        slot.priorityLevel == "HIGH" -> AmberStatus
        else -> SkyInfo
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timeline_slot_${slot.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (slot.isBreak) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${LifeOsFormulas.formatMinutes(slot.startMinutes)}–${LifeOsFormulas.formatMinutes(slot.endMinutes)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    if (slot.isFixed) {
                        Icon(Icons.Default.Lock, contentDescription = "Fixed commitment", tint = RedStatus, modifier = Modifier.size(14.dp))
                    }
                    StatusPill(slot.category, accent)
                }
                Text(slot.title, style = MaterialTheme.typography.titleSmall)
                Text(slot.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (canComplete) {
                TextButton(
                    onClick = onMarkDone,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Mark done", tint = MintSuccess, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Done")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddUnifiedTaskDialog(
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (UnifiedTask) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(defaultDate) }
    var time by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("45") }
    var category by remember { mutableStateOf(TaskCategory.ASSIGNMENT.name) }
    var isFixed by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Unified Task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task / Event Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_task_title_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject / Context (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = { Text("HH:mm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Estimated minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskCategory.entries.filter { it != TaskCategory.BREAK }.forEach { cat ->
                        FilterChip(
                            selected = category == cat.name,
                            onClick = {
                                category = cat.name
                                if (cat == TaskCategory.CLASS || cat == TaskCategory.EXAM) isFixed = true
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFixed, onCheckedChange = { isFixed = it })
                    Text("Fixed commitment (never auto-moved)", style = MaterialTheme.typography.bodySmall)
                }
                if (validationError != null) {
                    Text(
                        validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = RedStatus,
                        modifier = Modifier.testTag("add_task_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedDate = date.trim()
                    val trimmedTime = time.trim()
                    val dateOk = trimmedDate.isBlank() || runCatching { LocalDate.parse(trimmedDate) }.isSuccess
                    val timeOk = trimmedTime.isBlank() || Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(trimmedTime)
                    if (!dateOk) {
                        validationError = "Use valid date format YYYY-MM-DD."
                        return@Button
                    }
                    if (!timeOk) {
                        validationError = "Use valid 24-hour time HH:mm (e.g. 09:30)."
                        return@Button
                    }
                    validationError = null
                    onSave(
                        UnifiedTask(
                            title = title.trim(),
                            subject = subject.trim(),
                            category = category,
                            sourceApp = "MANUAL",
                            deadlineDate = date.trim(),
                            deadlineTime = time.trim(),
                            estimatedMinutes = minutes.toIntOrNull()?.coerceIn(5, 600) ?: 45,
                            isFixed = isFixed,
                            priorityLevel = TaskPriority.MEDIUM.name,
                            confirmed = true,
                            status = "PENDING"
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_task_save_button")
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
        }
    )
}

@Composable
private fun DisruptionPickerDialog(
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    val options = listOf(
        "Emergency meeting added",
        "Woke up late / delayed start",
        "Class or lab cancelled",
        "Assignment took longer than planned",
        "Urgent exam prep priority"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adaptive Day Replanner") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Choose what changed. Fixed lectures, exams & confirmed meetings stay untouched; only flexible blocks are adjusted after you confirm the diff.",
                    style = MaterialTheme.typography.bodySmall
                )
                options.forEach { opt ->
                    OutlinedButton(
                        onClick = { onPick(opt) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) { Text(opt) }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
        }
    )
}

@Composable
private fun ReplanDiffConfirmDialog(
    proposal: ReplanProposal,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review Revised Schedule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Disruption: ${proposal.disruptionLabel}\n${proposal.fixedPreservedCount} fixed commitment(s) preserved unchanged.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (proposal.diffs.isEmpty()) {
                    Text(
                        "No flexible blocks needed to shift — your current slots still fit cleanly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MintSuccess
                    )
                } else {
                    proposal.diffs.forEach { diff ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(diff.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Before: ${diff.oldSlotLabel}  →  After: ${diff.newSlotLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkyInfo
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_replan_button")
            ) { Text("Apply Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Keep Current") }
        }
    )
}
