package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.SmartNotification
import com.example.data.model.TaskPriority
import com.example.data.model.UnifiedTask
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SkyInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationInboxAndTasksScreen(
    state: UnifiedScheduleUiState,
    selectedDate: String,
    onOverridePriority: (UnifiedTask, TaskPriority) -> Unit,
    onMarkStatus: (UnifiedTask, String, Int) -> Unit,
    onRecoverMissed: (UnifiedTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onMarkNotifRead: (SmartNotification) -> Unit,
    onSnoozeNotif: (SmartNotification) -> Unit = {},
    onDismissNotif: (SmartNotification) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf("TASKS") } // TASKS | INBOX
    var priorityFilter by remember { mutableStateOf("ALL") }
    var notifFilter by remember { mutableStateOf("ALL") }
    var completingTask by remember { mutableStateOf<UnifiedTask?>(null) }
    var actualMinInput by remember { mutableStateOf("") }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotifPermission = granted }

    completingTask?.let { t ->
        AlertDialog(
            onDismissRequest = { completingTask = null },
            title = { Text("Complete Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t.title, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = actualMinInput,
                        onValueChange = { actualMinInput = it.filter(Char::isDigit).take(4) },
                        label = { Text("Actual minutes spent (helps AI calibrate)") },
                        placeholder = { Text("${t.estimatedMinutes}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val actual = actualMinInput.toIntOrNull()?.takeIf { it > 0 } ?: t.estimatedMinutes
                        onMarkStatus(t, "COMPLETED", actual)
                        completingTask = null
                        actualMinInput = ""
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Mark Done") }
            },
            dismissButton = {
                TextButton(onClick = { completingTask = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }

    val filteredTasks = remember(state.tasks, priorityFilter) {
        if (priorityFilter == "ALL") state.tasks
        else state.tasks.filter { it.priorityLevel == priorityFilter }
    }
    val filteredNotifications = remember(state.notifications, notifFilter) {
        if (notifFilter == "ALL") state.notifications
        else state.notifications.filter { it.category == notifFilter }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("task_inbox_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = tab == "TASKS",
                    onClick = { tab = "TASKS" },
                    label = { Text("Task Queue (${state.tasks.size})") },
                    leadingIcon = { Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tab_tasks")
                )
                FilterChip(
                    selected = tab == "INBOX",
                    onClick = { tab = "INBOX" },
                    label = { Text("Inbox (${state.unreadNotifications})") },
                    leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tab_inbox")
                )
            }
        }

        if (tab == "TASKS") {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("ALL", "CRITICAL", "HIGH", "MEDIUM", "LOW").forEach { lvl ->
                        FilterChip(
                            selected = priorityFilter == lvl,
                            onClick = { priorityFilter = lvl },
                            label = { Text(lvl) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("priority_filter_$lvl")
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    SectionCard(
                        title = "No Tasks in This Filter",
                        subtitle = "Import a timetable or add tasks from AI My Day",
                        icon = Icons.Default.TaskAlt
                    ) {
                        Text(
                            "Dynamic priority ranks items from CRITICAL to LOW using deadline proximity, category weight, workload, and importance.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    UnifiedTaskQueueCard(
                        task = task,
                        selectedDate = selectedDate,
                        onOverridePriority = { p -> onOverridePriority(task, p) },
                        onOpenComplete = {
                            actualMinInput = task.estimatedMinutes.toString()
                            completingTask = task
                        },
                        onMarkMissed = { onMarkStatus(task, "MISSED", 0) },
                        onRecover = { onRecoverMissed(task) },
                        onDelete = { onDeleteTask(task.id) }
                    )
                }
            }
        } else {
            item {
                SectionCard(
                    title = "Smart Reminders & Alerts",
                    subtitle = if (hasNotifPermission) "Android notifications enabled (respects quiet hours)" else "Enable notifications for deadline & exam reminders",
                    icon = Icons.Default.NotificationsActive,
                    accentColor = if (hasNotifPermission) MintSuccess else AmberStatus
                ) {
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("enable_notifications_button")
                        ) {
                            Text("Enable Android Notifications")
                        }
                    } else {
                        Text(
                            "Reminders run via WorkManager and automatically pause during your configured quiet hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("ALL", "ACADEMIC", "EXAMINATION", "ASSIGNMENTS", "MEETINGS", "DEADLINES", "SCHEDULE_CHANGES").forEach { c ->
                        FilterChip(
                            selected = notifFilter == c,
                            onClick = { notifFilter = c },
                            label = { Text(c.replace("_", " ")) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (filteredNotifications.isEmpty()) {
                item {
                    SectionCard(title = "Inbox All Clear", subtitle = "No active alerts in this category", icon = Icons.Default.DoneAll) {
                        Text("Schedule changes, recovered tasks, and upcoming deadlines appear here.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(filteredNotifications, key = { it.id }) { notif ->
                    SmartNotificationCard(
                        notification = notif,
                        onRead = { onMarkNotifRead(notif) },
                        onSnooze = { onSnoozeNotif(notif) },
                        onDismiss = { onDismissNotif(notif) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
private fun UnifiedTaskQueueCard(
    task: UnifiedTask,
    selectedDate: String,
    onOverridePriority: (TaskPriority) -> Unit,
    onOpenComplete: () -> Unit,
    onMarkMissed: () -> Unit,
    onRecover: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val pColor = when (task.priorityLevel) {
        "CRITICAL" -> RedStatus
        "HIGH" -> AmberStatus
        "MEDIUM" -> SkyInfo
        else -> MintSuccess
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unified_task_card_${task.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, pColor.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f)
                )
                StatusPill("${task.priorityLevel} (${task.priorityScore})", pColor)
            }
            Text(
                buildString {
                    append("${task.sourceApp} • ${task.category}")
                    if (task.subject.isNotBlank()) append(" • ${task.subject}")
                    append("\nDue: ${task.deadlineDate.ifBlank { selectedDate }} ${task.deadlineTime} • ${task.estimatedMinutes}m")
                    if (task.priorityOverride) append(" • Manual override")
                    if (task.status != "PENDING") append(" • ${task.status}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    OutlinedButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("override_priority_${task.id}")
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Priority")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        TaskPriority.entries.forEach { p ->
                            DropdownMenuItem(
                                text = { Text("Set ${p.label}") },
                                onClick = {
                                    menuExpanded = false
                                    onOverridePriority(p)
                                }
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.status == "MISSED") {
                        TextButton(onClick = onRecover, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Restore, contentDescription = "Recover task", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Recover")
                        }
                    } else if (task.status != "COMPLETED") {
                        TextButton(onClick = onMarkMissed, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Missed")
                        }
                        TextButton(
                            onClick = onOpenComplete,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("complete_task_${task.id}")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Complete", tint = MintSuccess, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Done")
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = RedStatus)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartNotificationCard(
    notification: SmartNotification,
    onRead: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val color = when (notification.priorityLevel) {
        "CRITICAL" -> RedStatus
        "HIGH" -> AmberStatus
        else -> SkyInfo
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notif_card_${notification.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.read) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, color.copy(alpha = if (notification.read) 0.25f else 0.65f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(notification.category.replace("_", " "), color)
                if (!notification.read) {
                    StatusPill("NEW", MintSuccess)
                }
            }
            Text(notification.title, style = MaterialTheme.typography.titleSmall)
            Text(notification.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (!notification.read) {
                    TextButton(onClick = onRead, modifier = Modifier.heightIn(min = 48.dp)) { Text("Mark Read") }
                }
                TextButton(
                    onClick = onSnooze,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("snooze_notif_${notification.id}")
                ) { Text("Snooze 1h") }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Dismiss") }
            }
        }
    }
}
