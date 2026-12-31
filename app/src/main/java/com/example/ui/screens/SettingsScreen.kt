package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.data.PlumbAccent
import com.example.data.PlumbBackgroundStyle
import com.example.data.PlumbCardSurface
import com.example.data.PlumbCurrency
import com.example.data.PlumbLanguage
import com.example.data.PlumbLocalProfile
import com.example.data.UserPersona
import com.example.data.isEnabled
import com.example.domain.PLUMB_PC_WEB_URL
import com.example.domain.SupabaseSession
import com.example.domain.SyncHistoryEntry
import com.example.notifications.NotificationSettings
import com.example.ui.components.AppInfoSection
import com.example.ui.components.NotificationSettingsSection
import com.example.ui.components.PlumbCard
import com.example.ui.components.PlumbChip
import com.example.ui.components.PlumbLabeledChipGroup
import com.example.ui.components.PlumbPrimaryButton
import com.example.ui.components.PlumbSecondaryButton
import com.example.ui.components.PlumbSectionHeader
import com.example.ui.components.PlumbSwitchRow
import com.example.ui.components.SupabaseSheetTab
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.plumbStaggeredEnter
import com.example.ui.theme.rememberInitialListReveal
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.ThemePreference
import java.util.Locale

@Composable
fun SettingsScreen(
    data: FinTrackDashboardData,
    photoUrl: String?,
    isGuestMode: Boolean,
    themePreference: ThemePreference,
    privacyBlurEnabled: Boolean,
    currentPersona: UserPersona,
    features: FeatureToggles,
    activeProfile: PlumbLocalProfile,
    profileCount: Int,
    supabaseSession: SupabaseSession?,
    isSupabaseConfigured: Boolean,
    latestSyncEvent: SyncHistoryEntry?,
    syncHistoryCount: Int,
    notificationSettings: NotificationSettings,
    notificationsPermissionGranted: Boolean,
    notificationPermissionDeniedOnce: Boolean,
    smsPendingCount: Int = 0,
    isSaving: Boolean,
    onSignInWithGoogleFromGuest: () -> Unit,
    onOpenSmsInbox: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
    onUpdateNotificationSettings: (NotificationSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onSelectCurrency: (PlumbCurrency) -> Unit,
    onSelectLanguage: (PlumbLanguage) -> Unit,
    onSaveUpiId: (String) -> Unit,
    onTogglePrivacyBlur: (Boolean) -> Unit,
    onOpenPersonaPicker: () -> Unit,
    onOpenProfileSwitcher: () -> Unit,
    onLockProfileNow: (() -> Unit)?,
    onOpenSupabaseSheet: (SupabaseSheetTab) -> Unit,
    onOpenPcWebDirect: () -> Unit,
    onToggleFeature: (FeatureKey, Boolean) -> Unit,
    onSetAllFeatures: (FeatureToggles) -> Unit,
    onUpdateFallbackBudget: (Double) -> Unit,
    onOpenBulkImport: () -> Unit,
    onOpenAutoRules: () -> Unit,
    onOpenPdfReport: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onRestoreFromJsonDirect: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenAppInfo: (AppInfoSection) -> Unit,
    onRequestClearSampleData: () -> Unit,
    onSignOut: () -> Unit,
    bottomPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
    activeAccentId: String = data.profile.accentId ?: PlumbAccent.TEAL.id,
    backgroundStyle: PlumbBackgroundStyle = PlumbBackgroundStyle.SOFT_MESH,
    cardSurface: PlumbCardSurface = PlumbCardSurface.TRANSLUCENT_GLASS,
    feedbackPreferences: com.example.feedback.PlumbFeedbackPreferences = com.example.feedback.PlumbFeedbackPreferences(),
    onUpdateFeedbackPreferences: (com.example.feedback.PlumbFeedbackPreferences) -> Unit = {},
    onPreviewFeedback: () -> Unit = {}
) {
    val c = PlumbTheme.colors
    val revealState = rememberInitialListReveal("settings_initial_reveal")
    var budgetText by remember(data.profile.monthlyBudgetLimit) {
        mutableStateOf(String.format(Locale.US, "%.0f", data.profile.monthlyBudgetLimit))
    }
    var upiText by remember(data.profile.upiId) {
        mutableStateOf(data.profile.upiId.orEmpty())
    }
    val currentAccent = PlumbAccent.fromId(data.profile.accentId)
    val currentCurrency = PlumbCurrency.fromCode(data.profile.currencyCode)
    val currentLanguage = PlumbLanguage.fromCode(data.profile.languageCode)

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = PlumbDimens.MaxContentWidth)
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(
            start = PlumbSpace.Md,
            end = PlumbSpace.Md,
            top = PlumbSpace.Xs,
            bottom = bottomPadding.calculateBottomPadding() + 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Lg)
    ) {
        // 1. Account, Profiles & Supabase Cloud Sync
        item(key = "settings_account", contentType = "settings_section") {
            Column(
                modifier = Modifier.plumbStaggeredEnter(0, revealState),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbSectionHeader(title = "Account, Profiles & Sync")

                PlumbCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PlumbSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(c.brand),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = "Profile avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (isGuestMode) {
                                    Icon(
                                        imageVector = Icons.Outlined.PersonOutline,
                                        contentDescription = "Guest avatar",
                                        tint = c.brandInk,
                                        modifier = Modifier.size(PlumbIcon.Lg)
                                    )
                                } else {
                                    Text(
                                        text = data.profile.displayName.firstOrNull()?.uppercase() ?: "P",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.brandInk
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (isGuestMode) "Guest" else data.profile.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink
                                )
                                Text(
                                    text = if (isGuestMode) {
                                        "On-device session · No account required"
                                    } else {
                                        data.profile.email ?: "Signed in with Google"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(PlumbSpace.Xxs))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                ) {
                                    Icon(
                                        imageVector = if (isGuestMode) Icons.Outlined.PhoneAndroid else Icons.Outlined.CloudDone,
                                        contentDescription = null,
                                        tint = if (isGuestMode) c.brand else c.good,
                                        modifier = Modifier.size(PlumbIcon.Sm)
                                    )
                                    Text(
                                        text = if (isGuestMode) {
                                            "Guest Mode · Stored locally on this device"
                                        } else {
                                            "Google account signed in · Firestore live"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isGuestMode) c.brand else c.good
                                    )
                                }
                            }
                        }

                        if (isGuestMode) {
                            PlumbPrimaryButton(
                                text = stringResource(R.string.sign_in_with_google_cloud_sync),
                                onClick = onSignInWithGoogleFromGuest,
                                leadingIcon = Icons.Outlined.VerifiedUser,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_guest_google_signin_button")
                            )
                        }
                    }
                }

                // Active Profile Switching & PIN/Password Security Card
                PlumbCard(
                    onClick = onOpenProfileSwitcher,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_profiles_card")
                ) {
                    Column(
                        modifier = Modifier.padding(PlumbSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeProfile.avatarColorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeProfile.name.firstOrNull()?.uppercase() ?: "P",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                                ) {
                                    Text(
                                        text = "Profile: ${activeProfile.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink
                                    )
                                    if (activeProfile.isLocked) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "PIN protected",
                                            tint = c.brand,
                                            modifier = Modifier.size(PlumbIcon.Sm)
                                        )
                                    }
                                }
                                Text(
                                    text = "$profileCount profile${if (profileCount == 1) "" else "s"} · ${if (activeProfile.isLocked) "${activeProfile.lockMode.label} enabled" else "No PIN/password lock"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            PlumbSecondaryButton(
                                text = "Switch / PIN Lock",
                                onClick = onOpenProfileSwitcher,
                                leadingIcon = Icons.Outlined.PeopleOutline,
                                accent = true,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_switch_profile_button")
                            )
                            if (onLockProfileNow != null) {
                                PlumbSecondaryButton(
                                    text = "Lock",
                                    onClick = onLockProfileNow,
                                    leadingIcon = Icons.Outlined.Lock,
                                    compact = true,
                                    modifier = Modifier.testTag("settings_lock_now_button")
                                )
                            }
                        }
                    }
                }

                // Supabase Sync + Link to Plumb Web for PC + Sync History Card
                PlumbCard(
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = c.noteBg,
                    borderColor = c.noteLine
                ) {
                    Column(
                        modifier = Modifier.padding(PlumbSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudSync,
                                    contentDescription = null,
                                    tint = c.brand,
                                    modifier = Modifier.size(PlumbIcon.Md)
                                )
                                Text(
                                    text = "Supabase Sync & PC Web",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.ink
                                )
                            }
                            Text(
                                text = when {
                                    !isSupabaseConfigured -> "Setup key"
                                    supabaseSession != null -> "Linked"
                                    else -> "Connect"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (supabaseSession != null) c.good else c.brand
                            )
                        }

                        Text(
                            text = when {
                                latestSyncEvent != null -> "Last sync: ${latestSyncEvent.formattedTime} · ${latestSyncEvent.summary}"
                                supabaseSession != null -> "Connected as ${supabaseSession.email ?: "Supabase user"} · Ready to sync with Plumb Web on PC."
                                else -> "Sync your ledger with Plumb Web for PC ($PLUMB_PC_WEB_URL) using Supabase + Google Sign-In."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary
                        )

                        PlumbPrimaryButton(
                            text = if (supabaseSession != null) "Sync Now with Supabase" else "Connect Supabase & Link Google",
                            onClick = { onOpenSupabaseSheet(SupabaseSheetTab.CLOUD_SYNC) },
                            leadingIcon = Icons.Outlined.CloudSync,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_supabase_sync_button")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            PlumbSecondaryButton(
                                text = "PC Web",
                                onClick = onOpenPcWebDirect,
                                leadingIcon = Icons.Outlined.Computer,
                                trailingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                accent = true,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_pc_web_button")
                            )
                            PlumbSecondaryButton(
                                text = if (syncHistoryCount > 0) "History ($syncHistoryCount)" else "Sync History",
                                onClick = { onOpenSupabaseSheet(SupabaseSheetTab.HISTORY) },
                                leadingIcon = Icons.Outlined.History,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_sync_history_button")
                            )
                        }
                    }
                }
            }
        }

        // 2. Appearance & Privacy
        item(key = "settings_appearance", contentType = "settings_section") {
            Column(
                modifier = Modifier.plumbStaggeredEnter(1, revealState),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbSectionHeader(title = "Appearance & Privacy")

                // 3-segment Theme Switcher
                val segContainerBg = if (c.isGlassSurface) c.glassField else c.field
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PlumbRadius.ControlShape)
                        .border(
                            BorderStroke(
                                PlumbDimens.Border,
                                if (c.isGlassSurface) c.glassBorder else c.lineStrong.copy(alpha = 0.7f)
                            ),
                            PlumbRadius.ControlShape
                        )
                        .background(segContainerBg)
                ) {
                    ThemePreference.entries.forEach { pref ->
                        val active = themePreference == pref
                        val segInteraction = rememberPressInteractionSource()
                        val segBg by animateColorAsState(
                            targetValue = if (active) c.brand else Color.Transparent,
                            animationSpec = PlumbMotion.fastSpec(),
                            label = "theme_seg_bg_${pref.name}"
                        )
                        val segInk by animateColorAsState(
                            targetValue = if (active) c.brandInk else c.ink,
                            animationSpec = PlumbMotion.fastSpec(),
                            label = "theme_seg_ink_${pref.name}"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .plumbPressScale(segInteraction, pressedScale = 0.96f)
                                .background(segBg)
                                .clickable(
                                    interactionSource = segInteraction,
                                    indication = LocalIndication.current,
                                    onClick = { onSelectTheme(pref) }
                                )
                                .padding(vertical = PlumbSpace.Sm)
                                .testTag("theme_option_${pref.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = pref.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = segInk
                            )
                        }
                    }
                }

                if (features.themeStudio) {
                    PlumbCard(
                        onClick = onOpenThemeStudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_theme_studio_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(c.brand)
                                        .border(BorderStroke(PlumbDimens.Border, c.lineStrong), CircleShape)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Colors & background",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "${PlumbAccent.displayLabel(activeAccentId)} · ${backgroundStyle.label} · ${cardSurface.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = "Open Colors & background",
                                tint = c.brand,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                    }
                }

                PlumbCard(modifier = Modifier.fillMaxWidth()) {
                    PlumbSwitchRow(
                        title = "Privacy blur",
                        subtitle = "Mask amounts across Overview, Activity, and Budgets.",
                        checked = privacyBlurEnabled,
                        onCheckedChange = onTogglePrivacyBlur,
                        switchTestTag = "settings_privacy_switch",
                        showDivider = true
                    )
                    PlumbSwitchRow(
                        title = "Success haptics",
                        subtitle = "Subtle tactile confirmation when saving entries (follows system settings).",
                        checked = feedbackPreferences.hapticsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateFeedbackPreferences(feedbackPreferences.copy(hapticsEnabled = enabled))
                        },
                        switchTestTag = "settings_haptics_switch",
                        showDivider = true
                    )
                    PlumbSwitchRow(
                        title = "Success UI tone",
                        subtitle = "Optional short non-musical system tick on save (auto-muted in Silent & DND).",
                        checked = feedbackPreferences.tonesEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateFeedbackPreferences(feedbackPreferences.copy(tonesEnabled = enabled))
                        },
                        switchTestTag = "settings_tones_switch",
                        showDivider = true
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reduced motion follows system animations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                        PlumbSecondaryButton(
                            text = "Preview",
                            onClick = onPreviewFeedback,
                            compact = true,
                            modifier = Modifier.testTag("settings_preview_feedback_button")
                        )
                    }
                }
            }
        }

        // 2b. Currency, Language & UPI ID
        item(key = "settings_locale_upi", contentType = "settings_section") {
            Column(
                modifier = Modifier.plumbStaggeredEnter(2, revealState),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbSectionHeader(title = "Currency, Language & UPI")

                PlumbLabeledChipGroup(
                    label = "Currency",
                    labelTestTag = "settings_currency_label",
                    flowTestTag = "settings_currency_chips"
                ) {
                    PlumbCurrency.entries.forEach { curr ->
                        PlumbChip(
                            label = "${curr.symbol} ${curr.code}",
                            selected = curr == currentCurrency,
                            onClick = { onSelectCurrency(curr) },
                            modifier = Modifier.testTag("settings_currency_${curr.code.lowercase()}")
                        )
                    }
                }

                PlumbLabeledChipGroup(
                    label = "Language",
                    labelTestTag = "settings_language_label",
                    flowTestTag = "settings_language_chips"
                ) {
                    PlumbLanguage.entries.forEach { lang ->
                        PlumbChip(
                            label = lang.label,
                            selected = lang == currentLanguage,
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier.testTag("settings_lang_${lang.code.lowercase()}")
                        )
                    }
                }

                if (features.splitsAndQr) {
                    Text(
                        text = "Payee UPI ID (used to generate UPI payment QR codes in Splits & IOUs)",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = upiText,
                            onValueChange = { upiText = it },
                            placeholder = { Text("name@upi", color = c.inkSecondary) },
                            singleLine = true,
                            shape = PlumbRadius.ControlShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.brand,
                                unfocusedBorderColor = c.lineStrong.copy(alpha = 0.7f),
                                focusedContainerColor = if (c.isGlassSurface) c.glassField else c.field,
                                unfocusedContainerColor = if (c.isGlassSurface) c.glassField else c.field,
                                focusedTextColor = c.ink,
                                unfocusedTextColor = c.ink
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_upi_input")
                        )
                        PlumbPrimaryButton(
                            text = "Save",
                            onClick = { onSaveUpiId(upiText) },
                            enabled = !isSaving,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("settings_upi_save")
                        )
                    }
                }
            }
        }

        // 2b-bis. Notifications & Reminders
        item(key = "settings_notifications", contentType = "settings_section") {
            NotificationSettingsSection(
                activeProfileName = activeProfile.name,
                settings = notificationSettings,
                privacyBlurEnabled = privacyBlurEnabled,
                notificationsPermissionGranted = notificationsPermissionGranted,
                permissionDeniedOnce = notificationPermissionDeniedOnce,
                onRequestPermission = onRequestNotificationPermission,
                onOpenSystemNotificationSettings = onOpenSystemNotificationSettings,
                onUpdateSettings = onUpdateNotificationSettings,
                onSendTestNotification = onSendTestNotification
            )
        }

        // 2c. Features & Modules (Every App Feature Toggleable)
        item(key = "settings_feature_toggles", contentType = "settings_section") {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                PlumbSectionHeader(
                    title = "Features & Modules",
                    subtitle = "${features.enabledCount} of ${FeatureToggles.TOTAL_FEATURES} modules active · tailored to your profile"
                )

                // Active Persona Card
                PlumbCard(
                    onClick = onOpenPersonaPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_persona_card"),
                    backgroundColor = c.noteBg,
                    borderColor = c.noteLine
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PlumbSpace.Md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Profile type: ${currentPersona.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                            Text(
                                text = currentPersona.highlightTag,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                        PlumbSecondaryButton(
                            text = "Change",
                            onClick = onOpenPersonaPicker,
                            accent = true,
                            compact = true,
                            modifier = Modifier.testTag("settings_change_persona_button")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    PlumbSecondaryButton(
                        text = "Enable all",
                        onClick = { onSetAllFeatures(FeatureToggles.AllEnabled) },
                        accent = true,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_features_enable_all")
                    )
                    PlumbSecondaryButton(
                        text = "Minimal mode",
                        onClick = { onSetAllFeatures(FeatureToggles.Minimal) },
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_features_minimal")
                    )
                }

                PlumbCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_feature_toggles_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FeatureKey.entries.forEachIndexed { index, key ->
                            val enabled = features.isEnabled(key)
                            PlumbSwitchRow(
                                title = key.title,
                                subtitle = key.description,
                                checked = enabled,
                                onCheckedChange = { checked -> onToggleFeature(key, checked) },
                                switchTestTag = "toggle_${key.prefKey}",
                                showDivider = index < FeatureKey.entries.lastIndex
                            )
                        }
                    }
                }
            }
        }

        // 3. Default Monthly Cap (fallback when no per-category limits are set)
        item(key = "settings_monthly_cap") {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                PlumbSectionHeader(
                    title = "Fallback Monthly Budget",
                    subtitle = "Used in Budgets when no category limits are set."
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) budgetText = clean
                        },
                        prefix = { Text("${data.profile.currencySymbol} ", color = c.inkSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = PlumbRadius.ControlShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.brand,
                            unfocusedBorderColor = c.lineStrong.copy(alpha = 0.7f),
                            focusedContainerColor = if (c.isGlassSurface) c.glassField else c.field,
                            unfocusedContainerColor = if (c.isGlassSurface) c.glassField else c.field,
                            focusedTextColor = c.ink,
                            unfocusedTextColor = c.ink
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_budget_input")
                    )
                    PlumbPrimaryButton(
                        text = "Save",
                        onClick = {
                            val parsed = budgetText.toDoubleOrNull()
                            if (parsed != null && parsed > 0.0) {
                                onUpdateFallbackBudget(parsed)
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("settings_budget_save")
                    )
                }
            }
        }

        // 3.5. SMS Capture (hidden when SMS capture module is switched off)
        if (features.smsCapture) {
            item(key = "settings_sms_capture") {
                Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                    HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                    PlumbSectionHeader(
                        title = "SMS Capture",
                        subtitle = "Parse Indian bank, card & UPI alerts on your device. Raw messages are never stored or uploaded.",
                        trailingContent = if (smsPendingCount > 0) {
                            {
                                Box(
                                    modifier = Modifier
                                        .clip(PlumbRadius.PillShape)
                                        .background(c.brand)
                                        .padding(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xxs)
                                        .testTag("settings_sms_badge")
                                ) {
                                    Text(
                                        text = "$smsPendingCount pending",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = c.brandInk
                                    )
                                }
                            }
                        } else null
                    )
                    PlumbSecondaryButton(
                        text = if (smsPendingCount > 0) {
                            "Open From SMS ($smsPendingCount pending)"
                        } else {
                            "Open From SMS / Paste an alert"
                        },
                        onClick = onOpenSmsInbox,
                        leadingIcon = Icons.Outlined.Sms,
                        accent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_sms_capture_button")
                    )
                }
            }
        }

        // 4. Import & Automation
        if (features.importAndAutoRules) {
            item(key = "settings_import_rules") {
                Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                    HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                    PlumbSectionHeader(title = "Import & Automation")
                    PlumbSecondaryButton(
                        text = "Import Bank SMS / Text / CSV",
                        onClick = onOpenBulkImport,
                        leadingIcon = Icons.Outlined.FileUpload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_bulk_import_button")
                    )
                    PlumbSecondaryButton(
                        text = "Smart Auto-Rules (${data.autoRules.size})",
                        onClick = onOpenAutoRules,
                        leadingIcon = Icons.Outlined.AutoAwesome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_auto_rules_button")
                    )
                }
            }
        }

        // 5. Reports, Backup & Export
        item(key = "settings_export") {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                PlumbSectionHeader(
                    title = "Reports, Backup & Export",
                    subtitle = "Generate print-ready PDF statements, back up your entire ledger to JSON, or share CSV."
                )
                if (features.pdfAndBackup) {
                    PlumbSecondaryButton(
                        text = "Build PDF Report",
                        onClick = onOpenPdfReport,
                        leadingIcon = Icons.Outlined.PictureAsPdf,
                        accent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_pdf_report_button")
                    )
                    PlumbSecondaryButton(
                        text = "Restore from JSON File",
                        onClick = onRestoreFromJsonDirect,
                        leadingIcon = Icons.Outlined.Restore,
                        accent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_restore_json_button")
                    )
                    PlumbSecondaryButton(
                        text = "JSON Backup & Restore",
                        onClick = onOpenBackupRestore,
                        leadingIcon = Icons.Outlined.Backup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_backup_restore_button")
                    )
                }
                PlumbSecondaryButton(
                    text = "Export entries as CSV",
                    onClick = onExportCsv,
                    leadingIcon = Icons.Outlined.FileDownload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_export_csv_button")
                )
            }
        }

        // 6. Sample Data Management
        if (data.hasSampleData) {
            item(key = "settings_sample_data") {
                Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                    HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                    PlumbSectionHeader(
                        title = "Sample data",
                        subtitle = "Remove ${data.totalSampleItems} pre-loaded sample items (${data.sampleTransactionCount} entries, ${data.sampleBudgetCount} limits, ${data.sampleGoalCount} goals, ${data.sampleAccountCount} accounts, ${data.sampleSplitCount} splits). Your own data will not be touched."
                    )
                    PlumbSecondaryButton(
                        text = "Clear sample data",
                        onClick = onRequestClearSampleData,
                        enabled = !isSaving,
                        leadingIcon = Icons.Outlined.DeleteSweep,
                        destructive = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_clear_sample_button")
                    )
                }
            }
        }

        // 7. About Plumb v3.0.0
        item(key = "settings_about") {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                PlumbSectionHeader(title = "About Plumb v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    PlumbSecondaryButton(
                        text = "What's New",
                        onClick = { onOpenAppInfo(AppInfoSection.WHATS_NEW) },
                        leadingIcon = Icons.Outlined.Info,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_whats_new_button")
                    )
                    PlumbSecondaryButton(
                        text = "FAQ",
                        onClick = { onOpenAppInfo(AppInfoSection.FAQ) },
                        leadingIcon = Icons.Outlined.HelpOutline,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_faq_button")
                    )
                    PlumbSecondaryButton(
                        text = "Privacy",
                        onClick = { onOpenAppInfo(AppInfoSection.PRIVACY) },
                        leadingIcon = Icons.Outlined.PrivacyTip,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_privacy_info_button")
                    )
                }
            }
        }

        // 8. Sign Out
        item(key = "settings_sign_out") {
            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)) {
                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                PlumbSecondaryButton(
                    text = stringResource(if (isGuestMode) R.string.exit_guest_mode else R.string.sign_out),
                    onClick = onSignOut,
                    leadingIcon = Icons.AutoMirrored.Outlined.Logout,
                    destructive = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_sign_out_button")
                )
            }
        }
    }
}
