package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.ParsedBackupPayload
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinTrackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : LedgerRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, uid: String, op: OperationType, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { handleStreamError(it, uid, OperationType.GET, path) }
        )
    }

    override fun observeTransactions(userId: String): Flow<List<Transaction>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .orderBy("occurredAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Transaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, OperationType.LIST, path) }
        )
    }

    override fun observeCategoryBudgets(userId: String): Flow<List<CategoryBudget>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/categoryBudgets"
        emitAll(
            db.collection("users").document(uid).collection("categoryBudgets").snapshots()
                .map { it.toObjects(CategoryBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, OperationType.LIST, path) }
        )
    }

    override fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/savingsGoals"
        emitAll(
            db.collection("users").document(uid).collection("savingsGoals").snapshots()
                .map { it.toObjects(SavingsGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, OperationType.LIST, path) }
        )
    }

    override fun observeAccounts(userId: String): Flow<List<Account>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/accounts"
        emitAll(
            db.collection("users").document(uid).collection("accounts").snapshots()
                .map { it.toObjects(Account::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, OperationType.LIST, path) }
        )
    }

    override fun observeSplits(userId: String): Flow<List<SplitIou>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/splits"
        emitAll(
            db.collection("users").document(uid).collection("splits").snapshots()
                .map { it.toObjects(SplitIou::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, OperationType.LIST, path) }
        )
    }

    override fun observeAutoRules(userId: String): Flow<List<AutoRule>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/autoRules"
        emitAll(
            db.collection("users").document(uid).collection("autoRules").snapshots()
                .map { it.toObjects(AutoRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, uid, OperationType.LIST, path) }
        )
    }

    override suspend fun ensureProfileAndSeedOnce(
        userId: String,
        displayName: String,
        email: String?
    ): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)

            val profileRef = db.collection("users").document(uid)
            val existingSnapshot = profileRef.get().await()
            if (existingSnapshot.exists()) {
                return Result.success(Unit)
            }

            val safeName = displayName.trim().ifBlank { "Plumb Member" }.take(80)
            val safeEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(120)

            val profilePayload = buildMap<String, Any> {
                put("userId", uid)
                put("displayName", safeName)
                if (safeEmail != null) put("email", safeEmail)
                put("monthlyBudgetLimit", 42000.0)
                put("currencySymbol", "₹")
                put("currencyCode", "INR")
                put("languageCode", "en")
                put("accentId", "teal")
                put("mixNeeds", 50)
                put("mixWants", 30)
                put("mixSaved", 20)
                put("seededDemoData", true)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(profileRef, profilePayload)

            val transactionsCol = profileRef.collection("transactions")
            FinTrackConstants.buildInitialSeedTransactions(uid).forEachIndexed { index, seed ->
                val docRef = transactionsCol.document("${FinTrackConstants.SEED_TXN_PREFIX}${index + 1}")
                batch.set(docRef, buildTransactionCreateMap(uid, seed))
            }

            val budgetsCol = profileRef.collection("categoryBudgets")
            FinTrackConstants.buildInitialCategoryBudgets(uid).forEach { budget ->
                batch.set(
                    budgetsCol.document(budget.id),
                    mapOf(
                        "userId" to uid,
                        "category" to budget.category,
                        "limitAmount" to budget.limitAmount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val goalsCol = profileRef.collection("savingsGoals")
            FinTrackConstants.buildInitialSavingsGoals(uid).forEach { goal ->
                batch.set(goalsCol.document(goal.id), buildGoalCreateMap(uid, goal))
            }

            val accountsCol = profileRef.collection("accounts")
            FinTrackConstants.buildInitialAccounts(uid).forEach { acct ->
                batch.set(accountsCol.document(acct.id), buildAccountCreateMap(uid, acct))
            }

            val splitsCol = profileRef.collection("splits")
            FinTrackConstants.buildInitialSplits(uid).forEach { split ->
                batch.set(splitsCol.document(split.id), buildSplitCreateMap(uid, split))
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, profilePath)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updates = buildMap<String, Any> {
                if (monthlyBudgetLimit != null) {
                    require(monthlyBudgetLimit > 0.0 && monthlyBudgetLimit <= 10_000_000.0)
                    put("monthlyBudgetLimit", monthlyBudgetLimit)
                }
                if (currencySymbol != null) put("currencySymbol", currencySymbol.take(5))
                if (currencyCode != null) put("currencyCode", currencyCode.take(6))
                if (languageCode != null) put("languageCode", languageCode.take(10))
                if (accentId != null) put("accentId", accentId.take(30))
                if (upiId != null) put("upiId", upiId.trim().take(100))
                if (mixNeeds != null && mixWants != null && mixSaved != null) {
                    put("mixNeeds", mixNeeds.coerceIn(0, 100))
                    put("mixWants", mixWants.coerceIn(0, 100))
                    put("mixSaved", mixSaved.coerceIn(0, 100))
                }
                if (customCategories != null) {
                    put("customCategories", customCategories.distinct().take(40))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateMonthlyBudgetLimit(userId: String, newLimit: Double): Result<Unit> =
        updateUserPreferences(userId, monthlyBudgetLimit = newLimit)

    override suspend fun upsertCategoryBudget(
        userId: String,
        existingBudgetId: String?,
        category: String,
        limitAmount: Double
    ): Result<Unit> {
        val cleanCategory = category.trim().take(40)
        val docId = existingBudgetId?.takeIf { it.isNotBlank() } ?: FinTrackConstants.categoryBudgetDocId(cleanCategory)
        val docPath = "users/$userId/categoryBudgets/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanCategory.isNotEmpty() && limitAmount > 0.0 && limitAmount <= 10_000_000.0)
            val ref = db.collection("users").document(uid).collection("categoryBudgets").document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf("category" to cleanCategory, "limitAmount" to limitAmount, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "category" to cleanCategory,
                        "limitAmount" to limitAmount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteCategoryBudget(userId: String, budgetId: String): Result<Unit> {
        val docPath = "users/$userId/categoryBudgets/$budgetId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("categoryBudgets").document(budgetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addSavingsGoal(userId: String, goal: SavingsGoal): Result<Unit> {
        var docPath = "users/$userId/savingsGoals"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            validateGoalInput(goal)
            val docRef = db.collection("users").document(uid).collection("savingsGoals").document()
            docPath = docRef.path
            docRef.set(buildGoalCreateMap(uid, goal)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateSavingsGoal(userId: String, goalId: String, goal: SavingsGoal): Result<Unit> {
        val docPath = "users/$userId/savingsGoals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            validateGoalInput(goal)
            val payload = buildMap<String, Any> {
                put("name", goal.name.trim().take(80))
                put("targetAmount", goal.targetAmount)
                put("savedAmount", goal.savedAmount.coerceAtLeast(0.0))
                put("deadline", goal.deadline?.trim()?.take(20) ?: "")
                if (goal.monthlyTarget != null && goal.monthlyTarget >= 0.0) {
                    put("monthlyTarget", goal.monthlyTarget)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).collection("savingsGoals").document(goalId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateSavingsGoalAmount(userId: String, goalId: String, newSavedAmount: Double): Result<Unit> {
        val docPath = "users/$userId/savingsGoals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(newSavedAmount >= 0.0 && newSavedAmount <= 100_000_000.0)
            db.collection("users").document(uid).collection("savingsGoals").document(goalId)
                .update(mapOf("savedAmount" to newSavedAmount, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun transferBetweenGoals(userId: String, fromGoal: SavingsGoal, toGoal: SavingsGoal, amount: Double): Result<Unit> {
        val docPath = "users/$userId/savingsGoals"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(amount > 0.0 && amount <= fromGoal.savedAmount) { "Transfer amount exceeds available balance." }
            val goalsCol = db.collection("users").document(uid).collection("savingsGoals")
            val batch = db.batch()
            batch.update(goalsCol.document(fromGoal.id), mapOf("savedAmount" to (fromGoal.savedAmount - amount).coerceAtLeast(0.0), "updatedAt" to FieldValue.serverTimestamp()))
            batch.update(goalsCol.document(toGoal.id), mapOf("savedAmount" to (toGoal.savedAmount + amount), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> {
        val docPath = "users/$userId/savingsGoals/$goalId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("savingsGoals").document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ACCOUNTS CRUD & BILL PAY ---
    override suspend fun saveAccount(userId: String, existingId: String?, account: Account): Result<Unit> {
        var docPath = "users/$userId/accounts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(account.name.trim().isNotEmpty() && account.name.trim().length <= 80)
            val col = db.collection("users").document(uid).collection("accounts")
            if (existingId.isNullOrBlank()) {
                val ref = col.document()
                docPath = ref.path
                ref.set(buildAccountCreateMap(uid, account)).await()
            } else {
                val ref = col.document(existingId)
                docPath = ref.path
                ref.update(buildAccountUpdateMap(account)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        val docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("accounts").document(accountId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun payCreditCardBill(
        userId: String,
        cardAccount: Account,
        fromBankAccount: Account?,
        payAmount: Double
    ): Result<Unit> {
        val path = "users/$userId/accounts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(payAmount > 0.0 && payAmount <= 10_000_000.0)
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()

            // Reduce card balance
            val newCardBal = (cardAccount.balance - payAmount).coerceAtLeast(0.0)
            batch.update(
                userRef.collection("accounts").document(cardAccount.id),
                mapOf("balance" to newCardBal, "updatedAt" to FieldValue.serverTimestamp())
            )
            // Deduct from source bank account if selected
            if (fromBankAccount != null && fromBankAccount.id.isNotBlank()) {
                batch.update(
                    userRef.collection("accounts").document(fromBankAccount.id),
                    mapOf("balance" to (fromBankAccount.balance - payAmount), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            // Log self-transfer transaction
            val now = System.currentTimeMillis()
            val parts = FinTrackConstants.formatDateTimeParts(now)
            val transferTxn = Transaction(
                userId = uid,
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
            batch.set(userRef.collection("transactions").document(), buildTransactionCreateMap(uid, transferTxn))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SPLITS & IOUs CRUD ---
    override suspend fun addSplit(userId: String, split: SplitIou): Result<Unit> {
        val path = "users/$userId/splits"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(split.who.trim().isNotEmpty() && split.amount > 0.0)
            db.collection("users").document(uid).collection("splits").document()
                .set(buildSplitCreateMap(uid, split)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addSplitsBatch(userId: String, splits: List<SplitIou>): Result<Int> {
        val path = "users/$userId/splits"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val col = db.collection("users").document(uid).collection("splits")
            val valid = splits.filter { it.who.trim().isNotEmpty() && it.amount > 0.0 }
            valid.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { s -> batch.set(col.document(), buildSplitCreateMap(uid, s)) }
                batch.commit().await()
            }
            Result.success(valid.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSplit(userId: String, splitId: String): Result<Unit> {
        val path = "users/$userId/splits/$splitId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("splits").document(splitId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AUTO RULES CRUD ---
    override suspend fun addAutoRule(userId: String, keyword: String, category: String): Result<Unit> {
        val path = "users/$userId/autoRules"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val kw = keyword.trim().lowercase().take(80)
            val cat = category.trim().take(40)
            require(kw.isNotEmpty() && cat.isNotEmpty())
            val docId = "rule_" + kw.replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "kw" }
            db.collection("users").document(uid).collection("autoRules").document(docId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "keyword" to kw,
                        "category" to cat,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAutoRule(userId: String, ruleId: String): Result<Unit> {
        val path = "users/$userId/autoRules/$ruleId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("autoRules").document(ruleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TRANSACTIONS CRUD & BATCH OPS ---
    override suspend fun addTransaction(userId: String, transaction: Transaction): Result<Unit> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            validateTransactionInput(transaction)
            val docRef = db.collection("users").document(uid).collection("transactions").document()
            docPath = docRef.path
            docRef.set(buildTransactionCreateMap(uid, transaction)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addTransactionsBatch(userId: String, transactions: List<Transaction>): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val col = db.collection("users").document(uid).collection("transactions")
            val valid = transactions.filter { it.amount > 0.0 && it.merchant.isNotBlank() }
            valid.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { t ->
                    validateTransactionInput(t)
                    batch.set(col.document(), buildTransactionCreateMap(uid, t))
                }
                batch.commit().await()
            }
            Result.success(valid.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTransaction(userId: String, transactionId: String, updated: Transaction): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(transactionId.isNotBlank())
            validateTransactionInput(updated)
            val updatePayload = buildMap<String, Any> {
                put("merchant", updated.merchant.trim().take(100))
                put("amount", updated.amount)
                put("category", updated.category.trim().take(40))
                put("paymentMethod", updated.paymentMethod.trim().take(60))
                put("statusTag", updated.statusTag.trim().take(30))
                put("monthKey", updated.monthKey.trim())
                put("dateLabel", updated.dateLabel.trim().take(40))
                put("timeLabel", updated.timeLabel.trim().take(20))
                put("occurredAtMillis", updated.occurredAtMillis)
                put("taxDeductible", updated.taxDeductible)
                put("recurring", updated.recurring)
                put("note", updated.note?.trim()?.take(300) ?: "")
                put("taxTag", updated.taxTag?.trim()?.take(20) ?: "")
                put("reimbStatus", updated.reimbStatus?.trim()?.take(20) ?: "")
                put("fromAccountId", updated.fromAccountId?.trim()?.take(128) ?: "")
                put("toAccountId", updated.toAccountId?.trim()?.take(128) ?: "")
                updated.importSource?.trim()?.takeIf { it.isNotEmpty() }?.let { put("importSource", it.take(60)) }
                updated.importPage?.let { put("importPage", it) }
                updated.importRowIndex?.let { put("importRowIndex", it) }
                updated.importRawLine?.trim()?.takeIf { it.isNotEmpty() }?.let { put("importRawLine", it.take(500)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).collection("transactions").document(transactionId)
                .update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun toggleTaxDeductible(
        userId: String,
        transactionId: String,
        taxDeductible: Boolean,
        statusTag: String,
        taxTag: String?
    ): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("transactions").document(transactionId)
                .update(
                    mapOf(
                        "taxDeductible" to taxDeductible,
                        "statusTag" to statusTag.trim().take(30),
                        "taxTag" to (taxTag ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateReimbStatus(userId: String, transactionIds: List<String>, newStatus: String): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val col = db.collection("users").document(uid).collection("transactions")
            val ids = transactionIds.filter { it.isNotBlank() }.distinct()
            ids.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(col.document(id), mapOf("reimbStatus" to newStatus.take(20), "updatedAt" to FieldValue.serverTimestamp()))
                }
                batch.commit().await()
            }
            Result.success(ids.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun batchUpdateCategory(userId: String, transactionIds: List<String>, newCategory: String): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanCat = newCategory.trim().take(40)
            require(cleanCat.isNotEmpty())
            val col = db.collection("users").document(uid).collection("transactions")
            val ids = transactionIds.filter { it.isNotBlank() }.distinct()
            ids.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(col.document(id), mapOf("category" to cleanCat, "updatedAt" to FieldValue.serverTimestamp()))
                }
                batch.commit().await()
            }
            Result.success(ids.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun batchDeleteTransactions(userId: String, transactionIds: List<String>): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val col = db.collection("users").document(uid).collection("transactions")
            val ids = transactionIds.filter { it.isNotBlank() }.distinct()
            ids.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(col.document(id)) }
                batch.commit().await()
            }
            Result.success(ids.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("transactions").document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun clearSampleData(
        userId: String,
        sampleTransactionIds: List<String>,
        sampleBudgetIds: List<String>,
        sampleGoalIds: List<String>,
        sampleAccountIds: List<String>,
        sampleSplitIds: List<String>
    ): Result<Int> {
        val collectionPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userDoc = db.collection("users").document(uid)

            val refs = buildList {
                sampleTransactionIds.filter { it.startsWith(FinTrackConstants.SEED_TXN_PREFIX) }.distinct()
                    .forEach { add(userDoc.collection("transactions").document(it)) }
                sampleBudgetIds.filter { it.startsWith(FinTrackConstants.SEED_BUDGET_PREFIX) }.distinct()
                    .forEach { add(userDoc.collection("categoryBudgets").document(it)) }
                sampleGoalIds.filter { it.startsWith(FinTrackConstants.SEED_GOAL_PREFIX) }.distinct()
                    .forEach { add(userDoc.collection("savingsGoals").document(it)) }
                sampleAccountIds.filter { it.startsWith(FinTrackConstants.SEED_ACCOUNT_PREFIX) }.distinct()
                    .forEach { add(userDoc.collection("accounts").document(it)) }
                sampleSplitIds.filter { it.startsWith(FinTrackConstants.SEED_SPLIT_PREFIX) }.distinct()
                    .forEach { add(userDoc.collection("splits").document(it)) }
            }
            if (refs.isEmpty()) return Result.success(0)
            refs.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(refs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, collectionPath)
            Result.failure(e)
        }
    }

    override suspend fun restoreBackupPayload(userId: String, payload: ParsedBackupPayload, replaceExisting: Boolean): Result<Int> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userDoc = db.collection("users").document(uid)

            if (replaceExisting) {
                val cols = listOf("transactions", "categoryBudgets", "savingsGoals", "accounts", "splits", "autoRules")
                for (cName in cols) {
                    val docs = userDoc.collection(cName).get().await().documents
                    docs.chunked(400).forEach { chunk ->
                        val b = db.batch()
                        chunk.forEach { b.delete(it.reference) }
                        b.commit().await()
                    }
                }
            }

            var totalWritten = 0
            payload.transactions.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { t ->
                    validateTransactionInput(t)
                    b.set(userDoc.collection("transactions").document(), buildTransactionCreateMap(uid, t))
                    totalWritten++
                }
                b.commit().await()
            }
            payload.budgets.forEach { bud ->
                upsertCategoryBudget(uid, null, bud.category, bud.limitAmount)
                totalWritten++
            }
            payload.goals.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { g ->
                    b.set(userDoc.collection("savingsGoals").document(), buildGoalCreateMap(uid, g))
                    totalWritten++
                }
                b.commit().await()
            }
            payload.accounts.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { a ->
                    b.set(userDoc.collection("accounts").document(), buildAccountCreateMap(uid, a))
                    totalWritten++
                }
                b.commit().await()
            }
            payload.splits.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { s ->
                    b.set(userDoc.collection("splits").document(), buildSplitCreateMap(uid, s))
                    totalWritten++
                }
                b.commit().await()
            }
            payload.autoRules.forEach { r ->
                addAutoRule(uid, r.keyword, r.category)
                totalWritten++
            }
            if (!payload.currencySymbol.isNullOrBlank() || !payload.upiId.isNullOrBlank()) {
                updateUserPreferences(uid, currencySymbol = payload.currencySymbol, upiId = payload.upiId)
            }
            Result.success(totalWritten)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun validateGoalInput(g: SavingsGoal) {
        require(g.name.trim().isNotEmpty() && g.name.trim().length <= 80)
        require(g.targetAmount > 0.0 && g.targetAmount <= 100_000_000.0)
        require(g.savedAmount >= 0.0 && g.savedAmount <= 100_000_000.0)
    }

    private fun validateTransactionInput(t: Transaction) {
        require(t.merchant.trim().isNotEmpty() && t.merchant.trim().length <= 100)
        require(t.amount > 0.0 && t.amount <= 10_000_000.0)
        require(t.category.trim().isNotEmpty() && t.category.trim().length <= 40)
        require(t.paymentMethod.trim().isNotEmpty() && t.paymentMethod.trim().length <= 60)
        require(t.statusTag.trim().isNotEmpty() && t.statusTag.trim().length <= 30)
        require(Regex("^[0-9]{4}-[0-9]{2}$").matches(t.monthKey.trim()))
        require(t.occurredAtMillis > 0L)
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildGoalCreateMap(uid: String, g: SavingsGoal): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "name" to g.name.trim().take(80),
            "targetAmount" to g.targetAmount,
            "savedAmount" to g.savedAmount.coerceAtLeast(0.0),
            "deadline" to g.deadline?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
            "monthlyTarget" to g.monthlyTarget?.takeIf { it >= 0.0 },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildAccountCreateMap(uid: String, a: Account): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "name" to a.name.trim().take(80),
            "kind" to a.kind.takeIf { it in setOf("bank", "cash", "invest", "card", "debt") },
            "balance" to a.balance,
            "creditLimit" to a.creditLimit?.takeIf { it > 0.0 },
            "stmtDay" to a.stmtDay?.takeIf { it in 1..31 },
            "dueDay" to a.dueDay?.takeIf { it in 1..31 },
            "subkind" to a.subkind?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "interestRate" to a.interestRate?.takeIf { it >= 0.0 },
            "maturityDate" to a.maturityDate?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
            "grams" to a.grams?.takeIf { it > 0.0 },
            "ratePerGram" to a.ratePerGram?.takeIf { it > 0.0 },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    private fun buildAccountUpdateMap(a: Account): Map<String, Any> = buildMap {
        put("name", a.name.trim().take(80))
        put("kind", a.kind)
        put("balance", a.balance)
        put("creditLimit", (a.creditLimit ?: 0.0).coerceAtLeast(0.0))
        put("stmtDay", (a.stmtDay ?: 0).coerceIn(0, 31))
        put("dueDay", (a.dueDay ?: 0).coerceIn(0, 31))
        put("subkind", a.subkind?.trim()?.take(40) ?: "")
        put("interestRate", (a.interestRate ?: 0.0).coerceAtLeast(0.0))
        put("maturityDate", a.maturityDate?.trim()?.take(20) ?: "")
        put("grams", (a.grams ?: 0.0).coerceAtLeast(0.0))
        put("ratePerGram", (a.ratePerGram ?: 0.0).coerceAtLeast(0.0))
        put("updatedAt", FieldValue.serverTimestamp())
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildSplitCreateMap(uid: String, s: SplitIou): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "who" to s.who.trim().take(80),
            "direction" to if (s.direction == "owe") "owe" else "owed",
            "amount" to s.amount,
            "dateStr" to s.dateStr.trim().ifBlank { com.example.domain.IndiaFinanceEngine.todayIsoDate() }.take(20),
            "note" to s.note?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    @Suppress("UNCHECKED_CAST")
    private fun buildTransactionCreateMap(uid: String, t: Transaction): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "merchant" to t.merchant.trim().take(100),
            "amount" to t.amount,
            "category" to t.category.trim().take(40),
            "paymentMethod" to t.paymentMethod.trim().take(60),
            "statusTag" to t.statusTag.trim().take(30),
            "monthKey" to t.monthKey.trim(),
            "dateLabel" to t.dateLabel.trim().take(40),
            "timeLabel" to t.timeLabel.trim().take(20),
            "occurredAtMillis" to t.occurredAtMillis,
            "taxDeductible" to t.taxDeductible,
            "recurring" to t.recurring,
            "note" to t.note?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            "taxTag" to t.taxTag?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
            "reimbStatus" to t.reimbStatus?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
            "fromAccountId" to t.fromAccountId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            "toAccountId" to t.toAccountId?.trim()?.takeIf { it.isNotEmpty() }?.take(128),
            "refNumber" to t.refNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "importSource" to t.importSource?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
            "importPage" to t.importPage?.takeIf { it > 0 },
            "importRowIndex" to t.importRowIndex?.takeIf { it > 0 },
            "importRawLine" to t.importRawLine?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}
