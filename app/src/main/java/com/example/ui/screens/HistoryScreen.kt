package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterListOff
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EntryType
import com.example.data.FeatureToggles
import com.example.data.Transaction
import com.example.data.entryType
import com.example.ui.components.PlumbAlertDialog
import com.example.ui.components.PlumbBanner
import com.example.ui.components.PlumbCard
import com.example.ui.components.PlumbChip
import com.example.ui.components.PlumbChipFlowRow
import com.example.ui.components.PlumbEmptyState
import com.example.ui.components.PlumbLabeledChipGroup
import com.example.ui.components.PlumbPrimaryButton
import com.example.ui.components.PlumbSecondaryButton
import com.example.ui.components.PlumbTransactionRow
import com.example.ui.components.formatMoneyDisplay
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbGlassSurface
import com.example.ui.theme.plumbSharedBounds
import com.example.ui.theme.plumbStaggeredEnter
import com.example.ui.theme.rememberInitialListReveal
import com.example.viewmodel.ActivityScope
import com.example.viewmodel.ActivityTypeFilter
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.SortOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    features: FeatureToggles = FeatureToggles.AllEnabled,
    smsPendingCount: Int = 0,
    onOpenSmsInbox: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectScope: (ActivityScope) -> Unit,
    onSelectTypeFilter: (ActivityTypeFilter) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onExportClick: () -> Unit,
    onOpenPdfReport: () -> Unit,
    onOpenBulkImport: () -> Unit,
    onBatchMoveCategory: (List<String>, String, () -> Unit) -> Unit,
    onBatchDelete: (List<String>, () -> Unit) -> Unit,
    onResetFilters: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onToggleTaxDeductible: (Transaction) -> Unit,
    onMarkClaimed: (Transaction) -> Unit,
    onMarkAllClaimsClaimed: (List<Transaction>) -> Unit,
    onExportClaimsCsv: (List<Transaction>) -> Unit,
    onRequestDeleteTransaction: (Transaction) -> Unit,
    onRequestClearSampleData: () -> Unit,
    onAddEntry: () -> Unit = {},
    bottomPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val revealState = rememberInitialListReveal("activity_initial_reveal")

    var selectionMode by remember(features.batchSelect) { mutableStateOf(false) }
    var selectedIds by remember(features.batchSelect) { mutableStateOf(setOf<String>()) }
    var showBatchCategoryDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    val availableCategories = remember(data.allTransactions) {
        data.allTransactions.map { it.category }.distinct().sorted()
    }

    val summaryStats = remember(data.filteredTransactions) {
        var inc = 0.0
        var out = 0.0
        var tr = 0.0
        data.filteredTransactions.forEach { t ->
            when (t.entryType()) {
                EntryType.INCOME -> inc += t.amount
                EntryType.EXPENSE -> out += t.amount
                EntryType.TRANSFER -> tr += t.amount
            }
        }
        Triple(inc, out, tr)
    }

    fun toggleSelect(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = PlumbDimens.MaxContentWidth)
            .testTag("activity_screen_list"),
        contentPadding = PaddingValues(
            start = PlumbSpace.Md,
            end = PlumbSpace.Md,
            top = PlumbSpace.Xs,
            bottom = bottomPadding.calculateBottomPadding() + 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
    ) {
        // Collapsible sample data banner
        item(key = "activity_sample_banner", contentType = "banner") {
            AnimatedVisibility(visible = data.hasSampleData) {
                PlumbBanner(modifier = Modifier.testTag("activity_sample_banner")) {
                    with(rowScope) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Sample data active (${data.totalSampleItems} items)",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                            Text(
                                text = "Swipe any row right to edit, left to delete, or clear starter data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                        PlumbSecondaryButton(
                            text = "Clear",
                            onClick = onRequestClearSampleData,
                            accent = true,
                            compact = true,
                            modifier = Modifier.testTag("activity_clear_sample_button")
                        )
                    }
                }
            }
        }

        // From SMS entry point (hidden when SMS capture module is switched off)
        if (features.smsCapture) {
            item(key = "activity_from_sms_entry", contentType = "sms_entry") {
                PlumbCard(
                    onClick = onOpenSmsInbox,
                    modifier = Modifier
                        .fillMaxWidth()
                        .plumbStaggeredEnter(0, revealState)
                        .testTag("activity_sms_inbox_entry"),
                    backgroundColor = if (smsPendingCount > 0) c.noteBg else c.surface,
                    borderColor = if (smsPendingCount > 0) c.brand.copy(alpha = 0.45f) else c.line
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(PlumbSpace.Md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(PlumbRadius.PillShape)
                                .background(c.brand.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Sms,
                                contentDescription = null,
                                tint = c.brand,
                                modifier = Modifier.size(PlumbIcon.Md)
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
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.ink
                                )
                                if (smsPendingCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(PlumbRadius.PillShape)
                                            .background(c.brand)
                                            .padding(horizontal = PlumbSpace.Xs, vertical = 2.dp)
                                            .testTag("activity_sms_badge")
                                    ) {
                                        Text(
                                            text = "$smsPendingCount to review",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = c.brandInk
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (smsPendingCount > 0) {
                                    "Tap to review, edit, or accept parsed bank & UPI alerts."
                                } else {
                                    "Paste or scan Indian bank, card & UPI alerts on-device."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Open SMS inbox",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                    }
                }
            }
        }

        // Pending Reimbursement Claims Card
        if (features.reimbursementClaims && data.pendingClaims.isNotEmpty()) {
            item(key = "activity_pending_claims", contentType = "claims") {
                val formattedClaimsTotal = remember(data.pendingClaimsTotal, currency, privacyBlur) {
                    formatMoneyDisplay(data.pendingClaimsTotal, currency, privacyBlur)
                }
                PlumbCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                        .plumbStaggeredEnter(1, revealState)
                        .testTag("activity_pending_claims_card")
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
                            Text(
                                text = "Pending claims (${data.pendingClaims.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.warn
                            )
                            Text(
                                text = formattedClaimsTotal,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                        ) {
                            PlumbPrimaryButton(
                                text = "Mark all claimed",
                                onClick = { onMarkAllClaimsClaimed(data.pendingClaims) },
                                compact = true,
                                modifier = Modifier.testTag("claims_mark_all_button")
                            )
                            PlumbSecondaryButton(
                                text = "Export claims CSV",
                                onClick = { onExportClaimsCsv(data.pendingClaims) },
                                compact = true,
                                modifier = Modifier.testTag("claims_export_csv_button")
                            )
                        }
                    }
                }
            }
        }

        // Plumb Search Bar
        item(key = "activity_search", contentType = "search") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .plumbStaggeredEnter(1, revealState)
                    .height(PlumbDimens.ButtonHeight)
                    .plumbGlassSurface(
                        shape = PlumbRadius.ControlShape,
                        cornerRadius = PlumbRadius.Control,
                        surfaceColor = if (c.isGlassSurface) c.glassSurface else c.surface,
                        borderColor = if (c.isGlassSurface) null else c.lineStrong.copy(alpha = 0.7f)
                    )
                    .padding(horizontal = PlumbSpace.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = c.inkSecondary,
                    modifier = Modifier.size(PlumbIcon.Md)
                )
                Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (data.searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkSecondary
                        )
                    }
                    BasicTextField(
                        value = data.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.ink),
                        cursorBrush = SolidColor(c.brand),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("activity_search_input")
                    )
                }
                if (data.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = c.inkSecondary,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                    }
                }
            }
        }

        // Filter & Sort Chip Groups (Period, Type, Category, Sort) + Wrapping Tools Row
        item(key = "activity_scope_type_pills", contentType = "filters") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = PlumbMotion.fastSpec())
                    .plumbStaggeredEnter(2, revealState),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbLabeledChipGroup(
                    label = "Period",
                    labelTestTag = "activity_group_period_label",
                    flowTestTag = "activity_period_chips"
                ) {
                    ActivityScope.entries.forEach { scope ->
                        PlumbChip(
                            label = scope.label,
                            selected = data.activityScope == scope,
                            onClick = { onSelectScope(scope) },
                            modifier = Modifier.testTag("scope_pill_${scope.name.lowercase()}")
                        )
                    }
                }

                PlumbLabeledChipGroup(
                    label = "Type",
                    labelTestTag = "activity_group_type_label",
                    flowTestTag = "activity_type_chips"
                ) {
                    ActivityTypeFilter.entries
                        .filter { filter ->
                            when (filter) {
                                ActivityTypeFilter.TAX_TAGGED -> features.taxAndCalculators
                                ActivityTypeFilter.REIMBURSABLE -> features.reimbursementClaims
                                else -> true
                            }
                        }
                        .forEach { filter ->
                            PlumbChip(
                                label = filter.label,
                                selected = data.activityTypeFilter == filter,
                                onClick = { onSelectTypeFilter(filter) },
                                modifier = Modifier.testTag("type_pill_${filter.name.lowercase()}")
                            )
                        }
                }

                // Category group (active chip shares element bounds with Overview category rows)
                PlumbLabeledChipGroup(
                    label = "Category",
                    labelTestTag = "activity_group_category_label",
                    flowTestTag = "activity_category_chips"
                ) {
                    PlumbChip(
                        label = "All categories",
                        selected = data.selectedCategoryFilter == null,
                        onClick = { onSelectCategoryFilter(null) },
                        modifier = Modifier.testTag("category_pill_all")
                    )
                    availableCategories.forEach { cat ->
                        val isSelectedCat = data.selectedCategoryFilter.equals(cat, ignoreCase = true)
                        PlumbChip(
                            label = cat,
                            selected = isSelectedCat,
                            onClick = {
                                onSelectCategoryFilter(if (isSelectedCat) null else cat)
                            },
                            modifier = Modifier
                                .plumbSharedBounds(
                                    key = "category_chip_$cat",
                                    enabled = isSelectedCat
                                )
                                .testTag("category_pill_${cat.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                PlumbLabeledChipGroup(
                    label = "Sort",
                    labelTestTag = "activity_group_sort_label",
                    flowTestTag = "activity_sort_chips"
                ) {
                    SortOption.entries.forEach { option ->
                        PlumbChip(
                            label = option.label,
                            selected = data.sortOption == option,
                            onClick = { onSelectSort(option) },
                            subtle = true,
                            modifier = Modifier.testTag("sort_pill_${option.name.lowercase()}")
                        )
                    }
                }

                // Wrapping action bar (Batch Select + PDF + Import + CSV + Clear filters)
                PlumbChipFlowRow(
                    modifier = Modifier.testTag("activity_actions_row")
                ) {
                    if (features.batchSelect) {
                        PlumbSecondaryButton(
                            text = if (selectionMode) "Done" else "Select",
                            onClick = {
                                selectionMode = !selectionMode
                                if (!selectionMode) selectedIds = emptySet()
                            },
                            leadingIcon = Icons.Outlined.CheckBox,
                            accent = selectionMode,
                            compact = true,
                            modifier = Modifier.testTag("activity_batch_select_button")
                        )
                    }

                    if (features.pdfAndBackup) {
                        PlumbSecondaryButton(
                            text = "PDF",
                            onClick = onOpenPdfReport,
                            leadingIcon = Icons.Outlined.PictureAsPdf,
                            compact = true,
                            modifier = Modifier.testTag("activity_pdf_button")
                        )
                    }

                    if (features.importAndAutoRules) {
                        PlumbSecondaryButton(
                            text = "Import",
                            onClick = onOpenBulkImport,
                            leadingIcon = Icons.Outlined.FileUpload,
                            compact = true,
                            modifier = Modifier.testTag("activity_import_button")
                        )
                    }

                    PlumbSecondaryButton(
                        text = "CSV",
                        onClick = onExportClick,
                        leadingIcon = Icons.Outlined.FileDownload,
                        compact = true,
                        modifier = Modifier.testTag("activity_export_csv_button")
                    )

                    if (data.hasActiveActivityFilters) {
                        TextButton(onClick = onResetFilters) {
                            Text(
                                text = "Clear filters",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.brand
                            )
                        }
                    }
                }
            }
        }

        // Batch Selection Sticky Action Bar
        if (features.batchSelect && selectionMode) {
            item(key = "activity_batch_bar", contentType = "batch_bar") {
                PlumbBanner(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                        .testTag("activity_batch_bar")
                ) {
                    with(rowScope) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedIds.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                            Text(
                                text = "Tap rows below to toggle selection",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSecondary
                            )
                        }
                        IconButton(
                            onClick = { showBatchCategoryDialog = true },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DriveFileMove,
                                contentDescription = "Move selected to category",
                                tint = if (selectedIds.isNotEmpty()) c.brand else c.inkSecondary,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                        IconButton(
                            onClick = { showBatchDeleteConfirm = true },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete selected entries",
                                tint = if (selectedIds.isNotEmpty()) c.bad else c.inkSecondary,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                        }
                        TextButton(
                            onClick = {
                                selectionMode = false
                                selectedIds = emptySet()
                            }
                        ) {
                            Text("Done", color = c.brand)
                        }
                    }
                }
            }
        }

        // Live summary strip matching Plumb #act-sum
        if (data.filteredTransactions.isNotEmpty()) {
            item(key = "activity_summary_line", contentType = "summary") {
                val count = data.filteredTransactions.size
                val summary = remember(summaryStats, count, currency, privacyBlur) {
                    val (inc, out, tr) = summaryStats
                    buildString {
                        append("$count ${if (count == 1) "entry" else "entries"}. ")
                        append("Income ${formatMoneyDisplay(inc, currency, privacyBlur)}, ")
                        append("spent ${formatMoneyDisplay(out, currency, privacyBlur)}")
                        if (tr > 0.0) {
                            append(", transfer ${formatMoneyDisplay(tr, currency, privacyBlur)}")
                        }
                        append(".")
                    }
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary,
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                        .padding(top = 4.dp)
                )
            }
        }

        // Entries List (flat when Largest First, grouped by day otherwise; shared txn keys animate reorder smoothly)
        if (data.filteredTransactions.isEmpty()) {
            item(key = "activity_empty", contentType = "empty") {
                val isClaimsFilter = data.activityTypeFilter == ActivityTypeFilter.REIMBURSABLE
                val isSearchEmpty = data.searchQuery.isNotBlank()
                val emptyMod = Modifier
                    .animateItem(
                        fadeInSpec = PlumbMotion.listFadeInSpec,
                        placementSpec = PlumbMotion.listPlacementSpec,
                        fadeOutSpec = PlumbMotion.listFadeOutSpec
                    )
                    .padding(top = PlumbSpace.Xs)
                when {
                    isSearchEmpty -> PlumbEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No results for \"${data.searchQuery.trim()}\"",
                        message = "Try a different merchant name, category, or clear your search.",
                        actionLabel = "Clear search",
                        onAction = onClearSearch,
                        modifier = emptyMod.testTag("activity_empty_search")
                    )
                    isClaimsFilter -> PlumbEmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No reimbursement claims",
                        message = "Mark work or shared expenses as reimbursable to track and export claims here.",
                        actionLabel = "Reset filters",
                        onAction = onResetFilters,
                        modifier = emptyMod.testTag("activity_empty_claims")
                    )
                    data.hasActiveActivityFilters -> PlumbEmptyState(
                        icon = Icons.Outlined.FilterListOff,
                        title = "No matching entries",
                        message = "None of your entries match the active scope, type, or category filters.",
                        actionLabel = "Reset filters",
                        onAction = onResetFilters,
                        modifier = emptyMod.testTag("activity_empty_filters")
                    )
                    else -> PlumbEmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No entries in ${data.pace.monthLabel}",
                        message = "Add an expense, income, or transfer to start tracking this month.",
                        actionLabel = "Add entry",
                        onAction = onAddEntry,
                        modifier = emptyMod.testTag("activity_empty_state")
                    )
                }
            }
        } else if (data.sortOption == SortOption.LARGEST_FIRST) {
            items(
                items = data.filteredTransactions,
                key = { it.id },
                contentType = { "transaction" }
            ) { txn ->
                PlumbTransactionRow(
                    transaction = txn,
                    currencySymbol = currency,
                    privacyBlur = privacyBlur,
                    showDateInSubtitle = true,
                    selectionMode = selectionMode,
                    isSelected = txn.id in selectedIds,
                    onToggleSelect = { toggleSelect(txn.id) },
                    onEdit = { onTransactionClick(txn) },
                    onToggleTaxDeductible = { onToggleTaxDeductible(txn) },
                    onMarkClaimed = { onMarkClaimed(txn) },
                    onRequestDelete = { onRequestDeleteTransaction(txn) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = PlumbMotion.listFadeInSpec,
                        placementSpec = PlumbMotion.listPlacementSpec,
                        fadeOutSpec = PlumbMotion.listFadeOutSpec
                    )
                )
            }
        } else {
            data.groupedFeed.forEach { group ->
                item(key = "day_header_${group.dateLabel}", contentType = "day_header") {
                    val daySpentText = remember(group.daySpentTotal, currency, privacyBlur) {
                        if (group.daySpentTotal > 0.0) {
                            "Spent ${formatMoneyDisplay(group.daySpentTotal, currency, privacyBlur)}"
                        } else null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = PlumbMotion.listFadeInSpec,
                                placementSpec = PlumbMotion.listPlacementSpec,
                                fadeOutSpec = PlumbMotion.listFadeOutSpec
                            )
                            .padding(top = PlumbSpace.Md, bottom = PlumbSpace.Xxs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.dateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.inkSecondary
                        )
                        if (daySpentText != null) {
                            Text(
                                text = daySpentText,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = c.inkSecondary
                            )
                        }
                    }
                }

                items(
                    items = group.transactions,
                    key = { it.id },
                    contentType = { "transaction" }
                ) { txn ->
                    PlumbTransactionRow(
                        transaction = txn,
                        currencySymbol = currency,
                        privacyBlur = privacyBlur,
                        selectionMode = selectionMode,
                        isSelected = txn.id in selectedIds,
                        onToggleSelect = { toggleSelect(txn.id) },
                        onEdit = { onTransactionClick(txn) },
                        onToggleTaxDeductible = { onToggleTaxDeductible(txn) },
                        onMarkClaimed = { onMarkClaimed(txn) },
                        onRequestDelete = { onRequestDeleteTransaction(txn) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                    )
                }
            }
        }
    }

    if (showBatchCategoryDialog && selectedIds.isNotEmpty()) {
        PlumbAlertDialog(
            onDismissRequest = { showBatchCategoryDialog = false },
            title = { Text("Move ${selectedIds.size} entries to…") },
            text = {
                PlumbChipFlowRow {
                    data.allExpenseCategories.forEach { cat ->
                        PlumbChip(
                            label = cat,
                            selected = false,
                            onClick = {
                                val ids = selectedIds.toList()
                                showBatchCategoryDialog = false
                                onBatchMoveCategory(ids, cat) {
                                    selectedIds = emptySet()
                                    selectionMode = false
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBatchCategoryDialog = false }) {
                    Text("Cancel", color = c.inkSecondary)
                }
            }
        )
    }

    if (showBatchDeleteConfirm && selectedIds.isNotEmpty()) {
        PlumbAlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text("Delete ${selectedIds.size} selected entries?") },
            text = { Text("This permanently deletes the selected entries from your ledger.") },
            confirmButton = {
                PlumbPrimaryButton(
                    text = "Delete",
                    onClick = {
                        val ids = selectedIds.toList()
                        showBatchDeleteConfirm = false
                        onBatchDelete(ids) {
                            selectedIds = emptySet()
                            selectionMode = false
                        }
                    },
                    destructive = true,
                    compact = true
                )
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text("Cancel", color = c.inkSecondary)
                }
            }
        )
    }
}
