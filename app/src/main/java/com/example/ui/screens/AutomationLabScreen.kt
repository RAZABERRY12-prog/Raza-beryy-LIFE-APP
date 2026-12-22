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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.ui.Phase4UiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine

private val triggerChoices = listOf("HABIT_MISSED", "EXAM_SOON", "BUDGET_EXCEEDED", "FOCUS_COMPLETE", "WORKOUT_FATIGUE")
private val actionChoices = listOf("DRAFT_REMINDER", "DRAFT_RESCHEDULE", "DRAFT_REST_DAY", "DRAFT_REVIEW")

@Composable
fun AutomationLabScreen(
    state: Phase4UiState,
    selectedDate: String,
    onSaveRule: (AutomationRule) -> Unit,
    onDuplicateRule: (AutomationRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onTestEvaluate: (String, String, String, String) -> Unit,
    onUpdateLogStatus: (AutomationLog, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("HABIT_MISSED") }
    var conditionKey by remember { mutableStateOf("ANY") }
    var action by remember { mutableStateOf("DRAFT_REMINDER") }
    var payload by remember { mutableStateOf("") }
    var requiresApproval by remember { mutableStateOf(true) }
    var saveAsDraft by remember { mutableStateOf(false) }
    var ruleError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("automation_lab_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(
            title = "Automation Lab (IF → CONDITION → THEN)",
            subtitle = "Loop-guarded & approval-first personal rule builder with full undo history",
            icon = Icons.Default.AutoFixHigh
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; ruleError = null },
                label = { Text("Rule Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("automation_rule_name_input")
            )
            Text("IF Trigger:", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                triggerChoices.forEach { t ->
                    FilterChip(selected = trigger == t, onClick = { trigger = t }, label = { Text(t.replace('_', ' ')) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(
                value = conditionKey,
                onValueChange = { conditionKey = it },
                label = { Text("AND Condition Key (e.g., ANY, DSA, Food)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("THEN Action:", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                actionChoices.forEach { a ->
                    FilterChip(selected = action == a, onClick = { action = a }, label = { Text(a.replace("DRAFT_", "").replace('_', ' ')) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(
                value = payload,
                onValueChange = { payload = it },
                label = { Text("Suggested Message / Adjustment") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Require approval before applying", style = MaterialTheme.typography.bodySmall)
                Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Save as draft (inactive)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = saveAsDraft, onCheckedChange = { saveAsDraft = it })
            }
            ruleError?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("automation_rule_error"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (name.trim().isBlank()) {
                            ruleError = "Enter a rule name before saving."
                            return@Button
                        }
                        ruleError = null
                        onSaveRule(
                            AutomationRule(
                                name = name.trim(),
                                triggerType = trigger,
                                conditionKey = conditionKey.trim().ifBlank { "ANY" },
                                actionType = action,
                                actionPayload = payload.trim(),
                                enabled = !saveAsDraft,
                                requiresApproval = requiresApproval,
                                isDraft = saveAsDraft
                            )
                        )
                        name = ""
                        payload = ""
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("automation_save_rule_button")
                ) { Text("Save Rule") }
                OutlinedButton(
                    onClick = { onTestEvaluate(trigger, conditionKey.trim().ifBlank { "ANY" }, "Manual dry-run test", selectedDate) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Test Trigger")
                }
            }
        }

        SectionCard(title = "Your Rules (${state.automationRules.size})", subtitle = "Pause, duplicate, or delete anytime") {
            if (state.automationRules.isEmpty()) {
                Text("No automation rules created yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                state.automationRules.forEach { rule ->
                    Surface(
                        border = BorderStroke(1.dp, if (rule.enabled) SignatureTangerine.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("IF ${rule.triggerType} (${rule.conditionKey}) → ${rule.actionType}", style = MaterialTheme.typography.labelSmall)
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onSaveRule(rule.copy(enabled = it, isDraft = false)) }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                if (rule.isDraft) StatusPill("Draft", AmberStatus)
                                IconButton(onClick = { onDuplicateRule(rule) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate rule")
                                }
                                IconButton(onClick = { onDeleteRule(rule.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        SectionCard(title = "Execution History & Undo", subtitle = "Duplicate runs blocked automatically by idempotency guard") {
            if (state.automationLogs.isEmpty()) {
                Text("No automation runs logged yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                state.automationLogs.take(20).forEach { log ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.ruleName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                StatusPill(
                                    log.status,
                                    when (log.status) {
                                        "APPLIED" -> MintSuccess
                                        "PROPOSED" -> AmberStatus
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (log.status == "PROPOSED") {
                                    Button(onClick = { onUpdateLogStatus(log, "APPLIED") }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Approve") }
                                }
                                if (log.status == "APPLIED") {
                                    OutlinedButton(onClick = { onUpdateLogStatus(log, "UNDONE") }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Undo")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
