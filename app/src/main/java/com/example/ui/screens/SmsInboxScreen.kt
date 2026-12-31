package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AutoRule
import com.example.data.FinTrackConstants
import com.example.data.Transaction
import com.example.sms.SmsCaptureParser
import com.example.sms.SmsDirection
import com.example.sms.SmsParsedDraft
import com.example.ui.components.PlumbChipFlowRow
import com.example.ui.components.PlumbCard
import com.example.ui.components.PlumbEmptyState
import com.example.ui.components.PlumbPrimaryButton
import com.example.ui.components.PlumbSecondaryButton
import com.example.ui.components.PlumbSectionHeader
import com.example.ui.components.formatMoneyDisplay
import com.example.ui.theme.PlumbAppBackground
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmsInboxScreen(
    pendingDrafts: List<SmsParsedDraft>,
    existingTransactions: List<Transaction>,
    autoRules: List<AutoRule>,
    currencySymbol: String,
    privacyBlur: Boolean,
    isScanningMessages: Boolean,
    scanStatusMessage: String?,
    isSaving: Boolean,
    isKnownFingerprint: (String) -> Boolean,
    onAcceptDraft: (SmsParsedDraft) -> Unit,
    onEditDraft: (SmsParsedDraft) -> Unit,
    onDiscardDraft: (SmsParsedDraft) -> Unit,
    onAcceptAllDrafts: () -> Unit,
    onEnqueueBatchDrafts: (List<SmsParsedDraft>) -> Unit,
    onAcceptLiveDraft: (SmsParsedDraft) -> Unit,
    onEditLiveDraft: (SmsParsedDraft) -> Unit,
    onDiscardLiveDraft: (SmsParsedDraft) -> Unit,
    onScanDeviceMessages: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    // Ephemeral RAM-only paste buffer (never written to SavedStateHandle/Parcel so raw SMS is never persisted)
    var pasteInput by remember { mutableStateOf("") }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    BackHandler(onBack = onClose)

    // Parse pasted SMS ephemerally in memory — raw string is never stored or logged
    val parsedFromPaste = remember(pasteInput, autoRules, existingTransactions) {
        if (pasteInput.isBlank()) {
            emptyList()
        } else {
            SmsCaptureParser.parseBatch(
                rawBatchText = pasteInput,
                autoRules = autoRules,
                existingTransactions = existingTransactions
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("sms_inbox_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        PlumbAppBackground(modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = PlumbDimens.MaxContentWidth)
                .align(Alignment.TopCenter)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("sms_inbox_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = c.ink,
                        modifier = Modifier.size(PlumbIcon.Lg)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Text(
                            text = "From SMS",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            color = c.ink
                        )
                        if (pendingDrafts.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(PlumbRadius.PillShape)
                                    .background(c.brand)
                                    .padding(horizontal = PlumbSpace.Xs, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${pendingDrafts.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.brandInk,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("sms_pending_count_badge")
                                )
                            }
                        }
                    }
                    Text(
                        text = "Review parsed alerts before adding to your ledger",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = c.inkSecondary
                    )
                }

                if (pendingDrafts.isNotEmpty()) {
                    TextButton(
                        onClick = onAcceptAllDrafts,
                        enabled = !isSaving,
                        contentPadding = PaddingValues(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xxs),
                        modifier = Modifier.testTag("sms_accept_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DoneAll,
                            contentDescription = null,
                            tint = c.brand,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                        Spacer(modifier = Modifier.width(PlumbSpace.Xxs))
                        Text(
                            text = "Accept all",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            color = c.brand
                        )
                    }
                }
            }

            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("sms_inbox_list"),
                contentPadding = PaddingValues(
                    start = PlumbSpace.Md,
                    end = PlumbSpace.Md,
                    top = PlumbSpace.Sm,
                    bottom = 36.dp
                ),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Md)
            ) {
                // Privacy notice
                item(key = "sms_privacy_banner", contentType = "banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PlumbRadius.ControlShape)
                            .background(c.noteBg)
                            .border(BorderStroke(PlumbDimens.Border, c.noteLine), PlumbRadius.ControlShape)
                            .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Sm)
                            .testTag("sms_privacy_notice"),
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = c.brand,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(PlumbIcon.Sm)
                        )
                        Text(
                            text = "Raw SMS messages are parsed on your device and never uploaded or stored. Only the structured entry you accept syncs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink
                        )
                    }
                }

                // Prominent Paste an SMS card (single instant preview + batch newline paste)
                item(key = "sms_paste_section") {
                    PlumbCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sms_paste_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Paste an SMS",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Paste one bank/UPI alert to review right away, or multiple alerts separated by new lines.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkSecondary
                                    )
                                }
                                if (pasteInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { pasteInput = "" },
                                        modifier = Modifier.testTag("sms_paste_clear_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear pasted text",
                                            tint = c.inkSecondary,
                                            modifier = Modifier.size(PlumbIcon.Md)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = pasteInput,
                                onValueChange = { pasteInput = it },
                                placeholder = {
                                    Text(
                                        text = "e.g. Rs.480.00 debited from A/c XX1234 to VPA swiggy@okhdfcbank on 15-Dec-26. UPI Ref 432156789012.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkSecondary
                                    )
                                },
                                minLines = 3,
                                maxLines = 7,
                                shape = PlumbRadius.ControlShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = c.brand,
                                    unfocusedBorderColor = c.lineStrong.copy(alpha = 0.7f),
                                    focusedContainerColor = c.field,
                                    unfocusedContainerColor = c.field,
                                    focusedTextColor = c.ink,
                                    unfocusedTextColor = c.ink
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sms_paste_input")
                            )

                            val previewMode = when {
                                pasteInput.isBlank() -> 0
                                parsedFromPaste.isEmpty() -> 1
                                parsedFromPaste.size == 1 -> 2
                                else -> 3
                            }
                            AnimatedContent(
                                targetState = previewMode,
                                transitionSpec = { PlumbMotion.fadeThroughTransform() },
                                label = "sms_paste_preview_mode"
                            ) { mode ->
                                when (mode) {
                                    1 -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(PlumbRadius.ControlShape)
                                                .background(c.field)
                                                .padding(PlumbSpace.Sm)
                                                .testTag("sms_parse_ignored_note"),
                                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Info,
                                                contentDescription = null,
                                                tint = c.inkSecondary,
                                                modifier = Modifier.size(PlumbIcon.Sm)
                                            )
                                            Text(
                                                text = "No bank or UPI transaction found. OTPs, promos, KYC, and bill-due reminders are ignored.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.inkSecondary
                                            )
                                        }
                                    }

                                    2 -> {
                                        val liveDraft = parsedFromPaste.firstOrNull()
                                        if (liveDraft != null) {
                                            val alreadyKnown = isKnownFingerprint(liveDraft.fingerprint)
                                            val dupWarning = remember(liveDraft, existingTransactions, alreadyKnown) {
                                                SmsCaptureParser.findExistingDuplicateWarning(
                                                    liveDraft,
                                                    existingTransactions
                                                ) ?: if (alreadyKnown) "This alert was already reviewed or queued." else null
                                            }

                                            SmsDraftCard(
                                                draft = liveDraft,
                                                currencySymbol = currencySymbol,
                                                privacyBlur = privacyBlur,
                                                duplicateWarning = dupWarning,
                                                isLivePreview = true,
                                                isSaving = isSaving,
                                                onAccept = {
                                                    onAcceptLiveDraft(liveDraft)
                                                    pasteInput = ""
                                                },
                                                onEdit = {
                                                    onEditLiveDraft(liveDraft)
                                                    pasteInput = ""
                                                },
                                                onDiscard = {
                                                    onDiscardLiveDraft(liveDraft)
                                                    pasteInput = ""
                                                },
                                                onQueueInstead = {
                                                    onEnqueueBatchDrafts(listOf(liveDraft))
                                                    pasteInput = ""
                                                },
                                                modifier = Modifier.testTag("sms_live_preview_card")
                                            )
                                        }
                                    }

                                    3 -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${parsedFromPaste.size} transactions detected",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.brand,
                                                modifier = Modifier.testTag("sms_batch_count_label")
                                            )
                                            PlumbPrimaryButton(
                                                text = "Add ${parsedFromPaste.size} to queue",
                                                onClick = {
                                                    onEnqueueBatchDrafts(parsedFromPaste)
                                                    pasteInput = ""
                                                },
                                                modifier = Modifier.testTag("sms_batch_add_button")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Optional on-device SMS scan (READ_SMS requested only on tap)
                item(key = "sms_scan_section") {
                    PlumbCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sms_scan_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Scan device messages (optional)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.ink
                                )
                                Text(
                                    text = "Reads the last 30 days of alerts on-device, or use \"Share to Plumb\" from your Messages app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }

                            if (isScanningMessages) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PlumbDimens.ButtonHeight)
                                        .clip(PlumbRadius.ControlShape)
                                        .background(c.noteBg)
                                        .border(BorderStroke(PlumbDimens.Border, c.brand), PlumbRadius.ControlShape)
                                        .padding(horizontal = PlumbSpace.Md)
                                        .testTag("sms_scan_device_button"),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    com.example.ui.components.PlumbFinanceLoader(
                                        variant = com.example.ui.components.PlumbLoaderVariant.RECEIPT,
                                        size = com.example.ui.components.PlumbLoaderSize.Inline,
                                        tint = c.brand,
                                        statusLabel = "Scanning last 30 days on device…",
                                        labelColor = c.brand,
                                        inlineHorizontal = true
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (com.example.ui.theme.rememberPlumbReducedMotion()) {
                                        LinearProgressIndicator(
                                            progress = { 0.5f },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .clip(PlumbRadius.PillShape),
                                            color = c.brand,
                                            trackColor = c.track
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .clip(PlumbRadius.PillShape),
                                            color = c.brand,
                                            trackColor = c.track
                                        )
                                    }
                                }
                            } else {
                                PlumbSecondaryButton(
                                    text = "Scan my messages",
                                    onClick = onScanDeviceMessages,
                                    leadingIcon = Icons.Outlined.Sms,
                                    accent = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sms_scan_device_button")
                                )
                            }

                            if (!scanStatusMessage.isNullOrBlank()) {
                                Text(
                                    text = scanStatusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary,
                                    modifier = Modifier.testTag("sms_scan_status_text")
                                )
                            }
                        }
                    }
                }

                // Review queue header
                item(key = "sms_queue_heading", contentType = "header") {
                    PlumbSectionHeader(
                        title = if (pendingDrafts.isEmpty()) {
                            "Review queue"
                        } else {
                            "Review queue (${pendingDrafts.size})"
                        }
                    )
                }

                if (pendingDrafts.isEmpty()) {
                    item(key = "sms_queue_empty", contentType = "empty") {
                        PlumbEmptyState(
                            icon = Icons.Outlined.Sms,
                            title = "No SMS drafts waiting",
                            message = "Paste an alert above, share a message to Plumb from your Messages app, or scan device messages.",
                            actionLabel = "Scan my messages",
                            onAction = onScanDeviceMessages,
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = PlumbMotion.listFadeInSpec,
                                    placementSpec = PlumbMotion.listPlacementSpec,
                                    fadeOutSpec = PlumbMotion.listFadeOutSpec
                                )
                                .testTag("sms_queue_empty_card")
                        )
                    }
                } else {
                    items(
                        items = pendingDrafts,
                        key = { it.id },
                        contentType = { "sms_draft" }
                    ) { draft ->
                        val dupWarning = remember(draft, existingTransactions) {
                            SmsCaptureParser.findExistingDuplicateWarning(draft, existingTransactions)
                        }
                        SmsDraftCard(
                            draft = draft,
                            currencySymbol = currencySymbol,
                            privacyBlur = privacyBlur,
                            duplicateWarning = dupWarning,
                            isLivePreview = false,
                            isSaving = isSaving,
                            onAccept = { onAcceptDraft(draft) },
                            onEdit = { onEditDraft(draft) },
                            onDiscard = { onDiscardDraft(draft) },
                            onQueueInstead = null,
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = PlumbMotion.listFadeInSpec,
                                    placementSpec = PlumbMotion.listPlacementSpec,
                                    fadeOutSpec = PlumbMotion.listFadeOutSpec
                                )
                                .testTag("sms_draft_card_${draft.id}")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmsDraftCard(
    draft: SmsParsedDraft,
    currencySymbol: String,
    privacyBlur: Boolean,
    duplicateWarning: String?,
    isLivePreview: Boolean,
    isSaving: Boolean,
    onAccept: () -> Unit,
    onEdit: () -> Unit,
    onDiscard: () -> Unit,
    onQueueInstead: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val parts = remember(draft.timestampMillis) {
        FinTrackConstants.formatDateTimeParts(draft.timestampMillis)
    }
    val confPct = (draft.categoryConfidence.coerceIn(0f, 1f) * 100f).roundToInt()
    val isCredit = draft.direction == SmsDirection.CREDIT
    val amountText = remember(draft.amount, currencySymbol, privacyBlur, isCredit) {
        val formattedAmt = formatMoneyDisplay(draft.amount, currencySymbol, privacyBlur)
        if (isCredit && !privacyBlur) "+$formattedAmt" else formattedAmt
    }
    val subtitleText = remember(draft, parts) {
        "${draft.sourceSummary()} · ${parts.dateLabel}, ${parts.timeLabel}"
    }
    val balancePillText = remember(draft.balance, currencySymbol, privacyBlur) {
        draft.balance?.let { "Bal ${formatMoneyDisplay(it, currencySymbol, privacyBlur)}" }
    }

    PlumbCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = if (isLivePreview) c.noteBg else c.surface,
        borderColor = if (isLivePreview) c.brand.copy(alpha = 0.45f) else c.line
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PlumbSpace.Md),
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
        ) {
            if (isLivePreview) {
                Text(
                    text = "PARSED PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.brand
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = draft.merchant,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(PlumbSpace.Sm))
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isCredit) c.good else c.ink
                )
            }

            PlumbChipFlowRow(
                modifier = Modifier.testTag(if (isLivePreview) "sms_live_meta_chips" else "sms_draft_meta_${draft.id}")
            ) {
                // Category chip with confidence
                Box(
                    modifier = Modifier
                        .clip(PlumbRadius.PillShape)
                        .background(c.brand.copy(alpha = 0.12f))
                        .border(BorderStroke(PlumbDimens.Border, c.brand.copy(alpha = 0.35f)), PlumbRadius.PillShape)
                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xxs)
                ) {
                    Text(
                        text = "${draft.suggestedCategory} · $confPct%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.brand
                    )
                }

                // Direction pill
                SmsMetaPill(text = draft.direction.label)

                if (!draft.reference.isNullOrBlank()) {
                    SmsMetaPill(text = "Ref ${draft.reference}")
                }

                if (balancePillText != null) {
                    SmsMetaPill(text = balancePillText)
                }
            }

            if (!duplicateWarning.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PlumbRadius.ControlShape)
                        .background(c.warn.copy(alpha = 0.12f))
                        .border(BorderStroke(PlumbDimens.Border, c.warn.copy(alpha = 0.4f)), PlumbRadius.ControlShape)
                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs)
                        .testTag(if (isLivePreview) "sms_live_duplicate_warning" else "sms_draft_dup_${draft.id}"),
                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = c.warn,
                        modifier = Modifier.size(PlumbIcon.Sm)
                    )
                    Text(
                        text = duplicateWarning,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = c.ink
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlumbPrimaryButton(
                    text = "Accept",
                    onClick = onAccept,
                    enabled = !isSaving,
                    leadingIcon = Icons.Outlined.Check,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(if (isLivePreview) "sms_live_accept" else "sms_draft_accept_${draft.id}")
                )

                PlumbSecondaryButton(
                    text = "Edit",
                    onClick = onEdit,
                    enabled = !isSaving,
                    leadingIcon = Icons.Outlined.Edit,
                    modifier = Modifier.testTag(if (isLivePreview) "sms_live_edit" else "sms_draft_edit_${draft.id}")
                )

                PlumbSecondaryButton(
                    text = "Discard",
                    onClick = onDiscard,
                    enabled = !isSaving,
                    destructive = true,
                    modifier = Modifier.testTag(if (isLivePreview) "sms_live_discard" else "sms_draft_discard_${draft.id}")
                )
            }

            if (onQueueInstead != null) {
                TextButton(
                    onClick = onQueueInstead,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("sms_live_queue")
                ) {
                    Text(
                        text = "Save to review queue instead",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.brand
                    )
                }
            }
        }
    }
}

@Composable
private fun SmsMetaPill(text: String) {
    val c = PlumbTheme.colors
    Box(
        modifier = Modifier
            .clip(PlumbRadius.PillShape)
            .background(c.field)
            .border(BorderStroke(PlumbDimens.Border, c.line), PlumbRadius.PillShape)
            .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xxs)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = c.inkSecondary
        )
    }
}
