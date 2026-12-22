package com.example.core

import com.example.data.model.AcademicSubject
import com.example.data.model.AnnualResolution
import com.example.data.model.FinanceTransaction
import com.example.data.model.FocusSession
import com.example.data.model.HaradaCell
import com.example.data.model.RevisionItem
import com.example.data.model.ScheduleBlock
import com.example.data.model.SkillEvidence
import com.example.data.model.WorkoutLog
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class AcademicPriorityAdvice(
    val subjectName: String,
    val urgencyLabel: String,
    val dueReviews: Int,
    val reason: String
)

/**
 * Pure Kotlin Academic Intelligence engine (Module 14).
 * Never fabricates marks or grades; prioritizes strictly from logged exams & SM-2 queue.
 */
object AcademicIntelligenceEngine {

    fun rankStudyPriorities(
        subjects: List<AcademicSubject>,
        revisions: List<RevisionItem>,
        todayStr: String
    ): List<AcademicPriorityAdvice> {
        val today = runCatching { LocalDate.parse(todayStr) }.getOrElse { LocalDate.now() }
        return subjects.map { sub ->
            val due = revisions.count { it.subjectName.equals(sub.name, true) && it.nextReviewDate <= todayStr }
            val examDate = runCatching { LocalDate.parse(sub.examDate) }.getOrNull()
            val daysToExam = examDate?.let { ChronoUnit.DAYS.between(today, it) }
            val score = (due * 15) + sub.difficulty * 8 + when {
                daysToExam == null -> 0
                daysToExam in 0..3 -> 50
                daysToExam in 4..7 -> 30
                daysToExam in 8..14 -> 15
                else -> 0
            }
            val label = when {
                score >= 50 -> "High Priority"
                score >= 25 -> "Moderate"
                else -> "Steady"
            }
            val reason = buildString {
                if (daysToExam != null && daysToExam >= 0) append("Exam in ${daysToExam}d. ")
                if (due > 0) append("$due SM-2 card(s) due. ")
                append("Difficulty ${sub.difficulty}/5.")
            }
            Triple(score, AcademicPriorityAdvice(sub.name, label, due, reason), sub.name)
        }
            .sortedByDescending { it.first }
            .map { it.second }
    }
}

data class OverloadGuidance(
    val allowIntensityIncrease: Boolean,
    val recommendedAction: String,
    val reason: String
)

/**
 * Pure Kotlin Fitness Intelligence engine (Module 15).
 * Enforces the safety gate: NEVER increases training intensity when pain or high fatigue is logged.
 */
object FitnessIntelligenceEngine {

    fun evaluateProgressiveOverload(
        recentWorkouts: List<WorkoutLog>,
        painReported: Boolean,
        fatigueLevel1To5: Int
    ): OverloadGuidance {
        if (painReported) {
            return OverloadGuidance(
                allowIntensityIncrease = false,
                recommendedAction = "Rest or mobility only — do NOT add load",
                reason = "Safety gate triggered because pain was reported."
            )
        }
        val lastThree = recentWorkouts.sortedByDescending { it.date }.take(3)
        val highRpeStreak = lastThree.size >= 3 && lastThree.all { it.rpe >= 9 }
        if (fatigueLevel1To5 >= 4 || highRpeStreak) {
            return OverloadGuidance(
                allowIntensityIncrease = false,
                recommendedAction = "Hold load or take a deload session (-20% volume)",
                reason = if (fatigueLevel1To5 >= 4) "High self-reported fatigue ($fatigueLevel1To5/5)." else "3 consecutive sessions at RPE ≥ 9."
            )
        }
        if (lastThree.isEmpty()) {
            return OverloadGuidance(
                allowIntensityIncrease = false,
                recommendedAction = "Establish baseline with moderate RPE 6–7",
                reason = "Insufficient logged workout history for overload advice."
            )
        }
        return OverloadGuidance(
            allowIntensityIncrease = true,
            recommendedAction = "Optional small progression (+1 rep or +2.5% load)",
            reason = "No pain logged, manageable fatigue, and steady recent RPE."
        )
    }
}

data class InsightCategoryMetric(
    val category: String,
    val valueLabel: String,
    val evidenceSource: String,
    val dataPoints: Int,
    val sufficientData: Boolean
)

/**
 * Pure Kotlin Insights & Analytics engine (Module 12).
 * Exposes 9 separate categories with explicit source traceability and zero fabricated data.
 */
object InsightsEngine {

    fun buildNineCategoryMetrics(
        blocks: List<ScheduleBlock>,
        workouts: List<WorkoutLog>,
        revisions: List<RevisionItem>,
        focusSessions: List<FocusSession>,
        haradaCells: List<HaradaCell>,
        resolutions: List<AnnualResolution>,
        transactions: List<FinanceTransaction>,
        skillEvidence: List<SkillEvidence>,
        screenMinutesLogged: Int,
        anchorDate: String,
        daysWindow: Int,
        haradaCheckParser: (String) -> Map<String, String>
    ): List<InsightCategoryMetric> {
        val end = runCatching { LocalDate.parse(anchorDate) }.getOrElse { LocalDate.now() }
        val dates = (0 until daysWindow).map { end.minusDays(it.toLong()).toString() }.toSet()

        val scopedBlocks = blocks.filter { it.date in dates }
        val doneBlocks = scopedBlocks.count { it.status == "DONE" }

        val scopedFocus = focusSessions.filter { it.date in dates && it.completed }
        val focusMins = scopedFocus.sumOf { it.actualFocusedSeconds / 60 }

        val scopedWorkouts = workouts.filter { it.date in dates }
        val scopedRevs = revisions.filter { it.lastScore > 0 }
        val avgRevScore = if (scopedRevs.isEmpty()) 0.0 else scopedRevs.map { it.lastScore }.average()

        val habitCells = haradaCells.filter { it.pillarIndex > 0 && it.cellIndex > 0 }
        val habitChecks = habitCells.sumOf { cell ->
            haradaCheckParser(cell.checksSummary).count { (d, s) -> d in dates && (s == "DONE" || s == "PARTIAL") }
        }

        val realSpend = transactions.filter { it.source == "REAL_LOG" && it.txType == "EXPENSE" && it.date in dates }
            .sumOf { it.amountInr }

        val activeGoals = resolutions.filter { it.status == "ACTIVE" }
        val avgGoal = if (activeGoals.isEmpty()) 0 else activeGoals.map { it.progressPercent }.average().toInt()

        val scopedEvidence = skillEvidence.filter { it.recordedDate in dates }

        return listOf(
            InsightCategoryMetric("1. Routine Adherence", if (scopedBlocks.isEmpty()) "Insufficient data" else "$doneBlocks/${scopedBlocks.size} done", "schedule_blocks", scopedBlocks.size, scopedBlocks.isNotEmpty()),
            InsightCategoryMetric("2. Focus Time", if (scopedFocus.isEmpty()) "No sessions" else "${focusMins}m verified", "focus_sessions", scopedFocus.size, scopedFocus.isNotEmpty()),
            InsightCategoryMetric("3. Academic Recall", if (scopedRevs.isEmpty()) "No reviews" else "${"%.1f".format(avgRevScore)}/5 avg", "revisions", scopedRevs.size, scopedRevs.isNotEmpty()),
            InsightCategoryMetric("4. Physical Training", "${scopedWorkouts.size} workout(s)", "workouts", scopedWorkouts.size, scopedWorkouts.isNotEmpty()),
            InsightCategoryMetric("5. Harada Habits", "$habitChecks check-in(s)", "harada_goals", habitChecks, habitCells.isNotEmpty()),
            InsightCategoryMetric("6. Technical Evidence", "${scopedEvidence.size} artifact(s)", "skill_evidence", scopedEvidence.size, scopedEvidence.isNotEmpty()),
            InsightCategoryMetric("7. Annual Goals", if (activeGoals.isEmpty()) "No active goals" else "$avgGoal% avg", "resolutions", activeGoals.size, activeGoals.isNotEmpty()),
            InsightCategoryMetric("8. Finance Outflow", if (realSpend <= 0.0) "No real spend" else FinanceEngine.formatInr(realSpend), "finance_transactions (REAL_LOG)", transactions.count { it.source == "REAL_LOG" && it.date in dates }, transactions.any { it.source == "REAL_LOG" && it.date in dates }),
            InsightCategoryMetric("9. Digital Wellbeing", if (screenMinutesLogged <= 0) "Manual/off" else "${screenMinutesLogged}m today", "UsageStats / manual", if (screenMinutesLogged > 0) 1 else 0, screenMinutesLogged > 0)
        )
    }
}
