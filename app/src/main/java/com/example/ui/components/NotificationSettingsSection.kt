package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.notifications.NotificationLogic
import com.example.notifications.NotificationSettings
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsSection(
    activeProfileName: String,
    settings: NotificationSettings,
    privacyBlurEnabled: Boolean,
    notificationsPermissionGranted: Boolean,
    permissionDeniedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
    onUpdateSettings: (NotificationSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    var showTimePicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_notifications_section"),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
    ) {
        HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

        PlumbSectionHeader(
            title = "Notifications & Reminders",
            subtitle = "Saved for $activeProfileName · tap any reminder to open the matching screen"
        )

        // Graceful permission rationale / "Notifications are off" state
        if (!notificationsPermissionGranted) {
            PlumbCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_notifications_off_card"),
                backgroundColor = c.noteBg,
                borderColor = c.noteLine
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Icon(
                            imageVector = if (permissionDeniedOnce) {
                                Icons.Outlined.NotificationsOff
                            } else {
                                Icons.Outlined.NotificationsActive
                            },
                            contentDescription = null,
                            tint = if (permissionDeniedOnce) c.warn else c.brand,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                        Text(
                            text = if (permissionDeniedOnce) {
                                "Notifications are off"
                            } else {
                                "Allow notifications for reminders"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                    }
                    Text(
                        text = if (permissionDeniedOnce) {
                            "Notifications are currently disabled for Plumb. Daily check-ins, Sunday summaries, bill reminders, and budget alerts are paused until you turn notifications on."
                        } else {
                            "Plumb uses notifications only for your daily pace check-in, Sunday summary, recurring bill reminders, and 80%/100% category budget alerts."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(PlumbSpace.Xxs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        if (permissionDeniedOnce) {
                            PlumbPrimaryButton(
                                text = "Open Android Settings",
                                onClick = onOpenSystemNotificationSettings,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_notifications_open_system_button")
                            )
                            PlumbSecondaryButton(
                                text = "Allow",
                                onClick = onRequestPermission,
                                accent = true,
                                compact = true,
                                modifier = Modifier.testTag("settings_notifications_allow_button")
                            )
                        } else {
                            PlumbPrimaryButton(
                                text = "Allow notifications",
                                onClick = onRequestPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_notifications_allow_button")
                            )
                        }
                    }
                }
            }
        }

        if (privacyBlurEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PlumbRadius.ControlShape)
                    .background(c.noteBg)
                    .border(BorderStroke(PlumbDimens.Border, c.noteLine), PlumbRadius.ControlShape)
                    .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                    .testTag("settings_notifications_privacy_notice"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VisibilityOff,
                    contentDescription = null,
                    tint = c.brand,
                    modifier = Modifier.size(PlumbIcon.Sm)
                )
                Text(
                    text = "Privacy blur is on — notifications will show neutral messages with no amounts.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.ink
                )
            }
        }

        PlumbCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_notifications_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Daily check-in + time picker
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onUpdateSettings(settings.copy(dailyCheckInEnabled = !settings.dailyCheckInEnabled))
                        }
                        .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                        ) {
                            Text(
                                text = "Daily check-in",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                            Text(
                                text = "What's left to spend today and how many days remain in this cycle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(PlumbSpace.Sm))
                        Switch(
                            checked = settings.dailyCheckInEnabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings(settings.copy(dailyCheckInEnabled = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.brandInk,
                                checkedTrackColor = c.brand
                            ),
                            modifier = Modifier.testTag("notif_switch_daily")
                        )
                    }

                    Spacer(modifier = Modifier.height(PlumbSpace.Xs))

                    Row(
                        modifier = Modifier
                            .clip(PlumbRadius.ControlShape)
                            .background(c.field)
                            .border(
                                BorderStroke(PlumbDimens.Border, c.lineStrong.copy(alpha = 0.6f)),
                                PlumbRadius.ControlShape
                            )
                            .clickable { showTimePicker = true }
                            .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                            .testTag("notif_daily_time_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = "Pick daily check-in time",
                            tint = c.brand,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                        Text(
                            text = "Time: ${NotificationLogic.formatTime12Hour(settings.dailyCheckInHour, settings.dailyCheckInMinute)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                    }
                }

                HorizontalDivider(
                    thickness = PlumbDimens.Border,
                    color = c.line,
                    modifier = Modifier.padding(horizontal = PlumbSpace.Md)
                )

                // 2. Weekly summary
                PlumbSwitchRow(
                    title = "Weekly summary",
                    subtitle = "Sunday evening recap: spent this week, biggest category, and pace.",
                    checked = settings.weeklySummaryEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings(settings.copy(weeklySummaryEnabled = checked))
                    },
                    switchTestTag = "notif_switch_weekly",
                    showDivider = true
                )

                // 3. Bill & subscription reminders
                PlumbSwitchRow(
                    title = "Bill & subscription reminders",
                    subtitle = "Remind the day before and on the due date for recurring bills.",
                    checked = settings.billRemindersEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings(settings.copy(billRemindersEnabled = checked))
                    },
                    switchTestTag = "notif_switch_bills",
                    showDivider = true
                )

                // 4. Budget alerts
                PlumbSwitchRow(
                    title = "Budget alerts",
                    subtitle = "Notify once when a category passes 80% and once at 100% each month.",
                    checked = settings.budgetAlertsEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings(settings.copy(budgetAlertsEnabled = checked))
                    },
                    switchTestTag = "notif_switch_budget_alerts",
                    showDivider = true
                )

                // 5. Month-end spending comparison (opt-in, lock-screen private, on-device)
                PlumbSwitchRow(
                    title = "Month-end spending comparison",
                    subtitle = "On the 1st morning, compare your completed month's expenses vs the month before. Hidden on lock screen by default.",
                    checked = settings.monthlyComparisonEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings(settings.copy(monthlyComparisonEnabled = checked))
                    },
                    switchTestTag = "notif_switch_monthly_comparison",
                    showDivider = false
                )
            }
        }

        PlumbSecondaryButton(
            text = "Send a test notification",
            onClick = onSendTestNotification,
            leadingIcon = Icons.Outlined.NotificationsActive,
            accent = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_test_notification_button")
        )
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.dailyCheckInHour,
            initialMinute = settings.dailyCheckInMinute,
            is24Hour = false
        )
        PlumbAlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Text(
                    text = "Daily check-in time",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                PlumbPrimaryButton(
                    text = "Save",
                    onClick = {
                        onUpdateSettings(
                            settings.copy(
                                dailyCheckInHour = timePickerState.hour,
                                dailyCheckInMinute = timePickerState.minute
                            )
                        )
                        showTimePicker = false
                    },
                    compact = true,
                    modifier = Modifier.testTag("notif_time_picker_save")
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showTimePicker = false },
                    modifier = Modifier.testTag("notif_time_picker_cancel")
                ) {
                    Text("Cancel", color = c.inkSecondary)
                }
            }
        )
    }
}
