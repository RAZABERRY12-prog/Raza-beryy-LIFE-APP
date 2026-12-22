package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.core.AdaptiveReplannerEngine
import com.example.core.AiDailySchedulerEngine
import com.example.core.AssistantIntentParser
import com.example.core.ExamPrepIntelligenceEngine
import com.example.core.MissedTaskRecoveryEngine
import com.example.core.PriorityEngine
import com.example.core.ProductivityPatternEngine
import com.example.data.ai.AssistantAiResponse
import com.example.data.ai.ExtractedTaskDraft
import com.example.data.ai.UnifiedAiService
import com.example.data.model.ExamPrepPlan
import com.example.data.model.IntegrationCatalog
import com.example.data.model.IntegrationState
import com.example.data.model.IntegrationStatus
import com.example.data.model.ProductivityPattern
import com.example.data.model.ScheduleBlock
import com.example.data.model.SmartNotification
import com.example.data.model.TaskCategory
import com.example.data.model.TaskPriority
import com.example.data.model.UnifiedTask
import com.example.data.model.UserProfile
import com.example.ui.AssistantMessage
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.screens.AiAssistantSheet
import com.example.ui.screens.ImportConnectScreen
import com.example.ui.screens.NotificationInboxAndTasksScreen
import com.example.ui.screens.UnifiedMyDayScreen
import com.example.ui.theme.RazaberryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnifiedScheduleSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val today = "2026-12-21"

    @Test
    fun priorityEngine_ranksByDeadlineCategoryAndRespectsManualOverride() {
        val urgentExam = UnifiedTask(
            id = "t1",
            title = "OS Final Exam",
            category = TaskCategory.EXAM.name,
            deadlineDate = today,
            userImportance = 5,
            estimatedMinutes = 120
        )
        val chillPersonal = UnifiedTask(
            id = "t2",
            title = "Tidy desk",
            category = TaskCategory.PERSONAL.name,
            deadlineDate = "2027-01-20",
            userImportance = 1,
            estimatedMinutes = 20
        )
        val overridden = chillPersonal.copy(
            id = "t3",
            priorityLevel = TaskPriority.CRITICAL.name,
            priorityOverride = true
        )

        val ranked = PriorityEngine.recalculateAll(listOf(chillPersonal, urgentExam, overridden), today)
        assertEquals(TaskPriority.CRITICAL.name, ranked.first { it.id == "t1" }.priorityLevel)
        assertEquals(TaskPriority.CRITICAL.name, ranked.first { it.id == "t3" }.priorityLevel)
        assertEquals(TaskPriority.LOW.name, ranked.first { it.id == "t2" }.priorityLevel)

        val dup = urgentExam.copy(id = "t_dup", title = "os final exam!!")
        assertTrue(PriorityEngine.isDuplicate(listOf(urgentExam), dup))
    }

    @Test
    fun aiDailyScheduler_preservesFixedCommitmentsAndInsertsBreaksAndPrep() {
        val profile = UserProfile(wakeTimeMinutes = 7 * 60, bedTimeMinutes = 22 * 60)
        val routine = listOf(
            ScheduleBlock(id = "r1", date = today, title = "DBMS Lecture", category = "COLLEGE", startMinutes = 9 * 60, endMinutes = 10 * 60, tier = "MUST")
        )
        val fixedExam = UnifiedTask(
            id = "ex1",
            title = "Networks Quiz",
            category = TaskCategory.EXAM.name,
            deadlineDate = today,
            deadlineTime = "14:00",
            estimatedMinutes = 60,
            isFixed = true,
            confirmed = true
        )
        val studyTask = UnifiedTask(
            id = "st1",
            title = "Write CN Assignment",
            category = TaskCategory.ASSIGNMENT.name,
            deadlineDate = today,
            estimatedMinutes = 60,
            isFixed = false,
            confirmed = true
        )
        val pattern = ProductivityPattern(trackingEnabled = true, preferredBreakMinutes = 15, actualToEstimatedRatio = 1.25)

        val plan = AiDailySchedulerEngine.buildOptimizedDay(today, profile, routine, listOf(fixedExam, studyTask), pattern)

        val lectureSlot = plan.slots.first { it.id == "fix_blk_r1" }
        assertEquals(9 * 60, lectureSlot.startMinutes)
        assertTrue(lectureSlot.isFixed)

        val examSlot = plan.slots.first { it.id == "fix_task_ex1" }
        assertEquals(14 * 60, examSlot.startMinutes)
        assertTrue(examSlot.isFixed)

        assertTrue(plan.slots.any { it.id == "prep_ex1" })
        val studySlot = plan.slots.first { it.linkedTaskId == "st1" }
        assertEquals(75, studySlot.endMinutes - studySlot.startMinutes) // 60 * 1.25 learned ratio
        assertTrue(plan.slots.any { it.isBreak })
    }

    @Test
    fun adaptiveReplanner_andMissedTaskRecovery_preserveFixedEvents() {
        val profile = UserProfile(wakeTimeMinutes = 7 * 60, bedTimeMinutes = 22 * 60)
        val fixed = UnifiedTask(
            id = "fix1", title = "Lab", category = TaskCategory.CLASS.name,
            deadlineDate = today, deadlineTime = "10:00", estimatedMinutes = 60, isFixed = true, confirmed = true
        )
        val flex = UnifiedTask(
            id = "fl1", title = "Read Chapter 4", category = TaskCategory.STUDY.name,
            deadlineDate = today, estimatedMinutes = 45, isFixed = false, confirmed = true
        )
        val oldPlan = AiDailySchedulerEngine.buildOptimizedDay(today, profile, emptyList(), listOf(fixed, flex), ProductivityPattern())
        val urgent = UnifiedTask(
            id = "u1", title = "Emergency Team Sync", category = TaskCategory.MEETING.name,
            deadlineDate = today, deadlineTime = "18:00", estimatedMinutes = 60, isFixed = true, confirmed = true
        )
        val replan = AdaptiveReplannerEngine.proposeReplan(
            disruptionLabel = "Emergency meeting added",
            date = today,
            profile = profile,
            existingRoutineBlocks = emptyList(),
            oldPlan = oldPlan,
            updatedTasks = listOf(fixed, flex, urgent),
            pattern = ProductivityPattern()
        )
        assertEquals(2, replan.fixedPreservedCount)
        assertTrue(replan.diffs.any { it.taskId == "fl1" })

        val recovery = MissedTaskRecoveryEngine.suggestRecoverySlot(flex, today, oldPlan, profile.bedTimeMinutes)
        assertNotNull(recovery)
    }

    @Test
    fun examPrep_andProductivityOptOut_workAccurately() {
        val exam = ExamPrepPlan(
            id = "e1", subjectName = "Algorithms", examDate = "2026-12-25",
            syllabusChaptersCsv = "DP, Graphs, Greedy", completedChaptersCsv = "DP"
        )
        val revisions = ExamPrepIntelligenceEngine.generateRevisionSchedule(listOf(exam), today)
        assertTrue(revisions.isNotEmpty())
        assertTrue(revisions.none { it.chapterFocus == "DP" })

        val paused = ProductivityPatternEngine.summarize(emptyList(), ProductivityPattern(trackingEnabled = false))
        assertTrue(paused.recommendation.contains("paused", ignoreCase = true))
    }

    @Test
    fun assistantIntentParser_andOfflineExtractor_flagUncertainAndConfirmableItems() {
        val addExam = AssistantIntentParser.parseOffline("I have an exam next Monday at 10am", today)
        assertEquals("ADD_EXAM", addExam.intentType)
        assertTrue(addExam.requiresConfirmation)

        val deadlines = AssistantIntentParser.parseOffline("What deadlines do I have this week?", today)
        assertEquals("LIST_DEADLINES", deadlines.intentType)
        assertFalse(deadlines.requiresConfirmation)

        val freeSlot = AssistantIntentParser.parseOffline("Find two hours for studying tomorrow", today)
        assertEquals("FIND_FREE_SLOT", freeSlot.intentType)
        assertTrue(freeSlot.requiresConfirmation)

        val cancel = AssistantIntentParser.parseOffline("Cancel my study session", today)
        assertEquals("CANCEL_TASK", cancel.intentType)
        assertTrue(cancel.requiresConfirmation)

        val extracted = UnifiedAiService().extractOfflineHeuristic(
            "DBMS Internal Exam 2026-12-28 10:00\nSubmit tentative lab report maybe",
            today
        )
        assertEquals(2, extracted.size)
        assertEquals("EXAM", extracted[0].category)
        assertFalse(extracted[0].uncertain)
        assertTrue(extracted[1].uncertain)
    }

    @Test
    fun importConnectScreen_showsHonestStatusesAndConfirmsDraft() {
        val integrations = IntegrationCatalog.providers.map {
            IntegrationState(
                id = it.providerKey,
                providerKey = it.providerKey,
                displayName = it.displayName,
                status = it.defaultStatus.name,
                authMethod = it.authMethod,
                statusDetail = it.honestNote
            )
        }
        val draft = ExtractedTaskDraft(
            title = "DBMS Internal Exam",
            description = "Room 204",
            category = "EXAM",
            subject = "DBMS",
            deadlineDate = "2026-12-28",
            deadlineTime = "10:00",
            estimatedMinutes = 120,
            isFixed = true,
            uncertain = false,
            confidenceNote = "Explicit date/time",
            sourceRef = "msg_1"
        )
        var confirmed: ExtractedTaskDraft? = null

        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                ImportConnectScreen(
                    state = UnifiedScheduleUiState(integrations = integrations, pendingDrafts = listOf(draft)),
                    selectedDate = today,
                    onExtractText = { _, _, _ -> },
                    onExtractDocumentUri = { _, _, _ -> },
                    onConfirmDraft = { d, _ -> confirmed = d },
                    onConfirmAllValid = {},
                    onDismissDraft = {},
                    onClearPendingShared = {},
                    onUseAlternative = {},
                    onDisconnectIntegration = {}
                )
            }
        }

        // Verify never faking CONNECTED status
        assertTrue(integrations.none { it.status == IntegrationStatus.CONNECTED.name })
        composeTestRule.onNodeWithTag("import_connect_screen").performScrollToNode(hasTestTag("confirm_draft_0"))
        composeTestRule.onNodeWithTag("confirm_draft_0").performClick()
        assertEquals(draft, confirmed)
        composeTestRule.onNodeWithTag("import_connect_screen").performScrollToNode(hasText("Universal Integration Centre"))
        composeTestRule.onNodeWithText("Universal Integration Centre").assertIsDisplayed()
    }

    @Test
    fun myDayInboxAndAssistant_renderAndAcceptProposals() {
        val task = UnifiedTask(
            id = "u1", title = "Algorithms Lab", category = "ASSIGNMENT",
            priorityLevel = "HIGH", priorityScore = 68, deadlineDate = today, estimatedMinutes = 60, confirmed = true
        )
        val plan = AiDailySchedulerEngine.buildOptimizedDay(today, UserProfile(), emptyList(), listOf(task), ProductivityPattern())
        var navigatedTo: String? = null
        var assistantOpened = false

        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                UnifiedMyDayScreen(
                    displayName = "Alex Builder",
                    selectedDate = today,
                    state = UnifiedScheduleUiState(tasks = listOf(task)),
                    plan = plan,
                    onAddTask = {},
                    onNavigate = { navigatedTo = it },
                    onOpenAssistant = { assistantOpened = true },
                    onRequestReplan = {},
                    onConfirmReplan = {},
                    onDismissReplan = {},
                    onRecoverMissed = {},
                    onMarkTaskDone = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("unified_my_day_screen").performScrollToNode(hasTestTag("my_day_import_button"))
        composeTestRule.onNodeWithTag("my_day_import_button").performClick()
        assertEquals("import_connect", navigatedTo)
        composeTestRule.onNodeWithTag("unified_my_day_screen").performScrollToNode(hasTestTag("my_day_assistant_button"))
        composeTestRule.onNodeWithTag("my_day_assistant_button").performClick()
        assertTrue(assistantOpened)
    }

    @Test
    fun inboxScreen_switchesToNotificationsAndDisplaysAlert() {
        val notif = SmartNotification(
            id = "n1", category = "EXAMINATION", title = "Exam Tomorrow", body = "OS at 09:00", priorityLevel = "CRITICAL"
        )
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                NotificationInboxAndTasksScreen(
                    state = UnifiedScheduleUiState(notifications = listOf(notif)),
                    selectedDate = today,
                    onOverridePriority = { _, _ -> },
                    onMarkStatus = { _, _, _ -> },
                    onRecoverMissed = {},
                    onDeleteTask = {},
                    onMarkNotifRead = {},
                    onDismissNotif = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("tab_inbox").performClick()
        composeTestRule.onNodeWithText("Exam Tomorrow").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun assistantSheet_requiresConfirmationAndCallsAccept() {
        val prop = AssistantAiResponse(
            reply = "Proposal ready",
            intentType = "ADD_EXAM",
            proposedTaskTitle = "OS Exam",
            proposedDate = "2026-12-28",
            proposedTime = "09:00",
            proposedDurationMin = 120,
            requiresConfirmation = true
        )
        var accepted: AssistantAiResponse? = null

        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                AiAssistantSheet(
                    history = listOf(AssistantMessage("m1", false, "Confirm exam addition?", prop)),
                    isThinking = false,
                    onSendCommand = {},
                    onAcceptProposal = { accepted = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("accept_assistant_proposal_m1").performScrollTo().performClick()
        assertEquals(prop, accepted)
    }

    @Test
    fun smartReminderWorker_computesAccurateLeadDelayAndSkipsPastDeadlines() {
        val now = java.time.LocalDateTime.of(2026, 12, 21, 10, 0)
        // Deadline 12:00 with 60m lead -> trigger at 11:00 -> 60m delay
        assertEquals(60L, com.example.core.SmartReminderWorker.computeLeadDelayMinutes("2026-12-21", "12:00", 60, now))
        // Deadline 10:30 with 60m lead -> inside lead window -> fire in 1m
        assertEquals(1L, com.example.core.SmartReminderWorker.computeLeadDelayMinutes("2026-12-21", "10:30", 60, now))
        // Deadline 09:00 -> already past -> null (skip)
        assertEquals(null, com.example.core.SmartReminderWorker.computeLeadDelayMinutes("2026-12-21", "09:00", 60, now))
        // Zero lead -> disabled
        assertEquals(null, com.example.core.SmartReminderWorker.computeLeadDelayMinutes("2026-12-21", "12:00", 0, now))
    }

    @Test
    fun inboxScreen_snoozesNotificationAndTriggersCallback() {
        val notif = SmartNotification(
            id = "sn1", category = "DEADLINES", title = "Submit Report", body = "Tonight", priorityLevel = "HIGH"
        )
        var snoozed: SmartNotification? = null
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                NotificationInboxAndTasksScreen(
                    state = UnifiedScheduleUiState(notifications = listOf(notif)),
                    selectedDate = today,
                    onOverridePriority = { _, _ -> },
                    onMarkStatus = { _, _, _ -> },
                    onRecoverMissed = {},
                    onDeleteTask = {},
                    onMarkNotifRead = {},
                    onSnoozeNotif = { snoozed = it },
                    onDismissNotif = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("tab_inbox").performClick()
        composeTestRule.onNodeWithTag("snooze_notif_sn1").performScrollTo().performClick()
        assertEquals(notif, snoozed)
    }

    @Test
    fun examPrepScreen_rejectsInvalidDateWithInlineError() {
        var saved = 0
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                com.example.ui.screens.ExamPrepAndInsightsScreen(
                    state = UnifiedScheduleUiState(),
                    revisions = emptyList(),
                    productivitySummary = ProductivityPatternEngine.summarize(emptyList(), ProductivityPattern()),
                    defaultDate = "bad-date",
                    onSaveExamPlan = { saved++ },
                    onDeleteExamPlan = {},
                    onSaveProductivityPattern = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("exam_subject_input").performScrollTo().performTextInput("Algorithms")
        composeTestRule.onNodeWithTag("save_exam_plan_button").performScrollTo().performClick()
        assertEquals(0, saved)
        composeTestRule.onNodeWithTag("exam_form_error").assertIsDisplayed()
        composeTestRule.onNodeWithText("Enter a valid exam date (YYYY-MM-DD).").assertIsDisplayed()
    }

    @Test
    fun lateNightFixedTask_retainsVisibleDuration() {
        val lateTask = UnifiedTask(
            id = "late_1",
            title = "Midnight Submission Cutoff",
            category = TaskCategory.EXAM.name,
            deadlineDate = "2026-12-22",
            deadlineTime = "23:59",
            estimatedMinutes = 30,
            isFixed = true,
            confirmed = true,
            status = "PENDING"
        )
        val plan = AiDailySchedulerEngine.buildOptimizedDay(
            date = "2026-12-22",
            profile = UserProfile(wakeTimeMinutes = 420, bedTimeMinutes = 1380),
            existingRoutineBlocks = emptyList(),
            tasks = listOf(lateTask),
            pattern = ProductivityPattern()
        )
        val slot = plan.slots.firstOrNull { it.linkedTaskId == "late_1" && it.isFixed }
        assertTrue("Fixed task slot must exist", slot != null)
        assertTrue("Fixed task slot must have >= 15m visible duration", ((slot?.endMinutes ?: 0) - (slot?.startMinutes ?: 0)) >= 15)
    }
}
