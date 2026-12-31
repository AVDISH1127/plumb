package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import com.example.data.Account
import com.example.data.AutoRule
import com.example.data.CategoryBudget
import com.example.data.LedgerRepository
import com.example.data.SavingsGoal
import com.example.data.SplitIou
import com.example.data.Transaction
import com.example.data.UserProfile
import com.example.domain.ParsedBackupPayload
import com.example.ui.components.PlumbDashboardSkeleton
import com.example.ui.components.PlumbTab
import com.example.ui.theme.PlumbAppTheme
import com.example.ui.theme.PlumbTabBackStack
import com.example.ui.theme.rememberOnceChartProgress
import com.example.ui.theme.rememberPlumbTabBackStack
import com.example.viewmodel.ActivityScope
import com.example.viewmodel.ActivityTypeFilter
import com.example.viewmodel.FinTrackViewModel
import com.example.viewmodel.SortOption
import com.example.viewmodel.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionAndStateRestorationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `PlumbTabBackStack steps strictly one level up and round-trips through Saver`() {
        val stack = PlumbTabBackStack()
        assertEquals(PlumbTab.OVERVIEW, stack.currentTab)
        assertFalse(stack.canPopBack)

        stack.navigateTo(PlumbTab.ACTIVITY)
        stack.navigateTo(PlumbTab.BUDGETS)
        stack.navigateTo(PlumbTab.SETTINGS)
        assertEquals(PlumbTab.SETTINGS, stack.currentTab)
        assertTrue(stack.canPopBack)

        // Simulate Saver round-trip
        val saved = with(PlumbTabBackStack.Saver) {
            androidx.compose.runtime.saveable.SaverScope { true }.save(stack)
        }
        val restored = PlumbTabBackStack.Saver.restore(saved!!)!!
        assertEquals(PlumbTab.SETTINGS, restored.currentTab)
        assertTrue(restored.popBack())
        assertEquals(PlumbTab.BUDGETS, restored.currentTab)
        assertTrue(restored.popBack())
        assertEquals(PlumbTab.ACTIVITY, restored.currentTab)
        assertTrue(restored.popBack())
        assertEquals(PlumbTab.OVERVIEW, restored.currentTab)
        assertFalse(restored.popBack())
    }

    @Test
    fun `FinTrackViewModel restores month, filters, theme, and privacy without re-seeding`() {
        val repo = CountingFakeLedgerRepository()
        val handle = SavedStateHandle()

        val firstVm = FinTrackViewModel(
            repository = repo,
            currentUserId = "user_restore_test",
            userDisplayName = "Ananya",
            userEmail = null,
            savedStateHandle = handle
        )
        // Give init coroutine a moment on Robolectric main looper
        composeRule.waitForIdle()
        assertEquals(1, repo.seedCalls.get())

        firstVm.selectMonth("2026-10")
        firstVm.onSearchQueryChanged("Swiggy")
        firstVm.setActivityScope(ActivityScope.ALL_MONTHS)
        firstVm.setActivityTypeFilter(ActivityTypeFilter.EXPENSE)
        firstVm.setCategoryFilter("Food & Dining")
        firstVm.setSortOption(SortOption.LARGEST_FIRST)
        firstVm.setThemePreference(ThemePreference.DARK)
        firstVm.setPrivacyBlur(true)

        // Recreate ViewModel with the same SavedStateHandle (simulating process death)
        val restoredVm = FinTrackViewModel(
            repository = repo,
            currentUserId = "user_restore_test",
            userDisplayName = "Ananya",
            userEmail = null,
            savedStateHandle = handle
        )
        composeRule.waitForIdle()

        // Must NOT re-run ensureProfileAndSeedOnce on recreation
        assertEquals(1, repo.seedCalls.get())
        assertEquals(ThemePreference.DARK, restoredVm.themePreference.value)
        assertTrue(restoredVm.privacyBlurEnabled.value)
        assertEquals("2026-10", handle.get<String>("plumb_selected_month"))
        assertEquals("Swiggy", handle.get<String>("plumb_search_query"))
        assertEquals(ActivityScope.ALL_MONTHS.name, handle.get<String>("plumb_activity_scope"))
        assertEquals(ActivityTypeFilter.EXPENSE.name, handle.get<String>("plumb_activity_type"))
        assertEquals("Food & Dining", handle.get<String>("plumb_category_filter"))
        assertEquals(SortOption.LARGEST_FIRST.name, handle.get<String>("plumb_sort_option"))
    }

    @Test
    fun `Dashboard loading skeleton renders without a blank frame`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PlumbAppTheme(darkTheme = false) {
                PlumbDashboardSkeleton()
            }
        }
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.onNodeWithTag("dashboard_loading_skeleton").assertIsDisplayed()
    }

    @Test
    fun `StateRestorationTester preserves tab back stack and list scroll position across recreation`() {
        val restorationTester = StateRestorationTester(composeRule)
        lateinit var capturedStack: PlumbTabBackStack
        lateinit var capturedListState: LazyListState
        lateinit var capturedScope: kotlinx.coroutines.CoroutineScope

        restorationTester.setContent {
            val stack = rememberPlumbTabBackStack()
            val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            capturedStack = stack
            capturedListState = listState
            capturedScope = scope
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(40) { index ->
                    Box(modifier = Modifier.height(72.dp)) {
                        Text("Item $index")
                    }
                }
            }
        }

        composeRule.runOnIdle {
            capturedStack.navigateTo(PlumbTab.BUDGETS)
            capturedStack.navigateTo(PlumbTab.SETTINGS)
            capturedScope.launch {
                capturedListState.scrollToItem(12)
            }
        }
        composeRule.waitForIdle()

        // Simulate activity recreation / process death
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(PlumbTab.SETTINGS, capturedStack.currentTab)
        assertEquals(12, capturedListState.firstVisibleItemIndex)
        assertTrue(capturedStack.popBack())
        assertEquals(PlumbTab.BUDGETS, capturedStack.currentTab)
    }

    @Test
    fun `rememberOnceChartProgress reaches 1f once and does not reset on state restoration`() {
        val restorationTester = StateRestorationTester(composeRule)
        var latestProgress = 0f

        restorationTester.setContent {
            val progress by rememberOnceChartProgress("test_chart_once")
            latestProgress = progress
        }

        composeRule.waitForIdle()
        assertEquals(1f, latestProgress, 0.01f)

        restorationTester.emulateSavedInstanceStateRestore()
        // Immediately after restoration (before waiting for any animation), it must already be 1f
        assertEquals(1f, latestProgress, 0.01f)
    }
}

private class CountingFakeLedgerRepository : LedgerRepository {
    val seedCalls = AtomicInteger(0)
    private val profileFlow = MutableStateFlow<UserProfile?>(
        UserProfile(displayName = "Ananya", monthlyBudgetLimit = 60_000.0)
    )

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow
    override fun observeTransactions(userId: String): Flow<List<Transaction>> = flowOf(emptyList())
    override fun observeCategoryBudgets(userId: String): Flow<List<CategoryBudget>> = flowOf(emptyList())
    override fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = flowOf(emptyList())
    override fun observeAccounts(userId: String): Flow<List<Account>> = flowOf(emptyList())
    override fun observeSplits(userId: String): Flow<List<SplitIou>> = flowOf(emptyList())
    override fun observeAutoRules(userId: String): Flow<List<AutoRule>> = flowOf(emptyList())

    override suspend fun ensureProfileAndSeedOnce(userId: String, displayName: String, email: String?): Result<Unit> {
        seedCalls.incrementAndGet()
        return Result.success(Unit)
    }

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
    ): Result<Unit> = Result.success(Unit)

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
