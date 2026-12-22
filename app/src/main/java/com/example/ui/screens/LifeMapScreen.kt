package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.LifeOsUiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignatureTangerine

@Composable
fun LifeMapScreen(
    state: LifeOsUiState,
    onNavigate: (String) -> Unit
) {
    val years = listOf(
        "Year 1" to "Foundations: Programming, Math, Routine & Fitness Base",
        "Year 2" to "Core CSE: DSA, DBMS, OS, Networks & First Projects",
        "Year 3" to "Specialization: Systems/AI Projects, Internships & Research",
        "Year 4" to "Capstone, Placement/Postgrad Readiness & Life Mastery"
    )
    val pillars = state.haradaCells.filter { it.pillarIndex > 0 && it.cellIndex == 0 }.sortedBy { it.pillarIndex }
    val activeRes = state.resolutions.filter { it.status == "ACTIVE" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("life_map_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(
            title = "Life Map — Vision to Daily Action",
            subtitle = "Connects your 4-year CSE roadmap, Annual Resolutions, and Harada 64 pillars",
            icon = Icons.Default.AccountTree
        ) {
            years.forEachIndexed { idx, (label, detail) ->
                val isCurrent = state.profile.academicYear.contains("${idx + 1}")
                Surface(
                    color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (isCurrent) SignatureTangerine else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { onNavigate("study") }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(if (isCurrent) "$label (Current)" else label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (isCurrent) SignatureTangerine else MaterialTheme.colorScheme.onSurface)
                        Text(detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        SectionCard(title = "Annual Resolutions → Milestones (${activeRes.size})", subtitle = "Tap any goal to open My Year", actionLabel = "Open", onActionClick = { onNavigate("resolutions") }) {
            if (activeRes.isEmpty()) {
                Text("No active annual resolutions yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                activeRes.forEach { res ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onNavigate("resolutions") }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${res.title} (${res.category})", style = MaterialTheme.typography.bodyMedium)
                            Text("${res.progressPercent}%", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                        }
                        LinearProgressIndicator(progress = { (res.progressPercent / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        SectionCard(title = "Harada 64 Pillars (${pillars.size}/8)", subtitle = "Tap to inspect the 64-cell habit matrix", actionLabel = "Matrix", onActionClick = { onNavigate("habits") }) {
            if (pillars.isEmpty()) {
                Text("Seed your Harada 64 starter chart in the Habits tab to populate this map.", style = MaterialTheme.typography.bodySmall)
            } else {
                pillars.forEach { p ->
                    val children = state.haradaCells.filter { it.pillarIndex == p.pillarIndex && it.cellIndex > 0 }
                    Surface(
                        border = BorderStroke(1.dp, MintSuccess.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable { onNavigate("habits") }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Pillar ${p.pillarIndex}: ${p.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${children.size} habit action(s) • ${p.dimension}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
