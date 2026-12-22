package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Expand
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CommandCentreEngine
import com.example.core.PriorityBucket
import com.example.data.model.DashboardLayoutConfig
import com.example.data.model.FocusSession
import com.example.ui.LifeOsUiState
import com.example.ui.LifeOsViewModel
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SignatureTangerine

private val widgetLabels = mapOf(
    "PRIORITIES" to "Priority Panel",
    "DOMAIN_PROGRESS" to "6 Domain Indicators",
    "BRIEFING" to "Morning Briefing",
    "SUMMARY" to "Evening Summary",
    "OUTLETS" to "Module Outlets"
)

@Composable
fun CommandCentreSection(
    state: LifeOsUiState,
    focusSessions: List<FocusSession>,
    activeLayout: DashboardLayoutConfig,
    onNavigate: (String) -> Unit,
    onSaveLayout: (String, List<String>, Set<String>, Set<String>) -> Unit
) {
    val defaultOrder = DashboardLayoutConfig.DEFAULT_WIDGET_ORDER.split(",")
    var widgetOrder by remember(activeLayout.widgetOrderCsv) {
        val parsed = activeLayout.widgetOrderCsv.split(",").map { it.trim() }.filter { it in widgetLabels }
        mutableStateOf((parsed + defaultOrder.filterNot { it in parsed }).distinct())
    }
    var hiddenWidgets by remember(activeLayout.hiddenWidgetsCsv) {
        mutableStateOf(activeLayout.hiddenWidgetsCsv.split(",").map { it.trim() }.filter { it in widgetLabels }.toSet())
    }
    var compactWidgets by remember(activeLayout.compactWidgetsCsv) {
        mutableStateOf(activeLayout.compactWidgetsCsv.split(",").map { it.trim() }.filter { it in widgetLabels }.toSet())
    }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var briefingTab by remember { mutableStateOf("Morning") }

    val priorities = remember(state.todayBlocks, state.subjects, state.resolutions, state.selectedDate) {
        CommandCentreEngine.classifyPriorities(state.todayBlocks, state.subjects, state.resolutions, state.selectedDate)
    }
    val domainProgress = remember(
        state.todayBlocks,
        state.workouts,
        state.haradaCells,
        state.skillEvidence,
        state.resolutions,
        focusSessions,
        state.selectedDate
    ) {
        CommandCentreEngine.computeSeparateDomainProgress(
            blocks = state.todayBlocks,
            workouts = state.workouts,
            haradaCells = state.haradaCells,
            skillEvidence = state.skillEvidence,
            resolutions = state.resolutions,
            focusSessions = focusSessions,
            selectedDate = state.selectedDate,
            haradaCheckParser = LifeOsViewModel::parseChecksMap
        )
    }
    val morningBriefing = remember(state.todayBlocks, state.subjects, state.selectedDate, state.profile.commuteMinutesEachWay) {
        CommandCentreEngine.buildMorningBriefing(
            blocks = state.todayBlocks,
            subjects = state.subjects,
            selectedDate = state.selectedDate,
            commuteMinutes = state.profile.commuteMinutesEachWay
        )
    }
    val eveningSummary = remember(state.todayBlocks, focusSessions, state.workouts, state.todayLog, state.selectedDate) {
        CommandCentreEngine.buildEveningSummary(
            blocks = state.todayBlocks,
            focusSessions = focusSessions,
            workouts = state.workouts,
            dayLog = state.todayLog,
            selectedDate = state.selectedDate
        )
    }

    if (showCustomizeDialog) {
        var layoutName by remember(activeLayout.name) { mutableStateOf(activeLayout.name.ifBlank { "My Layout" }) }
        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = { Text("Customize Command Centre") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = layoutName,
                        onValueChange = { layoutName = it },
                        label = { Text("Layout Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Reorder, hide, or compact each widget:", style = MaterialTheme.typography.bodySmall)
                    widgetOrder.forEachIndexed { idx, key ->
                        val isHidden = key in hiddenWidgets
                        val isCompact = key in compactWidgets
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    widgetLabels[key] ?: key,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val m = widgetOrder.toMutableList()
                                        val tmp = m[idx - 1]
                                        m[idx - 1] = m[idx]
                                        m[idx] = tmp
                                        widgetOrder = m
                                    }
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    enabled = idx < widgetOrder.lastIndex,
                                    onClick = {
                                        val m = widgetOrder.toMutableList()
                                        val tmp = m[idx + 1]
                                        m[idx + 1] = m[idx]
                                        m[idx] = tmp
                                        widgetOrder = m
                                    }
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        compactWidgets = if (isCompact) compactWidgets - key else compactWidgets + key
                                    }
                                ) {
                                    Icon(
                                        if (isCompact) Icons.Default.Expand else Icons.Default.Compress,
                                        contentDescription = if (isCompact) "Expand widget" else "Compact widget",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        hiddenWidgets = if (isHidden) hiddenWidgets - key else hiddenWidgets + key
                                    }
                                ) {
                                    Icon(
                                        if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (isHidden) "Show widget" else "Hide widget",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveLayout(layoutName, widgetOrder, hiddenWidgets, compactWidgets)
                        showCustomizeDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("save_layout_button")
                ) { Text("Save Layout") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCustomizeDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().testTag("command_centre_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Dashboard, contentDescription = null, tint = SignatureTangerine)
                Column {
                    Text("Universal Command Centre", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Layout: ${activeLayout.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedButton(
                onClick = { showCustomizeDialog = true },
                modifier = Modifier.heightIn(min = 48.dp).testTag("customize_command_centre_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Customize")
            }
        }

        // Quick ecosystem shortcuts
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "focus" to "Focus Studio",
                "vault" to "Vault",
                "timeline" to "Calendar",
                "finance" to "Finance",
                "automation" to "Automation",
                "wellbeing" to "Wellbeing",
                "lifemap" to "Life Map",
                "security" to "Security"
            ).forEach { (route, label) ->
                FilterChip(
                    selected = false,
                    onClick = { onNavigate(route) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("quick_shortcut_$route")
                )
            }
        }

        widgetOrder.filterNot { it in hiddenWidgets }.forEach { widgetKey ->
            val compact = widgetKey in compactWidgets
            when (widgetKey) {
                "PRIORITIES" -> {
                    SectionCard(
                        title = "Today's Priority Panel",
                        subtitle = "Classified by deadline & MUST tier (CRITICAL / IMPORTANT / OPTIONAL)"
                    ) {
                        val crit = priorities[PriorityBucket.CRITICAL].orEmpty()
                        val imp = priorities[PriorityBucket.IMPORTANT].orEmpty()
                        val opt = priorities[PriorityBucket.OPTIONAL].orEmpty()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("${crit.size} Critical", RedStatus)
                            StatusPill("${imp.size} Important", AmberStatus)
                            StatusPill("${opt.size} Optional", MintSuccess)
                        }
                        if (!compact) {
                            Spacer(Modifier.height(8.dp))
                            val preview = (crit.take(2) + imp.take(2) + opt.take(1)).take(5)
                            if (preview.isEmpty()) {
                                Text("No pending tasks right now.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                preview.forEach { p ->
                                    val color = when (p.bucket) {
                                        PriorityBucket.CRITICAL -> RedStatus
                                        PriorityBucket.IMPORTANT -> AmberStatus
                                        PriorityBucket.OPTIONAL -> MintSuccess
                                    }
                                    Surface(
                                        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                            .clickable { onNavigate(p.route) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(p.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(p.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (p.timeLabel.isNotBlank()) {
                                                Text(p.timeLabel, style = MaterialTheme.typography.labelSmall, color = color)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "DOMAIN_PROGRESS" -> {
                    SectionCard(
                        title = "6 Independent Domain Indicators",
                        subtitle = "Kept separate intentionally — no single combined 'life score'"
                    ) {
                        domainProgress.forEach { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(item.route) }
                                    .padding(vertical = if (compact) 2.dp else 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(item.domain, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text("${item.percent}%", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                                }
                                LinearProgressIndicator(
                                    progress = { (item.percent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    color = when (item.domain) {
                                        "Physical Fitness" -> MintSuccess
                                        "Technical Dev" -> Color(0xFF4F9CF9)
                                        "Personal Goals" -> BrightAmber
                                        else -> SignatureTangerine
                                    }
                                )
                                if (!compact) {
                                    Text(item.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                "BRIEFING" -> {
                    SectionCard(
                        title = if (briefingTab == "Morning") "Daily Briefing" else "Evening Summary",
                        subtitle = "Grounded strictly in today's schedule, focus logs & exams"
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = briefingTab == "Morning",
                                onClick = { briefingTab = "Morning" },
                                leadingIcon = { Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Morning") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = briefingTab == "Evening",
                                onClick = { briefingTab = "Evening" },
                                leadingIcon = { Icon(Icons.Default.NightsStay, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Evening") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        if (briefingTab == "Morning") {
                            Text("Top 3 Tasks", style = MaterialTheme.typography.labelLarge)
                            morningBriefing.topThreeTasks.forEach {
                                Text("• $it", style = MaterialTheme.typography.bodySmall)
                            }
                            if (!compact) {
                                if (morningBriefing.upcomingDeadlines.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Deadlines", style = MaterialTheme.typography.labelLarge, color = RedStatus)
                                    morningBriefing.upcomingDeadlines.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                }
                                if (morningBriefing.freeWindows.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Free Windows", style = MaterialTheme.typography.labelLarge, color = MintSuccess)
                                    morningBriefing.freeWindows.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                }
                                if (morningBriefing.potentialConflicts.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Conflicts", style = MaterialTheme.typography.labelLarge, color = AmberStatus)
                                    morningBriefing.potentialConflicts.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(morningBriefing.preparationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(16.dp))
                                Text("${eveningSummary.completedCount} completed block(s)", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (!compact) {
                                Spacer(Modifier.height(4.dp))
                                Text("Achievements", style = MaterialTheme.typography.labelLarge, color = MintSuccess)
                                eveningSummary.achievements.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                if (eveningSummary.unfinishedTitles.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Unfinished", style = MaterialTheme.typography.labelLarge, color = AmberStatus)
                                    eveningSummary.unfinishedTitles.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("Tomorrow's Suggested Priorities", style = MaterialTheme.typography.labelLarge)
                                eveningSummary.tomorrowPriorities.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
                "SUMMARY" -> {
                    SectionCard(
                        title = "Evening Summary",
                        subtitle = "Completed progress, unfinished blocks & tomorrow's focus"
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(16.dp))
                            Text("${eveningSummary.completedCount} completed block(s)", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!compact) {
                            Spacer(Modifier.height(4.dp))
                            eveningSummary.achievements.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            if (eveningSummary.unfinishedTitles.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Unfinished", style = MaterialTheme.typography.labelLarge, color = AmberStatus)
                                eveningSummary.unfinishedTitles.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Tomorrow's Suggested Priorities", style = MaterialTheme.typography.labelLarge)
                            eveningSummary.tomorrowPriorities.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
