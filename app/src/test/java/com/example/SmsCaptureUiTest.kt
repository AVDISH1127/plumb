package com.example

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.FeatureKey
import com.example.data.FeatureToggles
import com.example.data.UserProfile
import com.example.data.withToggle
import com.example.domain.InvestmentSummary
import com.example.sms.SmsCaptureParser
import com.example.sms.SmsParsedDraft
import com.example.ui.screens.HistoryScreen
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmsCaptureUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun emptyDashboardData(): FinTrackDashboardData = FinTrackDashboardData(
        profile = UserProfile(displayName = "Test User", currencySymbol = "₹"),
        allTransactions = emptyList(),
        monthTransactions = emptyList(),
        filteredTransactions = emptyList(),
        groupedFeed = emptyList(),
        pace = PaceSummary(
            selectedMonthKey = "2026-12",
            monthLabel = "December 2026",
            plannedBudget = 50000.0,
            totalSpent = 12000.0,
            totalIncome = 80000.0,
            totalTransfers = 0.0,
            netAmount = 68000.0,
            leftToSpend = 38000.0,
            budgetFraction = 0.24f,
            budgetPercent = 24,
            status = PaceStatus.ON_TRACK,
            statusHeadline = "On track",
            evenPaceFraction = 0.5f,
            plannedToDate = 25000.0,
            diffFromEvenPace = -13000.0,
            daysInMonth = 31,
            elapsedDays = 15,
            daysLeft = 16,
            dailySafeAllowance = 2375.0,
            isCurrentMonth = true,
            isPastMonth = false,
            isFutureMonth = false
        ),
        pulse = PulseInsights(
            vsPrevMonthPct = null,
            prevMonthSpent = 0.0,
            savingsRatePct = 85,
            dailyAvgSpend = 800.0
        ),
        sixMonthBars = emptyList(),
        healthScore = HealthScoreSummary(
            totalScore = 82,
            label = "Strong",
            savingsPoints = 22,
            budgetPoints = 20,
            goalPoints = 20,
            runwayPoints = 20,
            savingsRatePercent = 40,
            budgetDisciplinePercent = 90,
            goalProgressPercent = 60,
            runwayMonths = 6.0,
            dailySafeToSpend = 2375.0
        ),
        mix503020 = Mix503020Summary(
            needsAmount = 8000.0,
            wantsAmount = 4000.0,
            savedAmount = 68000.0,
            needsPercent = 10,
            wantsPercent = 5,
            savedPercent = 85,
            targetNeeds = 50,
            targetWants = 30,
            targetSaved = 20,
            hasIncome = true
        ),
        categoryBreakdowns = emptyList(),
        cumulativeCurve = emptyList(),
        heatmapDays = emptyList(),
        heatmapFirstDayOffset = 0,
        noSpendDaysCount = 10,
        topMerchants = emptyList(),
        categoryBudgetRows = emptyList(),
        savingsGoals = emptyList(),
        recurringTransactions = emptyList(),
        subscriptionRadar = emptyList(),
        accounts = emptyList(),
        netWorth = NetWorthSummary(
            totalAssets = 100000.0,
            totalLiabilities = 0.0,
            netWorth = 100000.0,
            liquidCash = 100000.0,
            avgMonthlyBurn = 20000.0,
            investmentSummary = InvestmentSummary(emptyList(), 0.0)
        ),
        splits = emptyList(),
        splitsSummary = SplitsSummary(0.0, 0.0, 0.0),
        autoRules = emptyList(),
        pendingClaims = emptyList(),
        pendingClaimsTotal = 0.0,
        fyTaxSummary = FyTaxSummary("FY 2026–27", 0.0, 0.0, 0.0, 0.0, 0.0, 960000.0),
        allExpenseCategories = emptyList(),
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
        availableMonthOptions = listOf("2026-12" to "Dec 2026")
    )

    @Test
    fun `pasting an SMS produces an instant structured draft and Accept saves it`() {
        var acceptedLiveDraft: SmsParsedDraft? = null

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
                    onAcceptLiveDraft = { acceptedLiveDraft = it },
                    onEditLiveDraft = {},
                    onDiscardLiveDraft = {},
                    onScanDeviceMessages = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Privacy line must always be visible
        composeRule.onNodeWithTag("sms_privacy_notice").assertIsDisplayed()

        // Paste a real HDFC UPI debit alert
        val sampleSms = "Sent Rs.480.00 from HDFC Bank A/c XX4321 to VPA swiggy@okhdfcbank on 15-12-26. UPI Ref 432156789012. Avl Bal Rs.24,520.50"
        composeRule.onNodeWithTag("sms_paste_input").performTextInput(sampleSms)
        composeRule.waitForIdle()

        // Instant parsed draft card should appear with merchant, bank, and Accept/Edit/Discard buttons
        composeRule.onNodeWithTag("sms_live_preview_card").assertIsDisplayed()
        composeRule.onNode(
            hasText("swiggy@okhdfcbank", substring = true) and hasAnyAncestor(hasTestTag("sms_live_preview_card"))
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("sms_inbox_list")
            .performScrollToNode(hasTestTag("sms_scan_card"))
        composeRule.onNodeWithText("Food out", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sms_live_accept").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val saved = acceptedLiveDraft
        assertNotNull("Expected Accept to emit parsed draft", saved)
        assertEquals(480.0, saved!!.amount, 0.001)
        assertEquals("HDFC Bank", saved.bankName)
        assertEquals("432156789012", saved.reference)
    }

    @Test
    fun `batch pasting multiple newline-separated SMS alerts detects multiple drafts and adds to queue`() {
        var enqueuedBatch: List<SmsParsedDraft> = emptyList()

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
                    onEnqueueBatchDrafts = { enqueuedBatch = it },
                    onAcceptLiveDraft = {},
                    onEditLiveDraft = {},
                    onDiscardLiveDraft = {},
                    onScanDeviceMessages = {},
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()

        val batchSms = "Sent Rs.320.00 from HDFC Bank A/c XX4321 to VPA swiggy@okhdfcbank on 15-12-26. UPI Ref 435100001111.\n" +
            "INR 1,599.00 spent on YES BANK Credit Card ending 4455 at BOOKMYSHOW on 15-12-2026."

        composeRule.onNodeWithTag("sms_paste_input").performTextInput(batchSms)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sms_batch_count_label")
            .assertIsDisplayed()
            .assertTextContains("2 transactions detected")
        composeRule.onNodeWithTag("sms_batch_add_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(2, enqueuedBatch.size)
    }

    @Test
    fun `pasting an OTP shows ignored notice and does not create a draft preview`() {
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

        composeRule.onNodeWithTag("sms_paste_input")
            .performTextInput("Your OTP is 491204 for Rs.1,200.00 on HDFC Card XX1234. Do not share with anyone.")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sms_parse_ignored_note").assertIsDisplayed()
        composeRule.onNodeWithTag("sms_live_preview_card").assertDoesNotExist()
    }

    @Test
    fun `review queue renders pending drafts with badge, Accept all, and per-draft Discard`() {
        val draft = SmsCaptureParser.parse(
            "ICICI Bank Acct XX8901 debited for Rs 750.00 on 15-Dec-26; ZOMATO credited. UPI:435199887766."
        )!!
        var acceptedAll = false
        var discardedId: String? = null

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                SmsInboxScreen(
                    pendingDrafts = listOf(draft),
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
                    onDiscardDraft = { discardedId = it.id },
                    onAcceptAllDrafts = { acceptedAll = true },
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

        composeRule.onNodeWithTag("sms_pending_count_badge").assertIsDisplayed().assertTextContains("1")
        composeRule.onNodeWithTag("sms_accept_all_button").assertIsDisplayed().performClick()
        assertTrue(acceptedAll)

        composeRule.onNodeWithTag("sms_inbox_list")
            .performScrollToNode(hasTestTag("sms_draft_card_${draft.id}"))
        composeRule.onNodeWithTag("sms_draft_discard_${draft.id}").performClick()
        assertEquals(draft.id, discardedId)
    }

    @Test
    fun `SMS capture module toggle shows Activity entry point when ON`() {
        val dashboardData = emptyDashboardData()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                HistoryScreen(
                    data = dashboardData,
                    privacyBlur = false,
                    features = FeatureToggles.AllEnabled.withToggle(FeatureKey.SMS_CAPTURE, true),
                    smsPendingCount = 3,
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
                    bottomPadding = PaddingValues(0.dp)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_sms_inbox_entry")
            .assertIsDisplayed()
            .assertTextContains("3 to review", substring = true)
        composeRule.onNodeWithTag("activity_sms_badge", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `disabling SMS capture module hides Activity SMS inbox entry point completely`() {
        val dashboardData = emptyDashboardData()

        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                HistoryScreen(
                    data = dashboardData,
                    privacyBlur = false,
                    features = FeatureToggles.AllEnabled.withToggle(FeatureKey.SMS_CAPTURE, false),
                    smsPendingCount = 3,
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
                    bottomPadding = PaddingValues(0.dp)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("activity_sms_inbox_entry").assertDoesNotExist()
    }
}
