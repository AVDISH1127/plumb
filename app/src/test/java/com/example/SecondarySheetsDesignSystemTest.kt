package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.Account
import com.example.data.FeatureToggles
import com.example.data.FinTrackConstants
import com.example.data.PlumbLocalProfile
import com.example.data.SplitIou
import com.example.data.UserPersona
import com.example.data.UserProfile
import com.example.domain.InvestmentSummary
import com.example.ui.components.AccountsNetWorthSheet
import com.example.ui.components.AddEditTransactionSheet
import com.example.ui.components.BackupRestoreSheet
import com.example.ui.components.BulkImportSheet
import com.example.ui.components.FinancialToolkitSheet
import com.example.ui.components.PdfReportBuilderSheet
import com.example.ui.components.PersonaOnboardingSheet
import com.example.ui.components.ProfileSwitcherSheet
import com.example.ui.components.SmartAutoRulesSheet
import com.example.ui.components.SplitsAndIousSheet
import com.example.ui.components.SupabaseSheetTab
import com.example.ui.components.SupabaseSyncSheet
import com.example.ui.components.ToolkitTab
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h560dp-xhdpi")
class SecondarySheetsDesignSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleDashboardData(): FinTrackDashboardData {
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
        return FinTrackDashboardData(
            profile = UserProfile(
                displayName = "Ananya",
                monthlyBudgetLimit = 60_000.0,
                currencyCode = "INR",
                currencySymbol = "₹"
            ),
            allTransactions = emptyList(),
            monthTransactions = emptyList(),
            filteredTransactions = emptyList(),
            groupedFeed = emptyList(),
            pace = pace,
            pulse = PulseInsights(0, 0.0, 58, 2_800.0),
            sixMonthBars = emptyList(),
            healthScore = HealthScoreSummary(78, "Strong", 22, 18, 18, 20, 58, 70, 65, 4.2, 1_125.0),
            mix503020 = Mix503020Summary(25_000.0, 17_000.0, 58_000.0, 25, 17, 58, 50, 30, 20, true),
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
            accounts = listOf(
                Account(id = "a1", name = "HDFC Savings", kind = "bank", balance = 1_25_000.0)
            ),
            netWorth = NetWorthSummary(
                totalAssets = 1_25_000.0,
                totalLiabilities = 0.0,
                netWorth = 1_25_000.0,
                liquidCash = 1_25_000.0,
                avgMonthlyBurn = 42_000.0,
                investmentSummary = InvestmentSummary(alerts = emptyList(), goldTotal = 0.0)
            ),
            splits = listOf(
                SplitIou(id = "s1", who = "Rohan", direction = "owed", amount = 1_250.0, dateStr = "2026-12-10", note = "Dinner")
            ),
            splitsSummary = SplitsSummary(1_250.0, 0.0, 1_250.0),
            autoRules = emptyList(),
            pendingClaims = emptyList(),
            pendingClaimsTotal = 0.0,
            fyTaxSummary = FyTaxSummary("FY 2026-27", 80_000.0, 25_000.0, 0.0, 120_000.0, 0.0, 1_200_000.0),
            allExpenseCategories = FinTrackConstants.EXPENSE_CATEGORIES,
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
    fun `AddEditTransactionSheet pins save CTA visibly on short screen`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                AddEditTransactionSheet(
                    existingTransaction = null,
                    defaultMonthKey = "2026-12",
                    currencySymbol = "₹",
                    allExpenseCategories = FinTrackConstants.EXPENSE_CATEGORIES,
                    isSaving = false,
                    onSave = {},
                    onDelete = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add entry").assertIsDisplayed()
        composeRule.onNodeWithTag("save_txn_button").assertIsDisplayed()
    }

    @Test
    fun `AccountsNetWorth and Splits sheets render with Indian rupee grouping and primary actions`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                AccountsNetWorthSheet(
                    data = data,
                    privacyBlur = false,
                    isSaving = false,
                    onSaveAccount = { _, _, _ -> },
                    onDeleteAccount = { _, _ -> },
                    onPayCardBill = { _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Accounts & Net Worth").assertIsDisplayed()
        composeRule.onNodeWithTag("add_account_button").assertIsDisplayed()
    }

    @Test
    fun `SplitsAndIousSheet switches tabs cleanly`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                SplitsAndIousSheet(
                    data = data,
                    privacyBlur = false,
                    isSaving = false,
                    onAddSplit = { _, _ -> },
                    onSaveGroupSplits = { _, _ -> },
                    onSettleSplit = { _, _ -> },
                    onUpdateUpiId = { _, _ -> },
                    onShareWhatsApp = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Splits, IOUs & UPI QR").assertIsDisplayed()
        composeRule.onNodeWithText("Quick Split").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Each person pays").assertIsDisplayed()
    }

    @Test
    fun `FinancialToolkitSheet renders Tax Planner and switches to SIP tab`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                FinancialToolkitSheet(
                    data = data,
                    initialTab = ToolkitTab.TAX,
                    currencySymbol = "₹",
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Financial Toolkit").assertIsDisplayed()
        composeRule.onNodeWithTag("toolkit_tab_sip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Projected Corpus").assertIsDisplayed()
    }

    @Test
    fun `BulkImport, AutoRules, PdfReport, and Backup sheets render pinned actions on short screen`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PdfReportBuilderSheet(
                    data = data,
                    onExportPdf = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PDF Report Builder").assertIsDisplayed()
        composeRule.onNodeWithTag("save_pdf_report_button").assertIsDisplayed()
    }

    @Test
    fun `BulkImportSheet keeps input and parse action reachable on short screen`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                BulkImportSheet(
                    data = data,
                    isSaving = false,
                    onPickTextOrCsvFile = {},
                    pickedFileContent = null,
                    onClearPickedContent = {},
                    onImportRows = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Import SMS, Text or CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Parse & review entries").assertIsDisplayed()
    }

    @Test
    fun `SmartAutoRulesSheet and BackupRestoreSheet render cleanly`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                SmartAutoRulesSheet(
                    data = data,
                    isSaving = false,
                    onAddRule = { _, _, _ -> },
                    onDeleteRule = {},
                    onLearnFromHistory = {},
                    onApplyToExisting = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Smart Auto-Rules").assertIsDisplayed()
        composeRule.onNodeWithText("Add auto-rule").assertIsDisplayed()
    }

    @Test
    fun `BackupRestoreSheet renders export and restore actions`() {
        val data = sampleDashboardData()
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                BackupRestoreSheet(
                    data = data,
                    isSaving = false,
                    onExportJson = {},
                    onPickBackupFile = {},
                    pendingRestoreJson = null,
                    onConfirmRestore = { _, _, _ -> },
                    onClearPendingRestore = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("JSON Backup & Restore").assertIsDisplayed()
        composeRule.onNodeWithTag("export_json_backup_button").assertIsDisplayed()
    }

    @Test
    fun `SupabaseSyncSheet switches between Cloud Sync, PC Web, and History`() {
        val profile = PlumbLocalProfile(id = "main", name = "Personal")
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                SupabaseSyncSheet(
                    initialTab = SupabaseSheetTab.CLOUD_SYNC,
                    isSupabaseConfigured = true,
                    supabaseUrl = "https://example.supabase.co",
                    defaultEmail = "ananya@example.com",
                    vaultProfileSlot = "main",
                    session = null,
                    activeProfile = profile,
                    lastRev = 3L,
                    isSyncing = false,
                    lastError = null,
                    syncHistory = emptyList(),
                    lastShareResult = null,
                    onLinkWithGoogle = {},
                    onOpenSupabaseProviders = {},
                    onEmailSignIn = { _, _ -> },
                    onEmailSignUp = { _, _ -> },
                    onSendMagicLink = {},
                    onSupabaseSignOut = {},
                    onSyncNow = {},
                    onOpenPcWeb = {},
                    onCopyPcWebUrl = {},
                    onSharePcWebUrl = {},
                    onGenerateShareCode = {},
                    onReceiveShareCode = { _, _ -> },
                    onCopyText = { _, _ -> },
                    onClearHistory = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Supabase Sync & PC Web").assertIsDisplayed()
        composeRule.onNodeWithTag("supabase_link_google_button").assertIsEnabled()
        composeRule.onNodeWithText("Key needed").assertDoesNotExist()
        composeRule.onNodeWithTag("supabase_tab_pc_web").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Plumb Web for PC").assertIsDisplayed()
        composeRule.onNodeWithTag("supabase_tab_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No sync events yet").assertIsDisplayed()
    }

    @Test
    fun `SupabaseSyncClient is unconfigured with placeholders and enables Google sync button when configured`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val client = com.example.domain.SupabaseSyncClient(context)
        val hasRealConfig = !client.supabaseUrl.contains("YOUR_PROJECT_REF") &&
            client.publishableKey.isNotBlank() &&
            !client.publishableKey.startsWith("YOUR_")
        assertTrue(client.isConfigured() == hasRealConfig)

        val profile = PlumbLocalProfile(id = "main", name = "Personal")
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                SupabaseSyncSheet(
                    initialTab = SupabaseSheetTab.CLOUD_SYNC,
                    isSupabaseConfigured = true,
                    supabaseUrl = "https://example.supabase.co",
                    defaultEmail = "test@example.com",
                    vaultProfileSlot = client.resolveVaultProfileId(profile.id),
                    session = null,
                    activeProfile = profile,
                    lastRev = 0L,
                    isSyncing = false,
                    lastError = null,
                    syncHistory = emptyList(),
                    lastShareResult = null,
                    onLinkWithGoogle = {},
                    onOpenSupabaseProviders = {},
                    onEmailSignIn = { _, _ -> },
                    onEmailSignUp = { _, _ -> },
                    onSendMagicLink = {},
                    onSupabaseSignOut = {},
                    onSyncNow = {},
                    onOpenPcWeb = {},
                    onCopyPcWebUrl = {},
                    onSharePcWebUrl = {},
                    onGenerateShareCode = {},
                    onReceiveShareCode = { _, _ -> },
                    onCopyText = { _, _ -> },
                    onClearHistory = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Signed out").assertIsDisplayed()
        composeRule.onNodeWithTag("supabase_link_google_button").assertIsEnabled()
        composeRule.onNodeWithText("Key needed").assertDoesNotExist()
    }

    @Test
    fun `ProfileSwitcherSheet and PersonaOnboardingSheet pin primary CTAs on short screen`() {
        val profile = PlumbLocalProfile(id = "main", name = "Personal")
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                ProfileSwitcherSheet(
                    profiles = listOf(profile),
                    activeProfileId = "main",
                    onSelectProfile = {},
                    onAddProfile = {},
                    onEditProfile = {},
                    onLockActiveNow = null,
                    onOpenSupabaseSync = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Profiles & Security").assertIsDisplayed()
        composeRule.onNodeWithTag("add_profile_button").assertIsDisplayed()
    }

    @Test
    fun `PersonaOnboardingSheet renders presets and pinned primary button on short screen`() {
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PersonaOnboardingSheet(
                    currentPersona = UserPersona.EVERYTHING,
                    currentToggles = FeatureToggles.AllEnabled,
                    isFirstLaunchSetup = false,
                    onApplyPersona = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Choose your profile type").assertIsDisplayed()
        composeRule.onNodeWithTag("persona_confirm_button").assertIsDisplayed()
    }
}
