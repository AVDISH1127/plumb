package com.example.data

import com.example.domain.ParsedBackupPayload
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeTransactions(userId: String): Flow<List<Transaction>>
    fun observeCategoryBudgets(userId: String): Flow<List<CategoryBudget>>
    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>>
    fun observeAccounts(userId: String): Flow<List<Account>>
    fun observeSplits(userId: String): Flow<List<SplitIou>>
    fun observeAutoRules(userId: String): Flow<List<AutoRule>>

    suspend fun ensureProfileAndSeedOnce(
        userId: String,
        displayName: String,
        email: String?
    ): Result<Unit>

    suspend fun updateUserPreferences(
        userId: String,
        monthlyBudgetLimit: Double? = null,
        currencySymbol: String? = null,
        currencyCode: String? = null,
        languageCode: String? = null,
        accentId: String? = null,
        upiId: String? = null,
        mixNeeds: Int? = null,
        mixWants: Int? = null,
        mixSaved: Int? = null,
        customCategories: List<String>? = null
    ): Result<Unit>

    suspend fun updateMonthlyBudgetLimit(userId: String, newLimit: Double): Result<Unit>

    suspend fun upsertCategoryBudget(
        userId: String,
        existingBudgetId: String?,
        category: String,
        limitAmount: Double
    ): Result<Unit>

    suspend fun deleteCategoryBudget(userId: String, budgetId: String): Result<Unit>

    suspend fun addSavingsGoal(userId: String, goal: SavingsGoal): Result<Unit>
    suspend fun updateSavingsGoal(userId: String, goalId: String, goal: SavingsGoal): Result<Unit>
    suspend fun updateSavingsGoalAmount(userId: String, goalId: String, newSavedAmount: Double): Result<Unit>
    suspend fun transferBetweenGoals(userId: String, fromGoal: SavingsGoal, toGoal: SavingsGoal, amount: Double): Result<Unit>
    suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit>

    suspend fun saveAccount(userId: String, existingId: String?, account: Account): Result<Unit>
    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit>
    suspend fun payCreditCardBill(
        userId: String,
        cardAccount: Account,
        fromBankAccount: Account?,
        payAmount: Double
    ): Result<Unit>

    suspend fun addSplit(userId: String, split: SplitIou): Result<Unit>
    suspend fun addSplitsBatch(userId: String, splits: List<SplitIou>): Result<Int>
    suspend fun deleteSplit(userId: String, splitId: String): Result<Unit>

    suspend fun addAutoRule(userId: String, keyword: String, category: String): Result<Unit>
    suspend fun deleteAutoRule(userId: String, ruleId: String): Result<Unit>

    suspend fun addTransaction(userId: String, transaction: Transaction): Result<Unit>
    suspend fun addTransactionsBatch(userId: String, transactions: List<Transaction>): Result<Int>
    suspend fun updateTransaction(userId: String, transactionId: String, updated: Transaction): Result<Unit>
    suspend fun toggleTaxDeductible(
        userId: String,
        transactionId: String,
        taxDeductible: Boolean,
        statusTag: String,
        taxTag: String? = null
    ): Result<Unit>
    suspend fun updateReimbStatus(userId: String, transactionIds: List<String>, newStatus: String): Result<Int>
    suspend fun batchUpdateCategory(userId: String, transactionIds: List<String>, newCategory: String): Result<Int>
    suspend fun batchDeleteTransactions(userId: String, transactionIds: List<String>): Result<Int>
    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit>

    suspend fun clearSampleData(
        userId: String,
        sampleTransactionIds: List<String>,
        sampleBudgetIds: List<String>,
        sampleGoalIds: List<String>,
        sampleAccountIds: List<String> = emptyList(),
        sampleSplitIds: List<String> = emptyList()
    ): Result<Int>

    suspend fun restoreBackupPayload(
        userId: String,
        payload: ParsedBackupPayload,
        replaceExisting: Boolean
    ): Result<Int>
}
