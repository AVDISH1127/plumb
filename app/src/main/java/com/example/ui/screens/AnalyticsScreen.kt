package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.components.PlumbEmptyState
import com.example.ui.components.PlumbPrimaryButton
import com.example.ui.components.PlumbSecondaryButton
import com.example.ui.components.PlumbSectionHeader
import com.example.ui.components.PrivacyAmountText
import com.example.ui.components.formatMoneyDisplay
import com.example.ui.theme.PlumbDimens
import com.example.ui.theme.PlumbIcon
import com.example.ui.theme.PlumbMotion
import com.example.ui.theme.PlumbRadius
import com.example.ui.theme.PlumbSpace
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.plumbPressScale
import com.example.ui.theme.plumbSharedBounds
import com.example.ui.theme.plumbStaggeredEnter
import com.example.ui.theme.rememberInitialListReveal
import com.example.ui.theme.rememberOnceChartProgress
import com.example.ui.theme.rememberPressInteractionSource
import com.example.viewmodel.CategoryBudgetRow
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.Mix503020Summary
import com.example.viewmodel.PaceStatus
import com.example.viewmodel.PaceSummary
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    data: FinTrackDashboardData,
    privacyBlur: Boolean,
    features: FeatureToggles = FeatureToggles.AllEnabled,
    onEditCategoryLimit: (CategoryBudgetRow) -> Unit,
    onOpenCustomMix: () -> Unit,
    onSuggestLimitsFromHistory: () -> Unit,
    onAddCustomCategory: (String) -> Unit,
    onAddGoal: () -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onFundGoal: (SavingsGoal, Boolean) -> Unit, // isDeposit
    onTransferGoal: (SavingsGoal) -> Unit,
    onLogRecurringAgain: (Transaction) -> Unit,
    onOpenSubscriptionRadar: () -> Unit,
    bottomPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val currency = data.profile.currencySymbol
    val pace = data.pace
    val revealState = rememberInitialListReveal("budgets_initial_reveal")
    var categoryQuery by remember { mutableStateOf("") }
    var newCategoryName by remember { mutableStateOf("") }
    val filteredBudgetRows = remember(data.categoryBudgetRows, categoryQuery) {
        val q = categoryQuery.trim()
        if (q.isEmpty()) data.categoryBudgetRows
        else data.categoryBudgetRows.filter { it.category.contains(q, ignoreCase = true) }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = PlumbDimens.MaxContentWidth)
            .testTag("budgets_screen_list"),
        contentPadding = PaddingValues(
            start = PlumbSpace.Md,
            end = PlumbSpace.Md,
            top = PlumbSpace.Xs,
            bottom = bottomPadding.calculateBottomPadding() + 108.dp
        ),
        verticalArrangement = Arrangement.spacedBy(PlumbSpace.Lg)
    ) {
        // 1. Plumb Budgets Header Summary & Monthly Pace Card
        item(key = "budgets_header", contentType = "pace_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .plumbStaggeredEnter(0, revealState),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbBudgetPaceCard(
                    pace = pace,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    modifier = Modifier.plumbSharedBounds("hero_summary_card")
                )

                if (pace.totalIncome > 0.0 && pace.plannedBudget > pace.totalIncome) {
                    PlumbBanner(isWarn = true) {
                        with(rowScope) {
                            Text(
                                text = "Your limits add up to ${formatMoneyDisplay(pace.plannedBudget - pace.totalIncome, currency, privacyBlur)} more than the income logged in ${pace.monthLabel}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                        }
                    }
                }
            }
        }

        // 2. Plumb Custom Balance Mix Card
        if (features.balanceMix && data.mix503020.hasIncome) {
            item(key = "mix_50_30_20", contentType = "balance_mix") {
                PlumbMixBalanceCard(
                    mix = data.mix503020,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    onCustomize = onOpenCustomMix,
                    modifier = Modifier.plumbStaggeredEnter(1, revealState)
                )
            }
        }

        // 3. Monthly Category Limits List
        item(key = "category_limits_heading", contentType = "section_header") {
            Column(
                modifier = Modifier.plumbStaggeredEnter(2, revealState),
                verticalArrangement = Arrangement.spacedBy(PlumbSpace.Sm)
            ) {
                PlumbSectionHeader(
                    title = "Monthly category limits",
                    trailingContent = {
                        PlumbSecondaryButton(
                            text = "Suggest",
                            onClick = onSuggestLimitsFromHistory,
                            leadingIcon = Icons.Outlined.AutoAwesome,
                            accent = true,
                            compact = true,
                            modifier = Modifier.testTag("budgets_suggest_limits_button")
                        )
                    }
                )

                OutlinedTextField(
                    value = categoryQuery,
                    onValueChange = { categoryQuery = it },
                    placeholder = { Text("Filter categories…", color = c.inkSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = c.inkSecondary,
                            modifier = Modifier.size(PlumbIcon.Md)
                        )
                    },
                    singleLine = true,
                    shape = PlumbRadius.ControlShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.brand,
                        unfocusedBorderColor = c.lineStrong.copy(alpha = 0.65f),
                        focusedContainerColor = if (c.isGlassSurface) c.glassField else c.surface,
                        unfocusedContainerColor = if (c.isGlassSurface) c.glassField else c.surface,
                        focusedTextColor = c.ink,
                        unfocusedTextColor = c.ink
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budgets_category_search")
                )
            }
        }

        if (filteredBudgetRows.isEmpty() && categoryQuery.isNotBlank()) {
            item(key = "budgets_empty_search", contentType = "empty") {
                PlumbEmptyState(
                    icon = Icons.Outlined.Search,
                    title = "No matching categories",
                    message = "No category matches \"${categoryQuery.trim()}\". Clear the filter to see all limits.",
                    actionLabel = "Clear search",
                    onAction = { categoryQuery = "" },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                        .testTag("budgets_empty_search")
                )
            }
        } else {
            itemsIndexed(
                items = filteredBudgetRows,
                key = { _, row -> "bud_${row.category}" },
                contentType = { _, _ -> "budget_row" }
            ) { index, row ->
                PlumbCategoryBudgetRow(
                    row = row,
                    currency = currency,
                    privacyBlur = privacyBlur,
                    showDivider = index < filteredBudgetRows.lastIndex,
                    onEditLimit = { onEditCategoryLimit(row) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = PlumbMotion.listFadeInSpec,
                        placementSpec = PlumbMotion.listPlacementSpec,
                        fadeOutSpec = PlumbMotion.listFadeOutSpec
                    )
                )
            }
        }

        item(key = "add_custom_category_row", contentType = "add_category") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    placeholder = { Text("Add custom category (e.g. Pets, Fitness)", color = c.inkSecondary) },
                    singleLine = true,
                    shape = PlumbRadius.ControlShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.brand,
                        unfocusedBorderColor = c.lineStrong.copy(alpha = 0.65f),
                        focusedContainerColor = if (c.isGlassSurface) c.glassField else c.surface,
                        unfocusedContainerColor = if (c.isGlassSurface) c.glassField else c.surface,
                        focusedTextColor = c.ink,
                        unfocusedTextColor = c.ink
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("budgets_custom_cat_input")
                )
                PlumbPrimaryButton(
                    text = "Add",
                    onClick = {
                        val trimmed = newCategoryName.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCustomCategory(trimmed)
                            newCategoryName = ""
                        }
                    },
                    enabled = newCategoryName.isNotBlank(),
                    leadingIcon = Icons.Outlined.Add,
                    modifier = Modifier.testTag("budgets_custom_cat_add")
                )
            }
        }

        // 4. Savings Goals Section
        if (features.merchantsAndGoals) {
            item(key = "savings_goals_header", contentType = "section_header") {
                PlumbSectionHeader(
                    title = "Savings goals",
                    subtitle = "Track savings targets alongside monthly budgets.",
                    trailingContent = {
                        PlumbSecondaryButton(
                            text = "New goal",
                            onClick = onAddGoal,
                            leadingIcon = Icons.Outlined.Add,
                            compact = true,
                            modifier = Modifier.testTag("add_goal_button")
                        )
                    }
                )
            }

            if (data.savingsGoals.isEmpty()) {
                item(key = "empty_goals", contentType = "empty") {
                    PlumbEmptyState(
                        icon = Icons.Outlined.Savings,
                        title = "No savings goals yet",
                        message = "Set a target for an emergency fund, upcoming trip, or planned purchase.",
                        actionLabel = "Create goal",
                        onAction = onAddGoal,
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = PlumbMotion.listFadeInSpec,
                                placementSpec = PlumbMotion.listPlacementSpec,
                                fadeOutSpec = PlumbMotion.listFadeOutSpec
                            )
                            .testTag("budgets_empty_goals")
                    )
                }
            } else {
                itemsIndexed(
                    items = data.savingsGoals,
                    key = { _, goal -> "goal_${goal.id}" },
                    contentType = { _, _ -> "savings_goal" }
                ) { _, goal ->
                    PlumbSavingsGoalCard(
                        goal = goal,
                        currency = currency,
                        privacyBlur = privacyBlur,
                        canTransfer = data.savingsGoals.size >= 2 && goal.savedAmount > 0.0,
                        onDeposit = { onFundGoal(goal, true) },
                        onWithdraw = { onFundGoal(goal, false) },
                        onTransfer = { onTransferGoal(goal) },
                        onEdit = { onEditGoal(goal) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = PlumbMotion.listFadeInSpec,
                            placementSpec = PlumbMotion.listPlacementSpec,
                            fadeOutSpec = PlumbMotion.listFadeOutSpec
                        )
                    )
                }
            }
        }

        // 5. Subscription Radar & Recurring Bills Section
        if (features.subscriptionRadar) {
            item(key = "subscription_radar_banner", contentType = "sub_radar") {
                PlumbCard(
                    onClick = onOpenSubscriptionRadar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budgets_sub_radar_card")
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
                                imageVector = Icons.Outlined.Subscriptions,
                                contentDescription = null,
                                tint = c.brand,
                                modifier = Modifier.size(PlumbIcon.Md)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Subscription Radar",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.ink
                                )
                                Text(
                                    text = if (data.subscriptionRadar.isEmpty()) {
                                        "Scan recurring charges & annual burn"
                                    } else {
                                        "${data.subscriptionRadar.size} recurring patterns detected · tap to inspect"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.brand
                        )
                    }
                }
            }

            if (data.recurringTransactions.isNotEmpty()) {
                item(key = "recurring_header", contentType = "section_header") {
                    PlumbSectionHeader(
                        title = "Recurring bills",
                        actionLabel = "Radar (${data.subscriptionRadar.size})",
                        onActionClick = onOpenSubscriptionRadar
                    )
                }

                itemsIndexed(
                    items = data.recurringTransactions,
                    key = { _, bill -> "rec_${bill.id}" },
                    contentType = { _, _ -> "recurring_bill" }
                ) { _, bill ->
                    PlumbCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = PlumbMotion.listFadeInSpec,
                                placementSpec = PlumbMotion.listPlacementSpec,
                                fadeOutSpec = PlumbMotion.listFadeOutSpec
                            )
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
                                CategoryDot(category = bill.category, size = 10.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = bill.merchant,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bill.category} · ${formatMoneyDisplay(bill.amount, currency, privacyBlur)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(PlumbSpace.Xs))
                            PlumbSecondaryButton(
                                text = "Log now",
                                onClick = { onLogRecurringAgain(bill) },
                                leadingIcon = Icons.Outlined.Autorenew,
                                accent = true,
                                compact = true
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlumbBudgetPaceCard(
    pace: PaceSummary,
    currency: String,
    privacyBlur: Boolean,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val revealProgress by rememberOnceChartProgress("budgets_pace_reveal")
    val targetFraction = pace.budgetFraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction * revealProgress,
        animationSpec = PlumbMotion.standardSpec(),
        label = "budgets_pace_fraction"
    )
    val accentColor = when (pace.status) {
        PaceStatus.ON_TRACK -> c.good
        PaceStatus.AHEAD -> c.warn
        PaceStatus.OVER -> c.bad
    }
    val fillColor = when (pace.status) {
        PaceStatus.ON_TRACK -> c.brand
        PaceStatus.AHEAD -> c.warnFill
        PaceStatus.OVER -> c.bad
    }

    PlumbCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("budgets_pace_card")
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
                    verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)
                ) {
                    Text(
                        text = if (pace.leftToSpend >= 0.0) {
                            if (pace.isPastMonth) "Left unspent" else "Budget left to spend"
                        } else {
                            "Over monthly budget"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = c.inkSecondary
                    )
                    PrivacyAmountText(
                        amount = abs(pace.leftToSpend),
                        currencySymbol = currency,
                        privacyBlur = privacyBlur,
                        signedPrefix = if (pace.leftToSpend < 0.0) "−" else "",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (pace.leftToSpend < 0.0) c.bad else c.ink,
                        modifier = Modifier.testTag("budgets_left_to_spend_amount")
                    )
                    Text(
                        text = "${formatMoneyDisplay(pace.plannedBudget, currency, privacyBlur)} planned · ${pace.monthLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.width(PlumbSpace.Sm))

                Box(
                    modifier = Modifier.size(64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 6.dp.toPx()
                        val pad = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = c.track,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx)
                        )
                        drawArc(
                            color = fillColor,
                            startAngle = -90f,
                            sweepAngle = animatedFraction * 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = if (privacyBlur) "••%" else "${pace.budgetPercent.coerceAtMost(999)}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.ink
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .clip(PlumbRadius.PillShape)
                    .background(accentColor.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(accentColor))
                Text(
                    text = pace.statusHeadline,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    modifier = Modifier.testTag("budgets_pace_status")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                if (pace.isCurrentMonth) {
                    Text(
                        text = "Even pace today (Day ${pace.elapsedDays} of ${pace.daysInMonth})",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .testTag("budgets_pace_bar")
                ) {
                    val trackH = 10.dp.toPx()
                    val topY = (size.height - trackH) / 2f
                    val corner = CornerRadius(trackH / 2f, trackH / 2f)

                    drawRoundRect(
                        color = c.track,
                        topLeft = Offset(0f, topY),
                        size = Size(size.width, trackH),
                        cornerRadius = corner
                    )
                    val fillW = size.width * animatedFraction
                    if (fillW > 0f) {
                        drawRoundRect(
                            color = fillColor,
                            topLeft = Offset(0f, topY),
                            size = Size(fillW, trackH),
                            cornerRadius = corner
                        )
                    }
                    if (pace.isCurrentMonth) {
                        val markX = size.width * pace.evenPaceFraction.coerceIn(0.02f, 0.98f)
                        drawRoundRect(
                            color = c.ink,
                            topLeft = Offset(markX - 1.5.dp.toPx(), 1.dp.toPx()),
                            size = Size(3.dp.toPx(), size.height - 2.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatMoneyDisplay(0.0, currency, privacyBlur),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                    Text(
                        text = formatMoneyDisplay(pace.plannedBudget, currency, privacyBlur),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkSecondary
                    )
                }
            }

            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)

            Column(verticalArrangement = Arrangement.spacedBy(PlumbSpace.Xxs)) {
                val spentText = formatMoneyDisplay(pace.totalSpent, currency, privacyBlur)
                val budgetText = formatMoneyDisplay(pace.plannedBudget, currency, privacyBlur)
                Text(
                    text = "Spent $spentText of $budgetText.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink
                )

                if (pace.isCurrentMonth) {
                    val diffAbs = formatMoneyDisplay(abs(pace.diffFromEvenPace), currency, privacyBlur)
                    val plannedToday = formatMoneyDisplay(pace.plannedToDate, currency, privacyBlur)
                    val paceSentence = when {
                        pace.diffFromEvenPace > 1.0 -> "That is $diffAbs above an even pace for today ($plannedToday)."
                        pace.diffFromEvenPace < -1.0 -> "That is $diffAbs below an even pace for today ($plannedToday)."
                        else -> "That matches an even pace for today."
                    }
                    Text(
                        text = paceSentence,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkSecondary,
                        modifier = Modifier.testTag("budgets_even_pace_comparison")
                    )
                    if (pace.leftToSpend > 0.0 && pace.daysLeft > 0) {
                        val perDay = formatMoneyDisplay(pace.dailySafeAllowance, currency, privacyBlur)
                        Text(
                            text = "You can spend about $perDay a day for the ${pace.daysLeft} ${if (pace.daysLeft == 1) "day" else "days"} left.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkSecondary,
                            modifier = Modifier.testTag("budgets_daily_allowance")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlumbMixBalanceCard(
    mix: Mix503020Summary,
    currency: String,
    privacyBlur: Boolean,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val mixReveal by rememberOnceChartProgress("budgets_mix_reveal")
    PlumbCard(modifier = modifier.fillMaxWidth()) {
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
                    text = "${mix.targetNeeds} / ${mix.targetWants} / ${mix.targetSaved} balance",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.ink
                )
                TextButton(
                    onClick = onCustomize,
                    contentPadding = PaddingValues(horizontal = PlumbSpace.Xs, vertical = PlumbSpace.Xxs),
                    modifier = Modifier.testTag("budgets_customize_mix_button")
                ) {
                    Text(
                        text = "Customize",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.brand
                    )
                }
            }

            // Stacked horizontal bar (one-time GPU reveal)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(PlumbRadius.PillShape)
                    .background(c.track)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = mixReveal
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                ) {
                    if (mix.needsPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(mix.needsPercent.toFloat())
                                .height(12.dp)
                                .background(c.brand)
                        )
                    }
                    if (mix.wantsPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(mix.wantsPercent.toFloat())
                                .height(12.dp)
                                .background(c.warnFill)
                        )
                    }
                    if (mix.savedPercent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(mix.savedPercent.toFloat())
                                .height(12.dp)
                                .background(c.good)
                        )
                    }
                }
            }

            MixTargetRow("Needs", mix.needsPercent, mix.targetNeeds, mix.needsAmount, c.brand, currency, privacyBlur)
            MixTargetRow("Wants", mix.wantsPercent, mix.targetWants, mix.wantsAmount, c.warnFill, currency, privacyBlur)
            MixTargetRow("Saved", mix.savedPercent, mix.targetSaved, mix.savedAmount, c.good, currency, privacyBlur)

            Text(
                text = "Based on income this month. Needs = Housing, Groceries, Bills, Health, Transport, Education.",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkSecondary
            )
        }
    }
}

@Composable
private fun MixTargetRow(
    label: String,
    actualPct: Int,
    targetPct: Int,
    amount: Double,
    dotColor: Color,
    currency: String,
    privacyBlur: Boolean
) {
    val c = PlumbTheme.colors
    val delta = actualPct - targetPct
    val deltaText = when {
        delta == 0 -> "on target"
        delta > 0 -> "+$delta% vs $targetPct%"
        else -> "−${-delta}% vs $targetPct%"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(PlumbRadius.PillShape)
                    .background(dotColor)
            )
            Text(
                text = "$label: $actualPct% (${formatMoneyDisplay(amount, currency, privacyBlur)})",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = c.ink
            )
        }
        Text(
            text = deltaText,
            style = MaterialTheme.typography.labelSmall,
            color = c.inkSecondary
        )
    }
}

@Composable
private fun PlumbCategoryBudgetRow(
    row: CategoryBudgetRow,
    currency: String,
    privacyBlur: Boolean,
    showDivider: Boolean,
    onEditLimit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val interactionSource = rememberPressInteractionSource()
    val revealProgress by rememberOnceChartProgress("budgets_cat_bar_${row.category}")
    val limit = row.limitAmount ?: 0.0
    val hasLimit = limit > 0.0
    val pct = if (hasLimit) (row.spent / limit).toFloat().coerceIn(0f, 1f) else 0f
    val animatedPct by animateFloatAsState(
        targetValue = pct * revealProgress,
        animationSpec = PlumbMotion.standardSpec(),
        label = "budget_row_pct_${row.category}"
    )
    val statusColor = when {
        !hasLimit -> c.inkSecondary
        row.spent > limit -> c.bad
        row.spent >= limit * 0.85 -> c.warn
        else -> c.good
    }
    val barColor = when {
        row.spent > limit -> c.bad
        row.spent >= limit * 0.85 -> c.warnFill
        else -> c.brand
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .plumbPressScale(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onEditLimit
            )
            .padding(vertical = PlumbSpace.Xs)
            .testTag("budget_row_${row.category}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                modifier = Modifier.weight(1f)
            ) {
                CategoryDot(category = row.category, size = 10.dp)
                Text(
                    text = row.category,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(PlumbRadius.SmallShape)
                    .background(if (c.isGlassSurface) c.glassSurface else c.surface)
                    .border(
                        BorderStroke(
                            PlumbDimens.Border,
                            if (c.isGlassSurface) c.glassBorder else c.lineStrong.copy(alpha = 0.65f)
                        ),
                        PlumbRadius.SmallShape
                    )
                    .padding(horizontal = PlumbSpace.Sm, vertical = PlumbSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs)
            ) {
                Text(
                    text = if (hasLimit) formatMoneyDisplay(limit, currency, privacyBlur) else "Set limit",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (hasLimit) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (hasLimit) c.ink else c.inkSecondary
                )
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit ${row.category} limit",
                    tint = c.inkSecondary,
                    modifier = Modifier.size(PlumbIcon.Sm)
                )
            }
        }

        if (hasLimit) {
            Spacer(modifier = Modifier.height(PlumbSpace.Xs))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(PlumbRadius.PillShape)
                    .background(c.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedPct
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(PlumbRadius.PillShape)
                        .background(barColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(PlumbSpace.Xs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Spent ${formatMoneyDisplay(row.spent, currency, privacyBlur)}",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
            )
            val statusText = when {
                !hasLimit -> "No limit set"
                row.spent > limit -> "Over limit by ${formatMoneyDisplay(row.spent - limit, currency, privacyBlur)}"
                row.spent >= limit * 0.85 -> "Near limit · ${formatMoneyDisplay((limit - row.spent).coerceAtLeast(0.0), currency, privacyBlur)} left"
                else -> "On track · ${formatMoneyDisplay(limit - row.spent, currency, privacyBlur)} left"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = statusColor
            )
        }

        if (showDivider) {
            Spacer(modifier = Modifier.height(PlumbSpace.Sm))
            HorizontalDivider(thickness = PlumbDimens.Border, color = c.line)
        }
    }
}

@Composable
private fun PlumbSavingsGoalCard(
    goal: SavingsGoal,
    currency: String,
    privacyBlur: Boolean,
    canTransfer: Boolean,
    onDeposit: () -> Unit,
    onWithdraw: () -> Unit,
    onTransfer: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = PlumbTheme.colors
    val revealProgress by rememberOnceChartProgress("budgets_goal_bar_${goal.id}")
    val pct = if (goal.targetAmount > 0.0) {
        ((goal.savedAmount / goal.targetAmount) * 100.0).roundToInt().coerceIn(0, 100)
    } else 0
    val animatedFill by animateFloatAsState(
        targetValue = (pct / 100f).coerceIn(0f, 1f) * revealProgress,
        animationSpec = PlumbMotion.standardSpec(),
        label = "goal_bar_${goal.id}"
    )
    val reached = goal.savedAmount >= goal.targetAmount

    PlumbCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("goal_card_${goal.id}")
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
                    text = goal.name,
                    style = MaterialTheme.typography.titleMedium,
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
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedFill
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
                val rightText = when {
                    reached -> "Goal reached!"
                    !goal.deadline.isNullOrBlank() -> "By ${goal.deadline}"
                    else -> "${formatMoneyDisplay(goal.targetAmount - goal.savedAmount, currency, privacyBlur)} left"
                }
                Text(
                    text = rightText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (reached) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (reached) c.good else c.inkSecondary
                )
            }

            val monthly = goal.monthlyTarget
            if (monthly != null && monthly > 0.0 && !reached) {
                Text(
                    text = "Planned monthly contribution: ${formatMoneyDisplay(monthly, currency, privacyBlur)}/mo",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.brand
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PlumbSpace.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlumbPrimaryButton(
                    text = "+ Add",
                    onClick = onDeposit,
                    compact = true,
                    modifier = Modifier.testTag("goal_add_money_${goal.id}")
                )

                if (goal.savedAmount > 0.0) {
                    PlumbSecondaryButton(
                        text = "Withdraw",
                        onClick = onWithdraw,
                        compact = true
                    )
                }

                if (canTransfer) {
                    PlumbSecondaryButton(
                        text = "Move",
                        onClick = onTransfer,
                        leadingIcon = Icons.Outlined.SwapHoriz,
                        compact = true,
                        modifier = Modifier.testTag("goal_transfer_${goal.id}")
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(onClick = onEdit) {
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.brand
                    )
                }
            }
        }
    }
}
