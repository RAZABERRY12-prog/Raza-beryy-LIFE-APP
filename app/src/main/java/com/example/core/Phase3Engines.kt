package com.example.core

import com.example.data.model.AcademicSubject
import com.example.data.model.AnnualResolution
import com.example.data.model.BlockStatus
import com.example.data.model.BlockTier
import com.example.data.model.DayLog
import com.example.data.model.FocusCategory
import com.example.data.model.FocusSession
import com.example.data.model.HaradaCell
import com.example.data.model.ScheduleBlock
import com.example.data.model.SharedActivity
import com.example.data.model.SkillEvidence
import com.example.data.model.WorkoutLog
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class PriorityBucket(val label: String) {
    CRITICAL("CRITICAL"),
    IMPORTANT("IMPORTANT"),
    OPTIONAL("OPTIONAL")
}

data class PriorityItem(
    val id: String,
    val title: String,
    val bucket: PriorityBucket,
    val reason: String,
    val timeLabel: String = "",
    val route: String = "routine"
)

data class DomainProgressItem(
    val domain: String,
    val percent: Int,
    val detail: String,
    val route: String
)

data class DailyBriefingSummary(
    val date: String,
    val topThreeTasks: List<String>,
    val upcomingDeadlines: List<String>,
    val freeWindows: List<String>,
    val potentialConflicts: List<String>,
    val preparationNote: String
)

data class EveningSummary(
    val date: String,
    val completedCount: Int,
    val unfinishedTitles: List<String>,
    val achievements: List<String>,
    val tomorrowPriorities: List<String>
)

/**
 * Pure Kotlin engine backing the Universal Command Centre (Module 1).
 * Strictly preserves the no-single-life-score mandate by exposing 6 independent indicators.
 */
object CommandCentreEngine {

    fun classifyPriorities(
        blocks: List<ScheduleBlock>,
        subjects: List<AcademicSubject>,
        resolutions: List<AnnualResolution>,
        selectedDate: String
    ): Map<PriorityBucket, List<PriorityItem>> {
        val today = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
        val critical = mutableListOf<PriorityItem>()
        val important = mutableListOf<PriorityItem>()
        val optional = mutableListOf<PriorityItem>()

        subjects.forEach { sub ->
            val examDate = runCatching { LocalDate.parse(sub.examDate) }.getOrNull()
            if (examDate != null) {
                val days = ChronoUnit.DAYS.between(today, examDate)
                if (days in 0..7) {
                    critical.add(
                        PriorityItem(
                            id = "exam_${sub.id}",
                            title = "${sub.name} Exam",
                            bucket = PriorityBucket.CRITICAL,
                            reason = if (days == 0L) "Exam is today" else "In $days day(s) — high deadline priority",
                            timeLabel = sub.examDate,
                            route = "study"
                        )
                    )
                }
            }
        }

        blocks.filter { it.status == BlockStatus.PENDING.name }.forEach { blk ->
            val item = PriorityItem(
                id = "blk_${blk.id}",
                title = blk.title,
                bucket = when (blk.tier) {
                    BlockTier.MUST.name -> PriorityBucket.CRITICAL
                    BlockTier.SHOULD.name -> PriorityBucket.IMPORTANT
                    else -> PriorityBucket.OPTIONAL
                },
                reason = when (blk.tier) {
                    BlockTier.MUST.name -> "MUST block (60% weight)"
                    BlockTier.SHOULD.name -> "${blk.category} — scheduled commitment"
                    else -> "Optional / recovery / reading"
                },
                timeLabel = "${LifeOsFormulas.formatMinutes(blk.startMinutes)}–${LifeOsFormulas.formatMinutes(blk.endMinutes)}",
                route = when (blk.category) {
                    "Workout" -> "workout"
                    "Study", "College" -> "study"
                    else -> "routine"
                }
            )
            when (item.bucket) {
                PriorityBucket.CRITICAL -> critical.add(item)
                PriorityBucket.IMPORTANT -> important.add(item)
                PriorityBucket.OPTIONAL -> optional.add(item)
            }
        }

        resolutions.filter { it.status == "ACTIVE" && it.progressPercent < 80 }.take(3).forEach { res ->
            important.add(
                PriorityItem(
                    id = "res_${res.id}",
                    title = res.title,
                    bucket = PriorityBucket.IMPORTANT,
                    reason = "Annual goal at ${res.progressPercent}%",
                    timeLabel = res.deadline.ifBlank { "${res.year}" },
                    route = "resolutions"
                )
            )
        }

        return mapOf(
            PriorityBucket.CRITICAL to critical,
            PriorityBucket.IMPORTANT to important,
            PriorityBucket.OPTIONAL to optional
        )
    }

    fun computeSeparateDomainProgress(
        blocks: List<ScheduleBlock>,
        workouts: List<WorkoutLog>,
        haradaCells: List<HaradaCell>,
        skillEvidence: List<SkillEvidence>,
        resolutions: List<AnnualResolution>,
        focusSessions: List<FocusSession>,
        selectedDate: String,
        haradaCheckParser: (String) -> Map<String, String>
    ): List<DomainProgressItem> {
        val today = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
        val weekDates = (0..6).map { today.minusDays(it.toLong()).toString() }.toSet()

        val academicBlocks = blocks.filter { it.category in setOf("College", "Study") }
        val academicPct = if (academicBlocks.isEmpty()) 0 else {
            (academicBlocks.count { it.status == BlockStatus.DONE.name } * 100) / academicBlocks.size
        }

        val weekWorkouts = workouts.count { it.date in weekDates }
        val fitnessPct = ((weekWorkouts.coerceAtMost(4) * 100) / 4)

        val habitCells = haradaCells.filter { it.pillarIndex > 0 && it.cellIndex > 0 }
        val habitDone = habitCells.count {
            val s = haradaCheckParser(it.checksSummary)[selectedDate]
            s == "DONE" || s == "PARTIAL"
        }
        val habitPct = if (habitCells.isEmpty()) 0 else (habitDone * 100) / habitCells.size

        val techFocusMins = focusSessions
            .filter { it.date in weekDates && it.category in setOf(FocusCategory.PROGRAMMING.name, FocusCategory.PROJECT.name) }
            .sumOf { it.actualFocusedSeconds / 60 }
        val techEvidenceCount = skillEvidence.count { it.recordedDate in weekDates }
        val techPct = (((techFocusMins / 30) + techEvidenceCount * 20)).coerceIn(0, 100)

        val activeGoals = resolutions.filter { it.status == "ACTIVE" }
        val goalsPct = if (activeGoals.isEmpty()) 0 else activeGoals.map { it.progressPercent }.average().toInt()

        val routinePct = if (blocks.isEmpty()) 0 else {
            (blocks.count { it.status == BlockStatus.DONE.name } * 100) / blocks.size
        }

        return listOf(
            DomainProgressItem("Academic Progress", academicPct, "${academicBlocks.count { it.status == BlockStatus.DONE.name }}/${academicBlocks.size} blocks", "study"),
            DomainProgressItem("Physical Fitness", fitnessPct, "$weekWorkouts/4 workouts (7d)", "workout"),
            DomainProgressItem("Habit Consistency", habitPct, "$habitDone/${habitCells.size} habits today", "habits"),
            DomainProgressItem("Technical Dev", techPct, "${techFocusMins}m focused • $techEvidenceCount evidence (7d)", "focus"),
            DomainProgressItem("Personal Goals", goalsPct, "${activeGoals.size} active resolution(s)", "resolutions"),
            DomainProgressItem("Overall Daily Routine", routinePct, "${blocks.count { it.status == BlockStatus.DONE.name }}/${blocks.size} blocks", "routine")
        )
    }

    fun buildMorningBriefing(
        blocks: List<ScheduleBlock>,
        subjects: List<AcademicSubject>,
        selectedDate: String,
        commuteMinutes: Int
    ): DailyBriefingSummary {
        val today = runCatching { LocalDate.parse(selectedDate) }.getOrElse { LocalDate.now() }
        val sorted = blocks.sortedBy { it.startMinutes }
        val top3 = sorted
            .filter { it.tier == BlockTier.MUST.name }
            .take(3)
            .map { "${it.title} (${LifeOsFormulas.formatMinutes(it.startMinutes)})" }
            .ifEmpty { listOf("No MUST blocks scheduled yet — add up to 3 core tasks.") }

        val deadlines = subjects.mapNotNull { sub ->
            val d = runCatching { LocalDate.parse(sub.examDate) }.getOrNull() ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, d)
            if (days in 0..14) "${sub.name}: ${sub.examDate} (T-$days)" else null
        }

        val freeWindows = mutableListOf<String>()
        for (i in 0 until sorted.size - 1) {
            val gap = sorted[i + 1].startMinutes - sorted[i].endMinutes
            if (gap >= 30) {
                freeWindows.add("${LifeOsFormulas.formatMinutes(sorted[i].endMinutes)}–${LifeOsFormulas.formatMinutes(sorted[i + 1].startMinutes)} (${gap}m free)")
            }
        }

        val conflicts = mutableListOf<String>()
        for (i in 0 until sorted.size - 1) {
            if (sorted[i + 1].startMinutes < sorted[i].endMinutes) {
                conflicts.add("Overlap: ${sorted[i].title} & ${sorted[i + 1].title}")
            } else if (sorted[i].category == "College" && (sorted[i + 1].startMinutes - sorted[i].endMinutes) < commuteMinutes) {
                conflicts.add("Tight commute buffer before ${sorted[i + 1].title}")
            }
        }

        val prep = when {
            deadlines.isNotEmpty() -> "Exam approaching: start with short active-recall before heavy coding."
            conflicts.isNotEmpty() -> "Resolve ${conflicts.size} timing conflict(s) in Universal Calendar before starting."
            else -> "Protect sleep & breaks; begin with the first MUST block."
        }
        return DailyBriefingSummary(selectedDate, top3, deadlines, freeWindows.take(4), conflicts, prep)
    }

    fun buildEveningSummary(
        blocks: List<ScheduleBlock>,
        focusSessions: List<FocusSession>,
        workouts: List<WorkoutLog>,
        dayLog: DayLog?,
        selectedDate: String
    ): EveningSummary {
        val completed = blocks.count { it.status == BlockStatus.DONE.name }
        val unfinished = blocks.filter { it.status == BlockStatus.PENDING.name }.map { it.title }.take(5)
        val achievements = mutableListOf<String>()
        val focusedToday = focusSessions.filter { it.date == selectedDate && it.completed }.sumOf { it.actualFocusedSeconds / 60 }
        if (focusedToday > 0) achievements.add("${focusedToday}m verified focused work")
        if (workouts.any { it.date == selectedDate }) achievements.add("Workout completed today")
        if (!dayLog?.smallWin.isNullOrBlank()) achievements.add("Win: ${dayLog.smallWin}")
        if (achievements.isEmpty()) achievements.add("No completed achievements logged yet for $selectedDate")

        val tomorrow = unfinished.take(3).ifEmpty { listOf("Carry forward standard 3 MUST blocks") }
        return EveningSummary(selectedDate, completed, unfinished, achievements, tomorrow)
    }
}

data class FocusHistorySummary(
    val periodLabel: String,
    val sessionCount: Int,
    val completedCount: Int,
    val actualFocusedMinutes: Int,
    val elapsedMinutes: Int,
    val totalInterruptions: Int,
    val topDistractionCause: String,
    val completionRatePercent: Int
)

/**
 * Pure Kotlin Focus Studio rules (Module 2):
 * Distinguishes actual focused time from raw elapsed timer time, prevents
 * timer-only XP farming, and protects recovery/sleep duration.
 */
object FocusEngine {

    const val MIN_EVIDENCE_SECONDS = 300 // 5m minimum real focus + written reflection

    fun suggestSafeDurationMinutes(category: FocusCategory, availableFreeMinutes: Int): Int {
        val base = when (category) {
            FocusCategory.PROGRAMMING, FocusCategory.PROJECT -> 50
            FocusCategory.ACADEMIC -> 45
            FocusCategory.READING -> 25
            FocusCategory.LEARNING, FocusCategory.CUSTOM -> 30
        }
        return base.coerceAtMost(availableFreeMinutes.coerceIn(15, 90))
    }

    fun computeEvidenceXp(session: FocusSession): Int {
        if (!session.completed || !session.evidenceVerified) return 0
        if (session.actualFocusedSeconds < MIN_EVIDENCE_SECONDS) return 0
        if (session.reflectionAccomplished.trim().length < 5) return 0
        return when {
            session.actualFocusedSeconds >= 50 * 60 -> 25
            session.actualFocusedSeconds >= 25 * 60 -> 15
            else -> 10
        }
    }

    fun aggregateHistory(sessions: List<FocusSession>, anchorDate: String, daysWindow: Int, label: String): FocusHistorySummary {
        val end = runCatching { LocalDate.parse(anchorDate) }.getOrElse { LocalDate.now() }
        val dates = (0 until daysWindow).map { end.minusDays(it.toLong()).toString() }.toSet()
        val scoped = sessions.filter { it.date in dates }
        val completed = scoped.count { it.completed }
        val causes = scoped
            .flatMap { it.distractionCauses.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val topCause = causes.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: "None logged"
        val rate = if (scoped.isEmpty()) 0 else (completed * 100) / scoped.size
        return FocusHistorySummary(
            periodLabel = label,
            sessionCount = scoped.size,
            completedCount = completed,
            actualFocusedMinutes = scoped.sumOf { it.actualFocusedSeconds } / 60,
            elapsedMinutes = scoped.sumOf { it.elapsedSeconds } / 60,
            totalInterruptions = scoped.sumOf { it.interruptionCount },
            topDistractionCause = topCause,
            completionRatePercent = rate
        )
    }
}

enum class CalendarFilter(val label: String) {
    ALL("All"),
    ACADEMICS("Academics"),
    FITNESS("Fitness"),
    PERSONAL_DEV("Personal Dev"),
    FRIENDS("Friends"),
    DEADLINES("Deadlines"),
    CUSTOM("Custom")
}

data class UnifiedCalendarEvent(
    val id: String,
    val title: String,
    val date: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val filter: CalendarFilter,
    val sourceLabel: String,
    val detail: String,
    val isDeadline: Boolean = false
)

data class CalendarConflictWarning(
    val eventA: UnifiedCalendarEvent,
    val eventB: UnifiedCalendarEvent,
    val reason: String,
    val suggestedSlot: SlotSuggestion?
)

/**
 * Pure Kotlin Universal Calendar projection & conflict engine (Module 5).
 * Reads directly from the single existing scheduling engine + linked modules.
 */
object UniversalCalendarEngine {

    fun projectEvents(
        blocks: List<ScheduleBlock>,
        subjects: List<AcademicSubject>,
        workouts: List<WorkoutLog>,
        resolutions: List<AnnualResolution>,
        sharedActivities: List<SharedActivity>,
        focusSessions: List<FocusSession>,
        dateSet: Set<String>
    ): List<UnifiedCalendarEvent> {
        val out = mutableListOf<UnifiedCalendarEvent>()

        blocks.filter { it.date in dateSet }.forEach { b ->
            val filter = when (b.category) {
                "College", "Study" -> CalendarFilter.ACADEMICS
                "Workout" -> CalendarFilter.FITNESS
                "Reminder" -> CalendarFilter.DEADLINES
                "Reflection", "Growth", "Mind" -> CalendarFilter.PERSONAL_DEV
                else -> CalendarFilter.CUSTOM
            }
            out.add(
                UnifiedCalendarEvent(
                    id = "blk_${b.id}",
                    title = b.title,
                    date = b.date,
                    startMinutes = b.startMinutes,
                    endMinutes = b.endMinutes,
                    filter = filter,
                    sourceLabel = b.category,
                    detail = b.doneMeans
                )
            )
        }

        subjects.filter { it.examDate in dateSet }.forEach { s ->
            out.add(
                UnifiedCalendarEvent(
                    id = "exam_${s.id}",
                    title = "EXAM: ${s.name}",
                    date = s.examDate,
                    startMinutes = 9 * 60,
                    endMinutes = 12 * 60,
                    filter = CalendarFilter.DEADLINES,
                    sourceLabel = "Exam",
                    detail = "Code: ${s.code} • Difficulty ${s.difficulty}/5",
                    isDeadline = true
                )
            )
        }

        resolutions.filter { it.deadline in dateSet && it.status == "ACTIVE" }.forEach { r ->
            out.add(
                UnifiedCalendarEvent(
                    id = "res_${r.id}",
                    title = "Milestone: ${r.title}",
                    date = r.deadline,
                    startMinutes = 20 * 60,
                    endMinutes = 20 * 60 + 30,
                    filter = CalendarFilter.DEADLINES,
                    sourceLabel = "Resolution",
                    detail = "${r.progressPercent}% progress",
                    isDeadline = true
                )
            )
        }

        workouts.filter { it.date in dateSet }.forEach { w ->
            out.add(
                UnifiedCalendarEvent(
                    id = "wo_${w.id}",
                    title = "Logged: ${w.splitName}",
                    date = w.date,
                    startMinutes = 17 * 60,
                    endMinutes = (17 * 60 + w.durationMinutes).coerceAtMost(1439),
                    filter = CalendarFilter.FITNESS,
                    sourceLabel = "Workout Log",
                    detail = "${w.focus} • RPE ${w.rpe}"
                )
            )
        }

        sharedActivities.filter { it.status == "CONFIRMED" && it.date in dateSet }.forEach { sa ->
            out.add(
                UnifiedCalendarEvent(
                    id = "sa_${sa.id}",
                    title = "${sa.title} (Friend)",
                    date = sa.date,
                    startMinutes = sa.startMinutes,
                    endMinutes = sa.endMinutes,
                    filter = CalendarFilter.FRIENDS,
                    sourceLabel = sa.activityType,
                    detail = sa.location.ifBlank { sa.description }
                )
            )
        }

        focusSessions.filter { it.date in dateSet && it.completed }.forEach { fs ->
            out.add(
                UnifiedCalendarEvent(
                    id = "fs_${fs.id}",
                    title = "Focus: ${fs.title}",
                    date = fs.date,
                    startMinutes = 19 * 60,
                    endMinutes = (19 * 60 + (fs.actualFocusedSeconds / 60).coerceAtLeast(15)).coerceAtMost(1439),
                    filter = CalendarFilter.PERSONAL_DEV,
                    sourceLabel = "Focus Studio",
                    detail = "${fs.actualFocusedSeconds / 60}m focused"
                )
            )
        }

        return out.sortedWith(compareBy({ it.date }, { it.startMinutes }))
    }

    fun detectConflicts(
        dayBlocks: List<ScheduleBlock>,
        commuteMinutes: Int,
        studyBreakMinutes: Int,
        recoveryBreakMinutes: Int
    ): List<CalendarConflictWarning> {
        val sorted = dayBlocks.sortedBy { it.startMinutes }
        val warnings = mutableListOf<CalendarConflictWarning>()

        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted[i + 1]
            val gap = b.startMinutes - a.endMinutes
            val reason = when {
                gap < 0 -> "Overlaps by ${-gap}m"
                a.category == "College" && gap < commuteMinutes -> "Insufficient commute time (${gap}m < ${commuteMinutes}m)"
                a.category == "Workout" && gap < recoveryBreakMinutes -> "Short post-workout recovery (${gap}m < ${recoveryBreakMinutes}m)"
                a.category == "Study" && b.category == "Study" && gap < studyBreakMinutes -> "Short study break (${gap}m < ${studyBreakMinutes}m)"
                else -> null
            }
            if (reason != null) {
                val suggested = LifeOsFormulas.suggestNextOpenSlot(
                    blocks = dayBlocks,
                    skippedBlock = b
                )
                warnings.add(
                    CalendarConflictWarning(
                        eventA = UnifiedCalendarEvent(a.id, a.title, a.date, a.startMinutes, a.endMinutes, CalendarFilter.ALL, a.category, a.doneMeans),
                        eventB = UnifiedCalendarEvent(b.id, b.title, b.date, b.startMinutes, b.endMinutes, CalendarFilter.ALL, b.category, b.doneMeans),
                        reason = reason,
                        suggestedSlot = suggested
                    )
                )
            }
        }
        return warnings
    }
}
