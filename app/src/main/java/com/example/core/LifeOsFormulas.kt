package com.example.core

import com.example.data.model.AcademicSubject
import com.example.data.model.BlockStatus
import com.example.data.model.BlockTier
import com.example.data.model.DayLog
import com.example.data.model.HerRecord
import com.example.data.model.OperationalMode
import com.example.data.model.ScheduleBlock
import com.example.data.model.UserProfile
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

enum class SpecialWeekMode(val label: String, val guidance: String) {
    NONE("Standard Week", "Normal balanced college & personal schedule"),
    EXAM_WEEK("Exam Week (T-7)", "Academic 90–120m, Tech 20m, pause mind/comm, 20m walk/mobility, sleep unchanged"),
    ASSIGNMENT_DUE("Assignment / Lab Due", "Tech block converts into focused assignment/lab delivery; protect sleep"),
    ILLNESS_FAMILY("Illness / Family Pause", "Pause all non-essential blocks except hydration, meals, and sleep"),
    BURNOUT_RECOVERY("Burnout Recovery", "1 full Rest Day + 3 Minimum Days (~55m) — zero guilt")
}

enum class ScoreBand(val label: String) {
    GREEN("Green (On Track)"),
    AMBER("Amber (Steady / Adjust)"),
    RED("Red (Recovery Mode)")
}

enum class XpActionType(val delta: Int, val label: String) {
    DAILY_ROUTINE_BLOCK(10, "Daily Routine block"),
    STUDY_TECH_SESSION(20, "Study / Tech Skill session"),
    WORKOUT_COMPLETED(25, "Workout session"),
    HARADA_DONE(10, "Harada Habit done"),
    HARADA_PARTIAL(5, "Harada 2-min fallback"),
    FULL_DAY_STREAK_BONUS(30, "Full-day streak bonus (3+ tasks)")
}

data class SlotSuggestion(
    val startMinutes: Int,
    val endMinutes: Int,
    val reason: String
)

data class GapRecoveryGuidance(
    val gapDays: Int,
    val title: String,
    val prescription: String
)

object LifeOsFormulas {

    /**
     * Exact Formula (Section 14):
     * Day Score = 100 * (0.6 * MUST_done / MUST_total + 0.3 * SHOULD_done / SHOULD_total + 0.1 * OPT_done / OPT_total)
     * Min Day = IF full minimum day completed, score = MAX(score, 50)
     * Paused Day = Excluded from ALL calculations (returns null)
     * Matches Sheets ColJ:
     * =IF(I2="Y","",MAX(IF(H2="Y",50,0),IF(C2=0,0,100*(0.6*B2/C2+0.3*IF(E2=0,0,D2/E2)+0.1*IF(G2=0,0,F2/G2)))))
     */
    fun computeDayScore(
        mustDone: Int,
        mustTotal: Int,
        shouldDone: Int,
        shouldTotal: Int,
        optDone: Int,
        optTotal: Int,
        minDayCompleted: Boolean,
        pausedDay: Boolean
    ): Double? {
        if (pausedDay) return null
        val raw = if (mustTotal <= 0) {
            0.0
        } else {
            val mustRatio = (mustDone.coerceIn(0, mustTotal).toDouble() / mustTotal)
            val shouldRatio = if (shouldTotal <= 0) 0.0 else (shouldDone.coerceIn(0, shouldTotal).toDouble() / shouldTotal)
            val optRatio = if (optTotal <= 0) 0.0 else (optDone.coerceIn(0, optTotal).toDouble() / optTotal)
            100.0 * (0.6 * mustRatio + 0.3 * shouldRatio + 0.1 * optRatio)
        }
        val minFloor = if (minDayCompleted) 50.0 else 0.0
        return max(minFloor, raw).coerceIn(0.0, 100.0)
    }

    /**
     * Valid Day = (MUST_done / MUST_total >= 0.8) OR (Minimum Day completed).
     * Paused days return false and are excluded from denominator.
     */
    fun isValidDay(
        mustDone: Int,
        mustTotal: Int,
        minDayCompleted: Boolean,
        pausedDay: Boolean
    ): Boolean {
        if (pausedDay) return false
        if (minDayCompleted) return true
        if (mustTotal <= 0) return false
        return (mustDone.toDouble() / mustTotal.toDouble()) >= 0.8
    }

    /**
     * Weekly Consistency = valid_days_in_last_7 / non_paused_days_in_last_7
     */
    fun computeWeeklyConsistency(last7Days: List<DayLog>): Double {
        val nonPaused = last7Days.filter { !it.pausedDay }
        if (nonPaused.isEmpty()) return 0.0
        val validCount = nonPaused.count { it.validDay }
        return (validCount.toDouble() / nonPaused.size.toDouble()).coerceIn(0.0, 1.0)
    }

    /**
     * Momentum = average of last 14 non-paused day scores (missed day = 0).
     * Input expects up to 14 daily records (with missing/missed days represented as 0 score or omitted).
     * If `expectedNonPausedWindowDays` is provided (e.g. 14 - pausedCount), missed days count as 0.0.
     */
    fun computeMomentum(last14Days: List<DayLog>, windowSize: Int = 14): Double {
        val pausedCount = last14Days.count { it.pausedDay }
        val nonPausedDenominator = (windowSize - pausedCount).coerceAtLeast(0)
        if (nonPausedDenominator == 0) return 0.0
        val sumScores = last14Days
            .filter { !it.pausedDay }
            .sumOf { log ->
                computeDayScore(
                    mustDone = log.mustDone,
                    mustTotal = log.mustTotal,
                    shouldDone = log.shouldDone,
                    shouldTotal = log.shouldTotal,
                    optDone = log.optDone,
                    optTotal = log.optTotal,
                    minDayCompleted = log.minDayCompleted,
                    pausedDay = false
                ) ?: 0.0
            }
        return (sumScores / nonPausedDenominator.toDouble()).coerceIn(0.0, 100.0)
    }

    fun scoreBand(score: Double): ScoreBand = when {
        score >= 70.0 -> ScoreBand.GREEN
        score >= 50.0 -> ScoreBand.AMBER
        else -> ScoreBand.RED
    }

    /**
     * Staleness = No evidence for 60 days marks skill "Stale" (visible, non-punitive).
     */
    fun isSkillStale(lastEvidenceIsoDate: String, referenceIsoDate: String = LocalDate.now().toString()): Boolean {
        return try {
            val last = LocalDate.parse(lastEvidenceIsoDate)
            val ref = LocalDate.parse(referenceIsoDate)
            ChronoUnit.DAYS.between(last, ref) >= 60L
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Spaced Rev = Pass (>= 4) advances interval (D1 -> D3 -> D7 -> D14 -> D30); Fail (<= 3) resets to Day 1.
     */
    fun nextSpacedInterval(currentIntervalDays: Int, score: Int): Int {
        if (score <= 3) return 1
        return when {
            currentIntervalDays < 3 -> 3
            currentIntervalDays < 7 -> 7
            currentIntervalDays < 14 -> 14
            else -> 30
        }
    }

    /**
     * Gap responses (Section 14):
     * 1 day (resume), 2-3 days (2 min days + 2 @ 60%), 4-7 days (3 min days + 3 @ 60-70%), >7 days (reset week)
     */
    fun computeGapRecoveryPlan(gapDays: Int): GapRecoveryGuidance = when {
        gapDays <= 1 -> GapRecoveryGuidance(1, "1-Day Gap: Clean Resume", "Resume normal Standard schedule immediately without catching up missed boxes.")
        gapDays in 2..3 -> GapRecoveryGuidance(gapDays, "2–3 Day Gap: Gentle Ramp", "Run 2 Minimum Days (~55m), then 2 days at 60% load before returning to Standard.")
        gapDays in 4..7 -> GapRecoveryGuidance(gapDays, "4–7 Day Gap: Stabilize", "Run 3 Minimum Days (~55m), then 3 days at 60–70% load. Protect 7.5h sleep.")
        else -> GapRecoveryGuidance(gapDays, ">7 Day Gap: Reset Week", "Archive prior week cleanly without guilt and start a fresh Reset Week with 3 MUSTs/day.")
    }

    /**
     * RAZABERRY HER Guarantee (Section 11):
     * "Never count skipped workouts/study during logged period days against streaks."
     */
    fun isLoggedPeriodDate(dateStr: String, herRecords: List<HerRecord>): Boolean {
        val target = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return false
        return herRecords.filter { it.recordType == "PERIOD_LOG" && it.herEnabled }.any { rec ->
            val start = runCatching { LocalDate.parse(rec.date) }.getOrNull() ?: return@any false
            val explicitEnd = runCatching { LocalDate.parse(rec.endDate) }.getOrNull()
            val end = explicitEnd ?: start.plusDays((rec.periodDuration.coerceIn(1, 15) - 1).toLong())
            !target.isBefore(start) && !target.isAfter(end)
        }
    }

    /**
     * Computes consecutive valid-day streak while excluding Planned Pause days AND
     * protecting logged RAZABERRY HER period days from breaking the streak.
     */
    fun computeProtectedStreak(
        logs: List<DayLog>,
        latestLog: DayLog? = null,
        herRecords: List<HerRecord> = emptyList()
    ): Int {
        val merged = if (latestLog != null) {
            (logs.filter { it.date != latestLog.date } + latestLog)
        } else {
            logs
        }.sortedByDescending { it.date }
        var streak = 0
        for (l in merged) {
            if (l.pausedDay) continue
            if (l.validDay) {
                streak++
            } else if (isLoggedPeriodDate(l.date, herRecords)) {
                // Protected period day: never penalizes or resets the streak
                continue
            } else {
                break
            }
        }
        return streak
    }

    /**
     * Anti-Farming XP Calculation:
     * Checking adds exact XP; unchecking subtracts exact awarded XP immediately.
     * Full-day streak bonus (+30 XP) triggers once when 3+ tasks are DONE and reverses if <3.
     */
    fun computeXpAdjustment(
        action: XpActionType,
        checking: Boolean,
        previousDoneCount: Int,
        newDoneCount: Int,
        streakBonusAlreadyGranted: Boolean
    ): Pair<Int, Boolean> {
        val baseDelta = if (checking) action.delta else -action.delta
        return when {
            !streakBonusAlreadyGranted && newDoneCount >= 3 -> (baseDelta + XpActionType.FULL_DAY_STREAK_BONUS.delta) to true
            streakBonusAlreadyGranted && newDoneCount < 3 -> (baseDelta - XpActionType.FULL_DAY_STREAK_BONUS.delta) to false
            else -> baseDelta to streakBonusAlreadyGranted
        }
    }

    /**
     * Non-punitive Skip/Reschedule: Finds the next open time slot without shifting the whole day or penalizing consistency.
     */
    fun suggestNextOpenSlot(
        blocks: List<ScheduleBlock>,
        skippedBlock: ScheduleBlock,
        bedTimeMinutes: Int = 22 * 60 + 45
    ): SlotSuggestion? {
        val duration = (skippedBlock.endMinutes - skippedBlock.startMinutes).coerceAtLeast(15)
        val sorted = blocks
            .filter { it.id != skippedBlock.id && it.status != BlockStatus.SKIPPED.name }
            .sortedBy { it.startMinutes }

        var candidateStart = max(skippedBlock.endMinutes + 10, skippedBlock.startMinutes + 30)
        for (block in sorted) {
            if (block.endMinutes <= candidateStart) continue
            if (candidateStart + duration <= block.startMinutes) {
                return SlotSuggestion(
                    startMinutes = candidateStart,
                    endMinutes = candidateStart + duration,
                    reason = "Open gap before ${block.title} (${formatMinutes(block.startMinutes)})"
                )
            }
            candidateStart = max(candidateStart, block.endMinutes + 10)
        }
        if (candidateStart + duration <= bedTimeMinutes) {
            return SlotSuggestion(
                startMinutes = candidateStart,
                endMinutes = candidateStart + duration,
                reason = "Open evening buffer before sleep (${formatMinutes(bedTimeMinutes)})"
            )
        }
        // Fallback 1: Find largest open evening gap >= 20m after skipped block for "Resume Small"
        var scan = max(skippedBlock.endMinutes + 10, skippedBlock.startMinutes + 30)
        for (block in sorted) {
            if (block.endMinutes <= scan) continue
            if (block.startMinutes - scan >= 20 && block.startMinutes <= bedTimeMinutes) {
                return SlotSuggestion(
                    startMinutes = scan,
                    endMinutes = block.startMinutes,
                    reason = "Compact recovery window before ${block.title}"
                )
            }
            scan = max(scan, block.endMinutes + 10)
        }
        // Fallback 2: Next-day morning open slot
        val nextMorningStart = 7 * 60 + 15
        return SlotSuggestion(
            startMinutes = nextMorningStart,
            endMinutes = nextMorningStart + duration.coerceAtMost(45),
            reason = "Next-morning fresh slot (protects 7.5h sleep tonight)"
        )
    }

    /**
     * Builds conflict-free, non-overlapping 17 A-to-Z daily schedule blocks protecting college & 7.5h sleep.
     */
    fun generateDailySchedule(
        userId: String,
        dateStr: String,
        profile: UserProfile,
        subjects: List<AcademicSubject>,
        mode: OperationalMode,
        herLightMode: Boolean = false,
        examWeekMode: Boolean = false,
        specialWeekMode: SpecialWeekMode = if (examWeekMode) SpecialWeekMode.EXAM_WEEK else SpecialWeekMode.NONE
    ): List<ScheduleBlock> {
        val effectiveSpecial = if (specialWeekMode == SpecialWeekMode.NONE && examWeekMode) {
            SpecialWeekMode.EXAM_WEEK
        } else {
            specialWeekMode
        }
        val wake = profile.wakeTimeMinutes.coerceIn(240, 600)
        val bed = profile.bedTimeMinutes.coerceIn(1200, 1430)
        val colStart = profile.collegeStartMinutes.coerceIn(wake + 60, 840)
        val colEnd = profile.collegeEndMinutes.coerceIn(colStart + 60, 1140)
        val commute = profile.commuteMinutesEachWay.coerceIn(0, 120)
        val workoutStart = profile.workoutStartMinutes.coerceIn(colEnd + commute, bed - 90)
        val workoutDur = when {
            effectiveSpecial == SpecialWeekMode.EXAM_WEEK || herLightMode || effectiveSpecial == SpecialWeekMode.BURNOUT_RECOVERY -> 25
            effectiveSpecial == SpecialWeekMode.ILLNESS_FAMILY -> 15
            else -> profile.workoutDurationMinutes.coerceIn(30, 90)
        }

        val blocks = mutableListOf<ScheduleBlock>()
        fun add(
            idx: Int,
            title: String,
            category: String,
            tier: BlockTier,
            start: Int,
            end: Int,
            doneMeans: String
        ) {
            val s = start.coerceIn(0, 1435)
            val e = end.coerceAtLeast(s + 10).coerceAtMost(1440)
            blocks.add(
                ScheduleBlock(
                    id = "${dateStr}_blk_${idx}",
                    userId = userId,
                    date = dateStr,
                    title = title,
                    category = category,
                    tier = tier.name,
                    startMinutes = s,
                    endMinutes = e,
                    doneMeans = doneMeans,
                    status = BlockStatus.PENDING.name,
                    xpAwarded = 0
                )
            )
        }

        // 1. Wake-up routine (15m)
        add(1, "Wake-up Routine & Hydration", "Routine", BlockTier.MUST, wake, wake + 15, "Out of bed on time + 500ml water")
        // 2. Morning hygiene & prep (20m)
        add(2, "Morning Hygiene & Prep", "Routine", BlockTier.MUST, wake + 15, wake + 35, "Fresh, dressed, bag packed")
        // 3. Morning exercise / mobility
        val morningMoveDur = when {
            herLightMode || effectiveSpecial != SpecialWeekMode.NONE -> 10
            mode == OperationalMode.MINIMUM -> 10
            else -> 20
        }
        add(
            3,
            if (herLightMode || effectiveSpecial == SpecialWeekMode.ILLNESS_FAMILY) "Gentle Mobility & Breathing" else "Morning Mobility (8m) & Sunlight",
            "Routine",
            BlockTier.SHOULD,
            wake + 35,
            wake + 35 + morningMoveDur,
            "Cat-cow, hip flexor, thoracic rotations"
        )
        // 4. Breakfast + write 3 MUSTs
        val breakfastStart = (wake + 35 + morningMoveDur).coerceAtLeast(profile.breakfastMinutes.coerceIn(wake + 35, colStart - 25))
        add(4, "Breakfast + Choose Mode & 3 MUSTs", "Meals", BlockTier.MUST, breakfastStart, breakfastStart + 25, "Nutritious breakfast + 3 MUST outcomes written")
        // 5. College prep & commuting
        val commuteOutStart = (colStart - commute).coerceAtLeast(breakfastStart + 25)
        if (commute > 0) {
            add(5, "College Prep & Commute", "Commute", BlockTier.SHOULD, commuteOutStart, colStart, "Audio/flashcard review or calm travel")
        } else {
            add(5, "College Prep & Buffer", "Routine", BlockTier.OPT, breakfastStart + 25, colStart, "Review day notes & setup")
        }
        // 6. College hours + 7. Lunch
        val subjectHint = subjects.filter { it.confirmed }.take(3).joinToString(", ") { it.name }.ifBlank { "Core CSE Classes & Labs" }
        val lunchStart = profile.lunchMinutes.coerceIn(colStart + 60, colEnd - 45)
        add(6, "College Hours ($subjectHint)", "College", BlockTier.MUST, colStart, lunchStart, "Active Cornell notes + zero passive scrolling")
        add(7, "Lunch & Midday Reset", "Meals", BlockTier.MUST, lunchStart, lunchStart + 40, "Balanced meal + 5m walk")
        add(18, "Afternoon Lectures & Labs", "College", BlockTier.MUST, lunchStart + 40, colEnd, "Attend labs + mark 1 faculty doubt")
        // 8. College commuting back
        val homeArrival = colEnd + commute
        if (commute > 0) {
            add(8, "Commute Home & Decompress", "Commute", BlockTier.OPT, colEnd, homeArrival, "Transition cleanly out of college mode")
        } else {
            add(8, "Post-College Transition", "Break", BlockTier.OPT, colEnd, colEnd + 15, "Step away from desk")
        }
        // 9. Rest & relaxation / NSDR (15m)
        val nsdrEnd = (homeArrival + 15).coerceAtMost(workoutStart - 5)
        if (nsdrEnd > homeArrival + 5) {
            add(9, "Rest & Relaxation / NSDR", "Break", BlockTier.SHOULD, homeArrival, nsdrEnd, "10–20m Non-Sleep Deep Rest")
        }
        // 12. Evening workout (default 5:00 PM)
        val workoutTitle = when {
            effectiveSpecial == SpecialWeekMode.ILLNESS_FAMILY -> "Gentle Breath & Hydration Walk (Optional)"
            herLightMode || effectiveSpecial == SpecialWeekMode.BURNOUT_RECOVERY -> "Light Comfort Movement / Stretch"
            effectiveSpecial == SpecialWeekMode.EXAM_WEEK -> "20m Brisk Walk & Mobility (Exam Week)"
            else -> "Evening Workout (${profile.workoutLocation.lowercase().replaceFirstChar { it.uppercase() }})"
        }
        add(12, workoutTitle, "Workout", BlockTier.MUST, workoutStart, workoutStart + workoutDur, "Log sets/RPE 7–8 or restorative mobility")

        val afterWorkout = workoutStart + workoutDur + 15
        val studyDur = when {
            effectiveSpecial == SpecialWeekMode.ILLNESS_FAMILY -> 15
            effectiveSpecial == SpecialWeekMode.EXAM_WEEK -> 90
            effectiveSpecial == SpecialWeekMode.BURNOUT_RECOVERY || mode == OperationalMode.MINIMUM -> 15
            mode == OperationalMode.HIGH_PERFORMANCE -> 75
            herLightMode -> 35
            else -> 45
        }
        val techDur = when {
            effectiveSpecial == SpecialWeekMode.ILLNESS_FAMILY -> 10
            effectiveSpecial == SpecialWeekMode.EXAM_WEEK -> 20
            effectiveSpecial == SpecialWeekMode.ASSIGNMENT_DUE -> 60
            effectiveSpecial == SpecialWeekMode.BURNOUT_RECOVERY || mode == OperationalMode.MINIMUM -> 20
            mode == OperationalMode.HIGH_PERFORMANCE -> 90
            herLightMode -> 35
            else -> 55
        }
        val examSubject = subjects.minByOrNull { it.examDate.ifBlank { "9999-12-31" } }?.name
        val studyTitle = if (examSubject != null) "Academic Study: $examSubject" else "Academic Study (Blank-Page Recall + PYQs)"
        // 10. Academic study
        add(10, studyTitle, "Study", BlockTier.MUST, afterWorkout, afterWorkout + studyDur, "5m preview + 15m blank-page recall + error log")

        // 11. Technical skill (UMPIRE) OR Assignment/Lab due
        val techStart = afterWorkout + studyDur + 10
        val dinnerStart = profile.dinnerMinutes.coerceIn(techStart + 20, bed - 95)
        val techEnd = (techStart + techDur).coerceAtMost(dinnerStart - 5)
        val techTitle = if (effectiveSpecial == SpecialWeekMode.ASSIGNMENT_DUE) {
            "Assignment / Lab Due Focus Sprint"
        } else {
            "Technical Mastery (UMPIRE & Git)"
        }
        if (techEnd - techStart >= 15) {
            add(11, techTitle, "Tech", BlockTier.SHOULD, techStart, techEnd, "1 problem with 20m struggle timer or assignment deliverable")
        }

        // 14. Dinner & family (40m)
        add(14, "Dinner & Family Time", "Meals", BlockTier.MUST, dinnerStart, dinnerStart + 40, "Screen-free meal with family")

        // 13. Personal development / Mind / Comm (paused during Exam Week, Minimum, Illness, Burnout)
        val mindStart = dinnerStart + 40
        val pauseMind = effectiveSpecial in listOf(
            SpecialWeekMode.EXAM_WEEK,
            SpecialWeekMode.ILLNESS_FAMILY,
            SpecialWeekMode.BURNOUT_RECOVERY
        ) || mode == OperationalMode.MINIMUM
        if (!pauseMind && mindStart + 25 <= bed - 45) {
            add(13, "Mind, Fintech & 15m Comm Drill", "PersonalDev", BlockTier.SHOULD, mindStart, mindStart + 25, "15m speaking/PREP drill or fintech case")
        }

        // 15. Reading or reflection (5 Character Qs + 1 Small Win / 1 Tiny Leak)
        val reflectStart = (bed - 40).coerceAtLeast(mindStart)
        add(15, "Reading & Reflection (5 Qs + Win/Leak)", "Reflection", BlockTier.SHOULD, reflectStart, bed - 15, "5 character Qs + 1 Small Win + 1 Tiny Leak")

        // 16. Prep for next day / buffer (15m)
        add(16, "Next-Day Prep & Digital Sunset", "Routine", BlockTier.OPT, bed - 15, bed, "Clothes, bag, phone away from bed")

        // 17. Sleep (7.5h fixed)
        add(17, "Sacred Sleep (7.5h Fixed)", "Sleep", BlockTier.MUST, bed, 1440, "Restorative 7.5h sleep window")

        return blocks.sortedBy { it.startMinutes }
    }

    fun formatMinutes(minutes: Int): String {
        val m = minutes.coerceIn(0, 1439)
        val h24 = m / 60
        val min = m % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "%d:%02d %s".format(h12, min, amPm)
    }

    // --- Fintech Hypothetical Calculators (Educational Only) ---
    fun compoundInterestFutureValue(principal: Double, annualRatePercent: Double, years: Double, compoundsPerYear: Int = 12): Double {
        if (principal <= 0 || years <= 0 || compoundsPerYear <= 0) return principal.coerceAtLeast(0.0)
        val r = annualRatePercent / 100.0
        return principal * (1.0 + r / compoundsPerYear).pow(compoundsPerYear * years)
    }

    fun ruleOf72Years(annualRatePercent: Double): Double {
        if (annualRatePercent <= 0.0) return 0.0
        return 72.0 / annualRatePercent
    }

    fun loanEmi(principal: Double, annualRatePercent: Double, tenureMonths: Int): Double {
        if (principal <= 0 || tenureMonths <= 0) return 0.0
        val monthlyRate = (annualRatePercent / 12.0) / 100.0
        if (monthlyRate <= 0.0) return principal / tenureMonths
        val factor = (1.0 + monthlyRate).pow(tenureMonths)
        return (principal * monthlyRate * factor) / (factor - 1.0)
    }

    fun startupRunwayMonths(cashBalance: Double, monthlyNetBurn: Double): Double {
        if (monthlyNetBurn <= 0.0) return 999.0
        return (cashBalance / monthlyNetBurn).coerceAtLeast(0.0)
    }

    fun contributionMarginPercent(pricePerUnit: Double, variableCostPerUnit: Double): Double {
        if (pricePerUnit <= 0.0) return 0.0
        return ((pricePerUnit - variableCostPerUnit) / pricePerUnit) * 100.0
    }

    fun ltvToCacRatio(ltv: Double, cac: Double): Double {
        if (cac <= 0.0) return 0.0
        return ltv / cac
    }

    fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
}
