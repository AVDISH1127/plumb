package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FeatureToggles
import com.example.data.SavingsGoal
import com.example.data.Transaction
import com.example.ui.components.CategoryDot
import com.example.ui.components.PlumbBanner
import com.example.ui.components.PlumbCard
import com.example.ui.components.PlumbChip
import com.example.ui.components.PlumbChipFlowRow
import com.example.ui.components.PlumbEmptyState
import com.example.ui.components.PlumbSecondaryButton
import com.example.ui.components.PlumbSectionHeader
import com.example.ui.components.PlumbTransactionRow
import com.example.ui.components.PrivacyAmountText
import com.example.ui.components.SpotlightJump
import com.example.ui.components.formatMoneyDisplay
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbCategoryColor
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.plumbSharedBounds
import com.example.ui.theme.plumbStaggeredEnter
import com.example.ui.theme.rememberInitialListReveal
import com.example.ui.theme.rememberOnceChartProgress
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.CategoryBreakdown
import com.example.viewmodel.CumulativeSpendPoint
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.HealthScoreSummary
import com.example.viewmodel.HeatmapDayCell
import com.example.viewmodel.MonthlyBarPoint
import com.example.viewmodel.NetWorthSummary
import com.example.viewmodel.PaceSummary
import com.example.viewmodel.PulseInsights
import com.example.viewmodel.SplitsSummary
import com.example.viewmodel.TopMerchantSummary
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    features: FeatureToggles = FeatureToggles.AllEnabled,
    onRequestClearSampleData: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenActivity: () -> Unit,
    onJumpTool: (SpotlightJump) -> Unit,
    onOpenHealthDetail: () -> Unit,
    onSelectMonth: (String) -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onToggleTaxDeductible: (Transaction) -> Unit,
    onMarkClaimed: (Transaction) -> Unit,
    onRequestDeleteTransaction: (Transaction) -> Unit,
    onAddEntry: () -> Unit = {},
    bottomPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val revealState = rememberInitialListReveal("overview_initial_reveal")
    val recentEntries = remember(data.monthTransactions) {
        data.monthTransactions.sortedByDescending { it.occurredAtMillis }.take(5)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = PlumbDimens.MaxContentWidth)
            .testTag("overview_screen_list"),
        contentPadding = PaddingValues(
            start = PlumbSpace.Md,
            end = PlumbSpace.Md,
            top = PlumbSpace.Xs,
            bottom = bottomPadding.calculateBottomPadding() + 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Lg)
    ) {
        // Sample data contextual banner
        item(key = "sample_banner") {
            AnimatedVisibility(visible = data.hasSampleData) {
                PlumbBanner(modifier = Modifier.testTag("overview_sample_banner")) {
                    with(rowScope) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Sample data is active (${data.totalSampleItems} items)",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                            Text(
                                text = "Clear starter entries anytime without losing your own.",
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
                            modifier = Modifier.testTag("overview_clear_sample_button")
                        )
                    }
                }
            }
        }

        // Quick Tools Strip
        if (features.quickSpotlight) {
            item(key = "quick_tools_strip", contentType = "tools") {
                Box(modifier = Modifier.plumbStaggeredEnter(0, revealState)) {
                    PlumbQuickToolsStrip(features = features, onJumpTool = onJumpTool)
                }
            }
        }

        // 1. Plumb Hero Net Balance Card
        item(key = "hero_net_balance_card", contentType = "hero") {
            PlumbHeroNetBalanceCard(
                pace = data.pace,
                currency = data.profile.currencySymbol,
                privacyBlur = privacyBlur,
                modifier = Modifier
                    .plumbSharedBounds("hero_summary_card")
                    .plumbStaggeredEnter(1, revealState)
            )
        }

        // 2. Plumb Income & Spend Pair
        item(key = "income_spend_pair", contentType = "metrics") {
            PlumbIncomeSpendRow(
                income = data.pace.totalIncome,
                spent = data.pace.totalSpent,
                currency = data.profile.currencySymbol,
                privacyBlur = privacyBlur,
                modifier = Modifier.plumbStaggeredEnter(2, revealState)
            )
        }

        // 2b. Pulse Insights Row
        if (features.pulseInsights) {
            item(key = "pulse_insights_row", contentType = "metrics") {
                Box(modifier = Modifier.plumbStaggeredEnter(3, revealState)) {
                    PlumbPulseRow(
                        pulse = data.pulse,
                        currency = data.profile.currencySymbol,
                        privacyBlur = privacyBlur
                    )
                }
            }
        }

        // 3. Financial Health Score & Safe-to-Spend Card
        if (features.healthScore) {
            item(key = "health_score_card", contentType = "card") {
                Box(modifier = Modifier.plumbStaggeredEnter(4, revealState)) {
                    PlumbHealthScoreCard(
                        health = data.healthScore,
                        currency = data.profile.currencySymbol,
                        privacyBlur = privacyBlur,
                        onClick = onOpenHealthDetail
                    )
                }
            }
        }

        // 3b. Net Worth & Splits Preview Row
        if (features.accountsNetWorth || features.splitsAndQr) {
            item(key = "net_worth_splits_row", contentType = "card") {
                Box(modifier = Modifier.plumbStaggeredEnter(5, revealState)) {
                    PlumbWealthAndSplitsRow(
                        netWorth = data.netWorth,
                        accountsCount = data.accounts.size,
                        splitsSummary = data.splitsSummary,
                        openSplitsCount = data.splits.size,
                        showAccounts = features.accountsNetWorth,
                        showSplits = features.splitsAndQr,
                        currency = data.profile.currencySymbol,
                        privacyBlur = privacyBlur,
                        onOpenAccounts = { onJumpTool(SpotlightJump.ACCOUNTS) },
                        onOpenSplits = { onJumpTool(SpotlightJump.SPLITS) }
                    )
                }
            }
        }

        // 4. Where it went (Donut + Category breakdown bars)
        if (features.chartsAndHeatmap) {
            item(key = "where_it_went", contentType = "chart") {
                PlumbWhereItWentSection(
                    breakdowns = data.categoryBreakdowns,
                    totalSpent = data.pace.totalSpent,
                    monthLabel = data.pace.monthLabel,
                    currency = data.profile.currencySymbol,
                    privacyBlur = privacyBlur,
                    onCategoryClick = onCategoryClick,
                    onSeeAllBudgets = onOpenBudgets,
                    onAddEntry = onAddEntry
                )
            }

            // 5. Spending through the month (Cumulative curve + Daily Heatmap)
            item(key = "spending_through_month", contentType = "chart") {
                PlumbSpendingTrendSection(
                    curve = data.cumulativeCurve,
                    plannedBudget = data.pace.plannedBudget,
                    daysInMonth = data.pace.daysInMonth,
                    heatmapDays = data.heatmapDays,
                    firstDayOffset = data.heatmapFirstDayOffset,
                    noSpendDays = data.noSpendDaysCount,
                    monthLabel = data.pace.monthLabel,
                    currency = data.profile.currencySymbol,
                    privacyBlur = privacyBlur
                )
            }

            // 5b. 6-Month Income vs Spending Bar Chart
            if (data.sixMonthBars.isNotEmpty()) {
                item(key = "six_month_bars", contentType = "chart") {
                    PlumbSixMonthBarChart(
                        bars = data.sixMonthBars,
                        currency = data.profile.currencySymbol,
                        privacyBlur = privacyBlur,
                        onSelectMonth = onSelectMonth
                    )
                }
            }
        }

        // 6. Top Merchants
        if (features.merchantsAndGoals && data.topMerchants.size >= 2) {
            item(key = "top_merchants", contentType = "card") {
                PlumbTopMerchantsSection(
                    merchants = data.topMerchants,
                    currency = data.profile.currencySymbol,
                    privacyBlur = privacyBlur,
                    onFilterInActivity = onOpenActivity
                )
            }
        }

        // 7. Savings Goals Preview
        if (features.merchantsAndGoals && data.savingsGoals.isNotEmpty()) {
            item(key = "goals_preview", contentType = "card") {
                PlumbGoalsPreviewSection(
                    goals = data.savingsGoals,
                    currency = data.profile.currencySymbol,
                    privacyBlur = privacyBlur,
                    onManageGoals = onOpenBudgets
                )
            }
        }

        // 8. Latest Entries
        item(key = "latest_entries_header", contentType = "header") {
            PlumbSectionHeader(
                title = "Latest entries",
                actionLabel = if (recentEntries.isNotEmpty()) "See all" else null,
                onActionClick = onOpenActivity
            )
        }

        if (recentEntries.isEmpty()) {
            item(key = "empty_recent", contentType = "empty") {
                PlumbEmptyState(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No entries in ${data.pace.monthLabel}",
                    message = "Log your income or expenses to see your cashflow and monthly trends.",
                    actionLabel = "Add entry",
                    onAction = onAddEntry,
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                        .testTag("overview_empty_entries")
                )
            }
        } else {
            items(recentEntries, key = { "ov_${it.id}" }, contentType = { "txn" }) { txn ->
                PlumbTransactionRow(
                    transaction = txn,
                    currencySymbol = data.profile.currencySymbol,
                    privacyBlur = privacyBlur,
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

private data class QuickToolChip(
    val label: String,
    val icon: ImageVector,
    val jump: SpotlightJump
)

@Composable
private fun PlumbQuickToolsStrip(
    features: FeatureToggles,
    onJumpTool: (SpotlightJump) -> Unit
) {
    val tools = remember(features) {
        buildList {
            if (features.accountsNetWorth) add(QuickToolChip("Net Worth", Icons.Outlined.AccountBalance, SpotlightJump.ACCOUNTS))
            if (features.splitsAndQr) add(QuickToolChip("Splits & QR", Icons.Outlined.Groups, SpotlightJump.SPLITS))
            if (features.taxAndCalculators) {
                add(QuickToolChip("Tax Planner", Icons.Outlined.ReceiptLong, SpotlightJump.TAX))
                add(QuickToolChip("Calculators", Icons.Outlined.Calculate, SpotlightJump.CALCULATORS))
            }
            if (features.importAndAutoRules) add(QuickToolChip("SMS Import", Icons.Outlined.FileUpload, SpotlightJump.IMPORT))
            if (features.subscriptionRadar) add(QuickToolChip("Sub Radar", Icons.Outlined.Subscriptions, SpotlightJump.RADAR))
            if (features.importAndAutoRules) add(QuickToolChip("Auto-Rules", Icons.Outlined.AutoAwesome, SpotlightJump.RULES))
            if (features.themeStudio) add(QuickToolChip("Theme", Icons.Outlined.Palette, SpotlightJump.THEME))
        }
    }
    if (tools.isEmpty()) return

    PlumbChipFlowRow(
        modifier = Modifier.testTag("overview_quick_tools")
    ) {
        tools.forEach { tool ->
            PlumbChip(
                label = tool.label,
                selected = false,
                onClick = { onJumpTool(tool.jump) },
                leadingIcon = tool.icon,
                subtle = true,
                modifier = Modifier.testTag("quick_tool_${tool.jump.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun PlumbPulseRow(
    pulse: PulseInsights,
    currency: String,
    privacyBlur: Boolean
) {
    val c = PlumbTheme.colors
    val vsLabel = pulse.vsPrevMonthPct?.let { pct ->
        when {
            pct > 0 -> "+$pct%"
            pct < 0 -> "−${abs(pct)}%"
            else -> "0%"
        }
    } ?: "—"
    val vsColor = when {
        pulse.vsPrevMonthPct == null -> c.inkSecondary
        pulse.vsPrevMonthPct <= 0 -> c.good
        pulse.vsPrevMonthPct >= 15 -> c.bad
        else -> c.warn
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
    ) {
        PulseMetricCard(
            title = "Vs last month",
            valueText = vsLabel,
            valueColor = vsColor,
            modifier = Modifier.weight(1f)
        )
        PulseMetricCard(
            title = "Savings rate",
            valueText = "${pulse.savingsRatePct}%",
            valueColor = if (pulse.savingsRatePct >= 20) c.good else c.ink,
            modifier = Modifier.weight(1f)
        )
        PlumbCard(modifier = Modifier.weight(1f)) {
            Column(
                modifier = Modifier.padding(PlumbSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
            ) {
                Text(
                    text = "Daily avg",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkSecondary,
                    maxLines = 1
                )
                PrivacyAmountText(
                    amount = pulse.dailyAvgSpend,
                    currencySymbol = currency,
                    privacyBlur = privacyBlur,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink
                )
            }
        }
    }
}

@Composable
private fun PulseMetricCard(
    title: String,
    valueText: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    PlumbCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(PlumbSpace.Sm),
            verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = c.inkSecondary,
                maxLines = 1
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlumbWealthAndSplitsRow(
    netWorth: NetWorthSummary,
    accountsCount: Int,
    splitsSummary: SplitsSummary,
    openSplitsCount: Int,
    showAccounts: Boolean,
    showSplits: Boolean,
    currency: String,
    privacyBlur: Boolean,
    onOpenAccounts: () -> Unit,
    onOpenSplits: () -> Unit
) {
    val c = PlumbTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
    ) {
        if (showAccounts) {
            PlumbCard(
                onClick = onOpenAccounts,
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_net_worth_card")
            ) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalance,
                            contentDescription = null,
                            tint = c.brand,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                        Text(
                            text = "Net worth",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkSecondary
                        )
                    }
                    PrivacyAmountText(
                        amount = abs(netWorth.netWorth),
                        currencySymbol = currency,
                        privacyBlur = privacyBlur,
                        signedPrefix = if (netWorth.netWorth < 0.0) "−" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (netWorth.netWorth >= 0.0) c.ink else c.bad
                    )
                    Text(
                        text = "$accountsCount ${if (accountsCount == 1) "account" else "accounts"} · tap",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (showSplits) {
            PlumbCard(
                onClick = onOpenSplits,
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_splits_card")
            ) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Groups,
                            contentDescription = null,
                            tint = c.brand,
                            modifier = Modifier.size(PlumbIcon.Sm)
                        )
                        Text(
                            text = "Splits & IOUs",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkSecondary
                        )
                    }
                    PrivacyAmountText(
                        amount = abs(splitsSummary.netBalance),
                        currencySymbol = currency,
                        privacyBlur = privacyBlur,
                        signedPrefix = when {
                            splitsSummary.netBalance > 0.0 -> "+"
                            splitsSummary.netBalance < 0.0 -> "−"
                            else -> ""
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = when {
                            splitsSummary.netBalance > 0.0 -> c.good
                            splitsSummary.netBalance < 0.0 -> c.bad
                            else -> c.ink
                        }
                    )
                    Text(
                        text = if (openSplitsCount == 0) "All settled · tap" else "$openSplitsCount open · UPI QR",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PlumbSixMonthBarChart(
    bars: List<MonthlyBarPoint>,
    currency: String,
    privacyBlur: Boolean,
    onSelectMonth: (String) -> Unit
) {
    val c = PlumbTheme.colors
    val chartReveal by rememberOnceChartProgress("overview_six_month_bars")
    val maxVal = remember(bars) {
        bars.maxOfOrNull { maxOf(it.income, it.spent) }?.coerceAtLeast(100.0) ?: 100.0
    }
    val selectedBar = remember(bars) {
        bars.firstOrNull { it.isSelected } ?: bars.lastOrNull()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlumbSectionHeader(title = "6-month cashflow")

        PlumbCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    bars.forEach { pt ->
                        val incFrac = (pt.income / maxVal).toFloat().coerceIn(0f, 1f)
                        val spdFrac = (pt.spent / maxVal).toFloat().coerceIn(0f, 1f)
                        val barInteraction = rememberPressInteractionSource()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .plumbPressScale(barInteraction, pressedScale = 0.95f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (pt.isSelected) c.noteBg else Color.Transparent)
                                .clickable(
                                    interactionSource = barInteraction,
                                    indication = LocalIndication.current,
                                    onClick = { onSelectMonth(pt.monthKey) }
                                )
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("six_month_bar_${pt.monthKey}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height((96f * incFrac).coerceAtLeast(if (pt.income > 0.0) 4f else 2f).dp)
                                        .graphicsLayer {
                                            scaleY = chartReveal
                                            transformOrigin = TransformOrigin(0.5f, 1f)
                                        }
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(if (pt.income > 0.0) c.good else c.track)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height((96f * spdFrac).coerceAtLeast(if (pt.spent > 0.0) 4f else 2f).dp)
                                        .graphicsLayer {
                                            scaleY = chartReveal
                                            transformOrigin = TransformOrigin(0.5f, 1f)
                                        }
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(if (pt.spent > 0.0) c.brand else c.track)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = pt.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (pt.isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (pt.isSelected) c.brand else c.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(c.good)
                            )
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(c.brand)
                            )
                            Text("Spent", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        }
                    }
                    Text(
                        text = "Tap a month to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }

                if (selectedBar != null) {
                    Text(
                        text = "${selectedBar.shortLabel}: Income ${formatMoneyDisplay(selectedBar.income, currency, privacyBlur)} · Spent ${formatMoneyDisplay(selectedBar.spent, currency, privacyBlur)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.ink
                    )
                }
            }
        }
    }
}

@Composable
private fun PlumbHeroNetBalanceCard(
    pace: PaceSummary,
    currency: String,
    privacyBlur: Boolean,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val hasIncome = pace.totalIncome > 0.0
    val incomeSpentRatio = if (hasIncome) (pace.totalSpent / pace.totalIncome).toFloat() else 0f
    val incomeSpentPct = if (hasIncome) (incomeSpentRatio * 100f).roundToInt().coerceAtMost(999) else 0
    val ringReveal by rememberOnceChartProgress("overview_hero_ring")
    val animatedRatio by animateFloatAsState(
        targetValue = incomeSpentRatio.coerceIn(0f, 1f),
        animationSpec = PlumbMotion.chartRevealSpec,
        label = "overview_income_ring_ratio"
    )
    // A dark, accent-tinted editorial surface stays legible for every custom accent.
    val base = Color(0xFF101D22)
    val accentShade = lerp(base, c.brand, 0.30f)
    val ringColor = when {
        privacyBlur -> Color.White.copy(alpha = 0.48f)
        incomeSpentRatio > 1.0f -> Color(0xFFFFA59B)
        incomeSpentRatio >= 0.85f -> Color(0xFFFFD47A)
        else -> lerp(c.brand, Color.White, 0.60f)
    }
    val netPrefix = if (pace.netAmount < 0.0) "−" else ""
    val netColor = if (pace.netAmount < 0.0) Color(0xFFFFB8AE) else Color.White
    val detailColor = Color.White.copy(alpha = 0.79f)
    val cardShape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_net_balance_card")
            .clip(cardShape)
            .background(Brush.linearGradient(listOf(accentShade, base)))
            .border(1.dp, Color.White.copy(alpha = 0.14f), cardShape)
    ) {
        // Abstract embossed contour lines; never imply financial data.
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * 0.91f, size.height * 1.24f)
            for (index in 0..6) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.045f),
                    radius = size.height * (0.42f + index * 0.14f),
                    center = center,
                    style = Stroke(1.dp.toPx())
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = detailColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Net balance",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = detailColor,
                        modifier = Modifier.testTag("overview_net_balance_label")
                    )
                }
                PrivacyAmountText(
                    amount = abs(pace.netAmount),
                    currencySymbol = currency,
                    privacyBlur = privacyBlur,
                    signedPrefix = netPrefix,
                    style = MaterialTheme.typography.displayLarge,
                    color = netColor,
                    modifier = Modifier.testTag("overview_net_balance_amount")
                )
                Text(
                    text = pace.monthLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = detailColor,
                    modifier = Modifier
                        .testTag("overview_net_balance_month")
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }

            if (hasIncome) {
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.testTag("overview_income_spent_ring")
                ) {
                    Box(
                        modifier = Modifier.size(68.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokePx = 6.dp.toPx()
                            val pad = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            drawArc(
                                color = Color.White.copy(alpha = 0.15f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = strokePx)
                            )
                            // Do not disclose the underlying fraction in privacy mode.
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = if (privacyBlur) 360f else animatedRatio * ringReveal * 360f,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = if (privacyBlur) "••%" else "$incomeSpentPct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "of income spent",
                        style = MaterialTheme.typography.labelSmall,
                        color = detailColor
                    )
                }
            }
        }
    }
}

@Composable
private fun PlumbIncomeSpendRow(
    income: Double,
    spent: Double,
    currency: String,
    privacyBlur: Boolean,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    PlumbCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("overview_income_spend_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IncomeSpendCell(
                label = "Income",
                amount = income,
                currency = currency,
                privacyBlur = privacyBlur,
                valueColor = c.good,
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_income_cell")
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(36.dp)
                    .background(c.line)
            )
            IncomeSpendCell(
                label = "Spend",
                amount = spent,
                currency = currency,
                privacyBlur = privacyBlur,
                valueColor = c.ink,
                modifier = Modifier
                    .weight(1f)
                    .testTag("overview_spend_cell")
            )
        }
    }
}

@Composable
private fun IncomeSpendCell(
    label: String,
    amount: Double,
    currency: String,
    privacyBlur: Boolean,
    valueColor: Color,
    signedPrefix: String = "",
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            val incoming = label == "Income"
            val iconTint = if (incoming) c.good else c.inkSecondary
            Box(
                modifier = Modifier.size(27.dp).clip(RoundedCornerShape(9.dp))
                    .background(iconTint.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (incoming) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
            )
        }
        PrivacyAmountText(
            amount = amount,
            currencySymbol = currency,
            privacyBlur = privacyBlur,
            signedPrefix = signedPrefix,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = valueColor
        )
    }
}

@Composable
private fun PlumbHealthScoreCard(
    health: HealthScoreSummary,
    currency: String,
    privacyBlur: Boolean,
    onClick: () -> Unit
) {
    val c = PlumbTheme.colors
    val badgeBg = if (health.totalScore >= 70) c.noteBg else c.warnBg
    val badgeBorder = if (health.totalScore >= 70) c.noteLine else c.warnLine
    val badgeText = if (health.totalScore >= 70) c.brand else c.warn

    PlumbCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overview_health_score_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Financial health score",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.ink
                    )
                    Text(
                        text = "4 pillars · tap for breakdown",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(PlumbRadius.PillShape)
                        .background(badgeBg)
                        .border(BorderStroke(PlumbDimens.Border, badgeBorder), PlumbRadius.PillShape)
                        .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xxs)
                ) {
                    Text(
                        text = "${health.totalScore}/100 · ${health.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeText
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                HealthPillarMini("Savings", health.savingsPoints, Modifier.weight(1f))
                HealthPillarMini("Budget", health.budgetPoints, Modifier.weight(1f))
                HealthPillarMini("Goals", health.goalPoints, Modifier.weight(1f))
                HealthPillarMini("Runway", health.runwayPoints, Modifier.weight(1f))
            }

            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Safe-to-spend today",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkSecondary
                )
                PrivacyAmountText(
                    amount = health.dailySafeToSpend,
                    currencySymbol = currency,
                    privacyBlur = privacyBlur,
                    style = MaterialTheme.typography.labelLarge,
                    color = c.brand
                )
            }
        }
    }
}

@Composable
private fun HealthPillarMini(
    title: String,
    pointsOutOf25: Int,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    Column(
        modifier = modifier
            .clip(PlumbRadius.SmallShape)
            .background(c.field)
            .border(BorderStroke(PlumbDimens.Border, c.line), PlumbRadius.SmallShape)
            .padding(PlumbSpace.Xs),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = c.inkSecondary,
            maxLines = 1
        )
        Text(
            text = "$pointsOutOf25/25",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = c.ink,
            maxLines = 1
        )
        val barReveal by rememberOnceChartProgress("overview_health_bars")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(PlumbRadius.PillShape)
                .background(c.track)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((pointsOutOf25 / 25f).coerceIn(0f, 1f))
                    .height(4.dp)
                    .graphicsLayer {
                        scaleX = barReveal
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(PlumbRadius.PillShape)
                    .background(c.brand)
            )
        }
    }
}

@Composable
private fun PlumbWhereItWentSection(
    breakdowns: List<CategoryBreakdown>,
    totalSpent: Double,
    monthLabel: String,
    currency: String,
    privacyBlur: Boolean,
    onCategoryClick: (String) -> Unit,
    onSeeAllBudgets: () -> Unit,
    onAddEntry: () -> Unit
) {
    val c = PlumbTheme.colors
    val donutReveal by rememberOnceChartProgress("overview_donut_reveal")
    val topBreakdowns = remember(breakdowns) { breakdowns.take(6) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
    ) {
        PlumbSectionHeader(
            title = "Where it went",
            actionLabel = if (breakdowns.size > 6) "See all" else null,
            onActionClick = onSeeAllBudgets
        )

        if (breakdowns.isEmpty()) {
            PlumbEmptyState(
                icon = Icons.Outlined.PieChart,
                title = "No spending yet in $monthLabel",
                message = "Your category breakdown appears automatically after your first expense.",
                actionLabel = "Add expense",
                onAction = onAddEntry,
                modifier = Modifier.testTag("overview_empty_spending")
            )
        } else {
            // Donut Chart centered inside subtle card
            PlumbCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Md)
                ) {
                    Box(
                        modifier = Modifier
                            .size(148.dp)
                            .align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 20.dp.toPx()
                            val pad = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            val maxAngle = 360f * donutReveal
                            var startAngle = -90f
                            var sweptSoFar = 0f
                            breakdowns.forEach { item ->
                                val rawSweep = (item.percentage * 360f).coerceAtLeast(1.5f)
                                val remaining = (maxAngle - sweptSoFar).coerceAtLeast(0f)
                                val visibleSweep = minOf(rawSweep, remaining)
                                if (visibleSweep > 0.5f) {
                                    drawArc(
                                        color = plumbCategoryColor(item.category),
                                        startAngle = startAngle,
                                        sweepAngle = (visibleSweep - 1.2f).coerceAtLeast(0.8f),
                                        useCenter = false,
                                        topLeft = Offset(pad, pad),
                                        size = arcSize,
                                        style = Stroke(width = strokeW)
                                    )
                                }
                                startAngle += rawSweep
                                sweptSoFar += rawSweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PrivacyAmountText(
                                amount = totalSpent,
                                currencySymbol = currency,
                                privacyBlur = privacyBlur,
                                style = MaterialTheme.typography.titleLarge,
                                color = c.ink
                            )
                            Text(
                                text = "spent",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSecondary
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        topBreakdowns.forEach { item ->
                            val sharePct = (item.percentage * 100f).roundToInt()
                            val dotColor = plumbCategoryColor(item.category)
                            val catInteraction = rememberPressInteractionSource()
                            Column(
                                modifier = Modifier
                                    .plumbSharedBounds("category_chip_${item.category}")
                                    .fillMaxWidth()
                                    .plumbPressScale(catInteraction, pressedScale = 0.985f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = catInteraction,
                                        indication = LocalIndication.current,
                                        onClick = { onCategoryClick(item.category) }
                                    )
                                    .padding(vertical = 4.dp, horizontal = 4.dp)
                                    .testTag("overview_cat_${item.category}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        CategoryDot(category = item.category, size = 10.dp)
                                        Text(
                                            text = item.category,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                            color = c.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    PrivacyAmountText(
                                        amount = item.totalAmount,
                                        currencySymbol = currency,
                                        privacyBlur = privacyBlur,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = c.ink
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(c.track)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(item.percentage.coerceIn(0.02f, 1f))
                                            .height(6.dp)
                                            .graphicsLayer {
                                                scaleX = donutReveal
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                            }
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "$sharePct% of spending · tap to view",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlumbSpendingTrendSection(
    curve: List<CumulativeSpendPoint>,
    plannedBudget: Double,
    daysInMonth: Int,
    heatmapDays: List<HeatmapDayCell>,
    firstDayOffset: Int,
    noSpendDays: Int,
    monthLabel: String,
    currency: String,
    privacyBlur: Boolean
) {
    val c = PlumbTheme.colors
    val trendReveal by rememberOnceChartProgress("overview_trend_curve")
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) }
    val linePath = remember { Path() }
    val areaPath = remember { Path() }
    var selectedDay by remember(heatmapDays) {
        val initial = heatmapDays.firstOrNull { it.isToday }?.day
            ?: heatmapDays.maxByOrNull { it.spentAmount }?.day
            ?: 1
        mutableIntStateOf(initial)
    }
    val focusedCell = remember(heatmapDays, selectedDay) {
        heatmapDays.firstOrNull { it.day == selectedDay }
    }
    val maxVal = remember(curve, plannedBudget) {
        maxOf(
            plannedBudget,
            curve.maxOfOrNull { it.cumulativeSpent } ?: 1.0,
            100.0
        )
    }
    val calendarRows = remember(heatmapDays, firstDayOffset) {
        (List<HeatmapDayCell?>(firstDayOffset) { null } + heatmapDays).chunked(7)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlumbSectionHeader(title = "Spending through the month")

        PlumbCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (curve.isEmpty()) {
                    Text(
                        text = "The chart appears once you log an expense in $monthLabel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    ) {
                        val padL = 8.dp.toPx()
                        val padR = 8.dp.toPx()
                        val padT = 10.dp.toPx()
                        val padB = 12.dp.toPx()
                        val chartW = (size.width - padL - padR).coerceAtLeast(1f)
                        val chartH = (size.height - padT - padB).coerceAtLeast(1f)

                        // Horizontal gridlines
                        for (i in 0..3) {
                            val y = padT + chartH * (i / 3f)
                            drawLine(
                                color = c.line,
                                start = Offset(padL, y),
                                end = Offset(padL + chartW, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Dashed even-pace line (day 1 -> end of month)
                        val paceStart = Offset(padL, padT + chartH)
                        val paceEndY = padT + chartH * (1f - (plannedBudget / maxVal).toFloat().coerceIn(0f, 1f))
                        drawLine(
                            color = c.inkSecondary.copy(alpha = 0.7f),
                            start = paceStart,
                            end = Offset(padL + chartW, paceEndY),
                            strokeWidth = 1.8.dp.toPx(),
                            pathEffect = dashEffect
                        )

                        // Cumulative spent line & subtle fill (reuses hoisted Path instances)
                        linePath.reset()
                        areaPath.reset()
                        val denomDays = (daysInMonth - 1).coerceAtLeast(1).toFloat()
                        var lastOffset = paceStart

                        curve.forEachIndexed { idx, pt ->
                            val x = padL + chartW * ((pt.day - 1) / denomDays).coerceIn(0f, 1f)
                            val y = padT + chartH * (1f - (pt.cumulativeSpent / maxVal).toFloat().coerceIn(0f, 1f))
                            lastOffset = Offset(x, y)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                areaPath.moveTo(x, padT + chartH)
                                areaPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                areaPath.lineTo(x, y)
                            }
                        }
                        areaPath.lineTo(lastOffset.x, padT + chartH)
                        areaPath.close()

                        clipRect(right = padL + chartW * trendReveal + 6.dp.toPx()) {
                            drawPath(path = areaPath, color = c.brand.copy(alpha = 0.12f))
                            drawPath(
                                path = linePath,
                                color = c.brand,
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawCircle(
                                color = c.surface,
                                radius = 5.dp.toPx(),
                                center = lastOffset
                            )
                            drawCircle(
                                color = c.brand,
                                radius = 3.5.dp.toPx(),
                                center = lastOffset
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(c.brand)
                            )
                            Text("Spent", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(2.dp)
                                    .background(c.inkSecondary.copy(alpha = 0.65f))
                            )
                            Text("Even pace", style = MaterialTheme.typography.labelSmall, color = c.inkSecondary)
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = c.line)

                // Daily Spending Heatmap (exact Plumb .cal-wrap)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily spending heatmap",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    Text(
                        text = "$noSpendDays no-spend ${if (noSpendDays == 1) "day" else "days"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }

                // Weekday headers
                val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekdays.forEach { d ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkSecondary
                            )
                        }
                    }
                }

                // Calendar grid rows (7 columns, hoisted via remember)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    calendarRows.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cell = week.getOrNull(col)
                                if (cell == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1.1f))
                                } else {
                                    val cellBg = when (cell.intensityLevel) {
                                        0 -> c.bg
                                        1 -> c.brand.copy(alpha = 0.22f)
                                        2 -> c.brand.copy(alpha = 0.45f)
                                        3 -> c.brand.copy(alpha = 0.72f)
                                        else -> c.brand
                                    }
                                    val textCol = if (cell.intensityLevel >= 3) c.brandInk else c.ink
                                    val isSelected = cell.day == selectedDay
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1.1f)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(cellBg)
                                            .border(
                                                BorderStroke(
                                                    width = if (isSelected || cell.isToday) 1.5.dp else 0.6.dp,
                                                    color = when {
                                                        isSelected -> c.ink
                                                        cell.isToday -> c.brand
                                                        else -> c.line
                                                    }
                                                ),
                                                RoundedCornerShape(7.dp)
                                            )
                                            .clickable { selectedDay = cell.day },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${cell.day}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = textCol
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (focusedCell != null) {
                    val readout = if (focusedCell.spentAmount > 0.0) {
                        val amtStr = formatMoneyDisplay(focusedCell.spentAmount, currency, privacyBlur)
                        "${focusedCell.dateLabel}: $amtStr across ${focusedCell.entryCount} ${if (focusedCell.entryCount == 1) "entry" else "entries"}"
                    } else {
                        "${focusedCell.dateLabel}: No spending logged"
                    }
                    Text(
                        text = readout,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.ink
                    )
                }
            }
        }
    }
}

@Composable
private fun PlumbTopMerchantsSection(
    merchants: List<TopMerchantSummary>,
    currency: String,
    privacyBlur: Boolean,
    onFilterInActivity: () -> Unit
) {
    val c = PlumbTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PlumbSectionHeader(
            title = "Top merchants",
            actionLabel = "Filter in Activity",
            onActionClick = onFilterInActivity
        )
        PlumbCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                merchants.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.merchant,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.count} ${if (item.count == 1) "time" else "times"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkSecondary
                            )
                        }
                        PrivacyAmountText(
                            amount = item.totalSpent,
                            currencySymbol = currency,
                            privacyBlur = privacyBlur,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                    }
                    if (idx < merchants.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = c.line)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlumbGoalsPreviewSection(
    goals: List<SavingsGoal>,
    currency: String,
    privacyBlur: Boolean,
    onManageGoals: () -> Unit
) {
    val c = PlumbTheme.colors
    val goalsReveal by rememberOnceChartProgress("overview_goals_bars")
    val totalSaved = remember(goals) { goals.sumOf { it.savedAmount } }
    val totalTarget = remember(goals) { goals.sumOf { it.targetAmount } }
    val previewGoals = remember(goals) { goals.take(2) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PlumbSectionHeader(
            title = "Savings goals",
            actionLabel = "Manage (${goals.size})",
            onActionClick = onManageGoals
        )
        Text(
            text = "Saved ${formatMoneyDisplay(totalSaved, currency, privacyBlur)} of ${formatMoneyDisplay(totalTarget, currency, privacyBlur)} across ${goals.size} ${if (goals.size == 1) "goal" else "goals"}.",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkSecondary
        )
        previewGoals.forEach { goal ->
            val pct = if (goal.targetAmount > 0.0) {
                ((goal.savedAmount / goal.targetAmount) * 100.0).roundToInt().coerceIn(0, 100)
            } else 0
            val reached = goal.savedAmount >= goal.targetAmount
            PlumbCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(PlumbSpace.Md),
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = goal.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (reached) c.good else c.brand
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(PlumbRadius.PillShape)
                            .background(c.track)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                .height(8.dp)
                                .graphicsLayer {
                                    scaleX = goalsReveal
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .clip(PlumbRadius.PillShape)
                                .background(if (reached) c.good else c.brand)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatMoneyDisplay(goal.savedAmount, currency, privacyBlur)} of ${formatMoneyDisplay(goal.targetAmount, currency, privacyBlur)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary
                        )
                        Text(
                            text = if (reached) "Reached!" else "${formatMoneyDisplay(goal.targetAmount - goal.savedAmount, currency, privacyBlur)} to go",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (reached) c.good else c.inkSecondary
                        )
                    }
                }
            }
        }
    }
}
