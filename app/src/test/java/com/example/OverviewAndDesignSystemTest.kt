package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.unit.dp
import com.example.data.FeatureToggles
import com.example.data.UserProfile
import com.example.domain.InvestmentSummary
import com.example.ui.components.formatMoneyDisplay
import com.example.ui.components.PlumbBottomDock
import com.example.ui.components.PlumbTab
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SmsInboxScreen
import com.example.ui.theme.PlumbAppTheme
import com.example.viewmodel.ActivityScope
import com.example.viewmodel.ActivityTypeFilter
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.FyTaxSummary
import com.example.viewmodel.HealthScoreSummary
import com.example.viewmodel.Mix503020Summary
import com.example.viewmodel.NetWorthSummary
import com.example.viewmodel.PaceStatus
import com.example.viewmodel.PaceSummary
import com.example.viewmodel.PulseInsights
import com.example.viewmodel.SortOption
import com.example.viewmodel.SplitsSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OverviewAndDesignSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `Dock selection changes and exposes the selected tab to accessibility`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                var selected by remember { mutableStateOf(PlumbTab.OVERVIEW) }
                PlumbBottomDock(
                    selectedTab = selected,
                    onSelectTab = { selected = it },
                    onAddClick = {}
                )
            }
        }
        composeRule.onNodeWithTag("dock_tab_overview").assertIsSelected()
        composeRule.onNodeWithTag("dock_tab_activity").assertIsNotSelected().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_tab_activity").assertIsSelected()
        composeRule.onNodeWithTag("dock_tab_overview").assertIsNotSelected()
        composeRule.onNodeWithTag("dock_add_button").assertIsDisplayed()
    }

    private fun sampleDashboardData(
        income: Double = 100_000.0,
        spent: Double = 42_000.0,
        plannedBudget: Double = 60_000.0,
        searchQuery: String = ""
    ): FinTrackDashboardData {
        val net = income - spent
        val leftToSpend = plannedBudget - spent
        val budgetFraction = if (plannedBudget > 0) (spent / plannedBudget).toFloat() else 0f
        val pace = PaceSummary(
            selectedMonthKey = "2026-12",
            monthLabel = "December 2026",
            plannedBudget = plannedBudget,
            totalSpent = spent,
            totalIncome = income,
            totalTransfers = 0.0,
            netAmount = net,
            leftToSpend = leftToSpend,
            budgetFraction = budgetFraction,
            budgetPercent = (budgetFraction * 100).toInt(),
            status = PaceStatus.AHEAD,
            statusHeadline = "Spending faster than an even pace",
            evenPaceFraction = 0.5f,
            plannedToDate = plannedBudget * 0.5,
            diffFromEvenPace = spent - (plannedBudget * 0.5),
            daysInMonth = 31,
            elapsedDays = 15,
            daysLeft = 16,
            dailySafeAllowance = if (leftToSpend > 0) leftToSpend / 16.0 else 0.0,
            isCurrentMonth = true,
            isPastMonth = false,
            isFutureMonth = false
        )
        return FinTrackDashboardData(
            profile = UserProfile(
                displayName = "Ananya",
                monthlyBudgetLimit = plannedBudget,
                currencyCode = "INR",
                currencySymbol = "₹"
            ),
            allTransactions = emptyList(),
            monthTransactions = emptyList(),
            filteredTransactions = emptyList(),
            groupedFeed = emptyList(),
            pace = pace,
            pulse = PulseInsights(
                vsPrevMonthPct = -8,
                prevMonthSpent = 45_600.0,
                savingsRatePct = 58,
                dailyAvgSpend = 2_800.0
            ),
            sixMonthBars = emptyList(),
            healthScore = HealthScoreSummary(
                totalScore = 78,
                label = "Strong",
                savingsPoints = 22,
                budgetPoints = 18,
                goalPoints = 18,
                runwayPoints = 20,
                savingsRatePercent = 58,
                budgetDisciplinePercent = 70,
                goalProgressPercent = 65,
                runwayMonths = 4.2,
                dailySafeToSpend = 1_125.0
            ),
            mix503020 = Mix503020Summary(
                needsAmount = 25_000.0,
                wantsAmount = 17_000.0,
                savedAmount = 58_000.0,
                needsPercent = 25,
                wantsPercent = 17,
                savedPercent = 58,
                targetNeeds = 50,
                targetWants = 30,
                targetSaved = 20,
                hasIncome = income > 0.0
            ),
            categoryBreakdowns = emptyList(),
            cumulativeCurve = emptyList(),
            heatmapDays = emptyList(),
            heatmapFirstDayOffset = 0,
            noSpendDaysCount = 4,
            topMerchants = emptyList(),
            categoryBudgetRows = emptyList(),
            savingsGoals = emptyList(),
            recurringTransactions = emptyList(),
            subscriptionRadar = emptyList(),
            accounts = emptyList(),
            netWorth = NetWorthSummary(
                totalAssets = 0.0,
                totalLiabilities = 0.0,
                netWorth = 0.0,
                liquidCash = 0.0,
                avgMonthlyBurn = 42_000.0,
                investmentSummary = InvestmentSummary(alerts = emptyList(), goldTotal = 0.0)
            ),
            splits = emptyList(),
            splitsSummary = SplitsSummary(0.0, 0.0, 0.0),
            autoRules = emptyList(),
            pendingClaims = emptyList(),
            pendingClaimsTotal = 0.0,
            fyTaxSummary = FyTaxSummary("FY 2026-27", 0.0, 0.0, 0.0, 0.0, 0.0, 1_200_000.0),
            allExpenseCategories = listOf("Food & Dining", "Groceries", "Transport"),
            searchQuery = searchQuery,
            activityScope = ActivityScope.THIS_MONTH,
            activityTypeFilter = ActivityTypeFilter.ALL,
            selectedCategoryFilter = null,
            sortOption = SortOption.NEWEST_FIRST,
            sampleTransactionCount = 0,
            sampleBudgetCount = 0,
            sampleGoalCount = 0,
            sampleAccountCount = 0,
            sampleSplitCount = 0,
            availableMonthOptions = listOf("2026-12" to "December 2026")
        )
    }

    @Test
    fun `Overview headline shows Net balance, share of income spent ring, and two-cell Income and Spend row`() {
        val data = sampleDashboardData(income = 100_000.0, spent = 42_000.0, plannedBudget = 60_000.0)

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                OverviewScreen(
                    data = data,
                    privacyBlur = false,
                    features = FeatureToggles.Minimal,
                    onRequestClearSampleData = {},
                    onCategoryClick = {},
                    onOpenBudgets = {},
                    onOpenActivity = {},
                    onJumpTool = {},
                    onOpenHealthDetail = {},
                    onSelectMonth = {},
                    onTransactionClick = {},
                    onToggleTaxDeductible = {},
                    onMarkClaimed = {},
                    onRequestDeleteTransaction = {},
                    onAddEntry = {},
                    bottomPadding = PaddingValues(0.dp)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hero_net_balance_card").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_net_balance_label")
            .assertIsDisplayed()
            .assertTextContains("Net balance")
        composeRule.onNodeWithTag("overview_net_balance_amount")
            .assertIsDisplayed()
            .assertTextContains("₹58,000")
        composeRule.onNodeWithTag("overview_net_balance_month")
            .assertIsDisplayed()
            .assertTextContains("December 2026")
        composeRule.onNodeWithTag("overview_income_spent_ring").assertIsDisplayed()
        composeRule.onNodeWithText("42%").assertIsDisplayed()
        composeRule.onNodeWithText("of income spent").assertIsDisplayed()

        // Two-cell Income / Spend row (Net cell dropped)
        composeRule.onNodeWithTag("overview_income_spend_row").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_income_cell").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_spend_cell").assertIsDisplayed()
        composeRule.onNodeWithText("₹1,00,000").assertIsDisplayed()
        composeRule.onNodeWithText("₹42,000").assertIsDisplayed()

        // Left-to-spend and pace copy removed from Overview
        assertEquals(0, composeRule.onAllNodesWithText("left to spend", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Even pace today", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `Overview negative net balance formats cleanly with minus sign`() {
        val data = sampleDashboardData(income = 30_000.0, spent = 42_000.0)

        composeRule.setContent {
            PlumbAppTheme(darkTheme = true) {
                OverviewScreen(
                    data = data,
                    privacyBlur = false,
                    features = FeatureToggles.Minimal,
                    onRequestClearSampleData = {},
                    onCategoryClick = {},
                    onOpenBudgets = {},
                    onOpenActivity = {},
                    onJumpTool = {},
                    onOpenHealthDetail = {},
                    onSelectMonth = {},
                    onTransactionClick = {},
                    onToggleTaxDeductible = {},
                    onMarkClaimed = {},
                    onRequestDeleteTransaction = {},
                    onAddEntry = {},
                    bottomPadding = PaddingValues(0.dp)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overview_net_balance_amount")
            .assertIsDisplayed()
            .assertTextContains("−₹12,000")
    }

    @Test
    fun `Budgets screen displays moved pace bar, even-pace comparison, and daily allowance`() {
        val data = sampleDashboardData(income = 100_000.0, spent = 42_000.0, plannedBudget = 60_000.0)

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                AnalyticsScreen(
                    data = data,
                    privacyBlur = false,
                    features = FeatureToggles.AllEnabled,
                    onEditCategoryLimit = {},
                    onOpenCustomMix = {},
                    onSuggestLimitsFromHistory = {},
                    onAddCustomCategory = {},
                    onAddGoal = {},
                    onEditGoal = {},
                    onFundGoal = { _, _ -> },
                    onTransferGoal = {},
                    onLogRecurringAgain = {},
                    onOpenSubscriptionRadar = {},
                    bottomPadding = PaddingValues(0.dp)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("budgets_pace_card").assertIsDisplayed()
        composeRule.onNodeWithTag("budgets_left_to_spend_amount")
            .assertIsDisplayed()
            .assertTextContains("₹18,000")
        composeRule.onNodeWithTag("budgets_pace_status")
            .assertIsDisplayed()
            .assertTextContains("Spending faster than an even pace")
        composeRule.onNodeWithTag("budgets_pace_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("budgets_even_pace_comparison").assertIsDisplayed()
        composeRule.onNodeWithTag("budgets_daily_allowance")
            .assertIsDisplayed()
            .assertTextContains("16 days left", substring = true)
    }

    @Test
    fun `Unified money formatting uses consistent Indian grouping with no mixed decimals`() {
        assertEquals("₹50", formatMoneyDisplay(50.0, "₹"))
        assertEquals("₹1,450", formatMoneyDisplay(1_450.0, "₹"))
        assertEquals("₹1,25,000", formatMoneyDisplay(125_000.0, "₹"))
        assertEquals("₹12,34,567", formatMoneyDisplay(1_234_567.4, "₹"))
        assertEquals("−₹4,500", formatMoneyDisplay(-4_500.0, "₹"))
        assertEquals("₹••••", formatMoneyDisplay(125_000.0, "₹", privacyBlur = true))
        assertEquals("$125,000", formatMoneyDisplay(125_000.0, "$"))
    }

    @Test
    fun `Shared empty states render clearly on Activity search and SMS inbox`() {
        val searchData = sampleDashboardData(searchQuery = "nonexistent_merchant_xyz")

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                HistoryScreen(
                    data = searchData,
                    privacyBlur = false,
                    features = FeatureToggles.AllEnabled,
                    smsPendingCount = 0,
                    onOpenSmsInbox = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onSelectScope = {},
                    onSelectTypeFilter = {},
                    onSelectCategoryFilter = {},
                    onSelectSort = {},
                    onExportClick = {},
                    onOpenPdfReport = {},
                    onOpenBulkImport = {},
                    onBatchMoveCategory = { _, _, _ -> },
                    onBatchDelete = { _, _ -> },
                    onResetFilters = {},
                    onTransactionClick = {},
                    onToggleTaxDeductible = {},
                    onMarkClaimed = {},
                    onMarkAllClaimsClaimed = {},
                    onExportClaimsCsv = {},
                    onRequestDeleteTransaction = {},
                    onRequestClearSampleData = {},
                    onAddEntry = {},
                    bottomPadding = PaddingValues(0.dp)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_screen_list")
            .performScrollToNode(hasTestTag("activity_empty_search"))
        composeRule.onNodeWithTag("activity_empty_search").assertIsDisplayed()
        composeRule.onNodeWithText("Clear search").assertIsDisplayed()
    }

    @Test
    fun `SMS inbox empty queue renders shared empty state with scan action`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                SmsInboxScreen(
                    pendingDrafts = emptyList(),
                    existingTransactions = emptyList(),
                    autoRules = emptyList(),
                    currencySymbol = "₹",
                    privacyBlur = false,
                    isScanningMessages = false,
                    scanStatusMessage = null,
                    isSaving = false,
                    isKnownFingerprint = { false },
                    onAcceptDraft = {},
                    onEditDraft = {},
                    onDiscardDraft = {},
                    onAcceptAllDrafts = {},
                    onEnqueueBatchDrafts = {},
                    onAcceptLiveDraft = {},
                    onEditLiveDraft = {},
                    onDiscardLiveDraft = {},
                    onScanDeviceMessages = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sms_inbox_list")
            .performScrollToNode(hasTestTag("sms_queue_empty_card"))
        composeRule.onNodeWithTag("sms_queue_empty_card").assertIsDisplayed()
        composeRule.onNodeWithText("No SMS drafts waiting").assertIsDisplayed()
    }
}
