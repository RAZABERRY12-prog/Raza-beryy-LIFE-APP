package com.example.core

import com.example.data.model.ExamPrepPlan
import com.example.data.model.ProductivityPattern
import com.example.data.model.ScheduleBlock
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.UnifiedTask
import com.example.data.model.UserProfile
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

data class PlannedTimeSlot(
    val id: String,
    val title: String,
    val category: String,
    val sourceApp: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val isFixed: Boolean,
    val priorityLevel: String,
    val reason: String,
    val linkedTaskId: String = "",
    val isBreak: Boolean = false
)

data class OptimizedDayPlan(
    val date: String,
    val slots: List<PlannedTimeSlot>,
    val unscheduledTasks: List<UnifiedTask>,
    val totalFreeMinutes: Int,
    val totalScheduledMinutes: Int,
    val completionPercent: Int,
    val warnings: List<String>
)

data class ReplanDiff(
    val taskId: String,
    val title: String,
    val oldSlotLabel: String,
    val newSlotLabel: String,
    val reason: String
)

data class ReplanProposal(
    val disruptionLabel: String,
    val updatedPlan: OptimizedDayPlan,
    val diffs: List<ReplanDiff>,
    val fixedPreservedCount: Int
)

data class ExamRevisionBlock(
    val subjectName: String,
    val examDate: String,
    val daysRemaining: Long,
    val suggestedDate: String,
    val durationMinutes: Int,
    val chapterFocus: String,
    val urgency: TaskPriority
)

data class AssistantParsedIntent(
    val intentType: String, // PLAN_DAY | LIST_DEADLINES | ADD_EXAM | MOVE_TASK | MISS_TASK | FIND_FREE_SLOT | CANCEL_TASK | TOMORROW_SUMMARY | EXAM_PLAN | CHAT
    val targetDate: String,
    val extractedTitle: String,
    val extractedTimeMinutes: Int?,
    val extractedDurationMinutes: Int?,
    val summary: String,
    val requiresConfirmation: Boolean
)

data class ProductivitySummary(
    val completionRatePercent: Int,
    val avgDurationRatio: Double,
    val mostPostponedCategory: String,
    val dailyTaskCount: Int,
    val preferredWindowLabel: String,
    val recommendation: String
)

object PriorityEngine {

    fun buildDuplicateKey(title: String, date: String, time: String): String {
        val normTitle = title.lowercase().replace(Regex("[^a-z0-9]"), "").take(48)
        return "${normTitle}_${date.trim()}_${time.trim()}"
    }

    fun isDuplicate(existing: List<UnifiedTask>, candidate: UnifiedTask): Boolean {
        val key = candidate.duplicateKey.ifBlank {
            buildDuplicateKey(candidate.title, candidate.deadlineDate, candidate.deadlineTime)
        }
        return existing.any {
            val eKey = it.duplicateKey.ifBlank { buildDuplicateKey(it.title, it.deadlineDate, it.deadlineTime) }
            eKey == key
        }
    }

    fun calculateScore(task: UnifiedTask, referenceDate: String): Int {
        val ref = runCatching { LocalDate.parse(referenceDate) }.getOrElse { LocalDate.now() }
        val daysToDue = runCatching {
            if (task.deadlineDate.isBlank()) 14L
            else ChronoUnit.DAYS.between(ref, LocalDate.parse(task.deadlineDate))
        }.getOrDefault(14L)

        val deadlinePts = when {
            daysToDue < 0 -> 45
            daysToDue == 0L -> 42
            daysToDue == 1L -> 36
            daysToDue <= 3L -> 28
            daysToDue <= 7L -> 18
            daysToDue <= 14L -> 10
            else -> 4
        }

        val catPts = when (TaskCategory.fromRaw(task.category)) {
            TaskCategory.EXAM -> 26
            TaskCategory.ASSIGNMENT -> 20
            TaskCategory.MEETING -> 20
            TaskCategory.PROJECT -> 16
            TaskCategory.CLASS -> 18
            TaskCategory.STUDY -> 12
            TaskCategory.PERSONAL -> 6
            TaskCategory.BREAK -> 0
        }

        val importancePts = (task.userImportance.coerceIn(1, 5) * 4)
        val workloadPts = if (task.estimatedMinutes >= 90 && daysToDue <= 3L) 9 else if (task.estimatedMinutes >= 60) 5 else 2
        val depPts = if (task.dependsOnTaskId.isNotBlank()) 4 else 0

        return (deadlinePts + catPts + importancePts + workloadPts + depPts).coerceIn(0, 100)
    }

    fun rankLevel(score: Int): TaskPriority = when {
        score >= 78 -> TaskPriority.CRITICAL
        score >= 58 -> TaskPriority.HIGH
        score >= 34 -> TaskPriority.MEDIUM
        else -> TaskPriority.LOW
    }

    fun recalculate(task: UnifiedTask, referenceDate: String): UnifiedTask {
        val score = calculateScore(task, referenceDate)
        val level = if (task.priorityOverride) {
            TaskPriority.fromRaw(task.priorityLevel)
        } else {
            rankLevel(score)
        }
        return task.copy(
            priorityScore = score,
            priorityLevel = level.name,
            duplicateKey = task.duplicateKey.ifBlank { buildDuplicateKey(task.title, task.deadlineDate, task.deadlineTime) }
        )
    }

    fun recalculateAll(tasks: List<UnifiedTask>, referenceDate: String): List<UnifiedTask> =
        tasks.map { recalculate(it, referenceDate) }
            .sortedWith(
                compareByDescending<UnifiedTask> { TaskPriority.fromRaw(it.priorityLevel).rank }
                    .thenByDescending { it.priorityScore }
                    .thenBy { it.deadlineDate.ifBlank { "9999-12-31" } }
            )
}

object AiDailySchedulerEngine {

    fun buildOptimizedDay(
        date: String,
        profile: UserProfile,
        existingRoutineBlocks: List<ScheduleBlock>,
        tasks: List<UnifiedTask>,
        pattern: ProductivityPattern
    ): OptimizedDayPlan {
        val wakeMin = profile.wakeTimeMinutes.coerceIn(300, 600)
        val bedMin = profile.bedTimeMinutes.coerceIn(wakeMin + 600, 1410)
        val breakLen = if (pattern.trackingEnabled) pattern.preferredBreakMinutes.coerceIn(10, 30) else 15
        val ratio = if (pattern.trackingEnabled) pattern.actualToEstimatedRatio.coerceIn(0.8, 2.0) else 1.0

        val slots = mutableListOf<PlannedTimeSlot>()
        val warnings = mutableListOf<String>()

        // 1. Lock ALL fixed routine blocks (college, sleep-boundary, confirmed lectures, exams)
        existingRoutineBlocks
            .filter { it.date == date && (it.category == "COLLEGE" || it.category == "EXAM" || it.category == "SLEEP" || it.tier == "MUST" && it.category == "MEAL") }
            .forEach { b ->
                slots += PlannedTimeSlot(
                    id = "fix_blk_${b.id}",
                    title = b.title,
                    category = b.category,
                    sourceApp = "ROUTINE",
                    startMinutes = b.startMinutes,
                    endMinutes = b.endMinutes,
                    isFixed = true,
                    priorityLevel = TaskPriority.CRITICAL.name,
                    reason = "Fixed commitment — preserved automatically"
                )
            }

        // 2. Lock ALL confirmed fixed UnifiedTasks for today
        val fixedTasks = tasks.filter { it.confirmed && it.isFixed && it.status != "COMPLETED" && (it.deadlineDate == date || it.assignedDate == date) }
        fixedTasks.forEach { t ->
            val start = (parseHhMmOrNull(t.deadlineTime) ?: t.assignedStartMinutes.takeIf { it >= 0 } ?: (9 * 60)).coerceIn(0, 1425)
            val dur = t.estimatedMinutes.coerceIn(15, 240)
            val end = (start + dur).coerceAtMost(1440)
            slots += PlannedTimeSlot(
                id = "fix_task_${t.id}",
                title = t.title,
                category = t.category,
                sourceApp = t.sourceApp,
                startMinutes = start,
                endMinutes = end,
                isFixed = true,
                priorityLevel = t.priorityLevel,
                reason = "Confirmed fixed ${t.category.lowercase()} — never moved automatically",
                linkedTaskId = t.id
            )
            // Add preparation buffer before exams or important meetings when possible
            if (t.category == TaskCategory.EXAM.name || t.category == TaskCategory.MEETING.name) {
                val prepDur = 30
                val prepStart = (start - prepDur).coerceAtLeast(wakeMin)
                if (prepStart + 15 <= start && slots.none { it.startMinutes < start && it.endMinutes > prepStart }) {
                    slots += PlannedTimeSlot(
                        id = "prep_${t.id}",
                        title = "Prep: ${t.title}",
                        category = TaskCategory.STUDY.name,
                        sourceApp = "AI_SCHEDULER",
                        startMinutes = prepStart,
                        endMinutes = start,
                        isFixed = false,
                        priorityLevel = TaskPriority.HIGH.name,
                        reason = "Preparation buffer reserved before ${t.category.lowercase()}",
                        linkedTaskId = t.id
                    )
                }
            }
        }

        // Check fixed-to-fixed overlaps honestly
        val sortedFixed = slots.sortedBy { it.startMinutes }
        for (i in 0 until sortedFixed.lastIndex) {
            if (sortedFixed[i + 1].startMinutes < sortedFixed[i].endMinutes) {
                warnings += "Conflict between fixed items '${sortedFixed[i].title}' and '${sortedFixed[i + 1].title}'."
            }
        }

        // 3. Calculate free windows between wakeMin and bedMin
        fun freeWindows(): List<Pair<Int, Int>> {
            val occupied = slots.sortedBy { it.startMinutes }
            val windows = mutableListOf<Pair<Int, Int>>()
            var cursor = wakeMin
            occupied.forEach { s ->
                if (s.startMinutes > cursor) windows += cursor to s.startMinutes
                if (s.endMinutes > cursor) cursor = s.endMinutes
            }
            if (cursor < bedMin) windows += cursor to bedMin
            return windows.filter { (st, en) -> en - st >= 20 }
        }

        // 4. Rank flexible confirmed tasks and allocate into best windows with breaks
        val flexibleTasks = PriorityEngine.recalculateAll(
            tasks.filter { it.confirmed && !it.isFixed && it.status !in listOf("COMPLETED", "NEEDS_CONFIRMATION") },
            date
        )

        val unscheduled = mutableListOf<UnifiedTask>()
        val usedFlexibleIds = mutableSetOf<String>()

        flexibleTasks.forEach { task ->
            val adaptedDuration = ceil(task.estimatedMinutes * ratio).toInt().coerceIn(20, 180)
            val windows = freeWindows()
            // Prefer user's productive study window for Study/Assignment/Project when possible
            val isCognitive = task.category in setOf(TaskCategory.STUDY.name, TaskCategory.ASSIGNMENT.name, TaskCategory.PROJECT.name, TaskCategory.EXAM.name)
            val preferred = if (isCognitive && pattern.trackingEnabled) {
                windows.firstOrNull { (st, en) ->
                    val overlapStart = maxOf(st, pattern.preferredStudyStartMin)
                    val overlapEnd = minOf(en, pattern.preferredStudyEndMin)
                    overlapEnd - overlapStart >= adaptedDuration
                }
            } else null

            val chosenWindow = preferred ?: windows.firstOrNull { (st, en) -> en - st >= adaptedDuration }
            if (chosenWindow != null) {
                val start = if (preferred != null) maxOf(chosenWindow.first, pattern.preferredStudyStartMin) else chosenWindow.first
                val end = (start + adaptedDuration).coerceAtMost(bedMin)
                val why = buildString {
                    append("${task.priorityLevel} priority (score ${task.priorityScore})")
                    if (task.deadlineDate.isNotBlank()) append(" • due ${task.deadlineDate}")
                    if (ratio > 1.05 && pattern.trackingEnabled) append(" • +${((ratio - 1.0) * 100).roundToInt()}% learned buffer")
                }
                slots += PlannedTimeSlot(
                    id = "flex_${task.id}",
                    title = task.title,
                    category = task.category,
                    sourceApp = task.sourceApp,
                    startMinutes = start,
                    endMinutes = end,
                    isFixed = false,
                    priorityLevel = task.priorityLevel,
                    reason = why,
                    linkedTaskId = task.id
                )
                usedFlexibleIds += task.id

                // Insert rest break after cognitive block if room allows
                if (end + breakLen <= chosenWindow.second && isCognitive) {
                    slots += PlannedTimeSlot(
                        id = "brk_${task.id}",
                        title = "Rest & Refresh Break",
                        category = TaskCategory.BREAK.name,
                        sourceApp = "AI_SCHEDULER",
                        startMinutes = end,
                        endMinutes = end + breakLen,
                        isFixed = false,
                        priorityLevel = TaskPriority.LOW.name,
                        reason = "Avoids unrealistic back-to-back scheduling",
                        isBreak = true
                    )
                }
            } else {
                unscheduled += task
            }
        }

        val finalSlots = slots.sortedBy { it.startMinutes }
        val totalScheduled = finalSlots.filterNot { it.isBreak }.sumOf { (it.endMinutes - it.startMinutes).coerceAtLeast(0) }
        val totalFree = freeWindows().sumOf { (st, en) -> (en - st).coerceAtLeast(0) }
        val relevantToday = tasks.filter { it.confirmed && (it.deadlineDate == date || it.assignedDate == date || it.id in usedFlexibleIds) }
        val doneCount = relevantToday.count { it.status == "COMPLETED" }
        val pct = if (relevantToday.isEmpty()) 0 else ((doneCount.toDouble() / relevantToday.size) * 100.0).roundToInt()

        if (unscheduled.isNotEmpty()) {
            warnings += "${unscheduled.size} flexible task(s) did not fit today and need tomorrow or shorter estimates."
        }

        return OptimizedDayPlan(
            date = date,
            slots = finalSlots,
            unscheduledTasks = unscheduled,
            totalFreeMinutes = totalFree,
            totalScheduledMinutes = totalScheduled,
            completionPercent = pct,
            warnings = warnings
        )
    }

    private fun parseHhMmOrNull(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}

object AdaptiveReplannerEngine {

    fun proposeReplan(
        disruptionLabel: String,
        date: String,
        profile: UserProfile,
        existingRoutineBlocks: List<ScheduleBlock>,
        oldPlan: OptimizedDayPlan,
        updatedTasks: List<UnifiedTask>,
        pattern: ProductivityPattern
    ): ReplanProposal {
        val newPlan = AiDailySchedulerEngine.buildOptimizedDay(
            date = date,
            profile = profile,
            existingRoutineBlocks = existingRoutineBlocks,
            tasks = updatedTasks,
            pattern = pattern
        )
        val diffs = mutableListOf<ReplanDiff>()
        val oldByTask = oldPlan.slots.filter { it.linkedTaskId.isNotBlank() && !it.id.startsWith("prep_") }.associateBy { it.linkedTaskId }
        val newByTask = newPlan.slots.filter { it.linkedTaskId.isNotBlank() && !it.id.startsWith("prep_") }.associateBy { it.linkedTaskId }

        (oldByTask.keys + newByTask.keys).forEach { taskId ->
            val oldSlot = oldByTask[taskId]
            val newSlot = newByTask[taskId]
            if (oldSlot?.startMinutes != newSlot?.startMinutes || oldSlot?.endMinutes != newSlot?.endMinutes) {
                val title = newSlot?.title ?: oldSlot?.title ?: "Task"
                val oldLbl = oldSlot?.let { "${LifeOsFormulas.formatMinutes(it.startMinutes)}–${LifeOsFormulas.formatMinutes(it.endMinutes)}" } ?: "Unscheduled"
                val newLbl = newSlot?.let { "${LifeOsFormulas.formatMinutes(it.startMinutes)}–${LifeOsFormulas.formatMinutes(it.endMinutes)}" } ?: "Moved to next day"
                diffs += ReplanDiff(taskId, title, oldLbl, newLbl, disruptionLabel)
            }
        }
        return ReplanProposal(
            disruptionLabel = disruptionLabel,
            updatedPlan = newPlan,
            diffs = diffs,
            fixedPreservedCount = newPlan.slots.count { it.isFixed }
        )
    }
}

object MissedTaskRecoveryEngine {

    fun suggestRecoverySlot(
        missedTask: UnifiedTask,
        todayDate: String,
        todayPlan: OptimizedDayPlan,
        bedMinutes: Int = 22 * 60 + 30
    ): Pair<String, Int>? {
        val needed = missedTask.estimatedMinutes.coerceIn(15, 180)
        // Try remaining open gap today
        val sorted = todayPlan.slots.sortedBy { it.startMinutes }
        for (i in 0 until sorted.lastIndex) {
            val gapStart = sorted[i].endMinutes + 10
            val gapEnd = sorted[i + 1].startMinutes
            if (gapEnd - gapStart >= needed) {
                return todayDate to gapStart
            }
        }
        val lastEnd = (sorted.lastOrNull()?.endMinutes ?: (17 * 60)) + 15
        if (bedMinutes - lastEnd >= needed) {
            return todayDate to lastEnd
        }
        val tomorrow = runCatching { LocalDate.parse(todayDate).plusDays(1).toString() }.getOrElse { todayDate }
        return tomorrow to (17 * 60)
    }
}

object ExamPrepIntelligenceEngine {

    fun generateRevisionSchedule(
        exams: List<ExamPrepPlan>,
        todayDate: String,
        dailyStudyMinutes: Int = 120
    ): List<ExamRevisionBlock> {
        val today = runCatching { LocalDate.parse(todayDate) }.getOrElse { LocalDate.now() }
        val activeExams = exams.mapNotNull { exam ->
            val d = runCatching { LocalDate.parse(exam.examDate) }.getOrNull() ?: return@mapNotNull null
            val daysLeft = ChronoUnit.DAYS.between(today, d)
            if (daysLeft < 0) null else exam to daysLeft
        }.sortedBy { it.second }

        if (activeExams.isEmpty()) return emptyList()

        val blocks = mutableListOf<ExamRevisionBlock>()
        val perDayBudget = dailyStudyMinutes.coerceIn(45, 360)

        for (dayOffset in 0L..6L) {
            val planDate = today.plusDays(dayOffset).toString()
            var remaining = perDayBudget
            activeExams.forEach { (exam, daysLeftAtStart) ->
                val remainingDaysForExam = daysLeftAtStart - dayOffset
                if (remainingDaysForExam >= 0 && remaining >= 30) {
                    val allChapters = exam.syllabusChaptersCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    val doneChapters = exam.completedChaptersCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                    val pendingChapters = allChapters.filterNot { it in doneChapters }
                    val chapterLabel = if (pendingChapters.isNotEmpty()) {
                        pendingChapters[(dayOffset.toInt()) % pendingChapters.size]
                    } else if (remainingDaysForExam <= 2) {
                        "Full Mock Paper & Timed Revision"
                    } else {
                        "Core Concepts & Error Review"
                    }
                    val urgency = when {
                        remainingDaysForExam <= 2 -> TaskPriority.CRITICAL
                        remainingDaysForExam <= 5 -> TaskPriority.HIGH
                        remainingDaysForExam <= 10 -> TaskPriority.MEDIUM
                        else -> TaskPriority.LOW
                    }
                    val alloc = when (urgency) {
                        TaskPriority.CRITICAL -> minOf(remaining, 75)
                        TaskPriority.HIGH -> minOf(remaining, 60)
                        else -> minOf(remaining, 45)
                    }
                    blocks += ExamRevisionBlock(
                        subjectName = exam.subjectName,
                        examDate = exam.examDate,
                        daysRemaining = remainingDaysForExam,
                        suggestedDate = planDate,
                        durationMinutes = alloc,
                        chapterFocus = chapterLabel,
                        urgency = urgency
                    )
                    remaining -= alloc
                }
            }
        }
        return blocks
    }
}

object ProductivityPatternEngine {

    fun summarize(tasks: List<UnifiedTask>, pattern: ProductivityPattern): ProductivitySummary {
        val completed = tasks.filter { it.status == "COMPLETED" }
        val postponed = tasks.filter { it.status == "MISSED" }
        val totalTrackable = completed.size + postponed.size + tasks.count { it.status == "PENDING" }
        val pct = if (totalTrackable == 0) 0 else ((completed.size.toDouble() / totalTrackable) * 100.0).roundToInt()

        val timedCompleted = completed.filter { it.actualMinutes > 0 && it.estimatedMinutes > 0 }
        val ratio = if (timedCompleted.isEmpty()) pattern.actualToEstimatedRatio else {
            (timedCompleted.sumOf { it.actualMinutes.toDouble() / it.estimatedMinutes } / timedCompleted.size)
                .coerceIn(0.6, 2.5)
        }

        val mostPostponed = postponed
            .groupingBy { it.category }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: "None"

        val startLbl = LifeOsFormulas.formatMinutes(pattern.preferredStudyStartMin)
        val endLbl = LifeOsFormulas.formatMinutes(pattern.preferredStudyEndMin)
        val rec = when {
            !pattern.trackingEnabled -> "Productivity learning is paused per your privacy setting."
            timedCompleted.isEmpty() -> "Log actual completion times on a few tasks to calibrate duration estimates."
            ratio > 1.2 -> "Tasks take ~${((ratio - 1.0) * 100).roundToInt()}% longer than estimated — future slots add buffer automatically."
            else -> "Your time estimates are well calibrated (${String.format("%.2f", ratio)}x actual/estimated)."
        }

        return ProductivitySummary(
            completionRatePercent = pct,
            avgDurationRatio = ratio,
            mostPostponedCategory = mostPostponed,
            dailyTaskCount = tasks.count { it.confirmed },
            preferredWindowLabel = "$startLbl–$endLbl",
            recommendation = rec
        )
    }
}

object AssistantIntentParser {

    fun parseOffline(command: String, todayDate: String): AssistantParsedIntent {
        val lower = command.trim().lowercase()
        val tomorrow = runCatching { LocalDate.parse(todayDate).plusDays(1).toString() }.getOrElse { todayDate }
        val nextMonday = runCatching {
            val d = LocalDate.parse(todayDate)
            var cursor = d.plusDays(1)
            while (cursor.dayOfWeek.value != 1) cursor = cursor.plusDays(1)
            cursor.toString()
        }.getOrElse { tomorrow }

        val timeMatch = Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b").find(lower)
        val parsedMinutes = timeMatch?.let { m ->
            var h = m.groupValues[1].toIntOrNull() ?: return@let null
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val ampm = m.groupValues[3]
            if (ampm == "pm" && h in 1..11) h += 12
            if (ampm == "am" && h == 12) h = 0
            if (h in 0..23 && min in 0..59) h * 60 + min else null
        }

        return when {
            "exam" in lower && ("next monday" in lower || "add" in lower || "have" in lower) -> {
                val target = if ("next monday" in lower) nextMonday else if ("tomorrow" in lower) tomorrow else todayDate
                AssistantParsedIntent(
                    intentType = "ADD_EXAM",
                    targetDate = target,
                    extractedTitle = command.trim().take(80),
                    extractedTimeMinutes = parsedMinutes ?: (9 * 60),
                    extractedDurationMinutes = 120,
                    summary = "Proposal: Add exam event on $target and generate prep blocks. Please confirm before saving.",
                    requiresConfirmation = true
                )
            }
            "deadline" in lower || "this week" in lower -> AssistantParsedIntent(
                intentType = "LIST_DEADLINES",
                targetDate = todayDate,
                extractedTitle = "",
                extractedTimeMinutes = null,
                extractedDurationMinutes = null,
                summary = "Showing upcoming deadlines for the next 7 days.",
                requiresConfirmation = false
            )
            "tomorrow" in lower && ("summary" in lower || "schedule" in lower) -> AssistantParsedIntent(
                intentType = "TOMORROW_SUMMARY",
                targetDate = tomorrow,
                extractedTitle = "",
                extractedTimeMinutes = null,
                extractedDurationMinutes = null,
                summary = "Summarizing scheduled commitments for $tomorrow.",
                requiresConfirmation = false
            )
            "revision" in lower && "exam" in lower -> AssistantParsedIntent(
                intentType = "EXAM_PLAN",
                targetDate = todayDate,
                extractedTitle = "",
                extractedTimeMinutes = null,
                extractedDurationMinutes = null,
                summary = "Opening your Exam Preparation Intelligence revision timetable.",
                requiresConfirmation = false
            )
            "cancel" in lower || "remove" in lower -> AssistantParsedIntent(
                intentType = "CANCEL_TASK",
                targetDate = todayDate,
                extractedTitle = command.trim(),
                extractedTimeMinutes = parsedMinutes,
                extractedDurationMinutes = null,
                summary = "Proposal: Cancel matching flexible session. Fixed classes/exams require manual editing.",
                requiresConfirmation = true
            )
            "couldn't complete" in lower || "missed" in lower || "incomplete" in lower -> AssistantParsedIntent(
                intentType = "MISS_TASK",
                targetDate = todayDate,
                extractedTitle = command.trim(),
                extractedTimeMinutes = null,
                extractedDurationMinutes = null,
                summary = "Proposal: Run Missed-Task Recovery to find the next available slot.",
                requiresConfirmation = true
            )
            "move" in lower || "evening" in lower || "reschedule" in lower -> AssistantParsedIntent(
                intentType = "MOVE_TASK",
                targetDate = if ("tomorrow" in lower) tomorrow else todayDate,
                extractedTitle = command.trim(),
                extractedTimeMinutes = parsedMinutes ?: if ("evening" in lower) 18 * 60 else null,
                extractedDurationMinutes = null,
                summary = "Proposal: Shift flexible study task to the requested window. Confirm to apply.",
                requiresConfirmation = true
            )
            "find two hours" in lower || "2 hours" in lower || "free afternoon" in lower -> AssistantParsedIntent(
                intentType = "FIND_FREE_SLOT",
                targetDate = if ("tomorrow" in lower) tomorrow else todayDate,
                extractedTitle = "Focused Study Block",
                extractedTimeMinutes = parsedMinutes,
                extractedDurationMinutes = 120,
                summary = "Proposal: Reserve a 2-hour flexible focus block in your next open window.",
                requiresConfirmation = true
            )
            "plan my day" in lower || "what should i complete" in lower || "organize" in lower -> AssistantParsedIntent(
                intentType = "PLAN_DAY",
                targetDate = todayDate,
                extractedTitle = "",
                extractedTimeMinutes = null,
                extractedDurationMinutes = null,
                summary = "Generating optimized MY DAY plan preserving all fixed commitments.",
                requiresConfirmation = false
            )
            else -> AssistantParsedIntent(
                intentType = "CHAT",
                targetDate = todayDate,
                extractedTitle = command.trim(),
                extractedTimeMinutes = parsedMinutes,
                extractedDurationMinutes = null,
                summary = "I can plan your day, find free study slots, list deadlines, add exams, or recover missed tasks.",
                requiresConfirmation = false
            )
        }
    }
}
