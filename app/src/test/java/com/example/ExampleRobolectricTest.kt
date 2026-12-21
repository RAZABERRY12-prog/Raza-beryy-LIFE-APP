package com.example

import android.content.Context
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.GenderOption
import com.example.data.model.UserProfile
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.RazaberryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appMetadataAndFirebaseResourcesArePresent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Razaberry LifeOS", context.getString(R.string.app_name))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue(dbId.isNotBlank())
        val webClientResId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        assertTrue("default_web_client_id must be generated from google-services.json", webClientResId != 0)
    }

    @Test
    fun authGateScreen_rendersGoogleSignInButton() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                AuthGateScreen(
                    errorMessage = null,
                    onAuthSuccess = {},
                    onAuthError = {}
                )
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithText("RAZABERRY LIFEOS").assertIsDisplayed()
    }

    @Test
    fun onboardingScreen_rendersGenderChipsAndActionButton() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                OnboardingScreen(
                    initialProfile = UserProfile(gender = GenderOption.PREFER_NOT_TO_SAY.name),
                    isEditingExisting = false,
                    onComplete = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("gender_female").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("gender_male").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("complete_onboarding_button").assertExists()
    }

    @Test
    fun herCycleScreen_isStrictlyUnmountedUnlessGenderIsFemale() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                com.example.ui.screens.HerCycleScreen(
                    state = com.example.ui.LifeOsUiState(
                        isLoading = false,
                        profile = UserProfile(userId = "u1", gender = GenderOption.MALE.name)
                    ),
                    onSaveHerProfile = {},
                    onLogHerEntry = {},
                    onRequestAiComfort = { _, _, _, _ -> },
                    onApplyConfirmedAdjustment = { _, _ -> },
                    onWipeAllHerData = {}
                )
            }
        }
        composeRule.onNodeWithText("RAZABERRY HER — 100% Isolated").assertDoesNotExist()
    }

    @Test
    fun herCycleScreen_rendersDisclaimerAndOnboardingWhenGenderIsFemale() {
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                com.example.ui.screens.HerCycleScreen(
                    state = com.example.ui.LifeOsUiState(
                        isLoading = false,
                        profile = UserProfile(userId = "u1", gender = GenderOption.FEMALE.name)
                    ),
                    onSaveHerProfile = {},
                    onLogHerEntry = {},
                    onRequestAiComfort = { _, _, _, _ -> },
                    onApplyConfirmedAdjustment = { _, _ -> },
                    onWipeAllHerData = {}
                )
            }
        }
        composeRule.onNodeWithText("RAZABERRY HER — 100% Isolated").assertIsDisplayed()
        composeRule.onNodeWithText("Menstrual Onboarding (Optional & Skippable)").performScrollTo().assertIsDisplayed()
    }
}
