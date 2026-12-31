package com.example.data

import android.content.Context
import com.example.domain.ParsedBackupPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * Fully local, persistent on-device repository for Guest Mode.
 * Never calls Firestore or Firebase anonymous auth, keeping guest usage 100% private and offline-capable.
 */
class LocalGuestRepository(context: Context) : LedgerRepository {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val profileFlow = MutableStateFlow<UserProfile?>(null)
    private val transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    private val budgetsFlow = MutableStateFlow<List<CategoryBudget>>(emptyList())
    private val goalsFlow = MutableStateFlow<List<SavingsGoal>>(emptyList())
    private val accountsFlow = MutableStateFlow<List<Account>>(emptyList())
    private val splitsFlow = MutableStateFlow<List<SplitIou>>(emptyList())
    private val rulesFlow = MutableStateFlow<List<AutoRule>>(emptyList())

    init {
        loadFromPrefs()
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow.asStateFlow()
    override fun observeTransactions(userId: String): Flow<List<Transaction>> = transactionsFlow.asStateFlow()
    override fun observeCategoryBudgets(userId: String): Flow<List<CategoryBudget>> = budgetsFlow.asStateFlow()
    override fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = goalsFlow.asStateFlow()
    override fun observeAccounts(userId: String): Flow<List<Account>> = accountsFlow.asStateFlow()
    override fun observeSplits(userId: String): Flow<List<SplitIou>> = splitsFlow.asStateFlow()
    override fun observeAutoRules(userId: String): Flow<List<AutoRule>> = rulesFlow.asStateFlow()

    override suspend fun ensureProfileAndSeedOnce(
        userId: String,
        displayName: String,
        email: String?
    ): Result<Unit> = synchronized(lock) {
        if (profileFlow.value != null) return Result.success(Unit)
        val profile = UserProfile(
            userId = userId,
            displayName = displayName.trim().ifBlank { "Guest" }.take(80),
            email = email,
            monthlyBudgetLimit = 42000.0,
            currencySymbol = "₹",
            currencyCode = "INR",
            languageCode = "en",
            accentId = "teal",
            mixNeeds = 50,
            mixWants = 30,
            mixSaved = 20,
            seededDemoData = true
        )
        profileFlow.value = profile
        transactionsFlow.value = FinTrackConstants.buildInitialSeedTransactions(userId).mapIndexed { index, seed ->
            seed.copy(id = "${FinTrackConstants.SEED_TXN_PREFIX}${index + 1}")
        }.sortedByDescending { it.occurredAtMillis }
        budgetsFlow.value = FinTrackConstants.buildInitialCategoryBudgets(userId)
        goalsFlow.value = FinTrackConstants.buildInitialSavingsGoals(userId)
        accountsFlow.value = FinTrackConstants.buildInitialAccounts(userId)
        splitsFlow.value = FinTrackConstants.buildInitialSplits(userId)
        rulesFlow.value = emptyList()
        persistLocked()
        Result.success(Unit)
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
    ): Result<Unit> = synchronized(lock) {
        val current = profileFlow.value ?: UserProfile(userId = userId, displayName = "Guest")
        profileFlow.value = current.copy(
            monthlyBudgetLimit = monthlyBudgetLimit?.coerceIn(1.0, 10_000_000.0) ?: current.monthlyBudgetLimit,
            currencySymbol = currencySymbol?.take(5) ?: current.currencySymbol,
            currencyCode = currencyCode?.take(6) ?: current.currencyCode,
            languageCode = languageCode?.take(10) ?: current.languageCode,
            accentId = accentId?.take(30) ?: current.accentId,
            upiId = upiId?.trim()?.take(100) ?: current.upiId,
            mixNeeds = if (mixNeeds != null && mixWants != null && mixSaved != null) mixNeeds.coerceIn(0, 100) else current.mixNeeds,
            mixWants = if (mixNeeds != null && mixWants != null && mixSaved != null) mixWants.coerceIn(0, 100) else current.mixWants,
            mixSaved = if (mixNeeds != null && mixWants != null && mixSaved != null) mixSaved.coerceIn(0, 100) else current.mixSaved,
            customCategories = customCategories?.distinct()?.take(40) ?: current.customCategories
        )
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun updateMonthlyBudgetLimit(userId: String, newLimit: Double): Result<Unit> =
        updateUserPreferences(userId, monthlyBudgetLimit = newLimit)

    override suspend fun upsertCategoryBudget(
        userId: String,
        existingBudgetId: String?,
        category: String,
        limitAmount: Double
    ): Result<Unit> = synchronized(lock) {
        val cleanCategory = category.trim().take(40)
        if (cleanCategory.isEmpty() || limitAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Invalid category budget."))
        }
        val docId = existingBudgetId?.takeIf { it.isNotBlank() } ?: FinTrackConstants.categoryBudgetDocId(cleanCategory)
        val item = CategoryBudget(id = docId, userId = userId, category = cleanCategory, limitAmount = limitAmount)
        budgetsFlow.value = budgetsFlow.value
            .filterNot { it.id == docId || it.category.equals(cleanCategory, ignoreCase = true) } + item
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun deleteCategoryBudget(userId: String, budgetId: String): Result<Unit> = synchronized(lock) {
        budgetsFlow.value = budgetsFlow.value.filterNot { it.id == budgetId }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun addSavingsGoal(userId: String, goal: SavingsGoal): Result<Unit> = synchronized(lock) {
        val created = goal.copy(id = newId("goal"), userId = userId)
        goalsFlow.value = goalsFlow.value + created
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun updateSavingsGoal(userId: String, goalId: String, goal: SavingsGoal): Result<Unit> = synchronized(lock) {
        goalsFlow.value = goalsFlow.value.map {
            if (it.id == goalId) goal.copy(id = goalId, userId = userId) else it
        }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun updateSavingsGoalAmount(userId: String, goalId: String, newSavedAmount: Double): Result<Unit> = synchronized(lock) {
        val safe = newSavedAmount.coerceIn(0.0, 100_000_000.0)
        goalsFlow.value = goalsFlow.value.map { if (it.id == goalId) it.copy(savedAmount = safe) else it }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun transferBetweenGoals(
        userId: String,
        fromGoal: SavingsGoal,
        toGoal: SavingsGoal,
        amount: Double
    ): Result<Unit> = synchronized(lock) {
        if (amount <= 0.0 || amount > fromGoal.savedAmount) {
            return Result.failure(IllegalArgumentException("Invalid transfer amount."))
        }
        goalsFlow.value = goalsFlow.value.map { g ->
            when (g.id) {
                fromGoal.id -> g.copy(savedAmount = (g.savedAmount - amount).coerceAtLeast(0.0))
                toGoal.id -> g.copy(savedAmount = g.savedAmount + amount)
                else -> g
            }
        }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> = synchronized(lock) {
        goalsFlow.value = goalsFlow.value.filterNot { it.id == goalId }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun saveAccount(userId: String, existingId: String?, account: Account): Result<Unit> = synchronized(lock) {
        val id = existingId?.takeIf { it.isNotBlank() } ?: newId("acc")
        val saved = account.copy(id = id, userId = userId)
        accountsFlow.value = accountsFlow.value.filterNot { it.id == id } + saved
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> = synchronized(lock) {
        accountsFlow.value = accountsFlow.value.filterNot { it.id == accountId }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun payCreditCardBill(
        userId: String,
        cardAccount: Account,
        fromBankAccount: Account?,
        payAmount: Double
    ): Result<Unit> = synchronized(lock) {
        if (payAmount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be positive."))
        accountsFlow.value = accountsFlow.value.map { a ->
            when (a.id) {
                cardAccount.id -> a.copy(balance = (a.balance - payAmount).coerceAtLeast(0.0))
                fromBankAccount?.id -> a.copy(balance = a.balance - payAmount)
                else -> a
            }
        }
        val now = System.currentTimeMillis()
        val parts = FinTrackConstants.formatDateTimeParts(now)
        val transferTxn = Transaction(
            id = newId("tx"),
            userId = userId,
            merchant = "${cardAccount.name} Bill Payment",
            amount = payAmount,
            category = "Transfer",
            paymentMethod = fromBankAccount?.name ?: "Bank Transfer",
            statusTag = "Transfer",
            monthKey = parts.monthKey,
            dateLabel = parts.dateLabel,
            timeLabel = parts.timeLabel,
            occurredAtMillis = now,
            fromAccountId = fromBankAccount?.id,
            toAccountId = cardAccount.id,
            note = "Credit card bill settlement"
        )
        transactionsFlow.value = (listOf(transferTxn) + transactionsFlow.value).sortedByDescending { it.occurredAtMillis }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun addSplit(userId: String, split: SplitIou): Result<Unit> = synchronized(lock) {
        val created = split.copy(id = newId("sp"), userId = userId)
        splitsFlow.value = splitsFlow.value + created
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun addSplitsBatch(userId: String, splits: List<SplitIou>): Result<Int> = synchronized(lock) {
        val valid = splits.filter { it.who.trim().isNotEmpty() && it.amount > 0.0 }
            .map { it.copy(id = newId("sp"), userId = userId) }
        splitsFlow.value = splitsFlow.value + valid
        persistLocked()
        Result.success(valid.size)
    }

    override suspend fun deleteSplit(userId: String, splitId: String): Result<Unit> = synchronized(lock) {
        splitsFlow.value = splitsFlow.value.filterNot { it.id == splitId }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun addAutoRule(userId: String, keyword: String, category: String): Result<Unit> = synchronized(lock) {
        val cleanKw = keyword.trim().lowercase(Locale.US).take(80)
        val cleanCat = category.trim().take(40)
        if (cleanKw.isEmpty() || cleanCat.isEmpty()) return Result.failure(IllegalArgumentException("Invalid rule."))
        val docId = "rule_" + cleanKw.replace(Regex("[^a-z0-9]+"), "_").trim('_').take(50).ifBlank { "kw" }
        val item = AutoRule(id = docId, userId = userId, keyword = cleanKw, category = cleanCat)
        rulesFlow.value = rulesFlow.value.filterNot { it.id == docId || it.keyword == cleanKw } + item
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun deleteAutoRule(userId: String, ruleId: String): Result<Unit> = synchronized(lock) {
        rulesFlow.value = rulesFlow.value.filterNot { it.id == ruleId }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun addTransaction(userId: String, transaction: Transaction): Result<Unit> = synchronized(lock) {
        val created = transaction.copy(id = newId("tx"), userId = userId)
        transactionsFlow.value = (listOf(created) + transactionsFlow.value).sortedByDescending { it.occurredAtMillis }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun addTransactionsBatch(userId: String, transactions: List<Transaction>): Result<Int> = synchronized(lock) {
        val created = transactions.map { it.copy(id = newId("tx"), userId = userId) }
        transactionsFlow.value = (created + transactionsFlow.value).sortedByDescending { it.occurredAtMillis }
        persistLocked()
        Result.success(created.size)
    }

    override suspend fun updateTransaction(userId: String, transactionId: String, updated: Transaction): Result<Unit> = synchronized(lock) {
        transactionsFlow.value = transactionsFlow.value.map {
            if (it.id == transactionId) updated.copy(id = transactionId, userId = userId) else it
        }.sortedByDescending { it.occurredAtMillis }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun toggleTaxDeductible(
        userId: String,
        transactionId: String,
        taxDeductible: Boolean,
        statusTag: String,
        taxTag: String?
    ): Result<Unit> = synchronized(lock) {
        transactionsFlow.value = transactionsFlow.value.map {
            if (it.id == transactionId) {
                it.copy(
                    taxDeductible = taxDeductible,
                    statusTag = statusTag.trim().take(30),
                    taxTag = taxTag?.takeIf { t -> t.isNotBlank() }
                )
            } else it
        }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun updateReimbStatus(userId: String, transactionIds: List<String>, newStatus: String): Result<Int> = synchronized(lock) {
        val idSet = transactionIds.toSet()
        transactionsFlow.value = transactionsFlow.value.map {
            if (it.id in idSet) it.copy(reimbStatus = newStatus.take(20)) else it
        }
        persistLocked()
        Result.success(idSet.size)
    }

    override suspend fun batchUpdateCategory(userId: String, transactionIds: List<String>, newCategory: String): Result<Int> = synchronized(lock) {
        val idSet = transactionIds.toSet()
        val clean = newCategory.trim().take(40)
        transactionsFlow.value = transactionsFlow.value.map {
            if (it.id in idSet) it.copy(category = clean) else it
        }
        persistLocked()
        Result.success(idSet.size)
    }

    override suspend fun batchDeleteTransactions(userId: String, transactionIds: List<String>): Result<Int> = synchronized(lock) {
        val idSet = transactionIds.toSet()
        val before = transactionsFlow.value.size
        transactionsFlow.value = transactionsFlow.value.filterNot { it.id in idSet }
        persistLocked()
        Result.success(before - transactionsFlow.value.size)
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> = synchronized(lock) {
        transactionsFlow.value = transactionsFlow.value.filterNot { it.id == transactionId }
        persistLocked()
        Result.success(Unit)
    }

    override suspend fun clearSampleData(
        userId: String,
        sampleTransactionIds: List<String>,
        sampleBudgetIds: List<String>,
        sampleGoalIds: List<String>,
        sampleAccountIds: List<String>,
        sampleSplitIds: List<String>
    ): Result<Int> = synchronized(lock) {
        val txIds = sampleTransactionIds.filter { it.startsWith(FinTrackConstants.SEED_TXN_PREFIX) }.toSet()
        val budIds = sampleBudgetIds.filter { it.startsWith(FinTrackConstants.SEED_BUDGET_PREFIX) }.toSet()
        val gIds = sampleGoalIds.filter { it.startsWith(FinTrackConstants.SEED_GOAL_PREFIX) }.toSet()
        val accIds = sampleAccountIds.filter { it.startsWith(FinTrackConstants.SEED_ACCOUNT_PREFIX) }.toSet()
        val spIds = sampleSplitIds.filter { it.startsWith(FinTrackConstants.SEED_SPLIT_PREFIX) }.toSet()

        val removed =
            transactionsFlow.value.count { it.id in txIds } +
            budgetsFlow.value.count { it.id in budIds } +
            goalsFlow.value.count { it.id in gIds } +
            accountsFlow.value.count { it.id in accIds } +
            splitsFlow.value.count { it.id in spIds }

        transactionsFlow.value = transactionsFlow.value.filterNot { it.id in txIds }
        budgetsFlow.value = budgetsFlow.value.filterNot { it.id in budIds }
        goalsFlow.value = goalsFlow.value.filterNot { it.id in gIds }
        accountsFlow.value = accountsFlow.value.filterNot { it.id in accIds }
        splitsFlow.value = splitsFlow.value.filterNot { it.id in spIds }
        persistLocked()
        Result.success(removed)
    }

    override suspend fun restoreBackupPayload(
        userId: String,
        payload: ParsedBackupPayload,
        replaceExisting: Boolean
    ): Result<Int> = synchronized(lock) {
        if (replaceExisting) {
            transactionsFlow.value = emptyList()
            budgetsFlow.value = emptyList()
            goalsFlow.value = emptyList()
            accountsFlow.value = emptyList()
            splitsFlow.value = emptyList()
            rulesFlow.value = emptyList()
        }
        val newTx = payload.transactions.map { it.copy(id = newId("tx"), userId = userId) }
        transactionsFlow.value = (newTx + transactionsFlow.value).sortedByDescending { it.occurredAtMillis }

        val budMap = budgetsFlow.value.associateBy { it.category.lowercase(Locale.US) }.toMutableMap()
        payload.budgets.forEach { b ->
            val id = FinTrackConstants.categoryBudgetDocId(b.category)
            budMap[b.category.lowercase(Locale.US)] = b.copy(id = id, userId = userId)
        }
        budgetsFlow.value = budMap.values.toList()

        val newGoals = payload.goals.map { it.copy(id = newId("goal"), userId = userId) }
        goalsFlow.value = goalsFlow.value + newGoals

        val newAccts = payload.accounts.map { it.copy(id = newId("acc"), userId = userId) }
        accountsFlow.value = accountsFlow.value + newAccts

        val newSplits = payload.splits.map { it.copy(id = newId("sp"), userId = userId) }
        splitsFlow.value = splitsFlow.value + newSplits

        val ruleMap = rulesFlow.value.associateBy { it.keyword.lowercase(Locale.US) }.toMutableMap()
        payload.autoRules.forEach { r ->
            val kw = r.keyword.trim().lowercase(Locale.US)
            ruleMap[kw] = r.copy(id = "rule_${kw.hashCode()}", userId = userId, keyword = kw)
        }
        rulesFlow.value = ruleMap.values.toList()

        val curProfile = profileFlow.value ?: UserProfile(userId = userId, displayName = "Guest")
        profileFlow.value = curProfile.copy(
            currencySymbol = payload.currencySymbol ?: curProfile.currencySymbol,
            currencyCode = payload.currencyCode ?: curProfile.currencyCode,
            languageCode = payload.languageCode ?: curProfile.languageCode,
            upiId = payload.upiId ?: curProfile.upiId
        )
        persistLocked()
        Result.success(payload.totalItemCount)
    }

    // --- Serialization ---

    private fun persistLocked() {
        val root = JSONObject()
        profileFlow.value?.let { p ->
            root.put(
                "profile",
                JSONObject().apply {
                    put("userId", p.userId)
                    put("displayName", p.displayName)
                    put("email", p.email ?: "")
                    put("monthlyBudgetLimit", p.monthlyBudgetLimit)
                    put("currencySymbol", p.currencySymbol)
                    put("currencyCode", p.currencyCode ?: "INR")
                    put("languageCode", p.languageCode ?: "en")
                    put("accentId", p.accentId ?: "teal")
                    put("upiId", p.upiId ?: "")
                    put("mixNeeds", p.mixNeeds ?: 50)
                    put("mixWants", p.mixWants ?: 30)
                    put("mixSaved", p.mixSaved ?: 20)
                    put("seededDemoData", p.seededDemoData)
                    put("customCategories", JSONArray(p.customCategories))
                }
            )
        }
        root.put(
            "transactions",
            JSONArray().apply {
                transactionsFlow.value.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("id", t.id)
                            put("userId", t.userId)
                            put("merchant", t.merchant)
                            put("amount", t.amount)
                            put("category", t.category)
                            put("paymentMethod", t.paymentMethod)
                            put("statusTag", t.statusTag)
                            put("monthKey", t.monthKey)
                            put("dateLabel", t.dateLabel)
                            put("timeLabel", t.timeLabel)
                            put("occurredAtMillis", t.occurredAtMillis)
                            put("taxDeductible", t.taxDeductible)
                            put("recurring", t.recurring)
                            put("note", t.note ?: "")
                            put("taxTag", t.taxTag ?: "")
                            put("reimbStatus", t.reimbStatus ?: "")
                            put("fromAccountId", t.fromAccountId ?: "")
                            put("toAccountId", t.toAccountId ?: "")
                            put("refNumber", t.refNumber ?: "")
                            if (!t.importSource.isNullOrBlank()) put("importSource", t.importSource)
                            t.importPage?.let { put("importPage", it) }
                            t.importRowIndex?.let { put("importRowIndex", it) }
                            if (!t.importRawLine.isNullOrBlank()) put("importRawLine", t.importRawLine)
                        }
                    )
                }
            }
        )
        root.put(
            "budgets",
            JSONArray().apply {
                budgetsFlow.value.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("userId", b.userId)
                            put("category", b.category)
                            put("limitAmount", b.limitAmount)
                        }
                    )
                }
            }
        )
        root.put(
            "goals",
            JSONArray().apply {
                goalsFlow.value.forEach { g ->
                    put(
                        JSONObject().apply {
                            put("id", g.id)
                            put("userId", g.userId)
                            put("name", g.name)
                            put("targetAmount", g.targetAmount)
                            put("savedAmount", g.savedAmount)
                            put("deadline", g.deadline ?: "")
                            put("monthlyTarget", g.monthlyTarget ?: 0.0)
                        }
                    )
                }
            }
        )
        root.put(
            "accounts",
            JSONArray().apply {
                accountsFlow.value.forEach { a ->
                    put(
                        JSONObject().apply {
                            put("id", a.id)
                            put("userId", a.userId)
                            put("name", a.name)
                            put("kind", a.kind)
                            put("balance", a.balance)
                            put("creditLimit", a.creditLimit ?: 0.0)
                            put("stmtDay", a.stmtDay ?: 0)
                            put("dueDay", a.dueDay ?: 0)
                            put("subkind", a.subkind ?: "")
                            put("interestRate", a.interestRate ?: 0.0)
                            put("maturityDate", a.maturityDate ?: "")
                            put("grams", a.grams ?: 0.0)
                            put("ratePerGram", a.ratePerGram ?: 0.0)
                        }
                    )
                }
            }
        )
        root.put(
            "splits",
            JSONArray().apply {
                splitsFlow.value.forEach { s ->
                    put(
                        JSONObject().apply {
                            put("id", s.id)
                            put("userId", s.userId)
                            put("who", s.who)
                            put("direction", s.direction)
                            put("amount", s.amount)
                            put("dateStr", s.dateStr)
                            put("note", s.note ?: "")
                        }
                    )
                }
            }
        )
        root.put(
            "rules",
            JSONArray().apply {
                rulesFlow.value.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("id", r.id)
                            put("userId", r.userId)
                            put("keyword", r.keyword)
                            put("category", r.category)
                        }
                    )
                }
            }
        )
        prefs.edit().putString(KEY_LEDGER_JSON, root.toString()).apply()
    }

    private fun loadFromPrefs() {
        val raw = prefs.getString(KEY_LEDGER_JSON, null) ?: return
        runCatching {
            val root = JSONObject(raw)
            root.optJSONObject("profile")?.let { p ->
                val cats = mutableListOf<String>()
                p.optJSONArray("customCategories")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val c = arr.optString(i, "")
                        if (c.isNotBlank()) cats.add(c)
                    }
                }
                profileFlow.value = UserProfile(
                    userId = p.optString("userId", GUEST_USER_ID),
                    displayName = p.optString("displayName", "Guest"),
                    email = p.optString("email", "").takeIf { it.isNotBlank() },
                    monthlyBudgetLimit = p.optDouble("monthlyBudgetLimit", 42000.0),
                    currencySymbol = p.optString("currencySymbol", "₹"),
                    currencyCode = p.optString("currencyCode", "INR"),
                    languageCode = p.optString("languageCode", "en"),
                    accentId = p.optString("accentId", "teal"),
                    upiId = p.optString("upiId", "").takeIf { it.isNotBlank() },
                    mixNeeds = p.optInt("mixNeeds", 50),
                    mixWants = p.optInt("mixWants", 30),
                    mixSaved = p.optInt("mixSaved", 20),
                    seededDemoData = p.optBoolean("seededDemoData", true),
                    customCategories = cats
                )
            }
            root.optJSONArray("transactions")?.let { arr ->
                transactionsFlow.value = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            Transaction(
                                id = o.optString("id", newId("tx")),
                                userId = o.optString("userId", GUEST_USER_ID),
                                merchant = o.optString("merchant", "Entry"),
                                amount = o.optDouble("amount", 0.0),
                                category = o.optString("category", "Other"),
                                paymentMethod = o.optString("paymentMethod", "UPI"),
                                statusTag = o.optString("statusTag", "Cleared"),
                                monthKey = o.optString("monthKey", FinTrackConstants.currentMonthKey()),
                                dateLabel = o.optString("dateLabel", ""),
                                timeLabel = o.optString("timeLabel", ""),
                                occurredAtMillis = o.optLong("occurredAtMillis", System.currentTimeMillis()),
                                taxDeductible = o.optBoolean("taxDeductible", false),
                                recurring = o.optBoolean("recurring", false),
                                note = o.optString("note", "").takeIf { it.isNotBlank() },
                                taxTag = o.optString("taxTag", "").takeIf { it.isNotBlank() },
                                reimbStatus = o.optString("reimbStatus", "").takeIf { it.isNotBlank() },
                                fromAccountId = o.optString("fromAccountId", "").takeIf { it.isNotBlank() },
                                toAccountId = o.optString("toAccountId", "").takeIf { it.isNotBlank() },
                                refNumber = o.optString("refNumber", "").takeIf { it.isNotBlank() },
                                importSource = o.optString("importSource", "").takeIf { it.isNotBlank() },
                                importPage = o.optInt("importPage", 0).takeIf { it > 0 },
                                importRowIndex = o.optInt("importRowIndex", 0).takeIf { it > 0 },
                                importRawLine = o.optString("importRawLine", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }.sortedByDescending { it.occurredAtMillis }
            }
            root.optJSONArray("budgets")?.let { arr ->
                budgetsFlow.value = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            CategoryBudget(
                                id = o.optString("id", ""),
                                userId = o.optString("userId", GUEST_USER_ID),
                                category = o.optString("category", ""),
                                limitAmount = o.optDouble("limitAmount", 0.0)
                            )
                        )
                    }
                }
            }
            root.optJSONArray("goals")?.let { arr ->
                goalsFlow.value = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            SavingsGoal(
                                id = o.optString("id", newId("goal")),
                                userId = o.optString("userId", GUEST_USER_ID),
                                name = o.optString("name", "Goal"),
                                targetAmount = o.optDouble("targetAmount", 1.0),
                                savedAmount = o.optDouble("savedAmount", 0.0),
                                deadline = o.optString("deadline", "").takeIf { it.isNotBlank() },
                                monthlyTarget = o.optDouble("monthlyTarget", 0.0).takeIf { it > 0.0 }
                            )
                        )
                    }
                }
            }
            root.optJSONArray("accounts")?.let { arr ->
                accountsFlow.value = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            Account(
                                id = o.optString("id", newId("acc")),
                                userId = o.optString("userId", GUEST_USER_ID),
                                name = o.optString("name", "Account"),
                                kind = o.optString("kind", "bank"),
                                balance = o.optDouble("balance", 0.0),
                                creditLimit = o.optDouble("creditLimit", 0.0).takeIf { it > 0.0 },
                                stmtDay = o.optInt("stmtDay", 0).takeIf { it in 1..31 },
                                dueDay = o.optInt("dueDay", 0).takeIf { it in 1..31 },
                                subkind = o.optString("subkind", "").takeIf { it.isNotBlank() },
                                interestRate = o.optDouble("interestRate", 0.0).takeIf { it > 0.0 },
                                maturityDate = o.optString("maturityDate", "").takeIf { it.isNotBlank() },
                                grams = o.optDouble("grams", 0.0).takeIf { it > 0.0 },
                                ratePerGram = o.optDouble("ratePerGram", 0.0).takeIf { it > 0.0 }
                            )
                        )
                    }
                }
            }
            root.optJSONArray("splits")?.let { arr ->
                splitsFlow.value = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            SplitIou(
                                id = o.optString("id", newId("sp")),
                                userId = o.optString("userId", GUEST_USER_ID),
                                who = o.optString("who", ""),
                                direction = o.optString("direction", "owed"),
                                amount = o.optDouble("amount", 0.0),
                                dateStr = o.optString("dateStr", ""),
                                note = o.optString("note", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
            root.optJSONArray("rules")?.let { arr ->
                rulesFlow.value = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            AutoRule(
                                id = o.optString("id", newId("rule")),
                                userId = o.optString("userId", GUEST_USER_ID),
                                keyword = o.optString("keyword", ""),
                                category = o.optString("category", "")
                            )
                        )
                    }
                }
            }
        }
    }

    private fun newId(prefix: String): String =
        "${prefix}_" + UUID.randomUUID().toString().replace("-", "").take(12)

    companion object {
        const val GUEST_USER_ID = "guest_local"
        private const val PREFS_NAME = "plumb_guest_ledger_v3"
        private const val KEY_LEDGER_JSON = "ledger_json"
        private const val KEY_GUEST_ACTIVE = "guest_mode_active"

        fun isGuestSessionActive(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_GUEST_ACTIVE, false)
        }

        fun setGuestSessionActive(context: Context, active: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_GUEST_ACTIVE, active)
                .apply()
        }
    }
}
