package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import com.example.data.Account
import com.example.data.AppearancePreferences
import com.example.data.AppearancePreferencesStore
import com.example.data.AutoRule
import com.example.data.CategoryBudget
import com.example.data.FeatureToggles
import com.example.data.LedgerRepository
import com.example.data.PlumbAccent
import com.example.data.PlumbBackgroundStyle
import com.example.data.PlumbCardSurface
import com.example.data.PlumbLocalProfile
import com.example.data.SavingsGoal
import com.example.data.SplitIou
import com.example.data.Transaction
import com.example.data.UserPersona
import com.example.data.UserProfile
import com.example.domain.InvestmentSummary
import com.example.domain.ParsedBackupPayload
import com.example.notifications.NotificationSettings
import com.example.ui.components.ColorsAndBackgroundSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PlumbAppTheme
import com.example.ui.theme.PlumbBackgroundCanvas
import com.example.ui.theme.PlumbExtendedColors
import com.example.ui.theme.PlumbTheme
import com.example.ui.theme.accessibleOnColor
import com.example.ui.theme.backgroundBaseColor
import com.example.ui.theme.tuneCustomAccentForSurface
import com.example.ui.theme.wcagContrastRatio
import com.example.viewmodel.ActivityScope
import com.example.viewmodel.ActivityTypeFilter
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.FinTrackViewModel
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppearanceCustomizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeAppearanceLedgerRepository : LedgerRepository {
        private val profileFlow = MutableStateFlow<UserProfile?>(
            UserProfile(userId = "u_appearance", displayName = "Ananya")
        )

        override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow
        override fun observeTransactions(userId: String): Flow<List<Transaction>> = flowOf(emptyList())
        override fun observeCategoryBudgets(userId: String): Flow<List<CategoryBudget>> = flowOf(emptyList())
        override fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = flowOf(emptyList())
        override fun observeAccounts(userId: String): Flow<List<Account>> = flowOf(emptyList())
        override fun observeSplits(userId: String): Flow<List<SplitIou>> = flowOf(emptyList())
        override fun observeAutoRules(userId: String): Flow<List<AutoRule>> = flowOf(emptyList())

        override suspend fun ensureProfileAndSeedOnce(userId: String, displayName: String, email: String?): Result<Unit> =
            Result.success(Unit)

        override suspend fun updateUserPreferences(
            userId: String,
            monthlyBudgetLimit: Double?,
            currencySymbol: String?,
            currencyCode: String?,
            languageCode: String?,
            accentId: String?,
            upiId: String?,
            mixNeeds: Int?,
            mixWants: Int?,
            mixSaved: Int?,
            customCategories: List<String>?
        ): Result<Unit> {
            profileFlow.value = profileFlow.value?.copy(
                accentId = accentId ?: profileFlow.value?.accentId
            )
            return Result.success(Unit)
        }

        override suspend fun updateMonthlyBudgetLimit(userId: String, newLimit: Double): Result<Unit> = Result.success(Unit)
        override suspend fun upsertCategoryBudget(userId: String, existingBudgetId: String?, category: String, limitAmount: Double): Result<Unit> = Result.success(Unit)
        override suspend fun deleteCategoryBudget(userId: String, budgetId: String): Result<Unit> = Result.success(Unit)
        override suspend fun addSavingsGoal(userId: String, goal: SavingsGoal): Result<Unit> = Result.success(Unit)
        override suspend fun updateSavingsGoal(userId: String, goalId: String, goal: SavingsGoal): Result<Unit> = Result.success(Unit)
        override suspend fun updateSavingsGoalAmount(userId: String, goalId: String, newSavedAmount: Double): Result<Unit> = Result.success(Unit)
        override suspend fun transferBetweenGoals(userId: String, fromGoal: SavingsGoal, toGoal: SavingsGoal, amount: Double): Result<Unit> = Result.success(Unit)
        override suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> = Result.success(Unit)
        override suspend fun saveAccount(userId: String, existingId: String?, account: Account): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> = Result.success(Unit)
        override suspend fun payCreditCardBill(userId: String, cardAccount: Account, fromBankAccount: Account?, payAmount: Double): Result<Unit> = Result.success(Unit)
        override suspend fun addSplit(userId: String, split: SplitIou): Result<Unit> = Result.success(Unit)
        override suspend fun addSplitsBatch(userId: String, splits: List<SplitIou>): Result<Int> = Result.success(0)
        override suspend fun deleteSplit(userId: String, splitId: String): Result<Unit> = Result.success(Unit)
        override suspend fun addAutoRule(userId: String, keyword: String, category: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAutoRule(userId: String, ruleId: String): Result<Unit> = Result.success(Unit)
        override suspend fun addTransaction(userId: String, transaction: Transaction): Result<Unit> = Result.success(Unit)
        override suspend fun addTransactionsBatch(userId: String, transactions: List<Transaction>): Result<Int> = Result.success(0)
        override suspend fun updateTransaction(userId: String, transactionId: String, updated: Transaction): Result<Unit> = Result.success(Unit)
        override suspend fun toggleTaxDeductible(userId: String, transactionId: String, taxDeductible: Boolean, statusTag: String, taxTag: String?): Result<Unit> = Result.success(Unit)
        override suspend fun updateReimbStatus(userId: String, transactionIds: List<String>, newStatus: String): Result<Int> = Result.success(0)
        override suspend fun batchUpdateCategory(userId: String, transactionIds: List<String>, newCategory: String): Result<Int> = Result.success(0)
        override suspend fun batchDeleteTransactions(userId: String, transactionIds: List<String>): Result<Int> = Result.success(0)
        override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> = Result.success(Unit)
        override suspend fun clearSampleData(userId: String, sampleTransactionIds: List<String>, sampleBudgetIds: List<String>, sampleGoalIds: List<String>, sampleAccountIds: List<String>, sampleSplitIds: List<String>): Result<Int> = Result.success(0)
        override suspend fun restoreBackupPayload(userId: String, payload: ParsedBackupPayload, replaceExisting: Boolean): Result<Int> = Result.success(0)
    }

    private fun sampleDashboardData(): FinTrackDashboardData {
        return FinTrackDashboardData(
            profile = UserProfile(userId = "u1", displayName = "Ananya", accentId = PlumbAccent.TEAL.id),
            allTransactions = emptyList(),
            monthTransactions = emptyList(),
            filteredTransactions = emptyList(),
            groupedFeed = emptyList(),
            pace = PaceSummary(
                selectedMonthKey = "2026-12",
                monthLabel = "December 2026",
                plannedBudget = 40000.0,
                totalSpent = 18000.0,
                totalIncome = 62000.0,
                totalTransfers = 0.0,
                netAmount = 44000.0,
                leftToSpend = 22000.0,
                budgetFraction = 0.45f,
                budgetPercent = 45,
                status = PaceStatus.ON_TRACK,
                statusHeadline = "On track",
                evenPaceFraction = 0.5f,
                plannedToDate = 20000.0,
                diffFromEvenPace = -2000.0,
                daysInMonth = 31,
                elapsedDays = 16,
                daysLeft = 15,
                dailySafeAllowance = 1466.0,
                isCurrentMonth = true,
                isPastMonth = false,
                isFutureMonth = false
            ),
            pulse = PulseInsights(
                vsPrevMonthPct = -8,
                prevMonthSpent = 20000.0,
                savingsRatePct = 71,
                dailyAvgSpend = 1125.0
            ),
            sixMonthBars = emptyList(),
            healthScore = HealthScoreSummary(82, "Strong", 22, 20, 20, 20, 35, 85, 60, 4.0, 1466.0),
            mix503020 = Mix503020Summary(12000.0, 6000.0, 44000.0, 19, 10, 71, 50, 30, 20, true),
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
                liquidCash = 50000.0,
                avgMonthlyBurn = 18000.0,
                investmentSummary = InvestmentSummary(alerts = emptyList(), goldTotal = 0.0)
            ),
            splits = emptyList(),
            splitsSummary = SplitsSummary(0.0, 0.0, 0.0),
            autoRules = emptyList(),
            pendingClaims = emptyList(),
            pendingClaimsTotal = 0.0,
            fyTaxSummary = FyTaxSummary("FY 2026-27", 0.0, 0.0, 0.0, 0.0, 0.0, 1_200_000.0),
            allExpenseCategories = listOf("Groceries", "Food out"),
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
    fun `AppearancePreferencesStore persists defaults and all appearance settings across restarts`() {
        val prefs = InMemorySharedPreferences()
        val firstStore = AppearancePreferencesStore(prefs)

        val defaults = firstStore.load("user_1")
        assertEquals(ThemePreference.SYSTEM, defaults.themePreference)
        assertEquals(PlumbAccent.TEAL.id, defaults.accentId)
        assertEquals(PlumbBackgroundStyle.SOFT_MESH, defaults.backgroundStyle)
        assertEquals(PlumbCardSurface.TRANSLUCENT_GLASS, defaults.cardSurface)

        val customId = PlumbAccent.customId(0xFF1D4ED8L)
        firstStore.save(
            "user_1",
            AppearancePreferences(
                themePreference = ThemePreference.DARK,
                accentId = customId,
                customAccentHex = 0xFF1D4ED8L,
                backgroundStyle = PlumbBackgroundStyle.LEDGER_GRID,
                cardSurface = PlumbCardSurface.CRISP_SOLID,
                privacyBlurEnabled = true
            )
        )

        val secondStore = AppearancePreferencesStore(prefs)
        val reloaded = secondStore.load("user_1")
        assertEquals(ThemePreference.DARK, reloaded.themePreference)
        assertEquals(customId, reloaded.accentId)
        assertEquals(0xFF1D4ED8L, reloaded.customAccentHex)
        assertEquals(PlumbBackgroundStyle.LEDGER_GRID, reloaded.backgroundStyle)
        assertEquals(PlumbCardSurface.CRISP_SOLID, reloaded.cardSurface)
        assertTrue(reloaded.privacyBlurEnabled)
    }

    @Test
    fun `FinTrackViewModel persists and restores appearance choices across fresh instance`() {
        val prefs = InMemorySharedPreferences()
        val store = AppearancePreferencesStore(prefs)
        val repo = FakeAppearanceLedgerRepository()

        val vm1 = FinTrackViewModel(
            repository = repo,
            currentUserId = "u_appearance",
            userDisplayName = "Ananya",
            userEmail = null,
            savedStateHandle = SavedStateHandle(),
            appearanceStore = store
        )
        composeRule.waitForIdle()

        vm1.setThemePreference(ThemePreference.LIGHT)
        vm1.setBackgroundStyle(PlumbBackgroundStyle.AURORA)
        vm1.setCardSurface(PlumbCardSurface.CRISP_SOLID)
        vm1.updateCustomAccent(0xFF7C3AEDL, emitToast = false)

        val vm2 = FinTrackViewModel(
            repository = repo,
            currentUserId = "u_appearance",
            userDisplayName = "Ananya",
            userEmail = null,
            savedStateHandle = SavedStateHandle(),
            appearanceStore = AppearancePreferencesStore(prefs)
        )
        composeRule.waitForIdle()

        assertEquals(ThemePreference.LIGHT, vm2.themePreference.value)
        assertEquals(PlumbBackgroundStyle.AURORA, vm2.backgroundStyle.value)
        assertEquals(PlumbCardSurface.CRISP_SOLID, vm2.cardSurface.value)
        assertEquals(PlumbAccent.customId(0xFF7C3AEDL), vm2.accentId.value)
        assertEquals(0xFF7C3AEDL, vm2.customAccentHex.value)
    }

    @Test
    fun `Glass ink tokens meet WCAG AA contrast across light and dark backgrounds`() {
        val captured = mutableListOf<Triple<Boolean, PlumbBackgroundStyle, PlumbExtendedColors>>()
        composeRule.setContent {
            listOf(false, true).forEach { isDark ->
                PlumbBackgroundStyle.entries.forEach { style ->
                    PlumbAppTheme(
                        darkTheme = isDark,
                        accent = PlumbAccent.TEAL,
                        accentId = PlumbAccent.TEAL.id,
                        backgroundStyle = style,
                        cardSurface = PlumbCardSurface.TRANSLUCENT_GLASS
                    ) {
                        captured.add(Triple(isDark, style, PlumbTheme.colors))
                    }
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(10, captured.size)
        captured.forEach { (isDark, style, colors) ->
            val baseBg = backgroundBaseColor(style, isDark)
            val effectiveCardBg = colors.glassSurface.compositeOver(baseBg)
            val primaryContrast = wcagContrastRatio(colors.ink, effectiveCardBg)
            val secondaryContrast = wcagContrastRatio(colors.inkSecondary, effectiveCardBg)

            assertTrue(
                "Primary ink contrast ($primaryContrast) below WCAG AA on $style (dark=$isDark)",
                primaryContrast >= 4.5f
            )
            assertTrue(
                "Secondary ink contrast ($secondaryContrast) below WCAG AA on $style (dark=$isDark)",
                secondaryContrast >= 4.5f
            )
        }

        val lightTuned = tuneCustomAccentForSurface(Color(0xFFFFFF00), darkTheme = false)
        assertTrue(wcagContrastRatio(lightTuned, Color.White) >= 3.5f)
        val darkTuned = tuneCustomAccentForSurface(Color(0xFF101820), darkTheme = true)
        assertTrue(wcagContrastRatio(darkTuned, Color(0xFF122022)) >= 3.5f)
        assertTrue(wcagContrastRatio(accessibleOnColor(lightTuned), lightTuned) >= 4.5f)
    }

    @Test
    fun `ColorsAndBackgroundSheet exposes live preview, Auto-Light-Dark, 6 accents + custom picker, 5 backgrounds, and surface toggle`() {
        var selectedTheme = ThemePreference.SYSTEM
        var selectedAccentId = PlumbAccent.TEAL.id
        var customHex = 0xFF0D9488L
        var selectedBg = PlumbBackgroundStyle.SOFT_MESH
        var selectedSurface = PlumbCardSurface.TRANSLUCENT_GLASS

        composeRule.setContent {
            PlumbAppTheme(
                darkTheme = false,
                accentId = selectedAccentId,
                backgroundStyle = selectedBg,
                cardSurface = selectedSurface
            ) {
                ColorsAndBackgroundSheet(
                    themePref = selectedTheme,
                    activeAccentId = selectedAccentId,
                    customAccentHex = customHex,
                    backgroundStyle = selectedBg,
                    cardSurface = selectedSurface,
                    onSelectTheme = { selectedTheme = it },
                    onSelectAccent = { selectedAccentId = it.id },
                    onSelectCustomAccent = { hex, _ ->
                        customHex = hex
                        selectedAccentId = PlumbAccent.customId(hex)
                    },
                    onSelectBackgroundStyle = { selectedBg = it },
                    onSelectCardSurface = { selectedSurface = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Colors & background").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_live_preview_card").assertIsDisplayed()

        composeRule.onNodeWithTag("appearance_theme_system").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_theme_light").assertIsDisplayed().performClick()
        assertEquals(ThemePreference.LIGHT, selectedTheme)
        composeRule.onNodeWithTag("appearance_theme_dark").assertIsDisplayed().performClick()
        assertEquals(ThemePreference.DARK, selectedTheme)

        PlumbAccent.entries.forEach { acc ->
            composeRule.onNodeWithTag("appearance_accent_${acc.id}")
                .performScrollTo()
                .assertIsDisplayed()
        }
        composeRule.onNodeWithTag("appearance_accent_indigo").performClick()
        assertEquals(PlumbAccent.INDIGO.id, selectedAccentId)

        composeRule.onNodeWithTag("appearance_accent_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("appearance_custom_picker").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_custom_hex_input").performScrollTo().performTextReplacement("#1D4ED8")
        composeRule.onNodeWithTag("appearance_custom_hex_apply").performScrollTo().performClick()
        assertEquals(0xFF1D4ED8L, customHex)
        assertEquals(PlumbAccent.customId(0xFF1D4ED8L), selectedAccentId)

        PlumbBackgroundStyle.entries.forEach { style ->
            composeRule.onNodeWithTag("appearance_bg_${style.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }
        composeRule.onNodeWithTag("appearance_bg_warm_linen").performScrollTo().performClick()
        assertEquals(PlumbBackgroundStyle.WARM_LINEN, selectedBg)

        composeRule.onNodeWithTag("appearance_surface_translucent_glass").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_surface_crisp_solid").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(PlumbCardSurface.CRISP_SOLID, selectedSurface)
    }

    @Test
    fun `All five background styles draw cleanly without crashing in light and dark mode`() {
        composeRule.setContent {
            Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                PlumbBackgroundStyle.entries.forEach { style ->
                    PlumbBackgroundCanvas(
                        style = style,
                        isDark = false,
                        brandColor = Color(0xFF0B5C57),
                        modifier = Modifier.width(120.dp).height(120.dp)
                    )
                    PlumbBackgroundCanvas(
                        style = style,
                        isDark = true,
                        brandColor = Color(0xFF5FC4BA),
                        modifier = Modifier.width(120.dp).height(120.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `SettingsScreen renders Colors & background entry card and opens appearance sheet`() {
        var openedAppearance = false
        val data = sampleDashboardData()

        composeRule.setContent {
            PlumbAppTheme(
                darkTheme = false,
                accent = PlumbAccent.INDIGO,
                accentId = PlumbAccent.INDIGO.id,
                backgroundStyle = PlumbBackgroundStyle.AURORA,
                cardSurface = PlumbCardSurface.TRANSLUCENT_GLASS
            ) {
                Box(modifier = Modifier.width(390.dp).height(900.dp)) {
                    SettingsScreen(
                        data = data,
                        photoUrl = null,
                        isGuestMode = true,
                        themePreference = ThemePreference.SYSTEM,
                        privacyBlurEnabled = false,
                        currentPersona = UserPersona.EVERYTHING,
                        features = FeatureToggles.AllEnabled,
                        activeProfile = PlumbLocalProfile("default", "Personal", 0xFF0B5C57L, UserPersona.EVERYTHING),
                        profileCount = 1,
                        supabaseSession = null,
                        isSupabaseConfigured = false,
                        latestSyncEvent = null,
                        syncHistoryCount = 0,
                        notificationSettings = NotificationSettings(),
                        notificationsPermissionGranted = false,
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
                        onOpenThemeStudio = { openedAppearance = true },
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
                        bottomPadding = PaddingValues(0.dp),
                        activeAccentId = PlumbAccent.INDIGO.id,
                        backgroundStyle = PlumbBackgroundStyle.AURORA,
                        cardSurface = PlumbCardSurface.TRANSLUCENT_GLASS
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_screen_list")
            .performScrollToNode(hasTestTag("settings_theme_studio_card"))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Colors & background").assertIsDisplayed()
        composeRule.onNodeWithText("Royal Indigo · Aurora · Translucent glass").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_theme_studio_card").performClick()
        assertTrue(openedAppearance)
    }
}
