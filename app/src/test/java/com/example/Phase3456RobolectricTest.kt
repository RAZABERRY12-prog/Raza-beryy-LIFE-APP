package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.data.backup.BackupManager
import com.example.data.model.AiMemorySettings
import com.example.data.model.WellbeingSettings
import com.example.ui.Phase3UiState
import com.example.ui.Phase4UiState
import com.example.ui.Phase6UiState
import com.example.ui.screens.AutomationLabScreen
import com.example.ui.screens.DigitalWellbeingScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.FocusStudioScreen
import com.example.ui.screens.KnowledgeVaultScreen
import com.example.ui.screens.SecurityCentreScreen
import com.example.ui.theme.RazaberryTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3456RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun focusStudioScreen_rendersCleanlyInDarkMode() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                FocusStudioScreen(
                    state = Phase3UiState(),
                    selectedDate = "2026-12-21",
                    availableFreeMinutes = 60,
                    onStartSession = { _, _, _, _, _, _, _ -> },
                    onTogglePause = {},
                    onExtend = {},
                    onUpdateNotes = { _, _ -> },
                    onLogDistraction = {},
                    onStopToReview = {},
                    onSaveReview = { _, _, _, _, _ -> },
                    onDiscardTimer = {}
                )
            }
        }
        composeRule.onNodeWithText("Focus Studio", substring = true).assertIsDisplayed()
    }

    @Test
    fun knowledgeVaultScreen_rendersPrivateNotice() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = false) {
                KnowledgeVaultScreen(
                    state = Phase3UiState(),
                    selectedDate = "2026-12-21",
                    onCreateFolder = { _, _ -> },
                    onSaveNote = {},
                    onToggleFavorite = {},
                    onDeleteNote = {},
                    onToggleSelectForAi = {},
                    onAskAiAssistant = { _, _ -> },
                    onConvertFlashcard = {}
                )
            }
        }
        composeRule.onNodeWithText("Knowledge Vault", substring = true).assertIsDisplayed()
    }

    @Test
    fun financeScreen_showsZeroPinOtpSafetyNotice() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                FinanceScreen(
                    state = Phase4UiState(),
                    selectedDate = "2026-12-21",
                    onSaveTransaction = {},
                    onDeleteTransaction = {},
                    onSaveBudget = {},
                    onSaveGoal = {},
                    onDeleteGoal = {}
                )
            }
        }
        composeRule.onNodeWithTag("finance_screen").assertIsDisplayed()
        composeRule.onNodeWithText("UPI PIN", substring = true).assertIsDisplayed()
    }

    @Test
    fun automationWellbeingAndSecurity_renderCleanly() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                SecurityCentreScreen(
                    state = Phase6UiState(aiMemorySettings = AiMemorySettings()),
                    userEmail = "student@cit.edu",
                    sharingEnabled = true,
                    connectedFriendsCount = 1,
                    onRevokeSession = {},
                    onSaveAiMemory = {},
                    onResetAiMemory = {},
                    onOpenSettings = {},
                    onOpenConnectPrivacy = {}
                )
            }
        }
        composeRule.onNodeWithTag("security_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Security & Privacy Centre").assertIsDisplayed()
    }

    @Test
    fun digitalWellbeing_rendersHonestDisclosure() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = false) {
                DigitalWellbeingScreen(
                    settings = WellbeingSettings(enabled = true),
                    onSaveSettings = {}
                )
            }
        }
        composeRule.onNodeWithTag("digital_wellbeing_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Honest Disclosure", substring = true).assertIsDisplayed()
    }

    @Test
    fun automationLab_rendersRuleBuilder() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                AutomationLabScreen(
                    state = Phase4UiState(),
                    selectedDate = "2026-12-21",
                    onSaveRule = {},
                    onDuplicateRule = {},
                    onDeleteRule = {},
                    onTestEvaluate = { _, _, _, _ -> },
                    onUpdateLogStatus = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("automation_lab_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("automation_save_rule_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun backupManager_buildsRestorePreviewAndCsv() {
        val sample = """{"schedule_blocks":[{"title":"Study"}],"vault_items":[]}"""
        val preview = BackupManager.buildRestorePreview(sample)
        org.junit.Assert.assertTrue(preview.valid)
        org.junit.Assert.assertEquals(1, preview.collectionCounts["schedule_blocks"])
        org.junit.Assert.assertEquals(0, preview.collectionCounts["vault_items"])
        val csv = BackupManager.jsonToSummaryCsv(sample)
        org.junit.Assert.assertTrue(csv.contains("\"schedule_blocks\",1"))
    }
}
