package com.example.ui.screens

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.WellbeingSettings
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import java.util.Calendar

fun hasUsageAccessPermission(context: Context): Boolean {
    return runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
}

fun queryTodayScreenMinutes(context: Context): Int {
    if (!hasUsageAccessPermission(context)) return 0
    return runCatching {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return 0
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis())
        val totalMs = stats?.sumOf { it.totalTimeInForeground } ?: 0L
        (totalMs / 60_000L).toInt()
    }.getOrDefault(0)
}

@Composable
fun DigitalWellbeingScreen(
    settings: WellbeingSettings,
    onSaveSettings: (WellbeingSettings) -> Unit
) {
    val context = LocalContext.current
    var enabled by remember(settings) { mutableStateOf(settings.enabled) }
    var screenGoal by remember(settings) { mutableStateOf(settings.dailyScreenGoalMinutes.toString()) }
    var focusGoal by remember(settings) { mutableStateOf(settings.focusGoalMinutes.toString()) }
    var breakGoal by remember(settings) { mutableStateOf(settings.offlineBreakMinutes.toString()) }
    var distractingApps by remember(settings) { mutableStateOf(settings.distractingAppsCsv) }
    var manualMinutes by remember(settings) { mutableStateOf(settings.manualTodayScreenMinutes.toString()) }

    val usageGranted = remember(enabled) { hasUsageAccessPermission(context) }
    val detectedMinutes = remember(usageGranted, enabled) {
        if (enabled && usageGranted) queryTodayScreenMinutes(context) else 0
    }
    val effectiveMinutes = if (detectedMinutes > 0) detectedMinutes else settings.manualTodayScreenMinutes
    val goalVal = (screenGoal.toIntOrNull() ?: 180).coerceAtLeast(15)
    val ratio = (effectiveMinutes.toFloat() / goalVal.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("digital_wellbeing_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(
            title = "Digital Wellbeing (Read-Only & Opt-In)",
            subtitle = "Track screen awareness without blocking OS apps or reading private notifications",
            icon = Icons.Default.HourglassTop
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enable Digital Wellbeing module", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        onSaveSettings(settings.copy(enabled = it))
                    },
                    modifier = Modifier.testTag("wellbeing_enable_switch")
                )
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = AmberStatus, modifier = Modifier.size(18.dp))
                    Text(
                        "Honest Disclosure: Razaberry only reads aggregate foreground usage if you explicitly enable Usage Access in Android Settings. It never forcibly locks other apps and stays 100% private.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (enabled) {
            SectionCard(
                title = "Today's Screen Time",
                subtitle = if (usageGranted) "Source: Android UsageStatsManager" else "Source: Manual entry fallback (Usage Access off)"
            ) {
                Text(
                    "${effectiveMinutes}m / ${goalVal}m goal",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (effectiveMinutes > goalVal) RedStatus else MintSuccess
                )
                LinearProgressIndicator(
                    progress = { ratio },
                    color = if (effectiveMinutes > goalVal) RedStatus else MintSuccess,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
                if (!usageGranted) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Open Android Usage Access Settings (Opt-In)") }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = manualMinutes,
                        onValueChange = { manualMinutes = it.filter(Char::isDigit) },
                        label = { Text("Manual Today Screen Time (min)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            SectionCard(title = "Goals & Offline Breaks", subtitle = "Configure distracting app labels & recovery breaks") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = screenGoal, onValueChange = { screenGoal = it.filter(Char::isDigit) }, label = { Text("Screen cap (m)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = focusGoal, onValueChange = { focusGoal = it.filter(Char::isDigit) }, label = { Text("Focus goal (m)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = breakGoal, onValueChange = { breakGoal = it.filter(Char::isDigit) }, label = { Text("Offline (m)") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = distractingApps,
                    onValueChange = { distractingApps = it },
                    label = { Text("Distracting apps (comma-separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                enabled = true,
                                dailyScreenGoalMinutes = screenGoal.toIntOrNull() ?: 180,
                                focusGoalMinutes = focusGoal.toIntOrNull() ?: 90,
                                offlineBreakMinutes = breakGoal.toIntOrNull() ?: 30,
                                distractingAppsCsv = distractingApps.trim(),
                                manualTodayScreenMinutes = manualMinutes.toIntOrNull() ?: 0
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Save Wellbeing Preferences") }
            }
        }
    }
}
