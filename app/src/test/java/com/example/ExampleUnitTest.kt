package com.example

import com.example.core.LifeOsFormulas
import com.example.core.ScoreBand
import com.example.core.XpActionType
import com.example.data.model.AcademicSubject
import com.example.data.model.BlockStatus
import com.example.data.model.DayLog
import com.example.data.model.OperationalMode
import com.example.data.model.ScheduleBlock
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun dayScore_exactWeightedFormula_matchesSpec() {
        // 100 * (0.6 * 2/3 + 0.3 * 1/2 + 0.1 * 1/1) = 100 * (0.4 + 0.15 + 0.1) = 65.0
        val score = LifeOsFormulas.computeDayScore(
            mustDone = 2,
            mustTotal = 3,
            shouldDone = 1,
            shouldTotal = 2,
            optDone = 1,
            optTotal = 1,
            minDayCompleted = false,
            pausedDay = false
        )
        assertNotNull(score)
        assertEquals(65.0, score!!, 0.001)
    }

    @Test
    fun minDay_floorsScoreAt50_andCountsAsValidDay() {
        val score = LifeOsFormulas.computeDayScore(
            mustDone = 1,
            mustTotal = 5,
            shouldDone = 0,
            shouldTotal = 3,
            optDone = 0,
            optTotal = 2,
            minDayCompleted = true,
            pausedDay = false
        )
        assertEquals(50.0, score!!, 0.001)
        assertTrue(LifeOsFormulas.isValidDay(mustDone = 1, mustTotal = 5, minDayCompleted = true, pausedDay = false))
    }

    @Test
    fun pausedDay_excludedFromScore_andWeeklyConsistency() {
        val pausedScore = LifeOsFormulas.computeDayScore(
            mustDone = 0,
            mustTotal = 4,
            shouldDone = 0,
            shouldTotal = 2,
            optDone = 0,
            optTotal = 1,
            minDayCompleted = false,
            pausedDay = true
        )
        assertNull(pausedScore)
        assertFalse(LifeOsFormulas.isValidDay(4, 4, minDayCompleted = true, pausedDay = true))

        val logs = listOf(
            DayLog(date = "2026-12-15", mustDone = 4, mustTotal = 4, validDay = true, pausedDay = false),
            DayLog(date = "2026-12-16", mustDone = 0, mustTotal = 4, validDay = false, pausedDay = true), // excluded
            DayLog(date = "2026-12-17", mustDone = 4, mustTotal = 5, validDay = true, pausedDay = false),
            DayLog(date = "2026-12-18", mustDone = 1, mustTotal = 5, validDay = false, pausedDay = false)
        )
        // 2 valid out of 3 non-paused days = 0.6667
        assertEquals(2.0 / 3.0, LifeOsFormulas.computeWeeklyConsistency(logs), 0.001)
    }

    @Test
    fun momentum_14DayAverage_excludesPausedAndCountsMissedAsZero() {
        val logs = listOf(
            DayLog(date = "2026-12-10", mustDone = 3, mustTotal = 3, shouldDone = 2, shouldTotal = 2, optDone = 1, optTotal = 1), // 100
            DayLog(date = "2026-12-11", pausedDay = true), // 1 paused -> denominator becomes 13
            DayLog(date = "2026-12-12", mustDone = 1, mustTotal = 2, minDayCompleted = true) // 50
        )
        val momentum = LifeOsFormulas.computeMomentum(logs, windowSize = 14)
        assertEquals(150.0 / 13.0, momentum, 0.001)
        assertEquals(ScoreBand.GREEN, LifeOsFormulas.scoreBand(70.0))
        assertEquals(ScoreBand.AMBER, LifeOsFormulas.scoreBand(50.0))
        assertEquals(ScoreBand.RED, LifeOsFormulas.scoreBand(49.9))
    }

    @Test
    fun staleness_and_spacedRepetition_matchSpec() {
        assertTrue(LifeOsFormulas.isSkillStale("2026-10-01", "2026-12-21"))
        assertFalse(LifeOsFormulas.isSkillStale("2026-11-15", "2026-12-21"))

        assertEquals(3, LifeOsFormulas.nextSpacedInterval(1, 4))
        assertEquals(7, LifeOsFormulas.nextSpacedInterval(3, 5))
        assertEquals(14, LifeOsFormulas.nextSpacedInterval(7, 4))
        assertEquals(30, LifeOsFormulas.nextSpacedInterval(14, 5))
        assertEquals(1, LifeOsFormulas.nextSpacedInterval(14, 3))
    }

    @Test
    fun antiFarmingXp_reversesExactAwardedXpOnUncheck() {
        val (deltaCheck, bonusAfter3) = LifeOsFormulas.computeXpAdjustment(
            action = XpActionType.DAILY_ROUTINE_BLOCK,
            checking = true,
            previousDoneCount = 2,
            newDoneCount = 3,
            streakBonusAlreadyGranted = false
        )
        assertEquals(40, deltaCheck) // +10 + 30 streak bonus
        assertTrue(bonusAfter3)

        val (deltaUncheck, bonusAfterUncheck) = LifeOsFormulas.computeXpAdjustment(
            action = XpActionType.DAILY_ROUTINE_BLOCK,
            checking = false,
            previousDoneCount = 3,
            newDoneCount = 2,
            streakBonusAlreadyGranted = true
        )
        assertEquals(-40, deltaUncheck) // -10 - 30 streak bonus reversed
        assertFalse(bonusAfterUncheck)
    }

    @Test
    fun dailyScheduleGenerator_buildsConflictFreeBlocksProtectingCollegeAndSleep() {
        val profile = UserProfile(userId = "u1")
        val blocks = LifeOsFormulas.generateDailySchedule(
            userId = "u1",
            dateStr = "2026-12-21",
            profile = profile,
            subjects = listOf(AcademicSubject(name = "Data Structures", examDate = "2027-01-10", confirmed = true)),
            mode = OperationalMode.STANDARD
        )
        assertTrue(blocks.size >= 15)
        for (i in 0 until blocks.size - 1) {
            assertTrue(
                "Overlap between ${blocks[i].title} and ${blocks[i + 1].title}",
                blocks[i].endMinutes <= blocks[i + 1].startMinutes
            )
        }
        val skipped = blocks.first { it.category == "Study" }
        val slot = LifeOsFormulas.suggestNextOpenSlot(blocks, skipped, profile.bedTimeMinutes)
        assertNotNull(slot)
    }

    @Test
    fun fintechCalculators_returnExpectedValues() {
        val fv = LifeOsFormulas.compoundInterestFutureValue(10_000.0, 12.0, 1.0, 1)
        assertEquals(11_200.0, fv, 0.01)
        assertEquals(6.0, LifeOsFormulas.ruleOf72Years(12.0), 0.001)
        val emi = LifeOsFormulas.loanEmi(120_000.0, 12.0, 12)
        assertTrue("EMI should be positive and realistic", emi in 10_600.0..10_700.0)
        assertEquals(6.0, LifeOsFormulas.startupRunwayMonths(120_000.0, 20_000.0), 0.001)
        assertEquals(60.0, LifeOsFormulas.contributionMarginPercent(500.0, 200.0), 0.001)
        assertEquals(4.0, LifeOsFormulas.ltvToCacRatio(1200.0, 300.0), 0.001)
    }

    @Test
    fun specialWeekModes_and_highPerformanceCap_matchSpec() {
        val profile = UserProfile(userId = "u1")
        val subjects = listOf(AcademicSubject(name = "Algorithms", examDate = "2027-01-10", confirmed = true))

        val examBlocks = LifeOsFormulas.generateDailySchedule(
            userId = "u1",
            dateStr = "2026-12-21",
            profile = profile,
            subjects = subjects,
            mode = OperationalMode.STANDARD,
            specialWeekMode = com.example.core.SpecialWeekMode.EXAM_WEEK
        )
        assertTrue(examBlocks.none { it.category == "PersonalDev" })
        val examStudy = examBlocks.first { it.category == "Study" }
        assertTrue((examStudy.endMinutes - examStudy.startMinutes) >= 90)

        val hpBlocks = LifeOsFormulas.generateDailySchedule(
            userId = "u1",
            dateStr = "2026-12-22",
            profile = profile,
            subjects = subjects,
            mode = OperationalMode.HIGH_PERFORMANCE
        )
        val structuredWorkMinutes = hpBlocks
            .filter { it.category in setOf("Workout", "Study", "Tech", "PersonalDev") }
            .sumOf { it.endMinutes - it.startMinutes }
        assertTrue("Structured work <= 270m (4.5h) cap, was $structuredWorkMinutes", structuredWorkMinutes <= 270)
    }

    @Test
    fun gapRecoveryPlan_and_periodProtectedStreak_matchSpec() {
        assertEquals(1, LifeOsFormulas.computeGapRecoveryPlan(1).gapDays)
        assertTrue(LifeOsFormulas.computeGapRecoveryPlan(3).prescription.contains("2 Minimum Days"))
        assertTrue(LifeOsFormulas.computeGapRecoveryPlan(5).prescription.contains("3 Minimum Days"))
        assertTrue(LifeOsFormulas.computeGapRecoveryPlan(10).title.contains("Reset Week"))

        val herLogs = listOf(
            com.example.data.model.HerRecord(
                recordType = "PERIOD_LOG",
                date = "2026-12-19",
                periodDuration = 4,
                herEnabled = true
            )
        )
        assertTrue(LifeOsFormulas.isLoggedPeriodDate("2026-12-20", herLogs))
        assertFalse(LifeOsFormulas.isLoggedPeriodDate("2026-12-25", herLogs))

        val dayLogs = listOf(
            DayLog(date = "2026-12-18", validDay = true, pausedDay = false),
            DayLog(date = "2026-12-19", validDay = false, pausedDay = false), // protected period day
            DayLog(date = "2026-12-20", validDay = false, pausedDay = true),  // paused day excluded
            DayLog(date = "2026-12-21", validDay = true, pausedDay = false)
        )
        // Both valid days (18th and 21st) count toward streak because 19th is protected and 20th is paused
        assertEquals(2, LifeOsFormulas.computeProtectedStreak(dayLogs, null, herLogs))
    }

    @Test
    fun sheetsColJ_zeroMustTotalWithNoMinDay_returnsZero() {
        val score = LifeOsFormulas.computeDayScore(
            mustDone = 0,
            mustTotal = 0,
            shouldDone = 2,
            shouldTotal = 2,
            optDone = 1,
            optTotal = 1,
            minDayCompleted = false,
            pausedDay = false
        )
        assertEquals(0.0, score!!, 0.001)
    }
}
