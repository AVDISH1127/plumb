package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.FeatureToggles
import com.example.data.FinTrackConstants
import com.example.data.PlumbCurrency
import com.example.data.PlumbLanguage
import com.example.data.PlumbLocalProfile
import com.example.data.Transaction
import com.example.data.UserPersona
import com.example.data.UserProfile
import com.example.domain.InvestmentSummary
import com.example.notifications.NotificationSettings
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SettingsScreen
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
import com.example.viewmodel.ThemePreference
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h1200dp-xhdpi")
class ChipRowLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testDashboardData(
        categories: List<String> = FinTrackConstants.EXPENSE_CATEGORIES
    ): FinTrackDashboardData {
        val pace = PaceSummary(
            selectedMonthKey = "2026-12",
            monthLabel = "December 2026",
            plannedBudget = 60_000.0,
            totalSpent = 42_000.0,
            totalIncome = 100_000.0,
            totalTransfers = 0.0,
            netAmount = 58_000.0,
            leftToSpend = 18_000.0,
            budgetFraction = 0.7f,
            budgetPercent = 70,
            status = PaceStatus.AHEAD,
            statusHeadline = "Spending faster than an even pace",
            evenPaceFraction = 0.5f,
            plannedToDate = 30_000.0,
            diffFromEvenPace = 12_000.0,
            daysInMonth = 31,
            elapsedDays = 15,
            daysLeft = 16,
            dailySafeAllowance = 1_125.0,
            isCurrentMonth = true,
            isPastMonth = false,
            isFutureMonth = false
        )
        val sampleTxns = categories.mapIndexed { idx, cat ->
            Transaction(
                id = "txn_cat_$idx",
                userId = "test_user",
                merchant = "Merchant $idx",
                category = cat,
                amount = 1_250.0,
                monthKey = "2026-12"
            )
        }
        return FinTrackDashboardData(
            profile = UserProfile(
                displayName = "Ananya",
                monthlyBudgetLimit = 60_000.0,
                currencyCode = "INR",
                currencySymbol = "₹"
            ),
            allTransactions = sampleTxns,
            monthTransactions = sampleTxns,
            filteredTransactions = sampleTxns,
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
                hasIncome = true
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
            allExpenseCategories = categories,
            searchQuery = "",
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
    fun `Overview shortcut chips wrap inside phone width with no right-edge clipping`() {
        val data = testDashboardData()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                    OverviewScreen(
                        data = data,
                        privacyBlur = false,
                        features = FeatureToggles.AllEnabled,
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
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overview_screen_list")
            .performScrollToNode(hasTestTag("overview_quick_tools"))
        composeRule.waitForIdle()

        val rowBounds = composeRule.onNodeWithTag("overview_quick_tools").getUnclippedBoundsInRoot()
        val expectedTags = listOf(
            "quick_tool_accounts",
            "quick_tool_splits",
            "quick_tool_tax",
            "quick_tool_calculators",
            "quick_tool_import",
            "quick_tool_radar",
            "quick_tool_rules",
            "quick_tool_theme"
        )
        val tops = mutableSetOf<Float>()
        expectedTags.forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("Chip $tag left clipped (${bounds.left} < ${rowBounds.left})", bounds.left >= rowBounds.left - 1.dp)
            assertTrue("Chip $tag right clipped (${bounds.right} > ${rowBounds.right})", bounds.right <= rowBounds.right + 1.dp)
            tops.add(bounds.top.value)
        }
        assertTrue("Expected Overview shortcut chips to wrap onto multiple lines at 360dp", tops.size >= 2)
    }

    @Test
    fun `Activity filter and sort chips split into Period, Type, Category, Sort groups and never clip`() {
        val data = testDashboardData()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                Box(modifier = Modifier.width(360.dp).height(1200.dp)) {
                    HistoryScreen(
                        data = data,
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
                        onResetFilters = {},
                        onTransactionClick = {},
                        onToggleTaxDeductible = {},
                        onMarkClaimed = {},
                        onRequestDeleteTransaction = {},
                        onBatchMoveCategory = { _, _, done -> done() },
                        onBatchDelete = { _, done -> done() },
                        onMarkAllClaimsClaimed = {},
                        onExportClaimsCsv = {},
                        onExportClick = {},
                        onOpenPdfReport = {},
                        onOpenBulkImport = {},
                        onRequestClearSampleData = {},
                        onAddEntry = {},
                        bottomPadding = PaddingValues(0.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_group_period_label").assertIsDisplayed()
        composeRule.onNodeWithTag("activity_group_type_label").assertIsDisplayed()
        composeRule.onNodeWithTag("activity_group_category_label").assertIsDisplayed()
        composeRule.onNodeWithTag("activity_group_sort_label").assertIsDisplayed()

        // Verify every chip in every group fits inside its FlowRow container without right-edge clipping
        val groupChecks = listOf(
            "activity_period_chips" to listOf("scope_pill_this_month", "scope_pill_all_months"),
            "activity_type_chips" to listOf(
                "type_pill_all",
                "type_pill_expense",
                "type_pill_income",
                "type_pill_transfer",
                "type_pill_tax_tagged",
                "type_pill_reimbursable"
            ),
            "activity_category_chips" to (listOf("category_pill_all") + FinTrackConstants.EXPENSE_CATEGORIES.map {
                "category_pill_${it.lowercase().replace(" ", "_")}"
            }),
            "activity_sort_chips" to listOf(
                "sort_pill_newest_first",
                "sort_pill_largest_first",
                "sort_pill_oldest_first"
            ),
            "activity_actions_row" to listOf(
                "activity_batch_select_button",
                "activity_pdf_button",
                "activity_import_button",
                "activity_export_csv_button"
            )
        )

        groupChecks.forEach { (containerTag, childTags) ->
            val containerBounds = composeRule.onNodeWithTag(containerTag).getUnclippedBoundsInRoot()
            childTags.forEach { tag ->
                val bounds = composeRule.onNodeWithTag(tag).assertIsDisplayed().getUnclippedBoundsInRoot()
                assertTrue("$tag left clipped in $containerTag", bounds.left >= containerBounds.left - 1.dp)
                assertTrue("$tag right clipped in $containerTag (${bounds.right} > ${containerBounds.right})", bounds.right <= containerBounds.right + 1.dp)
            }
        }
    }

    @Test
    fun `Settings currency and language chip groups wrap cleanly without clipping`() {
        val data = testDashboardData()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                Box(modifier = Modifier.width(360.dp).height(900.dp)) {
                    SettingsScreen(
                        data = data,
                        photoUrl = null,
                        isGuestMode = false,
                        themePreference = ThemePreference.SYSTEM,
                        privacyBlurEnabled = false,
                        currentPersona = UserPersona.EVERYTHING,
                        features = FeatureToggles.AllEnabled,
                        activeProfile = PlumbLocalProfile(id = "main", name = "Personal"),
                        profileCount = 1,
                        supabaseSession = null,
                        isSupabaseConfigured = false,
                        latestSyncEvent = null,
                        syncHistoryCount = 0,
                        notificationSettings = NotificationSettings(),
                        notificationsPermissionGranted = true,
                        notificationPermissionDeniedOnce = false,
                        smsPendingCount = 0,
                        isSaving = false,
                        onSignInWithGoogleFromGuest = {},
                        onOpenSmsInbox = {},
                        onRequestNotificationPermission = {},
                        onOpenSystemNotificationSettings = {},
                        onUpdateNotificationSettings = {},
                        onSendTestNotification = {},
                        onSelectTheme = {},
                        onOpenThemeStudio = {},
                        onSelectCurrency = {},
                        onSelectLanguage = {},
                        onSaveUpiId = {},
                        onTogglePrivacyBlur = {},
                        onOpenPersonaPicker = {},
                        onOpenProfileSwitcher = {},
                        onLockProfileNow = null,
                        onOpenSupabaseSheet = {},
                        onOpenPcWebDirect = {},
                        onToggleFeature = { _, _ -> },
                        onSetAllFeatures = {},
                        onUpdateFallbackBudget = {},
                        onOpenBulkImport = {},
                        onOpenAutoRules = {},
                        onOpenPdfReport = {},
                        onOpenBackupRestore = {},
                        onRestoreFromJsonDirect = {},
                        onExportCsv = {},
                        onOpenAppInfo = {},
                        onRequestClearSampleData = {},
                        onSignOut = {},
                        bottomPadding = PaddingValues(0.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_screen_list")
            .performScrollToNode(hasTestTag("settings_currency_chips"))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Currency").assertIsDisplayed()
        val currContainer = composeRule.onNodeWithTag("settings_currency_chips").getUnclippedBoundsInRoot()
        PlumbCurrency.entries.forEach { curr ->
            val bounds = composeRule.onNodeWithTag("settings_currency_${curr.code.lowercase()}")
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("Currency ${curr.code} right clipped", bounds.right <= currContainer.right + 1.dp)
        }

        composeRule.onNodeWithTag("settings_screen_list")
            .performScrollToNode(hasTestTag("settings_language_chips"))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Language").assertIsDisplayed()
        val langContainer = composeRule.onNodeWithTag("settings_language_chips").getUnclippedBoundsInRoot()
        PlumbLanguage.entries.forEach { lang ->
            val bounds = composeRule.onNodeWithTag("settings_lang_${lang.code.lowercase()}")
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("Language ${lang.code} right clipped", bounds.right <= langContainer.right + 1.dp)
        }
    }
}
