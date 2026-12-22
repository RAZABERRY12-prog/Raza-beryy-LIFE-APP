package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CalendarConflictWarning
import com.example.core.CalendarFilter
import com.example.core.LifeOsFormulas
import com.example.core.UniversalCalendarEngine
import com.example.data.model.FocusSession
import com.example.data.model.ScheduleBlock
import com.example.ui.LifeOsUiState
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.FriendAccentBlue
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.RedStatus
import com.example.ui.theme.SignatureTangerine
import java.time.LocalDate
import java.time.YearMonth

enum class CalendarViewMode(val label: String) {
    DAILY("Day"),
    THREE_DAY("3-Day"),
    WEEKLY("Week"),
    MONTHLY("Month"),
    YEARLY("Year")
}

@Composable
fun UniversalCalendarScreen(
    state: LifeOsUiState,
    focusSessions: List<FocusSession>,
    onSelectDate: (String) -> Unit,
    onShiftBlockToSlot: (ScheduleBlock, Int, Int) -> Unit
) {
    val anchorDate = remember(state.selectedDate) {
        runCatching { LocalDate.parse(state.selectedDate) }.getOrElse { LocalDate.now() }
    }
    var viewMode by remember { mutableStateOf(CalendarViewMode.WEEKLY) }
    var activeFilter by remember { mutableStateOf(CalendarFilter.ALL) }
    var pendingShift by remember { mutableStateOf<CalendarConflictWarning?>(null) }

    val dateSet = remember(anchorDate, viewMode) {
        when (viewMode) {
            CalendarViewMode.DAILY -> setOf(anchorDate.toString())
            CalendarViewMode.THREE_DAY -> (0..2).map { anchorDate.plusDays(it.toLong()).toString() }.toSet()
            CalendarViewMode.WEEKLY -> (0..6).map { anchorDate.minusDays((anchorDate.dayOfWeek.value - 1).toLong()).plusDays(it.toLong()).toString() }.toSet()
            CalendarViewMode.MONTHLY -> {
                val ym = YearMonth.from(anchorDate)
                (1..ym.lengthOfMonth()).map { ym.atDay(it).toString() }.toSet()
            }
            CalendarViewMode.YEARLY -> {
                (1..anchorDate.lengthOfYear()).map { LocalDate.ofYearDay(anchorDate.year, it).toString() }.toSet()
            }
        }
    }

    val allEvents = remember(state.scheduleBlocks, state.subjects, state.workouts, state.resolutions, state.sharedActivities, focusSessions, dateSet) {
        UniversalCalendarEngine.projectEvents(
            blocks = state.scheduleBlocks,
            subjects = state.subjects,
            workouts = state.workouts,
            resolutions = state.resolutions,
            sharedActivities = state.sharedActivities,
            focusSessions = focusSessions,
            dateSet = dateSet
        )
    }
    val filteredEvents = remember(allEvents, activeFilter) {
        if (activeFilter == CalendarFilter.ALL) allEvents else allEvents.filter { it.filter == activeFilter }
    }
    val conflicts = remember(state.todayBlocks, state.profile) {
        UniversalCalendarEngine.detectConflicts(
            dayBlocks = state.todayBlocks,
            commuteMinutes = state.profile.commuteMinutesEachWay,
            studyBreakMinutes = state.profile.studyBreakMinutes,
            recoveryBreakMinutes = state.profile.recoveryBreakMinutes
        )
    }

    pendingShift?.let { warn ->
        val slot = warn.suggestedSlot
        val targetBlock = state.todayBlocks.firstOrNull { it.id == warn.eventB.id }
        if (slot != null && targetBlock != null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingShift = null },
                title = { Text("Confirm Schedule Shift") },
                text = {
                    Text("Move '${targetBlock.title}' to ${LifeOsFormulas.formatMinutes(slot.startMinutes)}–${LifeOsFormulas.formatMinutes(slot.endMinutes)} to resolve: ${warn.reason}?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onShiftBlockToSlot(targetBlock, slot.startMinutes, slot.endMinutes)
                            pendingShift = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Confirm Shift") }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { pendingShift = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Keep As Is") }
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("universal_calendar_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(
            title = "Universal Calendar",
            subtitle = "Single scheduling source across Academics, Fitness, Focus, Friends & Deadlines",
            icon = Icons.Default.CalendarMonth
        ) {
            // Date navigator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val step = when (viewMode) {
                        CalendarViewMode.DAILY -> anchorDate.minusDays(1)
                        CalendarViewMode.THREE_DAY -> anchorDate.minusDays(3)
                        CalendarViewMode.WEEKLY -> anchorDate.minusWeeks(1)
                        CalendarViewMode.MONTHLY -> anchorDate.minusMonths(1)
                        CalendarViewMode.YEARLY -> anchorDate.minusYears(1)
                    }
                    onSelectDate(step.toString())
                }) { Icon(Icons.Default.ChevronLeft, contentDescription = "Previous period") }
                Text(
                    text = when (viewMode) {
                        CalendarViewMode.MONTHLY -> "${anchorDate.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${anchorDate.year}"
                        CalendarViewMode.YEARLY -> "${anchorDate.year}"
                        else -> state.selectedDate
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = {
                    val step = when (viewMode) {
                        CalendarViewMode.DAILY -> anchorDate.plusDays(1)
                        CalendarViewMode.THREE_DAY -> anchorDate.plusDays(3)
                        CalendarViewMode.WEEKLY -> anchorDate.plusWeeks(1)
                        CalendarViewMode.MONTHLY -> anchorDate.plusMonths(1)
                        CalendarViewMode.YEARLY -> anchorDate.plusYears(1)
                    }
                    onSelectDate(step.toString())
                }) { Icon(Icons.Default.ChevronRight, contentDescription = "Next period") }
            }

            // View mode switcher
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CalendarViewMode.entries.forEach { vm ->
                    FilterChip(
                        selected = viewMode == vm,
                        onClick = { viewMode = vm },
                        label = { Text(vm.label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("cal_mode_${vm.name.lowercase()}")
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // Category filters
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CalendarFilter.entries.forEach { f ->
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Conflict warnings
        if (conflicts.isNotEmpty()) {
            SectionCard(
                title = "Conflict Warnings (${conflicts.size})",
                subtitle = "Overlap, commute, study-break & recovery protection — confirm before shifting",
                icon = Icons.Default.Warning,
                accentColor = AmberStatus
            ) {
                conflicts.forEach { w ->
                    Surface(
                        border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.5f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${w.eventA.title} → ${w.eventB.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(w.reason, style = MaterialTheme.typography.bodySmall, color = AmberStatus)
                            val slot = w.suggestedSlot
                            if (slot != null) {
                                OutlinedButton(
                                    onClick = { pendingShift = w },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Suggest Shift → ${LifeOsFormulas.formatMinutes(slot.startMinutes)}")
                                }
                            }
                        }
                    }
                }
            }
        }

        // View body
        when (viewMode) {
            CalendarViewMode.MONTHLY -> {
                val ym = YearMonth.from(anchorDate)
                val first = ym.atDay(1)
                val leading = (first.dayOfWeek.value - 1).coerceIn(0, 6)
                val cells = List(leading) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
                SectionCard(title = "Monthly Grid", subtitle = "Tap any day to focus events") {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Text(d, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        }
                    }
                    cells.chunked(7).forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0 until 7) {
                                val d = week.getOrNull(i)
                                if (d == null) {
                                    Spacer(Modifier.weight(1f).height(48.dp))
                                } else {
                                    val count = filteredEvents.count { it.date == d.toString() }
                                    val selected = d.toString() == state.selectedDate
                                    Surface(
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        border = if (selected) BorderStroke(1.5.dp, SignatureTangerine) else null,
                                        shape = MaterialTheme.shapes.extraSmall,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clickable { onSelectDate(d.toString()) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                            if (count > 0) {
                                                Text("$count", style = MaterialTheme.typography.labelSmall, color = BrightAmber)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CalendarViewMode.YEARLY -> {
                SectionCard(title = "Year Overview (${anchorDate.year})", subtitle = "Event density by month") {
                    (1..12).chunked(3).forEach { quarter ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            quarter.forEach { month ->
                                val ym = YearMonth.of(anchorDate.year, month)
                                val prefix = "%04d-%02d".format(anchorDate.year, month)
                                val count = filteredEvents.count { it.date.startsWith(prefix) }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .clickable {
                                            onSelectDate(ym.atDay(1).toString())
                                            viewMode = CalendarViewMode.MONTHLY
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(ym.month.name.take(3), style = MaterialTheme.typography.labelLarge)
                                        Text("$count events", style = MaterialTheme.typography.labelSmall, color = if (count > 0) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                SectionCard(
                    title = "${viewMode.label} Events (${filteredEvents.size})",
                    subtitle = "Showing ${activeFilter.label}"
                ) {
                    if (filteredEvents.isEmpty()) {
                        Text("No events scheduled in this range for ${activeFilter.label}.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        filteredEvents.groupBy { it.date }.forEach { (d, items) ->
                            Text(d, style = MaterialTheme.typography.labelLarge, color = SignatureTangerine, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
                            items.forEach { ev ->
                                val accent = when {
                                    ev.isDeadline -> RedStatus
                                    ev.filter == CalendarFilter.FRIENDS -> FriendAccentBlue
                                    ev.filter == CalendarFilter.FITNESS -> MintSuccess
                                    else -> BrightAmber
                                }
                                Surface(
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ev.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${ev.sourceLabel}${if (ev.detail.isNotBlank()) " • ${ev.detail}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "${LifeOsFormulas.formatMinutes(ev.startMinutes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Honest Android calendar sync disclosure
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Note: Optional Android system calendar import is opt-in and never enabled silently. No READ_CALENDAR/WRITE_CALENDAR permissions are requested automatically.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
