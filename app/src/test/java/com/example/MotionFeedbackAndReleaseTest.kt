package com.example

import android.app.NotificationManager
import android.media.AudioManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.PlumbReleaseCatalog
import com.example.data.PlumbReleasePolicy
import com.example.data.PlumbReleaseStore
import com.example.feedback.PlumbFeedbackPolicy
import com.example.feedback.PlumbFeedbackPreferences
import com.example.feedback.PlumbFeedbackPreferencesStore
import com.example.ui.components.PlumbDashboardSkeleton
import com.example.ui.components.PlumbFinanceLoader
import com.example.ui.components.PlumbLoaderSize
import com.example.ui.components.PlumbLoaderVariant
import com.example.ui.components.PlumbSuccessBurst
import com.example.ui.components.PlumbSuccessEvent
import com.example.ui.components.PlumbWhatsNewModal
import com.example.ui.theme.PlumbAppTheme
import com.example.ui.theme.ProvidePlumbReducedMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MotionFeedbackAndReleaseTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `finance loader exposes accessible labels and respects reduced motion`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                ProvidePlumbReducedMotion(reduced = true) {
                    PlumbFinanceLoader(
                        variant = PlumbLoaderVariant.RUPEE_COIN,
                        size = PlumbLoaderSize.Featured,
                        statusLabel = "Loading your ledger…"
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Loading your ledger…").assertIsDisplayed()
        composeRule.onNode(hasContentDescription("Loading your ledger…")).assertExists()
        composeRule.onNodeWithTag("plumb_loader_glyph_static", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `finance loader uses animated glyph when motion is enabled`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PlumbAppTheme(darkTheme = true) {
                ProvidePlumbReducedMotion(reduced = false) {
                    PlumbFinanceLoader(
                        variant = PlumbLoaderVariant.CLOUD_SYNC,
                        size = PlumbLoaderSize.Compact,
                        statusLabel = "Syncing cloud vault…"
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("plumb_loader_cloud_sync").assertExists()
        composeRule.onNodeWithTag("plumb_loader_glyph_animated", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Syncing cloud vault…").assertIsDisplayed()
    }

    @Test
    fun `all five finance loader variants compose cleanly under reduced motion`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                ProvidePlumbReducedMotion(reduced = true) {
                    androidx.compose.foundation.layout.Column {
                        PlumbLoaderVariant.entries.forEach { variant ->
                            PlumbFinanceLoader(
                                variant = variant,
                                size = PlumbLoaderSize.Inline,
                                statusLabel = variant.defaultStateLabel,
                                inlineHorizontal = true
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        PlumbLoaderVariant.entries.forEach { variant ->
            composeRule.onNodeWithTag("plumb_loader_${variant.name.lowercase()}").assertExists()
        }
    }

    @Test
    fun `dashboard skeleton renders under reduced motion with rupee loader label`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                ProvidePlumbReducedMotion(reduced = true) {
                    PlumbDashboardSkeleton()
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_loading_skeleton").assertIsDisplayed()
        composeRule.onNodeWithText("Loading your ledger…").assertIsDisplayed()
        composeRule.onNodeWithTag("plumb_loader_glyph_static", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `success burst displays confirmation label and detail under reduced motion`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                ProvidePlumbReducedMotion(reduced = true) {
                    PlumbSuccessBurst(
                        event = PlumbSuccessEvent(id = 1L, label = "Entry saved", detail = "Coffee Shop"),
                        onFinished = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.onNodeWithTag("plumb_success_burst").assertIsDisplayed()
        composeRule.onNodeWithText("Entry saved").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee Shop").assertIsDisplayed()
    }

    @Test
    fun `feedback preferences persist across store instances`() {
        val backing = InMemorySharedPreferences()
        val storeA = PlumbFeedbackPreferencesStore(backing)
        assertEquals(PlumbFeedbackPreferences(hapticsEnabled = true, tonesEnabled = false), storeA.load())

        storeA.save(PlumbFeedbackPreferences(hapticsEnabled = false, tonesEnabled = true))

        val storeB = PlumbFeedbackPreferencesStore(backing)
        assertEquals(PlumbFeedbackPreferences(hapticsEnabled = false, tonesEnabled = true), storeB.load())
    }

    @Test
    fun `feedback policy strictly respects opt-in, silent, vibrate, DND, and volume`() {
        // Enabled + normal + DND off + volume > 0 -> play
        assertTrue(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = true,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
                systemStreamVolume = 4
            )
        )
        // Disabled -> never play
        assertFalse(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = false,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
                systemStreamVolume = 4
            )
        )
        // Silent or vibrate -> never play
        assertFalse(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = true,
                ringerMode = AudioManager.RINGER_MODE_SILENT,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
                systemStreamVolume = 4
            )
        )
        assertFalse(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = true,
                ringerMode = AudioManager.RINGER_MODE_VIBRATE,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
                systemStreamVolume = 4
            )
        )
        // DND active -> never play
        assertFalse(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = true,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                systemStreamVolume = 4
            )
        )
        assertFalse(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = true,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_NONE,
                systemStreamVolume = 4
            )
        )
        // Zero volume -> never play
        assertFalse(
            PlumbFeedbackPolicy.shouldPlayTone(
                tonesEnabled = true,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
                systemStreamVolume = 0
            )
        )
        // Haptic gating respects both app toggle and system setting
        assertTrue(PlumbFeedbackPolicy.shouldPerformHaptic(hapticsEnabled = true, systemHapticsEnabled = true))
        assertFalse(PlumbFeedbackPolicy.shouldPerformHaptic(hapticsEnabled = false, systemHapticsEnabled = true))
        assertFalse(PlumbFeedbackPolicy.shouldPerformHaptic(hapticsEnabled = true, systemHapticsEnabled = false))
    }

    @Test
    fun `release store shows What's New once per version upgrade and never regresses`() {
        assertTrue(PlumbReleasePolicy.shouldShowWhatsNew(lastSeenVersionCode = 0, currentVersionCode = 4))
        assertTrue(PlumbReleasePolicy.shouldShowWhatsNew(lastSeenVersionCode = 3, currentVersionCode = 4))
        assertFalse(PlumbReleasePolicy.shouldShowWhatsNew(lastSeenVersionCode = 4, currentVersionCode = 4))
        assertFalse(PlumbReleasePolicy.shouldShowWhatsNew(lastSeenVersionCode = 5, currentVersionCode = 4))

        val backing = InMemorySharedPreferences()
        val store = PlumbReleaseStore(backing)
        assertEquals(0, store.lastSeenVersionCode())
        assertTrue(store.shouldShowFor(4))

        store.markVersionSeen(4)
        assertEquals(4, store.lastSeenVersionCode())
        assertFalse(store.shouldShowFor(4))
        // Re-marking an older code must not regress
        store.markVersionSeen(2)
        assertEquals(4, store.lastSeenVersionCode())
        // Next version triggers again
        assertTrue(store.shouldShowFor(5))

        // Verify catalog contains v4 and extensible history
        assertTrue(PlumbReleaseCatalog.entries.any { it.versionCode == 4 })
        assertTrue(PlumbReleaseCatalog.entries.size >= 4)
    }

    @Test
    fun `What's New modal renders release cards and dismisses cleanly`() {
        var dismissCount = 0
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PlumbWhatsNewModal(
                    currentVersionCode = 5,
                    onDismiss = { dismissCount += 1 }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("whats_new_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("release_card_v5").assertIsDisplayed()
        composeRule.onNodeWithText("v1.0.0-beta.1 · Build 5").assertIsDisplayed()
        composeRule.onNodeWithTag("release_card_v4").assertExists()
        composeRule.onNodeWithTag("whats_new_dismiss_button").performClick()
        assertEquals(1, dismissCount)
    }
}
