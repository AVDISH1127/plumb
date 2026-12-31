package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.notifications.NotificationSettings
import com.example.notifications.NotificationTarget
import com.example.notifications.PlumbNotificationManager
import com.example.ui.components.CustomNeedsModulePickerContent
import com.example.ui.components.NotificationSettingsSection
import com.example.ui.theme.PlumbAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlumbUiVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `Custom Needs module picker toggles a module off, saves, and toggles back on`() {
        var savedToggles: FeatureToggles? = null
        var cancelled = false

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                CustomNeedsModulePickerContent(
                    initialToggles = FeatureToggles.AllEnabled,
                    onSave = { savedToggles = it },
                    onCancel = { cancelled = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("custom_modules_active_count")
            .assertIsDisplayed()
            .assertTextContains("16 of 16 modules active")

        // Switch Quick Spotlight off
        composeRule.onNodeWithTag("persona_custom_${FeatureKey.QUICK_SPOTLIGHT.prefKey}")
            .assertIsOn()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("custom_modules_active_count")
            .assertTextContains("15 of 16 modules active")

        // Tap Save -> verify persisted selection (Save button must stay visible without scrolling)
        composeRule.onNodeWithTag("custom_modules_save_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertFalse(cancelled)
        val firstSave = savedToggles
        assertNotNull(firstSave)
        assertEquals(15, firstSave!!.enabledCount)
        assertFalse(firstSave.quickSpotlight)

        // Toggle it back on
        composeRule.onNodeWithTag("persona_custom_${FeatureKey.QUICK_SPOTLIGHT.prefKey}")
            .assertIsOff()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("custom_modules_active_count")
            .assertTextContains("16 of 16 modules active")
        composeRule.onNodeWithTag("custom_modules_save_button").performClick()
        composeRule.waitForIdle()

        val secondSave = savedToggles
        assertNotNull(secondSave)
        assertEquals(16, secondSave!!.enabledCount)
        assertTrue(secondSave.quickSpotlight)
    }

    @Test
    fun `Notifications settings section shows defaults, privacy blur notice, off state, and triggers test button`() {
        var testClicked = false
        var latestSettings = NotificationSettings()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NotificationSettingsSection(
                        activeProfileName = "Personal",
                        settings = latestSettings,
                        privacyBlurEnabled = true,
                        notificationsPermissionGranted = false,
                        permissionDeniedOnce = true,
                        onRequestPermission = {},
                        onOpenSystemNotificationSettings = {},
                        onUpdateSettings = { latestSettings = it },
                        onSendTestNotification = { testClicked = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Notifications are off").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_notifications_privacy_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("notif_switch_daily").performScrollTo().assertIsOff()
        composeRule.onNodeWithText("Time: 9:00 PM").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("notif_switch_weekly").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("notif_switch_bills").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("notif_switch_budget_alerts").performScrollTo().assertIsOn()

        composeRule.onNodeWithTag("settings_test_notification_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(testClicked)
    }

    @Test
    fun `PlumbNotificationManager creates all 4 channels and posts test notification with deep link`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        PlumbNotificationManager.createChannels(app)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelIds = nm.notificationChannels.map { it.id }.toSet()
        assertTrue(PlumbNotificationManager.CHANNEL_DAILY_CHECKIN in channelIds)
        assertTrue(PlumbNotificationManager.CHANNEL_WEEKLY_SUMMARY in channelIds)
        assertTrue(PlumbNotificationManager.CHANNEL_BILL_REMINDERS in channelIds)
        assertTrue(PlumbNotificationManager.CHANNEL_BUDGET_ALERTS in channelIds)

        val posted = PlumbNotificationManager.sendTestNotification(app, privacyBlur = true)
        assertTrue(posted)

        val shadowNm = Shadows.shadowOf(nm)
        assertEquals(1, shadowNm.allNotifications.size)
        val notif = shadowNm.allNotifications.first()
        val shadowPi = Shadows.shadowOf(notif.contentIntent)
        assertEquals(
            NotificationTarget.SETTINGS_NOTIFICATIONS.extraValue,
            shadowPi.savedIntent.getStringExtra(NotificationTarget.EXTRA_KEY)
        )
    }
}
