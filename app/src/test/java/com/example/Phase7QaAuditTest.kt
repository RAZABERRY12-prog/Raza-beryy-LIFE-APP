package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.QaAuditEngine
import com.example.core.QaCheckStatus
import com.example.data.model.AiMemorySettings
import com.example.data.model.BlockedUser
import com.example.data.model.ConnectGroup
import com.example.data.model.FinanceTransaction
import com.example.data.model.FocusSession
import com.example.data.model.GenderOption
import com.example.data.model.HaradaCell
import com.example.data.model.HerRecord
import com.example.data.model.RevisionItem
import com.example.data.model.SavingsGoal
import com.example.data.model.ScheduleBlock
import com.example.data.model.UserProfile
import com.example.ui.LifeOsUiState
import com.example.ui.Phase3UiState
import com.example.ui.Phase4UiState
import com.example.ui.Phase6UiState
import com.example.ui.screens.AutomationLabScreen
import com.example.ui.screens.ConnectGroupsSection
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.SecurityCentreScreen
import com.example.ui.theme.RazaberryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase7QaAuditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun qaAudit_cleanStatePassesAllCoreInvariants() {
        val report = QaAuditEngine.runAudit(
            lifeState = LifeOsUiState(
                profile = UserProfile(userId = "u1", gender = GenderOption.MALE.name),
                selectedDate = "2026-12-21",
                scheduleBlocks = listOf(
                    ScheduleBlock(id = "b1", date = "2026-12-21", title = "DSA", startMinutes = 540, endMinutes = 600),
                    ScheduleBlock(id = "b2", date = "2026-12-21", title = "Gym", startMinutes = 630, endMinutes = 690)
                ),
                revisions = listOf(RevisionItem(id = "r1", topic = "Paging", intervalDays = 7)),
                haradaCells = listOf(HaradaCell(id = "h1", pillarIndex = 1, cellIndex = 2, title = "Read"))
            ),
            p3State = Phase3UiState(
                focusSessions = listOf(FocusSession(id = "f1", xpAwarded = 20, evidenceVerified = true))
            ),
            p4State = Phase4UiState(
                transactions = listOf(FinanceTransaction(id = "t1", amountInr = 120.0, source = "REAL_LOG")),
                savingsGoals = listOf(SavingsGoal(id = "g1", title = "Laptop", targetInr = 50000.0, savedInr = 10000.0))
            ),
            p6State = Phase6UiState(
                aiMemorySettings = AiMemorySettings(
                    allowFinanceContext = false,
                    allowHerContext = false,
                    allowVaultOnSelectionOnly = true
                )
            ),
            deviceLockSecure = true,
            localSnapshotCount = 2
        )

        assertEquals(0, report.failures)
        assertEquals(0, report.warnings)
        assertEquals(9, report.passed)
    }

    @Test
    fun qaAudit_detectsViolationsAccurately() {
        val report = QaAuditEngine.runAudit(
            lifeState = LifeOsUiState(
                profile = UserProfile(userId = "u1", gender = GenderOption.MALE.name),
                selectedDate = "2026-12-21",
                scheduleBlocks = listOf(
                    ScheduleBlock(id = "b1", date = "2026-12-21", title = "Bad", startMinutes = 600, endMinutes = 540)
                ),
                herRecords = listOf(HerRecord(id = "hr1", recordType = "WELLNESS_LOG", date = "2026-12-21")),
                revisions = listOf(RevisionItem(id = "r1", topic = "Oops", intervalDays = 150)),
                haradaCells = listOf(HaradaCell(id = "h1", pillarIndex = 12, cellIndex = 0, title = "Bad"))
            ),
            p3State = Phase3UiState(
                focusSessions = listOf(FocusSession(id = "f1", xpAwarded = 15, evidenceVerified = false))
            ),
            p4State = Phase4UiState(
                transactions = listOf(FinanceTransaction(id = "t1", amountInr = -50.0, source = "REAL_LOG"))
            ),
            p6State = Phase6UiState(
                aiMemorySettings = AiMemorySettings(allowFinanceContext = true)
            ),
            deviceLockSecure = false,
            localSnapshotCount = 0
        )

        val statusesById = report.checks.associate { it.id to it.status }
        assertEquals(QaCheckStatus.FAIL, statusesById["schedule_bounds"])
        assertEquals(QaCheckStatus.FAIL, statusesById["her_isolation"])
        assertEquals(QaCheckStatus.FAIL, statusesById["focus_xp_integrity"])
        assertEquals(QaCheckStatus.FAIL, statusesById["sm2_bounds"])
        assertEquals(QaCheckStatus.FAIL, statusesById["finance_hygiene"])
        assertEquals(QaCheckStatus.FAIL, statusesById["harada_bounds"])
        assertEquals(QaCheckStatus.WARN, statusesById["ai_memory_guard"])
        assertEquals(QaCheckStatus.WARN, statusesById["device_lock"])
        assertEquals(QaCheckStatus.WARN, statusesById["backup_readiness"])
    }

    @Test
    fun financeScreen_rejectsZeroAndInvalidDecimalInput() {
        var savedCount = 0
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                FinanceScreen(
                    state = Phase4UiState(),
                    selectedDate = "2026-12-21",
                    onSaveTransaction = { savedCount++ },
                    onDeleteTransaction = {},
                    onSaveBudget = {},
                    onSaveGoal = {},
                    onDeleteGoal = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("finance_save_tx_button").performScrollTo().performClick()
        assertEquals(0, savedCount)
        composeTestRule.onNodeWithTag("finance_form_error").assertIsDisplayed()

        composeTestRule.onNodeWithTag("finance_amount_input").performScrollTo().performTextInput("12.3.4")
        composeTestRule.onNodeWithTag("finance_save_tx_button").performScrollTo().performClick()
        assertEquals(1, savedCount)
    }

    @Test
    fun automationLab_rejectsBlankRuleName() {
        var savedCount = 0
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                AutomationLabScreen(
                    state = Phase4UiState(),
                    selectedDate = "2026-12-21",
                    onSaveRule = { savedCount++ },
                    onDuplicateRule = {},
                    onDeleteRule = {},
                    onTestEvaluate = { _, _, _, _ -> },
                    onUpdateLogStatus = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("automation_save_rule_button").performScrollTo().performClick()
        assertEquals(0, savedCount)
        composeTestRule.onNodeWithTag("automation_rule_error").assertIsDisplayed()
    }

    @Test
    fun connectGroups_isolatesDraftsPerGroupAndUnblocksUsers() {
        var unblockedUid: String? = null
        val groups = listOf(
            ConnectGroup(id = "g1", name = "DSA Circle", groupType = "STUDY_GROUP", adminUid = "u1", memberUids = listOf("u1")),
            ConnectGroup(id = "g2", name = "Gym Crew", groupType = "CHALLENGE", adminUid = "u1", memberUids = listOf("u1"))
        )
        val blocked = listOf(
            BlockedUser(id = "b_u2", userId = "u1", blockedUid = "u2", blockedName = "SpamUser")
        )
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ConnectGroupsSection(
                        myUid = "u1",
                        groups = groups,
                        blockedUsers = blocked,
                        onCreateGroup = { _, _, _ -> },
                        onPostDiscussion = { _, _ -> },
                        onLeaveGroup = {},
                        onReportTarget = { _, _, _ -> },
                        onBlockUser = { _, _, _ -> },
                        onUnblockUser = { unblockedUid = it.blockedUid }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("group_note_input_g1").performScrollTo().performTextInput("Meet at 6pm")
        composeTestRule.onNodeWithTag("group_note_input_g1").assertTextContains("Meet at 6pm")
        composeTestRule.onNodeWithTag("group_note_input_g2").performScrollTo().assertTextContains("")
        assertTrue(composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Meet at 6pm")).fetchSemanticsNodes().size == 1)
        composeTestRule.onNodeWithTag("unblock_user_u2").performScrollTo().performClick()
        assertEquals("u2", unblockedUid)
    }

    @Test
    fun securityCentre_persistsLockPreferenceAndRunsLiveQaAudit() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("razaberry_security_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        var loggedEvent: Pair<String, Boolean>? = null
        var auditRan = false
        composeTestRule.setContent {
            RazaberryTheme(darkTheme = true) {
                SecurityCentreScreen(
                    state = Phase6UiState(),
                    userEmail = "test@razaberry.app",
                    sharingEnabled = true,
                    connectedFriendsCount = 1,
                    onRevokeSession = {},
                    onSaveAiMemory = {},
                    onResetAiMemory = {},
                    onOpenSettings = {},
                    onOpenConnectPrivacy = {},
                    userScopeKey = "u_test",
                    onLockPreferenceChanged = { label, enabled -> loggedEvent = label to enabled },
                    onRunQaAudit = {
                        auditRan = true
                        QaAuditEngine.runAudit(
                            lifeState = LifeOsUiState(profile = UserProfile(userId = "u_test", gender = GenderOption.MALE.name)),
                            p3State = Phase3UiState(),
                            p4State = Phase4UiState(),
                            p6State = Phase6UiState(),
                            deviceLockSecure = true,
                            localSnapshotCount = 1
                        )
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("lock_vault_switch").performScrollTo().performClick()
        assertEquals("Knowledge Vault" to true, loggedEvent)
        assertTrue(prefs.getBoolean("u_test_lock_vault", false))

        composeTestRule.onNodeWithTag("run_qa_audit_button").performScrollTo().performClick()
        assertTrue(auditRan)
        composeTestRule.onNodeWithText("9 Pass").performScrollTo().assertIsDisplayed()
    }
}
