package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.QuickCaptureRouter
import com.example.data.model.QuickCaptureType
import com.example.data.offline.SyncStatusKind
import com.example.data.offline.SyncStatusSnapshot
import com.example.ui.QuickCaptureUiState
import com.example.ui.screens.QuickCaptureFormContent
import com.example.ui.screens.SyncStatusBanner
import com.example.ui.theme.RazaberryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Phase2QuickCaptureRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun syncStatusBanner_showsOfflinePendingAndRetryAction() {
        var retried = false
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                SyncStatusBanner(
                    status = SyncStatusSnapshot(
                        kind = SyncStatusKind.OFFLINE,
                        isOnline = false,
                        pendingCount = 2
                    ),
                    onRetrySync = { retried = true }
                )
            }
        }
        composeRule.onNodeWithTag("sync_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Offline — 2 edit(s) queued safely").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun quickCaptureForm_autoRoutesExpenseAndConfirmsSave() {
        var savedType: QuickCaptureType? = null
        var savedModule = ""
        var savedAmount: Double? = null
        val initialText = "Paid ₹240 lunch at mess"
        val suggested = QuickCaptureRouter.suggestOffline(initialText, "2026-12-21")

        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                QuickCaptureFormContent(
                    state = QuickCaptureUiState(suggestion = suggested),
                    defaultDate = "2026-12-21",
                    onDismiss = {},
                    onTextChangedForRoute = { _, _ -> },
                    onRequestAiRoute = { _, _ -> },
                    onConfirmSave = { type, _, module, _, _, amt, _ ->
                        savedType = type
                        savedModule = module
                        savedAmount = amt
                    },
                    onVoiceUnavailable = {}
                )
            }
        }

        composeRule.onNodeWithTag("quick_capture_input").performTextInput(initialText)
        composeRule.onNodeWithText("Preview Destination: Finance").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_capture_save_button").performScrollTo().performClick()

        assertEquals(QuickCaptureType.EXPENSE, savedType)
        assertEquals("Finance", savedModule)
        assertEquals(240.0, savedAmount ?: 0.0, 0.01)
    }
}
