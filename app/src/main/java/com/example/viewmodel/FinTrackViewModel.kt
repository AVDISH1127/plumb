package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Account
import com.example.data.AccountKind
import com.example.data.AppearancePreferences
import com.example.data.AppearancePreferencesStore
import com.example.data.AutoRule
import com.example.data.CategoryBudget
import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.data.LedgerRepository
import com.example.data.PlumbAccent
import com.example.data.PlumbBackgroundStyle
import com.example.data.PlumbCardSurface
import com.example.data.PlumbCurrency
import com.example.data.PlumbLanguage
import com.example.data.SavingsGoal
import com.example.data.SplitIou
import com.example.data.Transaction
import com.example.data.UserProfile
import com.example.data.entryType
import com.example.data.isSampleEntry
import com.example.data.resolvedTaxTag
import com.example.domain.IndiaFinanceEngine
import com.example.domain.IndiaSmsParser
import com.example.domain.InvestmentSummary
import com.example.domain.ParsedBackupPayload
import com.example.domain.ParsedImportRow
import com.example.domain.PlumbBackupCodec
import com.example.domain.QuickCommandParse
import com.example.domain.ReportTimeline
import com.example.pdf.DraftDecision
import com.example.pdf.PdfStatementDraft
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemePreference(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("Auto")
}

enum class ActivityScope(val label: String) {
    THIS_MONTH("This month"),
    ALL_MONTHS("All months")
}

enum class ActivityTypeFilter(val label: String) {
    ALL("All"),
    EXPENSE("Spending"),
    INCOME("Income"),
    TRANSFER("Transfers"),
    TAX_TAGGED("Tax tagged"),
    REIMBURSABLE("Claims")
}

enum class SortOption(val label: String) {
    NEWEST_FIRST("Newest first"),
    LARGEST_FIRST("Largest first"),
    OLDEST_FIRST("Oldest first")
}

enum class PaceStatus { ON_TRACK, AHEAD, OVER }

data class TransactionDateGroup(
    val dateLabel: String,
    val transactions: List<Transaction>,
    val daySpentTotal: Double,
    val isToday: Boolean
)

data class CategoryBreakdown(
    val category: String,
    val totalAmount: Double,
    val percentage: Float,
    val transactionCount: Int
)

data class PaceSummary(
    val selectedMonthKey: String,
    val monthLabel: String,
    val plannedBudget: Double,
    val totalSpent: Double,
    val totalIncome: Double,
    val totalTransfers: Double,
    val netAmount: Double,
    val leftToSpend: Double,
    val budgetFraction: Float,
    val budgetPercent: Int,
    val status: PaceStatus,
    val statusHeadline: String,
    val evenPaceFraction: Float,
    val plannedToDate: Double,
    val diffFromEvenPace: Double,
    val daysInMonth: Int,
    val elapsedDays: Int,
    val daysLeft: Int,
    val dailySafeAllowance: Double,
    val isCurrentMonth: Boolean,
    val isPastMonth: Boolean,
    val isFutureMonth: Boolean
)

data class HealthScoreSummary(
    val totalScore: Int,
    val label: String,
    val savingsPoints: Int, // /25
    val budgetPoints: Int, // /25
    val goalPoints: Int, // /25
    val runwayPoints: Int, // /25
    val savingsRatePercent: Int,
    val budgetDisciplinePercent: Int,
    val goalProgressPercent: Int,
    val runwayMonths: Double,
    val dailySafeToSpend: Double
)

data class Mix503020Summary(
    val needsAmount: Double,
    val wantsAmount: Double,
    val savedAmount: Double,
    val needsPercent: Int,
    val wantsPercent: Int,
    val savedPercent: Int,
    val targetNeeds: Int,
    val targetWants: Int,
    val targetSaved: Int,
    val hasIncome: Boolean
)

data class CumulativeSpendPoint(
    val day: Int,
    val cumulativeSpent: Double,
    val evenPaceTarget: Double
)

data class MonthlyBarPoint(
    val monthKey: String,
    val shortLabel: String,
    val income: Double,
    val spent: Double,
    val isSelected: Boolean
)

data class PulseInsights(
    val vsPrevMonthPct: Int?, // null if no prev month data
    val prevMonthSpent: Double,
    val savingsRatePct: Int,
    val dailyAvgSpend: Double
)

data class HeatmapDayCell(
    val day: Int,
    val dateLabel: String,
    val spentAmount: Double,
    val entryCount: Int,
    val intensityLevel: Int,
    val isToday: Boolean
)

data class TopMerchantSummary(
    val merchant: String,
    val totalSpent: Double,
    val count: Int
)

data class CategoryBudgetRow(
    val category: String,
    val spent: Double,
    val limitAmount: Double?,
    val budgetDocId: String?
)

data class NetWorthSummary(
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val liquidCash: Double,
    val avgMonthlyBurn: Double,
    val investmentSummary: InvestmentSummary
)

data class SplitsSummary(
    val owedToYou: Double,
    val youOwe: Double,
    val netBalance: Double
)

data class RecurringCandidate(
    val merchant: String,
    val category: String,
    val avgAmount: Double,
    val monthsSeen: Int,
    val annualCost: Double,
    val alreadyTracked: Boolean
)

data class FyTaxSummary(
    val fyLabel: String,
    val sec80C: Double,
    val sec80D: Double,
    val nps: Double,
    val hra: Double,
    val business: Double,
    val estimatedAnnualIncome: Double
)

data class FinTrackDashboardData(
    val profile: UserProfile,
    val allTransactions: List<Transaction>,
    val monthTransactions: List<Transaction>,
    val filteredTransactions: List<Transaction>,
    val groupedFeed: List<TransactionDateGroup>,
    val pace: PaceSummary,
    val pulse: PulseInsights,
    val sixMonthBars: List<MonthlyBarPoint>,
    val healthScore: HealthScoreSummary,
    val mix503020: Mix503020Summary,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val cumulativeCurve: List<CumulativeSpendPoint>,
    val heatmapDays: List<HeatmapDayCell>,
    val heatmapFirstDayOffset: Int,
    val noSpendDaysCount: Int,
    val topMerchants: List<TopMerchantSummary>,
    val categoryBudgetRows: List<CategoryBudgetRow>,
    val savingsGoals: List<SavingsGoal>,
    val recurringTransactions: List<Transaction>,
    val subscriptionRadar: List<RecurringCandidate>,
    val accounts: List<Account>,
    val netWorth: NetWorthSummary,
    val splits: List<SplitIou>,
    val splitsSummary: SplitsSummary,
    val autoRules: List<AutoRule>,
    val pendingClaims: List<Transaction>,
    val pendingClaimsTotal: Double,
    val fyTaxSummary: FyTaxSummary,
    val allExpenseCategories: List<String>,
    val searchQuery: String,
    val activityScope: ActivityScope,
    val activityTypeFilter: ActivityTypeFilter,
    val selectedCategoryFilter: String?,
    val sortOption: SortOption,
    val sampleTransactionCount: Int,
    val sampleBudgetCount: Int,
    val sampleGoalCount: Int,
    val sampleAccountCount: Int,
    val sampleSplitCount: Int,
    val availableMonthOptions: List<Pair<String, String>>
) {
    val totalSampleItems: Int
        get() = sampleTransactionCount + sampleBudgetCount + sampleGoalCount + sampleAccountCount + sampleSplitCount
    val hasSampleData: Boolean get() = totalSampleItems > 0
    val hasActiveActivityFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            activityScope != ActivityScope.THIS_MONTH ||
            activityTypeFilter != ActivityTypeFilter.ALL ||
            selectedCategoryFilter != null ||
            sortOption != SortOption.NEWEST_FIRST
}

class FinTrackViewModel(
    private val repository: LedgerRepository,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String?,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val appearanceStore: AppearancePreferencesStore? = null
) : ViewModel() {

    private val initialAppearance: AppearancePreferences = appearanceStore?.load(currentUserId)
        ?: AppearancePreferences()

    private val _selectedMonthKey = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SELECTED_MONTH) ?: FinTrackConstants.currentMonthKey()
    )
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _themePreference = MutableStateFlow(
        savedStateHandle.get<String>(KEY_THEME_PREF)
            ?.let { name -> ThemePreference.entries.firstOrNull { it.name == name } }
            ?: initialAppearance.themePreference
    )
    val themePreference: StateFlow<ThemePreference> = _themePreference.asStateFlow()

    private val _backgroundStyle = MutableStateFlow(
        savedStateHandle.get<String>(KEY_BACKGROUND_STYLE)
            ?.let { id -> PlumbBackgroundStyle.fromId(id) }
            ?: initialAppearance.backgroundStyle
    )
    val backgroundStyle: StateFlow<PlumbBackgroundStyle> = _backgroundStyle.asStateFlow()

    private val _cardSurface = MutableStateFlow(
        savedStateHandle.get<String>(KEY_CARD_SURFACE)
            ?.let { id -> PlumbCardSurface.fromId(id) }
            ?: initialAppearance.cardSurface
    )
    val cardSurface: StateFlow<PlumbCardSurface> = _cardSurface.asStateFlow()

    private val _accentId = MutableStateFlow(
        savedStateHandle.get<String>(KEY_ACCENT_ID) ?: initialAppearance.accentId
    )
    val accentId: StateFlow<String> = _accentId.asStateFlow()

    private val _customAccentHex = MutableStateFlow(
        savedStateHandle.get<Long>(KEY_CUSTOM_ACCENT_HEX) ?: initialAppearance.customAccentHex
    )
    val customAccentHex: StateFlow<Long> = _customAccentHex.asStateFlow()

    private val _privacyBlurEnabled = MutableStateFlow(
        savedStateHandle.get<Boolean>(KEY_PRIVACY_BLUR) ?: initialAppearance.privacyBlurEnabled
    )
    val privacyBlurEnabled: StateFlow<Boolean> = _privacyBlurEnabled.asStateFlow()

    private val _searchQuery = MutableStateFlow(savedStateHandle.get<String>(KEY_SEARCH_QUERY) ?: "")
    private val _activityScope = MutableStateFlow(
        savedStateHandle.get<String>(KEY_ACTIVITY_SCOPE)
            ?.let { name -> ActivityScope.entries.firstOrNull { it.name == name } }
            ?: ActivityScope.THIS_MONTH
    )
    private val _activityTypeFilter = MutableStateFlow(
        savedStateHandle.get<String>(KEY_ACTIVITY_TYPE)
            ?.let { name -> ActivityTypeFilter.entries.firstOrNull { it.name == name } }
            ?: ActivityTypeFilter.ALL
    )
    private val _selectedCategoryFilter = MutableStateFlow(savedStateHandle.get<String>(KEY_CATEGORY_FILTER))
    private val _sortOption = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SORT_OPTION)
            ?.let { name -> SortOption.entries.firstOrNull { it.name == name } }
            ?: SortOption.NEWEST_FIRST
    )

    private var hasAutoSyncedInitialMonth: Boolean
        get() = savedStateHandle.get<Boolean>(KEY_AUTO_SYNCED_MONTH) ?: false
        set(value) {
            savedStateHandle[KEY_AUTO_SYNCED_MONTH] = value
        }

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private fun <T> Flow<T>.safeStateIn(tag: String, initial: T): StateFlow<T> = this
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing $tag", firestoreError ?: error)
            emit(initial)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initial)

    private val profileFlow: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId).safeStateIn("profile", null)

    private val categoryBudgetsFlow: StateFlow<List<CategoryBudget>> =
        repository.observeCategoryBudgets(currentUserId).safeStateIn("budgets", emptyList())

    private val savingsGoalsFlow: StateFlow<List<SavingsGoal>> =
        repository.observeSavingsGoals(currentUserId).safeStateIn("goals", emptyList())

    private val accountsFlow: StateFlow<List<Account>> =
        repository.observeAccounts(currentUserId).safeStateIn("accounts", emptyList())

    private val splitsFlow: StateFlow<List<SplitIou>> =
        repository.observeSplits(currentUserId).safeStateIn("splits", emptyList())

    private val autoRulesFlow: StateFlow<List<AutoRule>> =
        repository.observeAutoRules(currentUserId).safeStateIn("autoRules", emptyList())

    private val transactionsState: StateFlow<UiState<List<Transaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<Transaction>, UiState<List<Transaction>>> { list ->
                if (!hasAutoSyncedInitialMonth && list.isNotEmpty()) {
                    hasAutoSyncedInitialMonth = true
                    val current = _selectedMonthKey.value
                    if (list.none { it.monthKey == current }) {
                        list.maxByOrNull { it.occurredAtMillis }?.monthKey?.takeIf { it.isNotBlank() }?.let {
                            _selectedMonthKey.value = it
                            savedStateHandle[KEY_SELECTED_MONTH] = it
                        }
                    }
                }
                UiState.Success(list)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).message ?: "Unable to sync your Plumb ledger."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private data class FilterInputs(
        val monthKey: String,
        val query: String,
        val scope: ActivityScope,
        val typeFilter: ActivityTypeFilter,
        val categoryFilter: String?,
        val sortOption: SortOption
    )

    private val filterInputsFlow = combine(
        _selectedMonthKey, _searchQuery, _activityScope, _activityTypeFilter, _selectedCategoryFilter
    ) { month, query, scope, typeFilter, cat ->
        FilterInputs(month, query, scope, typeFilter, cat, _sortOption.value)
    }.combine(_sortOption) { inputs, sort -> inputs.copy(sortOption = sort) }

    private data class ExtendedEntities(
        val accounts: List<Account>,
        val splits: List<SplitIou>,
        val autoRules: List<AutoRule>
    )

    private val extendedEntitiesFlow = combine(accountsFlow, splitsFlow, autoRulesFlow) { a, s, r ->
        ExtendedEntities(a, s, r)
    }

    val uiState: StateFlow<UiState<FinTrackDashboardData>> = combine(
        transactionsState,
        profileFlow,
        categoryBudgetsFlow,
        savingsGoalsFlow,
        filterInputsFlow
    ) { txnState, profile, budgets, goals, filters ->
        Triple(txnState, profile, Triple(budgets, goals, filters))
    }.combine(extendedEntitiesFlow) { core, ext ->
        val (txnState, profile, rest) = core
        val (budgets, goals, filters) = rest
        when (txnState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(txnState.message)
            is UiState.Success -> {
                val effectiveProfile = profile ?: UserProfile(
                    userId = currentUserId,
                    displayName = userDisplayName.ifBlank { "Plumb Member" },
                    email = userEmail,
                    monthlyBudgetLimit = 42000.0,
                    currencySymbol = "₹"
                )
                UiState.Success(
                    buildDashboardData(
                        profile = effectiveProfile,
                        allTransactions = txnState.data,
                        categoryBudgets = budgets,
                        savingsGoals = goals,
                        accounts = ext.accounts,
                        splits = ext.splits,
                        autoRules = ext.autoRules,
                        filters = filters
                    )
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        if (savedStateHandle.get<Boolean>(KEY_INITIALIZED_PROFILE) != true) {
            savedStateHandle[KEY_INITIALIZED_PROFILE] = true
            viewModelScope.launch {
                val result = repository.ensureProfileAndSeedOnce(currentUserId, userDisplayName, userEmail)
                if (result.isFailure) {
                    savedStateHandle[KEY_INITIALIZED_PROFILE] = false
                    _snackbarMessages.tryEmit(result.exceptionOrNull()?.localizedMessage ?: "Could not initialize Plumb profile.")
                }
            }
        }
    }

    // --- UI Preferences ---
    fun setThemePreference(pref: ThemePreference) {
        _themePreference.value = pref
        savedStateHandle[KEY_THEME_PREF] = pref.name
        appearanceStore?.update(currentUserId) { it.copy(themePreference = pref) }
    }

    fun setBackgroundStyle(style: PlumbBackgroundStyle) {
        _backgroundStyle.value = style
        savedStateHandle[KEY_BACKGROUND_STYLE] = style.id
        appearanceStore?.update(currentUserId) { it.copy(backgroundStyle = style) }
    }

    fun setCardSurface(surface: PlumbCardSurface) {
        _cardSurface.value = surface
        savedStateHandle[KEY_CARD_SURFACE] = surface.id
        appearanceStore?.update(currentUserId) { it.copy(cardSurface = surface) }
    }

    fun toggleLightDarkQuick(isCurrentlyDark: Boolean) {
        setThemePreference(if (isCurrentlyDark) ThemePreference.LIGHT else ThemePreference.DARK)
    }

    fun togglePrivacyBlur() {
        setPrivacyBlur(!_privacyBlurEnabled.value)
    }

    fun setPrivacyBlur(enabled: Boolean) {
        _privacyBlurEnabled.value = enabled
        savedStateHandle[KEY_PRIVACY_BLUR] = enabled
        appearanceStore?.update(currentUserId) { it.copy(privacyBlurEnabled = enabled) }
    }

    fun prevMonth() {
        val next = FinTrackConstants.shiftMonth(_selectedMonthKey.value, -1)
        _selectedMonthKey.value = next
        savedStateHandle[KEY_SELECTED_MONTH] = next
        hasAutoSyncedInitialMonth = true
    }

    fun nextMonth() {
        val next = FinTrackConstants.shiftMonth(_selectedMonthKey.value, 1)
        _selectedMonthKey.value = next
        savedStateHandle[KEY_SELECTED_MONTH] = next
        hasAutoSyncedInitialMonth = true
    }

    fun selectMonth(monthKey: String) {
        if (monthKey == "ALL") {
            setActivityScope(ActivityScope.ALL_MONTHS)
        } else {
            _selectedMonthKey.value = monthKey
            savedStateHandle[KEY_SELECTED_MONTH] = monthKey
            hasAutoSyncedInitialMonth = true
        }
    }

    fun jumpToCurrentMonth() {
        val current = FinTrackConstants.currentMonthKey()
        _selectedMonthKey.value = current
        savedStateHandle[KEY_SELECTED_MONTH] = current
        hasAutoSyncedInitialMonth = true
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        savedStateHandle[KEY_SEARCH_QUERY] = query
    }

    fun clearSearch() {
        onSearchQueryChanged("")
    }

    fun setActivityScope(scope: ActivityScope) {
        _activityScope.value = scope
        savedStateHandle[KEY_ACTIVITY_SCOPE] = scope.name
    }

    fun setActivityTypeFilter(filter: ActivityTypeFilter) {
        _activityTypeFilter.value = filter
        savedStateHandle[KEY_ACTIVITY_TYPE] = filter.name
    }

    fun setCategoryFilter(category: String?) {
        _selectedCategoryFilter.value = category
        savedStateHandle[KEY_CATEGORY_FILTER] = category
    }

    fun setSortOption(option: SortOption) {
        _sortOption.value = option
        savedStateHandle[KEY_SORT_OPTION] = option.name
    }

    fun filterByCategoryFromOverview(category: String) {
        setActivityScope(ActivityScope.THIS_MONTH)
        setActivityTypeFilter(ActivityTypeFilter.EXPENSE)
        setCategoryFilter(category)
    }

    fun resetActivityFilters() {
        onSearchQueryChanged("")
        setActivityScope(ActivityScope.THIS_MONTH)
        setActivityTypeFilter(ActivityTypeFilter.ALL)
        setCategoryFilter(null)
        setSortOption(SortOption.NEWEST_FIRST)
    }

    // --- Profile Preferences (Accent, Currency, Language, UPI ID, 50/30/20 Mix, Custom Categories) ---
    fun updateAccent(accent: PlumbAccent) {
        _accentId.value = accent.id
        savedStateHandle[KEY_ACCENT_ID] = accent.id
        appearanceStore?.update(currentUserId) { it.copy(accentId = accent.id) }
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, accentId = accent.id)
                .onSuccess { _snackbarMessages.tryEmit("Theme accent set to ${accent.label}.") }
        }
    }

    fun updateCustomAccent(hex: Long, emitToast: Boolean = true) {
        val normalized = (hex and 0xFFFFFFL) or 0xFF000000L
        val customId = PlumbAccent.customId(normalized)
        _customAccentHex.value = normalized
        _accentId.value = customId
        savedStateHandle[KEY_CUSTOM_ACCENT_HEX] = normalized
        savedStateHandle[KEY_ACCENT_ID] = customId
        appearanceStore?.update(currentUserId) {
            it.copy(accentId = customId, customAccentHex = normalized)
        }
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, accentId = customId)
                .onSuccess {
                    if (emitToast) {
                        _snackbarMessages.tryEmit("Custom accent set to ${PlumbAccent.formatHexLabel(normalized)}.")
                    }
                }
        }
    }

    fun updateCurrency(currency: PlumbCurrency) {
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, currencySymbol = currency.symbol, currencyCode = currency.code)
                .onSuccess { _snackbarMessages.tryEmit("Currency updated to ${currency.label}.") }
        }
    }

    fun updateLanguage(language: PlumbLanguage) {
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, languageCode = language.code)
                .onSuccess { _snackbarMessages.tryEmit("Language set to ${language.label}.") }
        }
    }

    fun updateUpiId(upiId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateUserPreferences(currentUserId, upiId = upiId.trim())
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit(if (upiId.isBlank()) "UPI ID cleared." else "Saved UPI ID: ${upiId.trim()}")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to save UPI ID.") }
        }
    }

    fun updateMixTargets(needs: Int, wants: Int, saved: Int, onSuccess: () -> Unit = {}) {
        if (needs + wants + saved != 100) {
            _snackbarMessages.tryEmit("Mix targets must add up to 100%.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateUserPreferences(currentUserId, mixNeeds = needs, mixWants = wants, mixSaved = saved)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Updated balance mix to $needs / $wants / $saved.")
                onSuccess()
            }
        }
    }

    fun addCustomCategory(name: String) {
        val clean = name.trim().take(32)
        if (clean.isEmpty()) return
        val existing = (profileFlow.value?.customCategories.orEmpty() + FinTrackConstants.EXPENSE_CATEGORIES)
        if (existing.any { it.equals(clean, ignoreCase = true) }) {
            _snackbarMessages.tryEmit("$clean already exists.")
            return
        }
        val updated = profileFlow.value?.customCategories.orEmpty() + clean
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, customCategories = updated)
                .onSuccess { _snackbarMessages.tryEmit("Added custom category: $clean") }
        }
    }

    // --- Transactions ---
    fun addTransaction(transaction: Transaction, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addTransaction(currentUserId, transaction)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    val verb = when (transaction.entryType()) {
                        EntryType.INCOME -> "Income saved"
                        EntryType.TRANSFER -> "Transfer saved"
                        EntryType.EXPENSE -> "Expense saved"
                    }
                    _snackbarMessages.tryEmit("$verb · ${transaction.merchant}")
                    onSuccess()
                },
                onFailure = { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to save entry.") }
            )
        }
    }

    fun quickAddFromSpotlight(parsed: QuickCommandParse, onSuccess: () -> Unit = {}) {
        val now = System.currentTimeMillis()
        val parts = FinTrackConstants.formatDateTimeParts(now)
        val txn = Transaction(
            userId = currentUserId,
            merchant = parsed.merchant,
            amount = parsed.amount,
            category = parsed.category,
            paymentMethod = "UPI · GPay",
            statusTag = parsed.type.defaultStatusTag,
            monthKey = parts.monthKey,
            dateLabel = parts.dateLabel,
            timeLabel = parts.timeLabel,
            occurredAtMillis = now
        )
        addTransaction(txn, onSuccess)
    }

    fun importParsedRows(rows: List<ParsedImportRow>, onSuccess: () -> Unit = {}) {
        val selected = rows.filter { it.selected && it.amount > 0.0 }
        if (selected.isEmpty()) {
            _snackbarMessages.tryEmit("Select at least one row to import.")
            return
        }
        val txns = selected.map { r ->
            val millis = PlumbBackupCodec.ymdToMillis(r.dateIso)
            val parts = FinTrackConstants.formatDateTimeParts(millis)
            Transaction(
                userId = currentUserId,
                merchant = r.merchant.take(100),
                amount = r.amount,
                category = if (r.type == EntryType.TRANSFER) "Transfer" else r.category.take(40),
                paymentMethod = r.paymentMethod.take(60),
                statusTag = r.type.defaultStatusTag,
                monthKey = parts.monthKey,
                dateLabel = parts.dateLabel,
                timeLabel = parts.timeLabel,
                occurredAtMillis = millis,
                refNumber = r.refNumber.takeIf { it.isNotBlank() },
                note = "Imported via Plumb"
            )
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addTransactionsBatch(currentUserId, txns)
            _isSaving.value = false
            res.onSuccess { count ->
                _snackbarMessages.tryEmit("Imported $count entries to your ledger.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Import failed.") }
        }
    }

    fun importPdfDrafts(
        drafts: List<PdfStatementDraft>,
        bankName: String,
        targetAccount: Account?,
        onSuccess: () -> Unit = {}
    ) {
        val accepted = drafts.filter { it.decision == DraftDecision.ACCEPT && it.amount > BigDecimal.ZERO }
        if (accepted.isEmpty()) {
            _snackbarMessages.tryEmit("Accept at least one row to import.")
            return
        }
        val cleanSource = "${bankName.trim().ifBlank { "Bank" }} PDF".take(60)
        val paymentLabel = targetAccount?.name?.take(60) ?: cleanSource
        val txns = accepted.map { d ->
            val millis = PlumbBackupCodec.ymdToMillis(d.dateIso)
            val parts = FinTrackConstants.formatDateTimeParts(millis)
            Transaction(
                userId = currentUserId,
                merchant = d.merchant.trim().ifBlank { "Bank entry" }.take(100),
                amount = d.amount.toDouble().coerceAtMost(10_000_000.0),
                category = if (d.direction == EntryType.TRANSFER) "Transfer" else d.category.trim().ifBlank { "Other" }.take(40),
                paymentMethod = paymentLabel,
                statusTag = d.direction.defaultStatusTag,
                monthKey = parts.monthKey,
                dateLabel = parts.dateLabel,
                timeLabel = parts.timeLabel,
                occurredAtMillis = millis,
                fromAccountId = if (d.direction != EntryType.INCOME) targetAccount?.id else null,
                toAccountId = if (d.direction == EntryType.INCOME || d.direction == EntryType.TRANSFER) targetAccount?.id else null,
                refNumber = d.reference.trim().takeIf { it.isNotBlank() }?.take(40),
                note = d.narration.trim().takeIf { it.isNotBlank() }?.take(300),
                importSource = cleanSource,
                importPage = d.pageNumber,
                importRowIndex = d.rowIndex,
                importRawLine = d.rawStatementLine.trim().take(500)
            )
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addTransactionsBatch(currentUserId, txns)
            _isSaving.value = false
            res.onSuccess { count ->
                _snackbarMessages.tryEmit("Imported $count entries from $cleanSource.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "PDF import failed.") }
        }
    }

    fun updateTransaction(transactionId: String, updated: Transaction, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateTransaction(currentUserId, transactionId, updated)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessages.tryEmit("Changes saved for ${updated.merchant}.")
                    onSuccess()
                },
                onFailure = { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to update entry.") }
            )
        }
    }

    fun deleteTransaction(transaction: Transaction, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransaction(currentUserId, transaction.id)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessages.tryEmit("Deleted ${transaction.merchant}.")
                    onSuccess()
                },
                onFailure = { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to delete entry.") }
            )
        }
    }

    fun batchMoveCategory(ids: List<String>, category: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.batchUpdateCategory(currentUserId, ids, category)
            _isSaving.value = false
            res.onSuccess { n ->
                _snackbarMessages.tryEmit("Moved $n entries to $category.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Batch update failed.") }
        }
    }

    fun batchDeleteTransactions(ids: List<String>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.batchDeleteTransactions(currentUserId, ids)
            _isSaving.value = false
            res.onSuccess { n ->
                _snackbarMessages.tryEmit("Deleted $n selected entries.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Batch delete failed.") }
        }
    }

    fun toggleTaxDeductible(transaction: Transaction) {
        if (transaction.id.isBlank()) return
        viewModelScope.launch {
            val newTaxState = !transaction.taxDeductible
            val newTag = if (newTaxState) (transaction.taxTag?.takeIf { it.isNotBlank() } ?: "80C") else ""
            val newStatus = when {
                newTaxState && transaction.statusTag == "Cleared" -> "$newTag / Tax"
                !newTaxState && (transaction.statusTag.contains("Tax") || transaction.statusTag.contains("80")) -> "Cleared"
                else -> transaction.statusTag
            }
            repository.toggleTaxDeductible(currentUserId, transaction.id, newTaxState, newStatus, newTag)
                .onSuccess {
                    _snackbarMessages.tryEmit("${transaction.merchant}: ${if (newTaxState) "Tagged $newTag" else "Tax tag removed"}")
                }
        }
    }

    fun markClaimAsClaimed(transaction: Transaction) {
        if (transaction.id.isBlank()) return
        viewModelScope.launch {
            repository.updateReimbStatus(currentUserId, listOf(transaction.id), "claimed")
                .onSuccess { _snackbarMessages.tryEmit("Marked ${transaction.merchant} as claimed.") }
        }
    }

    fun markAllClaimsClaimed(claims: List<Transaction>) {
        if (claims.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateReimbStatus(currentUserId, claims.map { it.id }, "claimed")
            _isSaving.value = false
            res.onSuccess { n -> _snackbarMessages.tryEmit("Marked $n reimbursement claims as claimed.") }
        }
    }

    fun logRecurringAgain(template: Transaction) {
        val now = System.currentTimeMillis()
        val parts = FinTrackConstants.formatDateTimeParts(now)
        addTransaction(
            template.copy(
                id = "",
                monthKey = parts.monthKey,
                dateLabel = parts.dateLabel,
                timeLabel = parts.timeLabel,
                occurredAtMillis = now
            )
        )
    }

    fun trackDetectedSubscription(candidate: RecurringCandidate) {
        val now = System.currentTimeMillis()
        val parts = FinTrackConstants.formatDateTimeParts(now)
        addTransaction(
            Transaction(
                userId = currentUserId,
                merchant = candidate.merchant,
                amount = candidate.avgAmount,
                category = candidate.category,
                paymentMethod = "Auto-pay",
                statusTag = "Recurring",
                monthKey = parts.monthKey,
                dateLabel = parts.dateLabel,
                timeLabel = parts.timeLabel,
                occurredAtMillis = now,
                recurring = true,
                note = "Tracked from Subscription Radar"
            )
        )
    }

    // --- Budgets & Goals ---
    fun updateCategoryLimit(category: String, existingBudgetId: String?, newLimit: Double?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (newLimit == null || newLimit <= 0.0) {
                if (!existingBudgetId.isNullOrBlank()) repository.deleteCategoryBudget(currentUserId, existingBudgetId)
                else Result.success(Unit)
            } else {
                repository.upsertCategoryBudget(currentUserId, existingBudgetId, category, newLimit)
            }
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit(
                    if (newLimit == null || newLimit <= 0.0) "Removed limit for $category."
                    else "Set $category limit."
                )
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to update limit.") }
        }
    }

    fun suggestCategoryLimitsFromHistory() {
        val allTxns = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val cur = _selectedMonthKey.value
        val last3 = setOf(cur, FinTrackConstants.shiftMonth(cur, -1), FinTrackConstants.shiftMonth(cur, -2))
        val expenses = allTxns.filter { it.monthKey in last3 && it.entryType() == EntryType.EXPENSE }
        if (expenses.isEmpty()) {
            _snackbarMessages.tryEmit("Log a few expenses first to generate smart suggestions.")
            return
        }
        val activeMonths = expenses.map { it.monthKey }.distinct().size.coerceAtLeast(1)
        val byCat = expenses.groupBy { it.category }
        val existingByCat = categoryBudgetsFlow.value.associateBy { it.category.lowercase(Locale.US) }

        viewModelScope.launch {
            _isSaving.value = true
            var updatedCount = 0
            byCat.forEach { (cat, list) ->
                val avg = list.sumOf { it.amount } / activeMonths
                val suggested = IndiaFinanceEngine.roundUpToNearest500(avg)
                val existingId = existingByCat[cat.lowercase(Locale.US)]?.id
                if (repository.upsertCategoryBudget(currentUserId, existingId, cat, suggested).isSuccess) {
                    updatedCount++
                }
            }
            _isSaving.value = false
            _snackbarMessages.tryEmit("Updated $updatedCount category limits from your recent average.")
        }
    }

    fun saveGoal(existingId: String?, goal: SavingsGoal, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (!existingId.isNullOrBlank()) repository.updateSavingsGoal(currentUserId, existingId, goal)
            else repository.addSavingsGoal(currentUserId, goal)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit(if (!existingId.isNullOrBlank()) "Updated goal ${goal.name}." else "Created goal ${goal.name}.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to save goal.") }
        }
    }

    fun adjustGoalBalance(goal: SavingsGoal, deltaAmount: Double, onSuccess: () -> Unit = {}) {
        if (goal.id.isBlank()) return
        val updatedSaved = (goal.savedAmount + deltaAmount).coerceAtLeast(0.0)
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateSavingsGoalAmount(currentUserId, goal.id, updatedSaved)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("${if (deltaAmount >= 0) "Added to" else "Withdrew from"} ${goal.name}.")
                onSuccess()
            }
        }
    }

    fun transferBetweenGoals(fromGoal: SavingsGoal, toGoal: SavingsGoal, amount: Double, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.transferBetweenGoals(currentUserId, fromGoal, toGoal, amount)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Transferred to ${toGoal.name}.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Transfer failed.") }
        }
    }

    fun deleteGoal(goal: SavingsGoal, onSuccess: () -> Unit = {}) {
        if (goal.id.isBlank()) return
        viewModelScope.launch {
            _isSaving.value = true
            repository.deleteSavingsGoal(currentUserId, goal.id).onSuccess {
                _snackbarMessages.tryEmit("Deleted goal ${goal.name}.")
                onSuccess()
            }
            _isSaving.value = false
        }
    }

    // --- Accounts & Net Worth ---
    fun saveAccount(existingId: String?, account: Account, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveAccount(currentUserId, existingId, account)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit(if (existingId.isNullOrBlank()) "Added ${account.name}." else "Updated ${account.name}.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to save account.") }
        }
    }

    fun deleteAccount(account: Account, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.deleteAccount(currentUserId, account.id).onSuccess {
                _snackbarMessages.tryEmit("Removed account ${account.name}.")
                onSuccess()
            }
            _isSaving.value = false
        }
    }

    fun payCreditCardBill(card: Account, bank: Account?, amount: Double, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.payCreditCardBill(currentUserId, card, bank, amount)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Paid ${card.name} bill & logged transfer.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Card payment failed.") }
        }
    }

    // --- Splits & IOUs ---
    fun addSplit(split: SplitIou, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addSplit(currentUserId, split)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Added split with ${split.who}.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to add split.") }
        }
    }

    fun saveGroupSettlementSplits(splits: List<SplitIou>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addSplitsBatch(currentUserId, splits)
            _isSaving.value = false
            res.onSuccess { n ->
                _snackbarMessages.tryEmit("Saved $n group settlements to Splits & IOUs.")
                onSuccess()
            }
        }
    }

    fun settleSplit(split: SplitIou, logToLedger: Boolean) {
        viewModelScope.launch {
            _isSaving.value = true
            val del = repository.deleteSplit(currentUserId, split.id)
            if (del.isSuccess && logToLedger) {
                val now = System.currentTimeMillis()
                val parts = FinTrackConstants.formatDateTimeParts(now)
                val isOwed = split.direction == "owed"
                repository.addTransaction(
                    currentUserId,
                    Transaction(
                        userId = currentUserId,
                        merchant = if (isOwed) "Settled by ${split.who}" else "Paid ${split.who}",
                        amount = split.amount,
                        category = if (isOwed) "Other income" else "Other",
                        paymentMethod = "UPI",
                        statusTag = if (isOwed) "Income" else "Cleared",
                        monthKey = parts.monthKey,
                        dateLabel = parts.dateLabel,
                        timeLabel = parts.timeLabel,
                        occurredAtMillis = now,
                        note = split.note ?: "Split settlement"
                    )
                )
            }
            _isSaving.value = false
            if (del.isSuccess) {
                _snackbarMessages.tryEmit("Settled with ${split.who}.")
            }
        }
    }

    // --- Auto-Rules ---
    fun addAutoRule(keyword: String, category: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.addAutoRule(currentUserId, keyword, category)
            _isSaving.value = false
            res.onSuccess {
                _snackbarMessages.tryEmit("Rule saved: \"$keyword\" → $category")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to add rule.") }
        }
    }

    fun deleteAutoRule(rule: AutoRule) {
        viewModelScope.launch {
            repository.deleteAutoRule(currentUserId, rule.id)
                .onSuccess { _snackbarMessages.tryEmit("Removed rule \"${rule.keyword}\".") }
        }
    }

    fun learnRulesFromHistory() {
        val txns = (transactionsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.entryType() == EntryType.EXPENSE && it.category != "Other" }
        val existingKws = autoRulesFlow.value.map { it.keyword.lowercase(Locale.US) }.toSet()
        val merchantToCat = txns.groupBy { it.merchant.trim().lowercase(Locale.US) }
            .filter { (k, v) -> k.length >= 3 && v.size >= 1 && k !in existingKws }
            .mapNotNull { (k, list) ->
                val dominantCat = list.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key
                val firstToken = k.split(Regex("[^a-z0-9]+")).firstOrNull { it.length >= 4 } ?: k.take(20)
                if (dominantCat != null && firstToken !in existingKws) firstToken to dominantCat else null
            }
            .distinctBy { it.first }
            .take(8)

        if (merchantToCat.isEmpty()) {
            _snackbarMessages.tryEmit("No new merchant patterns to learn right now.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            var added = 0
            merchantToCat.forEach { (kw, cat) ->
                if (repository.addAutoRule(currentUserId, kw, cat).isSuccess) added++
            }
            _isSaving.value = false
            _snackbarMessages.tryEmit("Learned $added smart categorization rules from your history.")
        }
    }

    fun applyAutoRulesToExisting() {
        val rules = autoRulesFlow.value
        if (rules.isEmpty()) {
            _snackbarMessages.tryEmit("Add or learn at least one auto-rule first.")
            return
        }
        val txns = (transactionsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.entryType() == EntryType.EXPENSE }
        val toUpdate = mutableMapOf<String, MutableList<String>>()
        txns.forEach { t ->
            val hay = "${t.merchant} ${t.note ?: ""}".lowercase(Locale.US)
            val matched = rules.firstOrNull { hay.contains(it.keyword.lowercase(Locale.US)) }
            if (matched != null && !matched.category.equals(t.category, ignoreCase = true)) {
                toUpdate.getOrPut(matched.category) { mutableListOf() }.add(t.id)
            }
        }
        if (toUpdate.isEmpty()) {
            _snackbarMessages.tryEmit("All existing entries already match your rules.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            var count = 0
            toUpdate.forEach { (cat, ids) ->
                repository.batchUpdateCategory(currentUserId, ids, cat).onSuccess { count += it }
            }
            _isSaving.value = false
            _snackbarMessages.tryEmit("Re-categorized $count entries using your auto-rules.")
        }
    }

    // --- Backup, Sample Data & Exports ---
    fun clearSampleData(onSuccess: () -> Unit = {}) {
        val currentTxns = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val sampleTxnIds = currentTxns.filter { it.isSampleEntry() }.map { it.id }
        val sampleBudgetIds = categoryBudgetsFlow.value.filter { it.isSampleEntry() }.map { it.id }
        val sampleGoalIds = savingsGoalsFlow.value.filter { it.isSampleEntry() }.map { it.id }
        val sampleAccountIds = accountsFlow.value.filter { it.isSampleEntry() }.map { it.id }
        val sampleSplitIds = splitsFlow.value.filter { it.isSampleEntry() }.map { it.id }

        if (sampleTxnIds.isEmpty() && sampleBudgetIds.isEmpty() && sampleGoalIds.isEmpty() &&
            sampleAccountIds.isEmpty() && sampleSplitIds.isEmpty()
        ) {
            _snackbarMessages.tryEmit("No sample data remaining.")
            onSuccess()
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.clearSampleData(
                userId = currentUserId,
                sampleTransactionIds = sampleTxnIds,
                sampleBudgetIds = sampleBudgetIds,
                sampleGoalIds = sampleGoalIds,
                sampleAccountIds = sampleAccountIds,
                sampleSplitIds = sampleSplitIds
            )
            _isSaving.value = false
            result.onSuccess { count ->
                _snackbarMessages.tryEmit("Cleared $count sample items. Your own data was kept.")
                onSuccess()
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Failed to clear sample data.") }
        }
    }

    fun restoreBackup(jsonText: String, replaceExisting: Boolean, onSuccess: (Int) -> Unit = {}) {
        val parsed = PlumbBackupCodec.importFromJson(jsonText, currentUserId)
        if (parsed.isFailure) {
            _snackbarMessages.tryEmit(parsed.exceptionOrNull()?.localizedMessage ?: "Invalid backup JSON.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.restoreBackupPayload(currentUserId, parsed.getOrThrow(), replaceExisting)
            _isSaving.value = false
            res.onSuccess { count ->
                _snackbarMessages.tryEmit("Restored $count items from JSON backup.")
                onSuccess(count)
            }.onFailure { _snackbarMessages.tryEmit(it.localizedMessage ?: "Backup restore failed.") }
        }
    }

    fun mergeParsedPayload(
        payload: ParsedBackupPayload,
        replaceExisting: Boolean = false,
        onComplete: (Result<Int>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.restoreBackupPayload(currentUserId, payload, replaceExisting)
            _isSaving.value = false
            onComplete(res)
        }
    }

    fun updateMonthlyBudgetLimit(newLimit: Double, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateMonthlyBudgetLimit(currentUserId, newLimit)
            _isSaving.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("Fallback budget updated.")
                onSuccess()
            }
        }
    }

    fun buildExportCsv(transactions: List<Transaction>, currencyCode: String = "INR"): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Time,Type,Merchant,Category,Payment Method,Amount ($currencyCode),Tax Tag,Reimbursable,Note")
        transactions.forEach { t ->
            val safeMerchant = t.merchant.replace("\"", "\"\"")
            val safeNote = (t.note ?: "").replace("\"", "\"\"")
            sb.appendLine(
                "\"${t.dateLabel}\",\"${t.timeLabel}\",\"${t.entryType().label}\",\"$safeMerchant\",\"${t.category}\",\"${t.paymentMethod}\",${String.format(Locale.US, "%.2f", t.amount)},\"${t.resolvedTaxTag() ?: ""}\",\"${t.reimbStatus ?: ""}\",\"$safeNote\""
            )
        }
        return sb.toString()
    }

    fun filterTransactionsForReport(data: FinTrackDashboardData, timeline: ReportTimeline): Pair<String, List<Transaction>> {
        val cur = data.pace.selectedMonthKey
        return when (timeline) {
            ReportTimeline.THIS_MONTH -> data.pace.monthLabel to data.monthTransactions
            ReportTimeline.LAST_3_MONTHS -> {
                val keys = setOf(cur, FinTrackConstants.shiftMonth(cur, -1), FinTrackConstants.shiftMonth(cur, -2))
                "Last 3 months" to data.allTransactions.filter { it.monthKey in keys }
            }
            ReportTimeline.LAST_6_MONTHS -> {
                val keys = (0..5).map { FinTrackConstants.shiftMonth(cur, -it) }.toSet()
                "Last 6 months" to data.allTransactions.filter { it.monthKey in keys }
            }
            ReportTimeline.INDIAN_FY -> {
                val (start, end) = IndiaFinanceEngine.currentIndianFyBounds()
                IndiaFinanceEngine.currentIndianFyLabel() to data.allTransactions.filter { it.monthKey in start..end }
            }
            ReportTimeline.ALL_TIME -> "All time" to data.allTransactions
        }
    }

    private fun buildDashboardData(
        profile: UserProfile,
        allTransactions: List<Transaction>,
        categoryBudgets: List<CategoryBudget>,
        savingsGoals: List<SavingsGoal>,
        accounts: List<Account>,
        splits: List<SplitIou>,
        autoRules: List<AutoRule>,
        filters: FilterInputs
    ): FinTrackDashboardData {
        val monthKey = filters.monthKey
        val monthTransactions = allTransactions.filter { it.monthKey == monthKey }
        val monthExpenses = monthTransactions.filter { it.entryType() == EntryType.EXPENSE }
        val monthIncomes = monthTransactions.filter { it.entryType() == EntryType.INCOME }
        val monthTransfers = monthTransactions.filter { it.entryType() == EntryType.TRANSFER }

        val totalSpent = monthExpenses.sumOf { it.amount }
        val totalIncome = monthIncomes.sumOf { it.amount }
        val totalTransfers = monthTransfers.sumOf { it.amount }
        val netAmount = totalIncome - totalSpent

        val categoryBudgetSum = categoryBudgets.sumOf { it.limitAmount }
        val plannedBudget = if (categoryBudgetSum > 0.0) categoryBudgetSum else profile.monthlyBudgetLimit.coerceAtLeast(1.0)

        val currentMonthKey = FinTrackConstants.currentMonthKey()
        val daysInMonth = FinTrackConstants.daysInMonth(monthKey)
        val isCurrentMonth = monthKey == currentMonthKey
        val isPastMonth = monthKey < currentMonthKey
        val isFutureMonth = monthKey > currentMonthKey

        val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)
        val elapsedDays = when {
            isPastMonth -> daysInMonth
            isFutureMonth -> 0
            else -> todayDay
        }
        val daysLeft = when {
            isPastMonth -> 0
            isFutureMonth -> daysInMonth
            else -> (daysInMonth - todayDay + 1).coerceAtLeast(1)
        }
        val evenPaceFraction = if (daysInMonth > 0) (elapsedDays.toFloat() / daysInMonth.toFloat()).coerceIn(0f, 1f) else 0f
        val plannedToDate = plannedBudget * evenPaceFraction
        val leftToSpend = plannedBudget - totalSpent
        val diffFromEvenPace = totalSpent - plannedToDate
        val budgetFraction = (totalSpent / plannedBudget).toFloat().coerceAtLeast(0f)
        val budgetPercent = (budgetFraction * 100f).roundToInt()

        val paceStatus = when {
            isPastMonth -> if (totalSpent <= plannedBudget) PaceStatus.ON_TRACK else PaceStatus.OVER
            isFutureMonth -> PaceStatus.ON_TRACK
            totalSpent > plannedBudget -> PaceStatus.OVER
            totalSpent > plannedToDate * 1.08 -> PaceStatus.AHEAD
            else -> PaceStatus.ON_TRACK
        }
        val statusHeadline = when {
            isPastMonth -> if (totalSpent <= plannedBudget) "Finished within budget" else "Finished over budget"
            isFutureMonth -> "Not started yet"
            paceStatus == PaceStatus.OVER -> "Over budget"
            paceStatus == PaceStatus.AHEAD -> "Spending faster than an even pace"
            else -> "On track"
        }
        val dailySafeAllowance = if (leftToSpend > 0.0 && daysLeft > 0) floor(leftToSpend / daysLeft) else 0.0

        val paceSummary = PaceSummary(
            selectedMonthKey = monthKey,
            monthLabel = FinTrackConstants.monthDisplayName(monthKey),
            plannedBudget = plannedBudget,
            totalSpent = totalSpent,
            totalIncome = totalIncome,
            totalTransfers = totalTransfers,
            netAmount = netAmount,
            leftToSpend = leftToSpend,
            budgetFraction = budgetFraction.coerceIn(0f, 1f),
            budgetPercent = budgetPercent,
            status = paceStatus,
            statusHeadline = statusHeadline,
            evenPaceFraction = evenPaceFraction,
            plannedToDate = plannedToDate,
            diffFromEvenPace = diffFromEvenPace,
            daysInMonth = daysInMonth,
            elapsedDays = elapsedDays,
            daysLeft = daysLeft,
            dailySafeAllowance = dailySafeAllowance,
            isCurrentMonth = isCurrentMonth,
            isPastMonth = isPastMonth,
            isFutureMonth = isFutureMonth
        )

        // Pulse insights (vs previous month, savings rate, daily avg)
        val prevMonthKey = FinTrackConstants.shiftMonth(monthKey, -1)
        val prevMonthSpent = allTransactions
            .filter { it.monthKey == prevMonthKey && it.entryType() == EntryType.EXPENSE }
            .sumOf { it.amount }
        val vsPrevPct = if (prevMonthSpent > 0.0) (((totalSpent - prevMonthSpent) / prevMonthSpent) * 100.0).roundToInt() else null
        val savingsRate = if (totalIncome > 0.0) (((totalIncome - totalSpent) / totalIncome) * 100.0).roundToInt().coerceIn(0, 100) else 0
        val dailyAvg = if (elapsedDays > 0) totalSpent / elapsedDays else 0.0
        val pulse = PulseInsights(vsPrevPct, prevMonthSpent, savingsRate, dailyAvg)

        // 6-Month Bar Chart
        val sixMonthBars = (5 downTo 0).map { offset ->
            val mk = FinTrackConstants.shiftMonth(monthKey, -offset)
            val mTxns = allTransactions.filter { it.monthKey == mk }
            MonthlyBarPoint(
                monthKey = mk,
                shortLabel = FinTrackConstants.shortMonthName(mk),
                income = mTxns.filter { it.entryType() == EntryType.INCOME }.sumOf { it.amount },
                spent = mTxns.filter { it.entryType() == EntryType.EXPENSE }.sumOf { it.amount },
                isSelected = mk == monthKey
            )
        }

        // Net Worth & Emergency Runway
        var totalAssets = 0.0
        var totalLiabilities = 0.0
        var liquidCash = 0.0
        accounts.forEach { a ->
            val kind = AccountKind.fromKey(a.kind)
            val bal = a.effectiveBalance()
            if (kind.isLiability) {
                totalLiabilities += abs(bal)
            } else {
                totalAssets += bal
                if (kind == AccountKind.BANK || kind == AccountKind.CASH) {
                    liquidCash += bal.coerceAtLeast(0.0)
                }
            }
        }
        val last3Keys = setOf(monthKey, FinTrackConstants.shiftMonth(monthKey, -1), FinTrackConstants.shiftMonth(monthKey, -2))
        val last3Expenses = allTransactions.filter { it.monthKey in last3Keys && it.entryType() == EntryType.EXPENSE }
        val burnMonths = last3Expenses.map { it.monthKey }.distinct().size.coerceAtLeast(1)
        val avgMonthlyBurn = (last3Expenses.sumOf { it.amount } / burnMonths).let { if (it > 0.0) it else plannedBudget }
        val netWorthSummary = NetWorthSummary(
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = totalAssets - totalLiabilities,
            liquidCash = liquidCash,
            avgMonthlyBurn = avgMonthlyBurn,
            investmentSummary = IndiaFinanceEngine.calcInvestmentSummary(accounts)
        )

        // Splits Summary
        val owedToYou = splits.filter { it.direction == "owed" }.sumOf { it.amount }
        val youOwe = splits.filter { it.direction == "owe" }.sumOf { it.amount }
        val splitsSummary = SplitsSummary(owedToYou, youOwe, owedToYou - youOwe)

        // 4-Pillar Financial Health Score (0-100: Savings /25, Budget /25, Goals /25, Runway /25)
        val savingsPts = ((savingsRate / 25.0) * 25.0).roundToInt().coerceIn(0, 25)
        val budgetDiscipline = ((1.0 - (totalSpent / plannedBudget).coerceIn(0.0, 1.4)) * 100.0 + 35.0).roundToInt().coerceIn(0, 100)
        val budgetPts = ((budgetDiscipline / 100.0) * 25.0).roundToInt().coerceIn(0, 25)
        val goalProgress = if (savingsGoals.isNotEmpty()) {
            val saved = savingsGoals.sumOf { it.savedAmount }
            val target = savingsGoals.sumOf { it.targetAmount }.coerceAtLeast(1.0)
            ((saved / target) * 100.0).roundToInt().coerceIn(0, 100)
        } else 50
        val goalPts = ((goalProgress / 100.0) * 25.0).roundToInt().coerceIn(0, 25)
        val runwayMonths = if (avgMonthlyBurn > 0.0) (liquidCash / avgMonthlyBurn) else 0.0
        val runwayPts = ((runwayMonths / 6.0) * 25.0).roundToInt().coerceIn(0, 25)
        val totalHealth = (savingsPts + budgetPts + goalPts + runwayPts).coerceIn(0, 100)
        val healthLabel = when {
            totalHealth >= 78 -> "Strong"
            totalHealth >= 55 -> "Steady"
            else -> "Needs focus"
        }
        val healthScore = HealthScoreSummary(
            totalScore = totalHealth,
            label = healthLabel,
            savingsPoints = savingsPts,
            budgetPoints = budgetPts,
            goalPoints = goalPts,
            runwayPoints = runwayPts,
            savingsRatePercent = savingsRate,
            budgetDisciplinePercent = budgetDiscipline,
            goalProgressPercent = goalProgress,
            runwayMonths = runwayMonths,
            dailySafeToSpend = dailySafeAllowance
        )

        // Category Breakdowns & Customizable 50/30/20 Mix
        val byCategory = monthExpenses.groupBy { it.category }
        val categoryBreakdowns = byCategory.map { (cat, list) ->
            val sum = list.sumOf { it.amount }
            CategoryBreakdown(cat, sum, if (totalSpent > 0.0) (sum / totalSpent).toFloat() else 0f, list.size)
        }.sortedByDescending { it.totalAmount }

        var needsAmt = 0.0
        var wantsAmt = 0.0
        byCategory.forEach { (cat, list) ->
            val sum = list.sumOf { it.amount }
            if (FinTrackConstants.NEEDS_CATEGORIES.any { it.equals(cat, ignoreCase = true) }) needsAmt += sum else wantsAmt += sum
        }
        val savedAmt = (totalIncome - totalSpent).coerceAtLeast(0.0)
        val mixTotal = needsAmt + wantsAmt + savedAmt
        val needsPct = if (mixTotal > 0.0) ((needsAmt / mixTotal) * 100.0).roundToInt() else 0
        val wantsPct = if (mixTotal > 0.0) ((wantsAmt / mixTotal) * 100.0).roundToInt() else 0
        val savedPct = if (mixTotal > 0.0) (100 - needsPct - wantsPct).coerceAtLeast(0) else 0
        val mix503020 = Mix503020Summary(
            needsAmount = needsAmt,
            wantsAmount = wantsAmt,
            savedAmount = savedAmt,
            needsPercent = needsPct,
            wantsPercent = wantsPct,
            savedPercent = savedPct,
            targetNeeds = profile.mixNeeds ?: 50,
            targetWants = profile.mixWants ?: 30,
            targetSaved = profile.mixSaved ?: 20,
            hasIncome = totalIncome > 0.0
        )

        // Cumulative Curve & Daily Heatmap
        val spentByDay = DoubleArray(daysInMonth + 1)
        val countByDay = IntArray(daysInMonth + 1)
        val cal = Calendar.getInstance()
        monthExpenses.forEach { txn ->
            cal.timeInMillis = txn.occurredAtMillis
            val d = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)
            spentByDay[d] += txn.amount
            countByDay[d] += 1
        }
        val curveLimit = elapsedDays.coerceAtLeast(if (totalSpent > 0.0) 1 else 0)
        var running = 0.0
        val cumulativeCurve = (1..curveLimit).map { d ->
            running += spentByDay[d]
            CumulativeSpendPoint(d, running, plannedBudget * (d.toDouble() / daysInMonth.toDouble()))
        }
        val maxDaySpend = spentByDay.maxOrNull()?.coerceAtLeast(100.0) ?: 100.0
        var noSpendDays = 0
        val heatmapLimit = if (isCurrentMonth) elapsedDays else daysInMonth
        val shortMonth = FinTrackConstants.shortMonthName(monthKey)
        val heatmapDays = (1..daysInMonth).map { d ->
            val amt = spentByDay[d]
            if (d <= heatmapLimit && amt == 0.0) noSpendDays++
            val level = if (amt <= 0.0) 0 else {
                val ratio = sqrt(amt / maxDaySpend)
                when {
                    ratio >= 0.75 -> 4
                    ratio >= 0.45 -> 3
                    ratio >= 0.20 -> 2
                    else -> 1
                }
            }
            HeatmapDayCell(d, "$shortMonth $d", amt, countByDay[d], level, isCurrentMonth && d == todayDay)
        }

        // Top Merchants
        val topMerchants = monthExpenses
            .groupBy { it.merchant.trim().lowercase(Locale.getDefault()) }
            .values
            .map { list -> TopMerchantSummary(list.first().merchant, list.sumOf { it.amount }, list.size) }
            .sortedByDescending { it.totalSpent }
            .take(5)

        // All Expense Categories (built-in + user custom)
        val allExpenseCategories = (FinTrackConstants.EXPENSE_CATEGORIES + profile.customCategories).distinct()

        // Category Budget Rows
        val budgetByCat = categoryBudgets.associateBy { it.category.lowercase(Locale.US) }
        val allBudgetCategories = linkedSetOf<String>().apply {
            addAll(allExpenseCategories)
            categoryBudgets.forEach { add(it.category) }
            byCategory.keys.forEach { add(it) }
        }
        val categoryBudgetRows = allBudgetCategories.map { cat ->
            val budgetDoc = budgetByCat[cat.lowercase(Locale.US)]
            val spent = byCategory.entries.firstOrNull { it.key.equals(cat, true) }?.value?.sumOf { it.amount } ?: 0.0
            CategoryBudgetRow(cat, spent, budgetDoc?.limitAmount, budgetDoc?.id)
        }.sortedWith(
            compareByDescending<CategoryBudgetRow> { (it.limitAmount ?: 0.0) > 0.0 }
                .thenByDescending { it.spent }
                .thenBy { it.category }
        )

        // Subscription & Recurring Radar (detect merchants appearing in 2+ distinct months)
        val trackedRecurringNames = allTransactions.filter { it.recurring }.map { it.merchant.trim().lowercase(Locale.US) }.toSet()
        val radar = allTransactions
            .filter { it.entryType() == EntryType.EXPENSE }
            .groupBy { it.merchant.trim().lowercase(Locale.US) }
            .values
            .mapNotNull { list ->
                val distinctMonths = list.map { it.monthKey }.distinct().size
                if (distinctMonths < 2) return@mapNotNull null
                val avg = list.sumOf { it.amount } / list.size
                val maxDev = list.maxOf { abs(it.amount - avg) / avg.coerceAtLeast(1.0) }
                if (maxDev > 0.35) return@mapNotNull null
                val first = list.first()
                RecurringCandidate(
                    merchant = first.merchant,
                    category = first.category,
                    avgAmount = avg,
                    monthsSeen = distinctMonths,
                    annualCost = avg * 12.0,
                    alreadyTracked = first.merchant.trim().lowercase(Locale.US) in trackedRecurringNames
                )
            }
            .sortedByDescending { it.annualCost }

        // Pending Reimbursement Claims
        val pendingClaims = allTransactions.filter { it.reimbStatus.equals("pending", true) }
        val pendingClaimsTotal = pendingClaims.sumOf { it.amount }

        // Indian FY Tax Summary (Apr–Mar)
        val (fyStart, fyEnd) = IndiaFinanceEngine.currentIndianFyBounds()
        val fyTxns = allTransactions.filter { it.monthKey in fyStart..fyEnd }
        var fy80C = 0.0
        var fy80D = 0.0
        var fyNps = 0.0
        var fyHra = 0.0
        var fyBiz = 0.0
        fyTxns.filter { it.entryType() == EntryType.EXPENSE }.forEach { t ->
            when (t.resolvedTaxTag()?.uppercase(Locale.US)) {
                "80C" -> fy80C += t.amount
                "80D" -> fy80D += t.amount
                "NPS" -> fyNps += t.amount
                "HRA" -> fyHra += t.amount
                "BUSINESS" -> fyBiz += t.amount
            }
        }
        val fyIncomeMonths = fyTxns.filter { it.entryType() == EntryType.INCOME }.map { it.monthKey }.distinct().size
        val fyIncomeSum = fyTxns.filter { it.entryType() == EntryType.INCOME }.sumOf { it.amount }
        val estAnnualIncome = when {
            fyIncomeMonths >= 6 -> fyIncomeSum
            fyIncomeMonths > 0 -> (fyIncomeSum / fyIncomeMonths) * 12.0
            totalIncome > 0.0 -> totalIncome * 12.0
            else -> 1_200_000.0
        }
        val fyTaxSummary = FyTaxSummary(
            fyLabel = IndiaFinanceEngine.currentIndianFyLabel(),
            sec80C = fy80C,
            sec80D = fy80D,
            nps = fyNps,
            hra = fyHra,
            business = fyBiz,
            estimatedAnnualIncome = estAnnualIncome
        )

        // Activity Filtering & Grouping
        val basePool = if (filters.scope == ActivityScope.ALL_MONTHS) allTransactions else monthTransactions
        val qLow = filters.query.trim().lowercase(Locale.getDefault())
        val filtered = basePool.filter { txn ->
            val matchesQuery = qLow.isEmpty() ||
                txn.merchant.lowercase(Locale.getDefault()).contains(qLow) ||
                txn.category.lowercase(Locale.getDefault()).contains(qLow) ||
                txn.paymentMethod.lowercase(Locale.getDefault()).contains(qLow) ||
                txn.statusTag.lowercase(Locale.getDefault()).contains(qLow) ||
                (txn.taxTag?.lowercase(Locale.getDefault())?.contains(qLow) == true) ||
                (txn.note?.lowercase(Locale.getDefault())?.contains(qLow) == true) ||
                formatAmount(txn.amount).contains(qLow)

            val matchesType = when (filters.typeFilter) {
                ActivityTypeFilter.ALL -> true
                ActivityTypeFilter.EXPENSE -> txn.entryType() == EntryType.EXPENSE
                ActivityTypeFilter.INCOME -> txn.entryType() == EntryType.INCOME
                ActivityTypeFilter.TRANSFER -> txn.entryType() == EntryType.TRANSFER
                ActivityTypeFilter.TAX_TAGGED -> txn.taxDeductible || !txn.taxTag.isNullOrBlank()
                ActivityTypeFilter.REIMBURSABLE -> !txn.reimbStatus.isNullOrBlank()
            }

            val matchesCat = filters.categoryFilter == null || txn.category.equals(filters.categoryFilter, true)
            matchesQuery && matchesType && matchesCat
        }

        val sorted = when (filters.sortOption) {
            SortOption.NEWEST_FIRST -> filtered.sortedByDescending { it.occurredAtMillis }
            SortOption.OLDEST_FIRST -> filtered.sortedBy { it.occurredAtMillis }
            SortOption.LARGEST_FIRST -> filtered.sortedByDescending { it.amount }
        }

        val grouped = sorted.groupBy { it.dateLabel }.map { (label, items) ->
            TransactionDateGroup(
                dateLabel = label,
                transactions = items,
                daySpentTotal = items.filter { it.entryType() == EntryType.EXPENSE }.sumOf { it.amount },
                isToday = label.startsWith("Today", ignoreCase = true)
            )
        }

        val recurringList = allTransactions
            .filter { it.recurring }
            .distinctBy { it.merchant.lowercase(Locale.US) }
            .sortedByDescending { it.amount }

        val dynamicMonths = linkedMapOf<String, String>()
        dynamicMonths[currentMonthKey] = FinTrackConstants.monthDisplayName(currentMonthKey)
        dynamicMonths[monthKey] = FinTrackConstants.monthDisplayName(monthKey)
        allTransactions.map { it.monthKey }.distinct().forEach { key ->
            dynamicMonths[key] = FinTrackConstants.monthDisplayName(key)
        }
        val orderedMonths = dynamicMonths.entries.sortedByDescending { it.key }.map { it.key to it.value }

        return FinTrackDashboardData(
            profile = profile,
            allTransactions = allTransactions,
            monthTransactions = monthTransactions,
            filteredTransactions = sorted,
            groupedFeed = grouped,
            pace = paceSummary,
            pulse = pulse,
            sixMonthBars = sixMonthBars,
            healthScore = healthScore,
            mix503020 = mix503020,
            categoryBreakdowns = categoryBreakdowns,
            cumulativeCurve = cumulativeCurve,
            heatmapDays = heatmapDays,
            heatmapFirstDayOffset = FinTrackConstants.firstDayOfWeekMondayZero(monthKey),
            noSpendDaysCount = noSpendDays,
            topMerchants = topMerchants,
            categoryBudgetRows = categoryBudgetRows,
            savingsGoals = savingsGoals.sortedByDescending { it.targetAmount },
            recurringTransactions = recurringList,
            subscriptionRadar = radar,
            accounts = accounts.sortedBy { AccountKind.fromKey(it.kind).ordinal },
            netWorth = netWorthSummary,
            splits = splits,
            splitsSummary = splitsSummary,
            autoRules = autoRules.sortedBy { it.keyword },
            pendingClaims = pendingClaims,
            pendingClaimsTotal = pendingClaimsTotal,
            fyTaxSummary = fyTaxSummary,
            allExpenseCategories = allExpenseCategories,
            searchQuery = filters.query,
            activityScope = filters.scope,
            activityTypeFilter = filters.typeFilter,
            selectedCategoryFilter = filters.categoryFilter,
            sortOption = filters.sortOption,
            sampleTransactionCount = allTransactions.count { it.isSampleEntry() },
            sampleBudgetCount = categoryBudgets.count { it.isSampleEntry() },
            sampleGoalCount = savingsGoals.count { it.isSampleEntry() },
            sampleAccountCount = accounts.count { it.isSampleEntry() },
            sampleSplitCount = splits.count { it.isSampleEntry() },
            availableMonthOptions = orderedMonths
        )
    }

    companion object {
        private const val TAG = "PlumbVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        private const val KEY_SELECTED_MONTH = "plumb_selected_month"
        private const val KEY_AUTO_SYNCED_MONTH = "plumb_auto_synced_month"
        private const val KEY_INITIALIZED_PROFILE = "plumb_initialized_profile"
        private const val KEY_THEME_PREF = "plumb_theme_pref"
        private const val KEY_BACKGROUND_STYLE = "plumb_background_style"
        private const val KEY_CARD_SURFACE = "plumb_card_surface"
        private const val KEY_ACCENT_ID = "plumb_accent_id"
        private const val KEY_CUSTOM_ACCENT_HEX = "plumb_custom_accent_hex"
        private const val KEY_PRIVACY_BLUR = "plumb_privacy_blur"
        private const val KEY_SEARCH_QUERY = "plumb_search_query"
        private const val KEY_ACTIVITY_SCOPE = "plumb_activity_scope"
        private const val KEY_ACTIVITY_TYPE = "plumb_activity_type"
        private const val KEY_CATEGORY_FILTER = "plumb_category_filter"
        private const val KEY_SORT_OPTION = "plumb_sort_option"

        fun formatAmount(amount: Double, useIndianGrouping: Boolean = true): String {
            val safe = if (amount.isNaN() || amount.isInfinite()) 0L else kotlin.math.round(abs(amount)).toLong()
            if (!useIndianGrouping) {
                return String.format(Locale.US, "%,d", safe)
            }
            val digits = safe.toString()
            if (digits.length <= 3) return digits
            val lastThree = digits.substring(digits.length - 3)
            val rest = digits.substring(0, digits.length - 3)
            val groupedRest = StringBuilder()
            var count = 0
            for (i in rest.length - 1 downTo 0) {
                groupedRest.append(rest[i])
                count++
                if (count == 2 && i != 0) {
                    groupedRest.append(',')
                    count = 0
                }
            }
            return "${groupedRest.reverse()},$lastThree"
        }
    }
}
