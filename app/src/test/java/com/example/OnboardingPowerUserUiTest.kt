package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.FeatureTogglesStore
import com.example.data.LocalGuestRepository
import com.example.data.UserPersona
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-xhdpi")
class OnboardingPowerUserUiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun clearOnboardingAndGuestPrefs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.fromResource(context)
                ?: FirebaseOptions.Builder()
                    .setApplicationId("1:000000000000:android:0000000000000000")
                    .setApiKey("test-api-key")
                    .setProjectId("test-project-id")
                    .build()
            FirebaseApp.initializeApp(context, options)
        }
        context.getSharedPreferences("plumb_feature_toggles", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("plumb_guest_ledger_v3", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("plumb_local_profiles_v1", Context.MODE_PRIVATE)
            .edit().clear().commit()
        LocalGuestRepository.setGuestSessionActive(context, true)
    }

    @Test
    fun `onboarding sheet Continue as Power User dismisses onboarding and reaches Overview with sample banner`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("Personalize your Plumb")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Personalize your Plumb").assertIsDisplayed()

            // Tap the exact "Continue as Power User (All Features) (16 modules)" button
            val powerUserButtonText = "Continue as Power User (All Features) (16 modules)"
            composeRule.onNodeWithText(powerUserButtonText)
                .assertIsDisplayed()
                .assertIsEnabled()
                .performClick()

            // Verify onboarding sheet closes and app reaches Overview with the sample data banner
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("Personalize your Plumb")
                    .fetchSemanticsNodes().isEmpty() &&
                    composeRule.onAllNodesWithText("Sample data is active", substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
            }

            composeRule.onNodeWithText("Personalize your Plumb").assertDoesNotExist()
            composeRule.onNodeWithTag("overview_screen_list").assertIsDisplayed()
            composeRule.onNodeWithTag("overview_sample_banner").assertIsDisplayed()
            composeRule.onNodeWithText("Sample data is active", substring = true).assertIsDisplayed()

            val store = FeatureTogglesStore(context)
            assertTrue(store.hasCompletedSetup(LocalGuestRepository.GUEST_USER_ID))
            assertEquals(UserPersona.EVERYTHING, store.loadPersona(LocalGuestRepository.GUEST_USER_ID))
        }
    }
}
