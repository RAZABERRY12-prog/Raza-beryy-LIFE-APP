package com.example.ui.screens

import android.app.KeyguardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.QaAuditReport
import com.example.core.QaCheckStatus
import com.example.data.model.AiMemorySettings
import com.example.data.model.DeviceSession
import com.example.ui.Phase6UiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus

@Composable
fun SecurityCentreScreen(
    state: Phase6UiState,
    userEmail: String,
    sharingEnabled: Boolean,
    connectedFriendsCount: Int,
    onRevokeSession: (DeviceSession) -> Unit,
    onSaveAiMemory: (AiMemorySettings) -> Unit,
    onResetAiMemory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConnectPrivacy: () -> Unit,
    userScopeKey: String = userEmail,
    onLockPreferenceChanged: (String, Boolean) -> Unit = { _, _ -> },
    onRunQaAudit: (() -> QaAuditReport)? = null
) {
    val context = LocalContext.current
    val deviceLockSecure = remember {
        runCatching {
            (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true
        }.getOrDefault(false)
    }
    val prefs = remember(context) {
        context.getSharedPreferences("razaberry_security_prefs", Context.MODE_PRIVATE)
    }
    val scopePrefix = remember(userScopeKey) {
        userScopeKey.ifBlank { "default" }.replace(Regex("[^a-zA-Z0-9_]"), "_")
    }
    var lockVaultHint by remember(scopePrefix) { mutableStateOf(prefs.getBoolean("${scopePrefix}_lock_vault", false)) }
    var lockFinanceHint by remember(scopePrefix) { mutableStateOf(prefs.getBoolean("${scopePrefix}_lock_finance", false)) }
    var lockHerHint by remember(scopePrefix) { mutableStateOf(prefs.getBoolean("${scopePrefix}_lock_her", false)) }
    var qaReport by remember { mutableStateOf<QaAuditReport?>(null) }
    val mem = state.aiMemorySettings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("security_centre_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(
            title = "Security & Privacy Centre",
            subtitle = "Owner-only encryption, Google Auth verification, device sessions & AI memory controls",
            icon = Icons.Default.Security,
            accentColor = MintSuccess
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Authenticated Account", style = MaterialTheme.typography.labelLarge)
                    Text(userEmail.ifBlank { "Google Sign-In Verified" }, style = MaterialTheme.typography.bodySmall)
                }
                StatusPill("Google Auth", MintSuccess)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hardware Device Lock", style = MaterialTheme.typography.labelLarge)
                    Text(
                        if (deviceLockSecure) "PIN/Biometric screen lock enabled on device"
                        else "No OS screen lock detected — enable PIN/Biometric in Android Settings",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                StatusPill(if (deviceLockSecure) "Secured" else "Check", if (deviceLockSecure) MintSuccess else AmberStatus)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "At-Rest Protection: Sensitive Room caches (Vault, Finance, Journal, HER, Security) use Android Keystore AES-256-GCM encryption.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(title = "Per-Module Private Lock Preferences", subtitle = "Persisted locally per account for OS lock gating", icon = Icons.Default.Lock) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Require lock for Knowledge Vault", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = lockVaultHint,
                    onCheckedChange = {
                        lockVaultHint = it
                        prefs.edit().putBoolean("${scopePrefix}_lock_vault", it).apply()
                        onLockPreferenceChanged("Knowledge Vault", it)
                    },
                    modifier = Modifier.testTag("lock_vault_switch")
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Require lock for Personal Finance", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = lockFinanceHint,
                    onCheckedChange = {
                        lockFinanceHint = it
                        prefs.edit().putBoolean("${scopePrefix}_lock_finance", it).apply()
                        onLockPreferenceChanged("Personal Finance", it)
                    },
                    modifier = Modifier.testTag("lock_finance_switch")
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Require lock for RAZABERRY HER", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = lockHerHint,
                    onCheckedChange = {
                        lockHerHint = it
                        prefs.edit().putBoolean("${scopePrefix}_lock_her", it).apply()
                        onLockPreferenceChanged("RAZABERRY HER", it)
                    },
                    modifier = Modifier.testTag("lock_her_switch")
                )
            }
            Text(
                "Note: These preferences are saved locally in private app storage and recorded in your audit log. Hardware biometric prompts require an enrolled device lock.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard(title = "Active Device Sessions (${state.deviceSessions.size})", subtitle = "Flag compromised devices as revoked", icon = Icons.Default.Devices) {
            if (state.deviceSessions.isEmpty()) {
                Text("Current session will appear shortly.", style = MaterialTheme.typography.bodySmall)
            } else {
                state.deviceSessions.forEach { s ->
                    Surface(
                        border = BorderStroke(1.dp, if (s.revoked) RedStatus.copy(alpha = 0.5f) else MintSuccess.copy(alpha = 0.4f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.deviceLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("${s.platform} • ${s.lastActiveIso.take(19).replace('T', ' ')}", style = MaterialTheme.typography.labelSmall)
                            }
                            if (s.revoked) {
                                StatusPill("Revoked", RedStatus)
                            } else {
                                OutlinedButton(
                                    onClick = { onRevokeSession(s) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Revoke") }
                            }
                        }
                    }
                }
            }
        }

        SectionCard(title = "AI Memory & Context Permissions", subtitle = "Choose exactly what Gemini AI Mentor is allowed to read", icon = Icons.Default.Psychology) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Share routine schedule context", style = MaterialTheme.typography.bodySmall)
                Switch(checked = mem.allowScheduleContext, onCheckedChange = { onSaveAiMemory(mem.copy(allowScheduleContext = it)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Share academic study context", style = MaterialTheme.typography.bodySmall)
                Switch(checked = mem.allowStudyContext, onCheckedChange = { onSaveAiMemory(mem.copy(allowStudyContext = it)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Share workout history context", style = MaterialTheme.typography.bodySmall)
                Switch(checked = mem.allowWorkoutContext, onCheckedChange = { onSaveAiMemory(mem.copy(allowWorkoutContext = it)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Vault: selected notes ONLY (recommended)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = mem.allowVaultOnSelectionOnly, onCheckedChange = { onSaveAiMemory(mem.copy(allowVaultOnSelectionOnly = it)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Allow Finance context (default OFF)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = mem.allowFinanceContext, onCheckedChange = { onSaveAiMemory(mem.copy(allowFinanceContext = it)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Allow HER wellness context (default OFF)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = mem.allowHerContext, onCheckedChange = { onSaveAiMemory(mem.copy(allowHerContext = it)) })
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onResetAiMemory,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reset_ai_memory_button")
            ) { Text("Reset & Lock Optional AI Context") }
        }

        SectionCard(title = "Sharing Overview & Audit Log", subtitle = "Connected friends: $connectedFriendsCount • Schedule sharing: ${if (sharingEnabled) "On" else "Paused"}") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenConnectPrivacy, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Connect Privacy")
                }
                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Export / Delete")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (state.securityEvents.isEmpty()) {
                Text("No security events recorded yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                state.securityEvents.take(8).forEach { ev ->
                    Text("• [${ev.eventType}] ${ev.summary} (${ev.dateIso.take(10)})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (onRunQaAudit != null) {
            SectionCard(
                title = "Live QA & Integrity Diagnostics",
                subtitle = "Runs deterministic checks across Schedule, Privacy, Focus XP, SM-2, Finance, Goals & Backups",
                icon = Icons.AutoMirrored.Filled.FactCheck
            ) {
                Button(
                    onClick = { qaReport = onRunQaAudit() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_qa_audit_button")
                ) { Text("Run Live QA Audit") }
                qaReport?.let { report ->
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("${report.passed} Pass", MintSuccess)
                        StatusPill("${report.warnings} Warn", AmberStatus)
                        StatusPill("${report.failures} Fail", RedStatus)
                    }
                    Spacer(Modifier.height(6.dp))
                    report.checks.forEach { chk ->
                        val color = when (chk.status) {
                            QaCheckStatus.PASS -> MintSuccess
                            QaCheckStatus.WARN -> AmberStatus
                            QaCheckStatus.FAIL -> RedStatus
                        }
                        Surface(
                            border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${chk.category}: ${chk.title}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                    StatusPill(chk.status.name, color)
                                }
                                Text(chk.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
