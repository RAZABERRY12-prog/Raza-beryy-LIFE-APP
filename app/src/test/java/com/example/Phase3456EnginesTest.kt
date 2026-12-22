package com.example

import com.example.core.AcademicIntelligenceEngine
import com.example.core.AutomationEngine
import com.example.core.AutomationTriggerEvent
import com.example.core.CommandCentreEngine
import com.example.core.FinanceEngine
import com.example.core.FitnessIntelligenceEngine
import com.example.core.FocusEngine
import com.example.core.InsightsEngine
import com.example.core.NotificationHelper
import com.example.core.PriorityBucket
import com.example.core.UniversalCalendarEngine
import com.example.data.backup.BackupManager
import com.example.data.model.AcademicSubject
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.data.model.FinanceBudget
import com.example.data.model.FinanceTransaction
import com.example.data.model.FocusCategory
import com.example.data.model.FocusSession
import com.example.data.model.RevisionItem
import com.example.data.model.SavingsGoal
import com.example.data.model.ScheduleBlock
import com.example.data.model.WorkoutLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3456EnginesTest {

    @Test
    fun commandCentre_classifiesPrioritiesAndKeepsSixDomainsSeparate() {
        val blocks = listOf(
            ScheduleBlock(id = "b1", date = "2026-12-21", title = "DSA Must", category = "Study", tier = "MUST", startMinutes = 540, endMinutes = 600, status = "PENDING"),
            ScheduleBlock(id = "b2", date = "2026-12-21", title = "Gym", category = "Workout", tier = "SHOULD", startMinutes = 1020, endMinutes = 1080, status = "DONE"),
            ScheduleBlock(id = "b3", date = "2026-12-21", title = "Reading", category = "Growth", tier = "OPT", startMinutes = 1200, endMinutes = 1230, status = "PENDING")
        )
        val subjects = listOf(AcademicSubject(id = "s1", name = "Maths", examDate = "2026-12-23", difficulty = 4))
        val buckets = CommandCentreEngine.classifyPriorities(blocks, subjects, emptyList(), "2026-12-21")
        assertTrue(buckets[PriorityBucket.CRITICAL]!!.size >= 2) // exam + MUST block
        assertEquals(1, buckets[PriorityBucket.OPTIONAL]!!.size)

        val progress = CommandCentreEngine.computeSeparateDomainProgress(
            blocks = blocks,
            workouts = listOf(WorkoutLog(date = "2026-12-21", splitName = "Upper", focus = "Push", durationMinutes = 50, rpe = 7)),
            haradaCells = emptyList(),
            skillEvidence = emptyList(),
            resolutions = emptyList(),
            focusSessions = emptyList(),
            selectedDate = "2026-12-21",
            haradaCheckParser = { emptyMap() }
        )
        assertEquals(6, progress.size)
        assertEquals(25, progress.first { it.domain == "Physical Fitness" }.percent)
    }

    @Test
    fun focusEngine_preventsTimerOnlyXpFarming() {
        val timerOnly = FocusSession(
            category = FocusCategory.PROGRAMMING.name,
            title = "Fake Run",
            actualFocusedSeconds = 3600,
            completed = true,
            evidenceVerified = false,
            reflectionAccomplished = "Done"
        )
        assertEquals(0, FocusEngine.computeEvidenceXp(timerOnly))

        val shortNoReflection = FocusSession(
            category = FocusCategory.PROGRAMMING.name,
            title = "Quick",
            actualFocusedSeconds = 120,
            completed = true,
            evidenceVerified = true,
            reflectionAccomplished = "Ok"
        )
        assertEquals(0, FocusEngine.computeEvidenceXp(shortNoReflection))

        val verified = FocusSession(
            category = FocusCategory.PROGRAMMING.name,
            title = "Real Tree Traversal",
            actualFocusedSeconds = 3000,
            completed = true,
            evidenceVerified = true,
            reflectionAccomplished = "Implemented BFS & DFS iteratively with unit tests"
        )
        assertEquals(25, FocusEngine.computeEvidenceXp(verified))
    }

    @Test
    fun universalCalendar_detectsOverlapAndTightCommute() {
        val blocks = listOf(
            ScheduleBlock(id = "a", date = "2026-12-21", title = "College", category = "College", tier = "MUST", startMinutes = 540, endMinutes = 900),
            ScheduleBlock(id = "b", date = "2026-12-21", title = "Lab Prep", category = "Study", tier = "SHOULD", startMinutes = 910, endMinutes = 970)
        )
        val warnings = UniversalCalendarEngine.detectConflicts(blocks, commuteMinutes = 30, studyBreakMinutes = 10, recoveryBreakMinutes = 15)
        assertEquals(1, warnings.size)
        assertTrue(warnings.first().reason.contains("commute", ignoreCase = true))
    }

    @Test
    fun financeEngine_separatesRealLogFromSandboxLabAndComputesSavings() {
        val txs = listOf(
            FinanceTransaction(txType = "INCOME", amountInr = 10000.0, category = "Allowance", date = "2026-12-01", source = "REAL_LOG"),
            FinanceTransaction(txType = "EXPENSE", amountInr = 2500.0, category = "Food", date = "2026-12-05", source = "REAL_LOG"),
            FinanceTransaction(txType = "EXPENSE", amountInr = 50000.0, category = "FakeSim", date = "2026-12-06", source = "SANDBOX_LAB"),
            FinanceTransaction(txType = "EXPENSE", amountInr = 2000.0, category = "Food", date = "2026-11-15", source = "REAL_LOG")
        )
        val budgets = listOf(FinanceBudget(monthKey = "2026-12", category = "Food", limitInr = 2000.0))
        val summary = FinanceEngine.computeMonthlySummary(txs, budgets, "2026-12")

        assertEquals(10000.0, summary.totalIncome, 0.01)
        assertEquals(2500.0, summary.totalExpenses, 0.01) // Sandbox excluded!
        assertEquals(75, summary.savingsRatePercent)
        assertEquals(25, summary.expenseChangePercentVsPrev)
        assertTrue(summary.budgetAdherence.first().exceeded)

        val goal = SavingsGoal(title = "Laptop", targetInr = 12000.0, savedInr = 6000.0, deadline = "2027-02-20")
        assertTrue(FinanceEngine.requiredMonthlySaving(goal, "2026-12-21") in 1900.0..3100.0)
    }

    @Test
    fun automationEngine_enforcesLoopGuardAndApproval() {
        val rule = AutomationRule(id = "r1", name = "Exam Alert", triggerType = "EXAM_SOON", conditionKey = "DSA", actionType = "DRAFT_REMINDER", enabled = true, requiresApproval = true, isDraft = false)
        val event = AutomationTriggerEvent("EXAM_SOON", "DSA", "ev_1", "DSA in 3 days")
        val firstRun = AutomationEngine.evaluateRules(listOf(rule), emptyList(), event, 100L)
        assertEquals(1, firstRun.size)
        assertEquals("PROPOSED", firstRun.first().status)

        val secondRun = AutomationEngine.evaluateRules(listOf(rule), firstRun, event, 200L)
        assertEquals("SKIPPED_GUARD", secondRun.first().status)
    }

    @Test
    fun fitnessSafetyGate_blocksIncreaseOnPainOrHighFatigue() {
        val workouts = listOf(WorkoutLog(date = "2026-12-20", splitName = "Upper", focus = "Chest", durationMinutes = 45, rpe = 7))
        val painResult = FitnessIntelligenceEngine.evaluateProgressiveOverload(workouts, painReported = true, fatigueLevel1To5 = 1)
        assertFalse(painResult.allowIntensityIncrease)

        val fatigueResult = FitnessIntelligenceEngine.evaluateProgressiveOverload(workouts, painReported = false, fatigueLevel1To5 = 5)
        assertFalse(fatigueResult.allowIntensityIncrease)

        val safeResult = FitnessIntelligenceEngine.evaluateProgressiveOverload(workouts, painReported = false, fatigueLevel1To5 = 2)
        assertTrue(safeResult.allowIntensityIncrease)
    }

    @Test
    fun academicAndInsightsAndNotifications_behaveAccurately() {
        val ranked = AcademicIntelligenceEngine.rankStudyPriorities(
            subjects = listOf(
                AcademicSubject(name = "Easy Elective", examDate = "2027-02-01", difficulty = 1),
                AcademicSubject(name = "DSA", examDate = "2026-12-23", difficulty = 5)
            ),
            revisions = listOf(RevisionItem(subjectName = "DSA", topic = "Graphs", nextReviewDate = "2026-12-20")),
            todayStr = "2026-12-21"
        )
        assertEquals("DSA", ranked.first().subjectName)
        assertEquals("High Priority", ranked.first().urgencyLabel)

        val nine = InsightsEngine.buildNineCategoryMetrics(
            blocks = emptyList(), workouts = emptyList(), revisions = emptyList(),
            focusSessions = emptyList(), haradaCells = emptyList(), resolutions = emptyList(),
            transactions = emptyList(), skillEvidence = emptyList(), screenMinutesLogged = 0,
            anchorDate = "2026-12-21", daysWindow = 7, haradaCheckParser = { emptyMap() }
        )
        assertEquals(9, nine.size)
        assertTrue(nine.first().valueLabel.contains("Insufficient", ignoreCase = true))

        assertTrue(NotificationHelper.isInsideQuietHours(true, "22:30", "06:30", 23 * 60))
        assertTrue(NotificationHelper.isInsideQuietHours(true, "22:30", "06:30", 5 * 60))
        assertFalse(NotificationHelper.isInsideQuietHours(true, "22:30", "06:30", 12 * 60))
    }
}
