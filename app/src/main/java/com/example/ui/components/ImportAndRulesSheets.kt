package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AutoRule
import com.example.data.EntryType
import com.example.data.PlumbAccent
import com.example.data.Transaction
import com.example.domain.IndiaFinanceEngine
import com.example.domain.IndiaSmsParser
import com.example.domain.ParsedImportRow
import com.example.domain.PdfReportConfig
import com.example.domain.PlumbBackupCodec
import com.example.domain.QuickCommandParse
import com.example.domain.ReportTimeline
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.RecurringCandidate
import com.example.viewmodel.ThemePreference
import java.util.Locale

enum class SpotlightJump(val label: String, val subtitle: String) {
    ACCOUNTS("Accounts & Net Worth", "Banks, FD/RD/PPF, Gold & credit cards"),
    SPLITS("Splits, IOUs & UPI QR", "Track IOUs, group trip splits & offline QR"),
    TAX("Indian Tax Planner", "FY 2025-26 / 26-27 New vs Old regime"),
    CALCULATORS("Financial Calculators", "EMI, SIP, FD/RD/PPF & Emergency Runway"),
    IMPORT("Import SMS / Text / CSV", "Paste bank/UPI alerts with auto-rules"),
    RADAR("Subscription Radar", "Auto-detected recurring bills & annual cost"),
    RULES("Smart Auto-Rules", "Keyword-to-category rules & auto-learn"),
    THEME("Colors & background", "Theme mode, accent colour, background & card surface"),
    PDF("PDF Financial Report", "Export multi-page ledger & FY summaries"),
    BACKUP("Backup & Restore JSON", "Export or restore Plumb Web/Android backups")
}

enum class AppInfoSection(val label: String) {
    WHATS_NEW("What's New"),
    FAQ("FAQ"),
    PRIVACY("Privacy & Terms")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkImportSheet(
    data: FinTrackDashboardData,
    isSaving: Boolean,
    onPickTextOrCsvFile: () -> Unit,
    pickedFileContent: String?,
    onClearPickedContent: () -> Unit,
    onImportRows: (List<ParsedImportRow>, () -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onOpenPdfImport: (() -> Unit)? = null
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var rawText by remember { mutableStateOf("") }
    var parsedRows by remember { mutableStateOf<List<ParsedImportRow>>(emptyList()) }

    val existingSignatures = remember(data.allTransactions) {
        buildSet {
            data.allTransactions.forEach { t ->
                val ref = t.refNumber.orEmpty()
                if (ref.isNotBlank()) add("ref:$ref")
                val cal = java.util.Calendar.getInstance().apply { timeInMillis = t.occurredAtMillis }
                val iso = String.format(
                    Locale.US, "%04d-%02d-%02d",
                    cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH) + 1,
                    cal.get(java.util.Calendar.DAY_OF_MONTH)
                )
                add(IndiaSmsParser.buildSignature(iso, t.amount, t.merchant, ref))
            }
        }
    }

    LaunchedEffect(pickedFileContent) {
        if (!pickedFileContent.isNullOrBlank()) {
            rawText = pickedFileContent
            parsedRows = IndiaSmsParser.parseBulkInput(pickedFileContent, data.autoRules, existingSignatures)
            onClearPickedContent()
        }
    }

    val selectedCount = parsedRows.count { it.selected }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Import SMS, Text or CSV",
                    subtitle = "Auto-detects Indian bank/UPI SMS, self-transfers & duplicates",
                    onClose = onDismiss
                )
            },
            footer = {
                if (parsedRows.isNotEmpty()) {
                    PlumbPrimaryButton(
                        text = "Import $selectedCount ${if (selectedCount == 1) "entry" else "entries"}",
                        enabled = !isSaving && selectedCount > 0,
                        onClick = { onImportRows(parsedRows, onDismiss) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_import_button")
                    )
                } else {
                    PlumbPrimaryButton(
                        text = "Parse & review entries",
                        enabled = rawText.isNotBlank(),
                        onClick = {
                            parsedRows = IndiaSmsParser.parseBulkInput(rawText, data.autoRules, existingSignatures)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                PlumbSecondaryButton(
                    text = "Pick .txt / .csv",
                    leadingIcon = Icons.Outlined.FileUpload,
                    compact = true,
                    onClick = onPickTextOrCsvFile,
                    modifier = Modifier.weight(1f)
                )
                PlumbSecondaryButton(
                    text = "Try sample SMS",
                    compact = true,
                    onClick = {
                        rawText = """
                            Rs 485.00 debited from A/c XX4821 on 14-03-26 to VPA swiggy@icici (Swiggy). UPI Ref 607312345678. Avl Bal Rs 48,200.
                            INR 14,200.00 debited from A/c XX4821 towards CRED Credit Card Bill Payment on 15-03-26. Ref 607498765432.
                            Rs 1,890.00 spent on HDFC Card XX9910 at BigBasket on 16-Mar-26.
                            Rs 62,000.00 credited to A/c XX4821 for Monthly Salary on 01-03-26.
                        """.trimIndent()
                        parsedRows = IndiaSmsParser.parseBulkInput(rawText, data.autoRules, existingSignatures)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (onOpenPdfImport != null) {
                PlumbSecondaryButton(
                    text = "Bank statement (PDF)",
                    leadingIcon = Icons.Outlined.Description,
                    compact = true,
                    onClick = onOpenPdfImport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_import_pdf_button")
                )
            }

            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                label = { Text("Paste bank SMS alerts, CSV rows, or quick list") },
                placeholder = { Text("e.g. Rs 450 debited to Swiggy via UPI… or Coffee 180") },
                minLines = 4,
                maxLines = 6,
                shape = PlumbRadius.ControlShape,
                colors = plumbOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_import_input")
            )

            if (parsedRows.isNotEmpty()) {
                PlumbSecondaryButton(
                    text = "Parse & review entries",
                    enabled = rawText.isNotBlank(),
                    compact = true,
                    onClick = {
                        parsedRows = IndiaSmsParser.parseBulkInput(rawText, data.autoRules, existingSignatures)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Review (${selectedCount}/${parsedRows.size} selected)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    Text(
                        text = "Tap category chip to cycle",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }

                parsedRows.forEachIndexed { idx, row ->
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            Checkbox(
                                checked = row.selected,
                                onCheckedChange = { checked ->
                                    parsedRows = parsedRows.toMutableList().also { it[idx] = row.copy(selected = checked) }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = c.brand)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                            ) {
                                Text(
                                    text = row.merchant,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.dateIso} · ${row.paymentMethod}" + if (row.refNumber.isNotBlank()) " · #${row.refNumber.takeLast(6)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkSecondary
                                )
                                PlumbChipFlowRow {
                                    Box(
                                        modifier = Modifier
                                            .clip(PlumbRadius.PillShape)
                                            .background(c.noteBg)
                                            .border(BorderStroke(PlumbDimens.Border, c.noteLine), PlumbRadius.PillShape)
                                            .clickable {
                                                val cats = data.allExpenseCategories
                                                val nextCat = cats[(cats.indexOf(row.category) + 1) % cats.size]
                                                parsedRows = parsedRows.toMutableList().also { it[idx] = row.copy(category = nextCat) }
                                            }
                                            .padding(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xxs)
                                    ) {
                                        Text(row.category, style = MaterialTheme.typography.labelSmall, color = c.brand)
                                    }
                                    if (row.type == EntryType.TRANSFER) {
                                        PlumbTinyBadge("Self-Transfer", c.surface, c.lineStrong, c.inkSecondary)
                                    }
                                    if (row.isPossibleDuplicate) {
                                        PlumbTinyBadge("Duplicate?", c.warnBg, c.warnLine, c.warn)
                                    }
                                }
                            }
                            val sign = when (row.type) {
                                EntryType.INCOME -> "+"
                                EntryType.EXPENSE -> "−"
                                EntryType.TRANSFER -> ""
                            }
                            Text(
                                text = "$sign${formatMoneyDisplay(row.amount, currency)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (row.type == EntryType.INCOME) c.good else c.ink
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartAutoRulesSheet(
    data: FinTrackDashboardData,
    isSaving: Boolean,
    onAddRule: (String, String, () -> Unit) -> Unit,
    onDeleteRule: (AutoRule) -> Unit,
    onLearnFromHistory: () -> Unit,
    onApplyToExisting: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyword by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf(data.allExpenseCategories.firstOrNull() ?: "Groceries") }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Smart Auto-Rules",
                    subtitle = "Auto-assign categories on SMS imports & quick entry",
                    onClose = onDismiss
                )
            },
            footer = {
                PlumbPrimaryButton(
                    text = "Add auto-rule",
                    leadingIcon = Icons.Outlined.Add,
                    enabled = !isSaving && keyword.isNotBlank(),
                    onClick = {
                        if (keyword.isNotBlank()) {
                            onAddRule(keyword.trim(), selectedCat) { keyword = "" }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                PlumbSecondaryButton(
                    text = "Learn from history",
                    leadingIcon = Icons.Outlined.AutoAwesome,
                    enabled = !isSaving,
                    compact = true,
                    onClick = onLearnFromHistory,
                    modifier = Modifier.weight(1f)
                )
                PlumbSecondaryButton(
                    text = "Apply to ledger",
                    enabled = !isSaving && data.autoRules.isNotEmpty(),
                    compact = true,
                    onClick = onApplyToExisting,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it.take(50) },
                label = { Text("If merchant / note contains…") },
                placeholder = { Text("e.g. zepto, starbucks, bescom") },
                singleLine = true,
                shape = PlumbRadius.ControlShape,
                colors = plumbOutlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            PlumbChipFlowRow {
                data.allExpenseCategories.forEach { cat ->
                    PlumbChip(
                        label = cat,
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat }
                    )
                }
            }

            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
            if (data.autoRules.isEmpty()) {
                PlumbEmptyState(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "",
                    message = "No custom rules yet. Add a keyword above or tap 'Learn from history'."
                )
            } else {
                PlumbCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PlumbRadius.Card
                ) {
                    Column {
                        data.autoRules.forEachIndexed { idx, rule ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlumbSpace.Md, vertical = PlumbSpace.Xs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                                ) {
                                    Text(
                                        text = "\"${rule.keyword}\"",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("→", color = c.inkSecondary)
                                    PlumbTinyBadge(rule.category, c.noteBg, c.noteLine, c.brand)
                                }
                                IconButton(
                                    onClick = { onDeleteRule(rule) },
                                    modifier = Modifier.size(PlumbDimens.TouchTarget)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete rule",
                                        tint = c.bad,
                                        modifier = Modifier.size(PlumbIcon.Md)
                                    )
                                }
                            }
                            if (idx < data.autoRules.lastIndex) {
                                HorizontalDivider(
                                    thickness = PlumbDimens.Border,
                                    color = c.line,
                                    modifier = Modifier.padding(horizontal = PlumbSpace.Md)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionRadarSheet(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    onTrackCandidate: (RecurringCandidate) -> Unit,
    onLogRecurringAgain: (Transaction) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalAnnual = remember(data.subscriptionRadar) { data.subscriptionRadar.sumOf { it.annualCost } }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "Subscription Radar",
                    subtitle = "Merchants repeating across multiple months",
                    onClose = onDismiss
                )
            }
        ) {
            if (data.subscriptionRadar.isNotEmpty()) {
                PlumbCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PlumbRadius.Card,
                    backgroundColor = c.noteBg,
                    borderColor = c.noteLine
                ) {
                    Column(
                        modifier = Modifier.padding(PlumbSpace.Md),
                        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                    ) {
                        Text("Estimated annual recurring spend", style = MaterialTheme.typography.labelSmall, color = c.brand)
                        PrivacyAmountText(
                            amount = totalAnnual,
                            currencySymbol = currency,
                            privacyBlur = privacyBlur,
                            style = MaterialTheme.typography.headlineSmall,
                            color = c.ink
                        )
                    }
                }
                data.subscriptionRadar.forEach { cand ->
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(PlumbSpace.Md),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                            ) {
                                Text(cand.merchant, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                                Text(
                                    text = "${formatMoneyDisplay(cand.avgAmount, currency, privacyBlur)}/mo · ${cand.monthsSeen} months · ${IndiaFinanceEngine.formatCompact(cand.annualCost, currency)}/yr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }
                            if (cand.alreadyTracked) {
                                PlumbTinyBadge("Tracked", c.noteBg, c.noteLine, c.good)
                            } else {
                                PlumbSecondaryButton(
                                    text = "Track",
                                    compact = true,
                                    onClick = { onTrackCandidate(cand) }
                                )
                            }
                        }
                    }
                }
            } else {
                PlumbEmptyState(
                    icon = Icons.Outlined.Autorenew,
                    title = "",
                    message = "No repeat multi-month patterns detected yet. As you log bills across 2+ months, Plumb spots them automatically."
                )
            }

            if (data.recurringTransactions.isNotEmpty()) {
                HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                PlumbSectionHeader(title = "Pinned Recurring Bills")
                PlumbCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PlumbRadius.Card
                ) {
                    Column {
                        data.recurringTransactions.forEachIndexed { idx, bill ->
                            PlumbListRow(
                                title = bill.merchant,
                                subtitle = "${bill.category} · ${formatMoneyDisplay(bill.amount, currency, privacyBlur)}",
                                showDivider = idx < data.recurringTransactions.lastIndex,
                                trailing = {
                                    PlumbSecondaryButton(
                                        text = "Log now",
                                        leadingIcon = Icons.Outlined.Autorenew,
                                        accent = true,
                                        compact = true,
                                        onClick = { onLogRecurringAgain(bill) }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSpotlightSheet(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    enabledJumps: Set<SpotlightJump> = SpotlightJump.entries.toSet(),
    onQuickAdd: (QuickCommandParse, () -> Unit) -> Unit,
    onSelectTransaction: (Transaction) -> Unit,
    onJumpTool: (SpotlightJump) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }

    val quickCmd = remember(query, data.autoRules) {
        IndiaSmsParser.parseQuickCommand(query, data.autoRules)
    }
    val matchingTools = remember(query, enabledJumps) {
        val available = SpotlightJump.entries.filter { it in enabledJumps }
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) available
        else available.filter { it.label.lowercase(Locale.US).contains(q) || it.subtitle.lowercase(Locale.US).contains(q) }
    }
    val matchingTxns = remember(query, data.allTransactions) {
        val q = query.trim().lowercase(Locale.US)
        if (q.length < 2) emptyList()
        else data.allTransactions.filter {
            it.merchant.lowercase(Locale.US).contains(q) || it.category.lowercase(Locale.US).contains(q)
        }.take(6)
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            scrollableBody = false,
            header = {
                PlumbSheetHeader(
                    title = "Quick Spotlight",
                    onClose = onDismiss
                )
            }
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = null,
                        tint = c.brand,
                        modifier = Modifier.size(PlumbIcon.Md)
                    )
                },
                placeholder = { Text("Try \"coffee 180\", \"+freelance 5000\", or search…") },
                singleLine = true,
                shape = PlumbRadius.ControlShape,
                colors = plumbOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spotlight_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp),
                contentPadding = PaddingValues(bottom = PlumbSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                if (quickCmd != null) {
                    item(key = "spotlight_quick_cmd", contentType = "quick_cmd") {
                        PlumbCard(
                            onClick = { onQuickAdd(quickCmd, onDismiss) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = PlumbMotion.listFadeInSpec,
                                    placementSpec = PlumbMotion.listPlacementSpec,
                                    fadeOutSpec = PlumbMotion.listFadeOutSpec
                                ),
                            cornerRadius = PlumbRadius.Card,
                            backgroundColor = c.noteBg,
                            borderColor = c.brand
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
                                    Icon(
                                        Icons.Outlined.FlashOn,
                                        contentDescription = null,
                                        tint = c.brand,
                                        modifier = Modifier.size(PlumbIcon.Lg)
                                    )
                                    Column {
                                        Text("Quick add ${quickCmd.type.label.lowercase()}", style = MaterialTheme.typography.labelSmall, color = c.brand)
                                        Text("${quickCmd.merchant} · ${quickCmd.category}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                                    }
                                }
                                Text(
                                    text = formatMoneyDisplay(quickCmd.amount, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (quickCmd.type == EntryType.INCOME) c.good else c.brand
                                )
                            }
                        }
                    }
                }

                if (matchingTxns.isNotEmpty()) {
                    item(key = "spotlight_txn_heading", contentType = "section") {
                        Text("Matching entries", style = MaterialTheme.typography.labelLarge, color = c.inkSecondary)
                    }
                    items(
                        items = matchingTxns,
                        key = { "spot_txn_${it.id}" },
                        contentType = { "txn_result" }
                    ) { txn ->
                        val rowInteraction = rememberPressInteractionSource()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = PlumbMotion.listFadeInSpec,
                                    placementSpec = PlumbMotion.listPlacementSpec,
                                    fadeOutSpec = PlumbMotion.listFadeOutSpec
                                )
                                .plumbPressScale(rowInteraction, pressedScale = 0.985f)
                                .clip(PlumbRadius.ControlShape)
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = LocalIndication.current
                                ) {
                                    onDismiss()
                                    onSelectTransaction(txn)
                                }
                                .padding(vertical = PlumbSpace.Xs, horizontal = PlumbSpace.Xs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(txn.merchant, style = MaterialTheme.typography.titleSmall, color = c.ink)
                                Text("${txn.category} · ${txn.dateLabel}", style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                            }
                            PrivacyAmountText(txn.amount, privacyBlur, MaterialTheme.typography.titleSmall, c.ink, currency)
                        }
                    }
                    item(key = "spotlight_txn_divider", contentType = "divider") {
                        HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
                    }
                }

                item(key = "spotlight_tools_heading", contentType = "section") {
                    Text("Jump to tools", style = MaterialTheme.typography.labelLarge, color = c.inkSecondary)
                }
                items(
                    items = matchingTools,
                    key = { "spot_tool_${it.name}" },
                    contentType = { "tool_result" }
                ) { jump ->
                    val jumpInteraction = rememberPressInteractionSource()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = PlumbMotion.listFadeInSpec,
                                placementSpec = PlumbMotion.listPlacementSpec,
                                fadeOutSpec = PlumbMotion.listFadeOutSpec
                            )
                            .plumbPressScale(jumpInteraction, pressedScale = 0.98f)
                            .clip(PlumbRadius.CardShape)
                            .background(if (c.isGlassSurface) c.glassField else c.field)
                            .border(BorderStroke(PlumbDimens.Border, if (c.isGlassSurface) c.glassBorder else c.line), PlumbRadius.CardShape)
                            .clickable(
                                interactionSource = jumpInteraction,
                                indication = LocalIndication.current
                            ) {
                                onDismiss()
                                onJumpTool(jump)
                            }
                            .padding(PlumbSpace.Md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                        ) {
                            Text(jump.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                            Text(jump.subtitle, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReportBuilderSheet(
    data: FinTrackDashboardData,
    onExportPdf: (PdfReportConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    var timeline by remember { mutableStateOf(ReportTimeline.THIS_MONTH) }
    var includeSummary by remember { mutableStateOf(true) }
    var includeCategories by remember { mutableStateOf(true) }
    var includeBudgets by remember { mutableStateOf(true) }
    var includeEntries by remember { mutableStateOf(true) }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "PDF Report Builder",
                    subtitle = "Generate clean multi-page financial statements",
                    onClose = onDismiss
                )
            },
            footer = {
                PlumbPrimaryButton(
                    text = "Save PDF Report",
                    leadingIcon = Icons.Outlined.Description,
                    onClick = {
                        onExportPdf(
                            PdfReportConfig(
                                timeline = timeline,
                                includeSummary = includeSummary,
                                includeCategories = includeCategories,
                                includeBudgets = includeBudgets,
                                includeEntries = includeEntries
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_pdf_report_button")
                )
            }
        ) {
            PlumbLabeledChipGroup(
                label = "Timeline",
                flowTestTag = "pdf_timeline_chips"
            ) {
                ReportTimeline.entries.forEach { tl ->
                    PlumbChip(
                        label = tl.label,
                        selected = tl == timeline,
                        onClick = { timeline = tl }
                    )
                }
            }

            Text(
                text = "Sections to include",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            PlumbCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PlumbRadius.Card
            ) {
                Column {
                    PlumbSwitchRow(
                        title = "Financial Summary (Income, Spent, Net, Tax)",
                        checked = includeSummary,
                        onCheckedChange = { includeSummary = it },
                        showDivider = true
                    )
                    PlumbSwitchRow(
                        title = "Top Spending Categories",
                        checked = includeCategories,
                        onCheckedChange = { includeCategories = it },
                        showDivider = true
                    )
                    PlumbSwitchRow(
                        title = "Budget vs Actual Status",
                        checked = includeBudgets,
                        onCheckedChange = { includeBudgets = it },
                        showDivider = true
                    )
                    PlumbSwitchRow(
                        title = "Detailed Ledger Table",
                        checked = includeEntries,
                        onCheckedChange = { includeEntries = it }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreSheet(
    data: FinTrackDashboardData,
    isSaving: Boolean,
    onExportJson: () -> Unit,
    onPickBackupFile: () -> Unit,
    pendingRestoreJson: String?,
    onConfirmRestore: (String, Boolean, () -> Unit) -> Unit,
    onClearPendingRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var replaceExisting by remember { mutableStateOf(false) }
    var showPasteBox by remember { mutableStateOf(false) }
    var pastedJson by remember { mutableStateOf("") }

    val activeJson = pendingRestoreJson?.takeIf { it.isNotBlank() } ?: pastedJson.takeIf { it.isNotBlank() }
    val previewResult = remember(activeJson) {
        activeJson?.let { PlumbBackupCodec.previewSummary(it) }
    }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "JSON Backup & Restore",
                    onClose = onDismiss
                )
            }
        ) {
            PlumbCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PlumbRadius.Card
            ) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                ) {
                    Text(
                        text = "Fully compatible with Plumb Android and Plumb Web v3.0.0 JSON backups (${data.allTransactions.size} entries, ${data.accounts.size} accounts, ${data.splits.size} splits).",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                    PlumbPrimaryButton(
                        text = "Save Full JSON Backup",
                        onClick = onExportJson,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_json_backup_button")
                    )
                }
            }

            PlumbCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PlumbRadius.Card
            ) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                ) {
                    Text(
                        text = "Restore from JSON file",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    PlumbSecondaryButton(
                        text = "Choose .json Backup File",
                        leadingIcon = Icons.Outlined.FileUpload,
                        accent = true,
                        enabled = !isSaving,
                        onClick = onPickBackupFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_json_backup_button")
                    )
                    TextButton(
                        onClick = { showPasteBox = !showPasteBox },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            text = if (showPasteBox) "Hide JSON paste box" else "Or paste backup JSON text",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.inkSecondary
                        )
                    }

                    if (showPasteBox) {
                        OutlinedTextField(
                            value = pastedJson,
                            onValueChange = { pastedJson = it },
                            label = { Text("Paste Plumb JSON backup") },
                            minLines = 3,
                            maxLines = 6,
                            shape = PlumbRadius.ControlShape,
                            colors = plumbOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paste_json_backup_input")
                        )
                    }
                }
            }

            if (activeJson != null && previewResult != null) {
                if (previewResult.isSuccess) {
                    val pv = previewResult.getOrThrow()
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card,
                        backgroundColor = c.noteBg,
                        borderColor = c.noteLine
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)) {
                            Column(
                                modifier = Modifier.padding(start = PlumbSpace.Md, end = PlumbSpace.Md, top = PlumbSpace.Md),
                                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                            ) {
                                Text(
                                    text = "${pv.formatLabel} ready (${activeJson.length / 1024 + 1} KB)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink
                                )
                                Text(
                                    text = "${pv.transactionCount} entries · ${pv.budgetCount} limits · ${pv.goalCount} goals · ${pv.accountCount} accounts · ${pv.splitCount} splits · ${pv.ruleCount} rules",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                                if (!pv.exportedAt.isNullOrBlank()) {
                                    Text(
                                        text = "Exported: ${pv.exportedAt.take(19).replace('T', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.brand
                                    )
                                }
                            }
                            PlumbSwitchRow(
                                title = "Replace existing ledger (off = Merge safely)",
                                checked = replaceExisting,
                                onCheckedChange = { replaceExisting = it }
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = PlumbSpace.Md, end = PlumbSpace.Md, bottom = PlumbSpace.Md),
                                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                            ) {
                                PlumbSecondaryButton(
                                    text = "Cancel",
                                    compact = true,
                                    onClick = {
                                        pastedJson = ""
                                        onClearPendingRestore()
                                    }
                                )
                                PlumbPrimaryButton(
                                    text = if (replaceExisting) "Replace & Restore (${pv.totalCount})" else "Merge & Restore (${pv.totalCount})",
                                    enabled = !isSaving && pv.totalCount > 0,
                                    compact = true,
                                    onClick = {
                                        onConfirmRestore(activeJson, replaceExisting) {
                                            pastedJson = ""
                                            onClearPendingRestore()
                                            onDismiss()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_json_restore_button")
                                )
                            }
                        }
                    }
                } else {
                    PlumbCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PlumbRadius.Card,
                        backgroundColor = c.warnBg,
                        borderColor = c.bad
                    ) {
                        Column(
                            modifier = Modifier.padding(PlumbSpace.Md),
                            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                        ) {
                            Text("Could not parse JSON backup", style = MaterialTheme.typography.titleSmall, color = c.bad)
                            Text(
                                text = previewResult.exceptionOrNull()?.localizedMessage ?: "Select a valid Plumb Android or Plumb Web .json backup file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppInfoSheet(
    initialSection: AppInfoSection,
    onDismiss: () -> Unit
) {
    val c = PlumbTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var active by remember(initialSection) { mutableStateOf(initialSection) }

    PlumbModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = PlumbRadius.SheetShape
    ) {
        PlumbSheetScaffold(
            header = {
                PlumbSheetHeader(
                    title = "About Plumb v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})",
                    onClose = onDismiss
                )
            }
        ) {
            PlumbSegmentedControl(
                items = AppInfoSection.entries,
                selectedItem = active,
                labelFor = { it.label },
                onSelect = { active = it }
            )

            when (active) {
                AppInfoSection.WHATS_NEW -> {
                    PlumbReleaseHistoryList(currentVersionCode = com.example.BuildConfig.VERSION_CODE)
                }
                AppInfoSection.FAQ -> {
                    InfoBullet("How does Privacy Blur work?", "Tap the eye icon in the top bar anytime to mask all amounts across Overview, Activity, Budgets, and tools.")
                    InfoBullet("How do I edit or delete an entry?", "Tap any entry, swipe right to edit, swipe left to delete, or use the three-dot menu.")
                    InfoBullet("Can I clear starter sample data safely?", "Yes — Clear Sample Data removes only pre-loaded starter items and never touches entries, goals, or accounts you created.")
                    InfoBullet("Does UPI QR need internet?", "No. QR codes are generated 100% locally on your device using a built-in encoder.")
                }
                AppInfoSection.PRIVACY -> {
                    InfoBullet("Your Private Cloud Ledger", "All ledger entries, budgets, goals, accounts, splits, and rules are stored strictly under your personal Google account in Firebase Firestore with zero-trust owner-only security rules.")
                    InfoBullet("Zero Ads or Data Brokers", "Plumb never sells financial data, never runs ad trackers, and never reads your SMS inbox automatically — bulk import only processes text you explicitly paste or select.")
                    InfoBullet("Full Portability", "Export your complete history anytime via CSV, PDF reports, or standard JSON backups.")
                }
            }
        }
    }
}

@Composable
private fun InfoBullet(title: String, body: String) {
    val c = PlumbTheme.colors
    PlumbCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = PlumbRadius.Card
    ) {
        Column(
            modifier = Modifier.padding(PlumbSpace.Md),
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            Text(body, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
        }
    }
}
