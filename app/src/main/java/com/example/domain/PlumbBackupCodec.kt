package com.example.domain

import com.example.data.Account
import com.example.data.AutoRule
import com.example.data.CategoryBudget
import com.example.data.EntryType
import com.example.data.FinTrackConstants
import com.example.data.PlumbCurrency
import com.example.data.SavingsGoal
import com.example.data.SplitIou
import com.example.data.Transaction
import com.example.data.entryType
import com.example.data.resolvedTaxTag
import com.example.viewmodel.FinTrackDashboardData
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

data class ParsedBackupPayload(
    val transactions: List<Transaction>,
    val budgets: List<CategoryBudget>,
    val goals: List<SavingsGoal>,
    val accounts: List<Account>,
    val splits: List<SplitIou>,
    val autoRules: List<AutoRule>,
    val currencySymbol: String?,
    val currencyCode: String? = null,
    val languageCode: String? = null,
    val upiId: String? = null,
    val rev: Long = 1L,
    val updatedAt: String? = null,
    val formatLabel: String = "Plumb JSON"
) {
    val totalItemCount: Int
        get() = transactions.size + budgets.size + goals.size + accounts.size + splits.size + autoRules.size
}

data class BackupPreview(
    val formatLabel: String,
    val exportedAt: String?,
    val transactionCount: Int,
    val budgetCount: Int,
    val goalCount: Int,
    val accountCount: Int,
    val splitCount: Int,
    val ruleCount: Int
) {
    val totalCount: Int
        get() = transactionCount + budgetCount + goalCount + accountCount + splitCount + ruleCount
}

object PlumbBackupCodec {

    private val isoUtcFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private val ymdFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun nowIsoUtc(): String = isoUtcFormat.format(Date())

    fun isoUtcFromMillis(millis: Long): String = isoUtcFormat.format(Date(millis))

    fun parseIsoUtcToMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val clean = iso.trim()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in formats) {
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(clean)?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }

    fun exportToJson(data: FinTrackDashboardData): String {
        val root = JSONObject()
        root.put("app", "plumb")
        root.put("version", "3.0.0")
        root.put("exported", nowIsoUtc())
        root.put("exportedAt", IndiaFinanceEngine.todayIsoDate())

        val settings = JSONObject().apply {
            put("currencySymbol", data.profile.currencySymbol)
            put("currencyCode", data.profile.currencyCode ?: "INR")
            put("languageCode", data.profile.languageCode ?: "en")
            put("accentId", data.profile.accentId ?: "teal")
            put("upiId", data.profile.upiId ?: "")
            put("monthlyBudgetLimit", data.profile.monthlyBudgetLimit)
            put("mixNeeds", data.profile.mixNeeds ?: 50)
            put("mixWants", data.profile.mixWants ?: 30)
            put("mixSaved", data.profile.mixSaved ?: 20)
        }
        root.put("settings", settings)

        val txnsArr = JSONArray()
        data.allTransactions.forEach { t ->
            txnsArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("type", t.entryType().name.lowercase(Locale.US))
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
                    put("taxTag", t.taxTag ?: "")
                    put("reimbStatus", t.reimbStatus ?: "")
                    put("recurring", t.recurring)
                    put("note", t.note ?: "")
                }
            )
        }
        root.put("transactions", txnsArr)

        val budArr = JSONArray()
        data.categoryBudgetRows.filter { (it.limitAmount ?: 0.0) > 0.0 }.forEach { b ->
            budArr.put(
                JSONObject().apply {
                    put("category", b.category)
                    put("limitAmount", b.limitAmount)
                }
            )
        }
        root.put("categoryBudgets", budArr)

        val goalsArr = JSONArray()
        data.savingsGoals.forEach { g ->
            goalsArr.put(
                JSONObject().apply {
                    put("name", g.name)
                    put("targetAmount", g.targetAmount)
                    put("savedAmount", g.savedAmount)
                    put("deadline", g.deadline ?: "")
                    put("monthlyTarget", g.monthlyTarget ?: 0.0)
                }
            )
        }
        root.put("goals", goalsArr)

        val acctsArr = JSONArray()
        data.accounts.forEach { a ->
            acctsArr.put(
                JSONObject().apply {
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
        root.put("accounts", acctsArr)

        val splitsArr = JSONArray()
        data.splits.forEach { s ->
            splitsArr.put(
                JSONObject().apply {
                    put("who", s.who)
                    put("direction", s.direction)
                    put("amount", s.amount)
                    put("dateStr", s.dateStr)
                    put("note", s.note ?: "")
                }
            )
        }
        root.put("splits", splitsArr)

        val rulesArr = JSONArray()
        data.autoRules.forEach { r ->
            rulesArr.put(
                JSONObject().apply {
                    put("keyword", r.keyword)
                    put("category", r.category)
                }
            )
        }
        root.put("autoRules", rulesArr)

        // Include Plumb Web v3.0.0 compatible "data" node so backups exported from Android
        // can also be restored directly on your configured Plumb Web instance.
        root.put("data", exportToWebVaultState(data, rev = 1L))

        return root.toString(2)
    }

    /**
     * Produces the exact state JSONObject expected by Plumb Web v3.0.0 and Supabase `public.plumb_vault.payload`.
     * Amounts are stored in minor integer units (paise/cents: amount * 100).
     */
    fun exportToWebVaultState(
        data: FinTrackDashboardData,
        rev: Long = 1L,
        tombstones: JSONArray = JSONArray()
    ): JSONObject {
        val state = JSONObject()
        state.put("v", 1)
        state.put("rev", rev.coerceAtLeast(1L))
        state.put("updatedAt", nowIsoUtc())
        state.put("currency", data.profile.currencyCode ?: "INR")
        val lang = when (data.profile.languageCode) {
            "hi" -> "hi-IN"
            "es" -> "es-ES"
            "fr" -> "fr-FR"
            "de" -> "de-DE"
            "ar" -> "ar-AE"
            else -> "en-IN"
        }
        state.put("lang", lang)
        state.put("upiId", data.profile.upiId.orEmpty())
        state.put("sample", data.hasSampleData)
        state.put("setupDone", true)

        val txArr = JSONArray()
        data.allTransactions.forEach { t ->
            val minor = (t.amount * 100.0).roundToLong().coerceIn(1L, 10_000_000_000L)
            val eType = t.entryType()
            val typeStr = when (eType) {
                EntryType.INCOME -> "income"
                EntryType.TRANSFER -> "transfer"
                EntryType.EXPENSE -> "expense"
            }
            val dateIso = millisToYmd(t.occurredAtMillis)
            val noteCombined = when {
                !t.note.isNullOrBlank() && !t.note.equals(t.merchant, ignoreCase = true) ->
                    "${t.merchant} · ${t.note}".take(80)
                else -> t.merchant.take(80)
            }
            val item = JSONObject().apply {
                put("id", t.id.ifBlank { "tx_${t.occurredAtMillis}_${t.merchant.hashCode()}" })
                put("type", typeStr)
                put("amt", minor)
                put("cat", if (eType == EntryType.TRANSFER) "Transfer" else t.category.take(24))
                put("date", dateIso)
                put("note", noteCombined)
                put("t", t.occurredAtMillis)
                if (!t.refNumber.isNullOrBlank()) put("ref", t.refNumber)
                if (eType == EntryType.EXPENSE) {
                    t.resolvedTaxTag()?.let { put("taxTag", it) }
                    if (t.reimbStatus == "pending" || t.reimbStatus == "claimed") {
                        put("reimb", t.reimbStatus)
                    }
                }
            }
            txArr.put(item)
        }
        state.put("tx", txArr)

        val budgetsObj = JSONObject()
        data.categoryBudgetRows.forEach { row ->
            val lim = row.limitAmount ?: 0.0
            if (lim > 0.0) {
                budgetsObj.put(row.category, (lim * 100.0).roundToLong().coerceAtLeast(1L))
            }
        }
        state.put("budgets", budgetsObj)

        val catsArr = JSONArray()
        data.profile.customCategories.forEach { catsArr.put(it) }
        state.put("cats", catsArr)

        val rulesObj = JSONObject()
        data.autoRules.forEach { r ->
            val cleanKw = r.keyword.lowercase(Locale.US).filter { it.isLetterOrDigit() }.take(24)
            if (cleanKw.length >= 3) {
                rulesObj.put(cleanKw, r.category)
            }
        }
        state.put("rules", rulesObj)

        val recurringArr = JSONArray()
        data.recurringTransactions.forEach { r ->
            val cal = Calendar.getInstance().apply { timeInMillis = r.occurredAtMillis }
            recurringArr.put(
                JSONObject().apply {
                    put("id", r.id.ifBlank { "rec_${r.merchant.hashCode()}" })
                    put("type", if (r.entryType() == EntryType.INCOME) "income" else "expense")
                    put("amt", (r.amount * 100.0).roundToLong().coerceAtLeast(1L))
                    put("cat", r.category.take(24))
                    put("day", cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, 31))
                    put("note", r.merchant.take(80))
                }
            )
        }
        state.put("recurring", recurringArr)

        val goalsArr = JSONArray()
        data.savingsGoals.forEach { g ->
            goalsArr.put(
                JSONObject().apply {
                    put("id", g.id.ifBlank { "goal_${g.name.hashCode()}" })
                    put("name", g.name.take(32))
                    put("target", (g.targetAmount * 100.0).roundToLong().coerceAtLeast(1L))
                    put("saved", (g.savedAmount * 100.0).roundToLong().coerceAtLeast(0L))
                    if (!g.deadline.isNullOrBlank()) put("deadline", g.deadline)
                    if ((g.monthlyTarget ?: 0.0) > 0.0) {
                        put("monthlyTarget", ((g.monthlyTarget ?: 0.0) * 100.0).roundToLong())
                    }
                }
            )
        }
        state.put("goals", goalsArr)

        val accountsArr = JSONArray()
        data.accounts.forEach { a ->
            val webKind = if (a.kind == "invest") "investment" else a.kind
            accountsArr.put(
                JSONObject().apply {
                    put("id", a.id.ifBlank { "acc_${a.name.hashCode()}" })
                    put("name", a.name.take(32))
                    put("kind", webKind)
                    put("bal", (a.balance.coerceAtLeast(0.0) * 100.0).roundToLong())
                    if (webKind == "card") {
                        if ((a.creditLimit ?: 0.0) > 0.0) put("limit", ((a.creditLimit ?: 0.0) * 100.0).roundToLong())
                        if ((a.stmtDay ?: 0) in 1..31) put("stmtDay", a.stmtDay)
                        if ((a.dueDay ?: 0) in 1..31) put("dueDay", a.dueDay)
                    } else if (webKind == "investment") {
                        if (!a.subkind.isNullOrBlank()) put("subkind", a.subkind)
                        if ((a.interestRate ?: 0.0) > 0.0) put("rate", a.interestRate)
                        if (!a.maturityDate.isNullOrBlank()) put("maturityDate", a.maturityDate)
                        if ((a.grams ?: 0.0) > 0.0) put("grams", a.grams)
                        if ((a.ratePerGram ?: 0.0) > 0.0) put("ratePerGram", ((a.ratePerGram ?: 0.0) * 100.0).roundToLong())
                    }
                }
            )
        }
        state.put("accounts", accountsArr)

        val splitsArr = JSONArray()
        data.splits.forEach { s ->
            splitsArr.put(
                JSONObject().apply {
                    put("id", s.id.ifBlank { "sp_${s.who.hashCode()}_${s.dateStr}" })
                    put("who", s.who.take(32))
                    put("dir", s.direction)
                    put("amt", (s.amount * 100.0).roundToLong().coerceAtLeast(1L))
                    put("date", s.dateStr)
                    put("note", s.note.orEmpty().take(80))
                }
            )
        }
        state.put("splits", splitsArr)

        state.put(
            "mix",
            JSONObject().apply {
                put("needs", data.profile.mixNeeds ?: 50)
                put("wants", data.profile.mixWants ?: 30)
                put("saved", data.profile.mixSaved ?: 20)
            }
        )
        state.put("tombstones", tombstones)

        return state
    }

    fun previewSummary(jsonText: String, userId: String = "preview"): Result<BackupPreview> {
        return importFromJson(jsonText, userId).map { parsed ->
            val root = runCatching { JSONObject(jsonText) }.getOrNull()
            val exported = root?.optString("exported", "")?.takeIf { it.isNotBlank() }
                ?: root?.optString("exportedAt", "")?.takeIf { it.isNotBlank() }
                ?: parsed.updatedAt
            BackupPreview(
                formatLabel = parsed.formatLabel,
                exportedAt = exported,
                transactionCount = parsed.transactions.size,
                budgetCount = parsed.budgets.size,
                goalCount = parsed.goals.size,
                accountCount = parsed.accounts.size,
                splitCount = parsed.splits.size,
                ruleCount = parsed.autoRules.size
            )
        }
    }

    /**
     * Parses:
     * 1) Native Android Plumb JSON backups (`transactions`, `categoryBudgets`, `goals`, ...)
     * 2) Plumb Web v3.0.0 JSON backups (`{ app: "plumb", data: { tx, budgets, rules, ... } }`)
     * 3) Raw Plumb Web vault payloads from Supabase `plumb_vault.payload` (`{ v: 1, tx, budgets, ... }`)
     */
    fun importFromJson(jsonText: String, userId: String): Result<ParsedBackupPayload> {
        return try {
            val cleaned = jsonText.trim().removePrefix("\uFEFF")
            val root = JSONObject(cleaned)
            val hasAndroidTxns = root.optJSONArray("transactions") != null
            val webNode = when {
                root.optJSONObject("data") != null -> root.optJSONObject("data")
                root.optJSONArray("tx") != null || root.optJSONArray("txns") != null -> root
                else -> null
            }

            if (hasAndroidTxns) {
                Result.success(parseAndroidBackup(root, userId))
            } else if (webNode != null) {
                Result.success(parseWebStateObject(webNode, userId))
            } else {
                Result.failure(IllegalArgumentException("JSON file does not contain Plumb ledger data."))
            }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid Plumb backup JSON: ${e.localizedMessage ?: "parse error"}"))
        }
    }

    fun parseWebStateObject(webNode: JSONObject, userId: String): ParsedBackupPayload {
        val txns = mutableListOf<Transaction>()
        val webTxArr = webNode.optJSONArray("tx") ?: webNode.optJSONArray("txns")
        if (webTxArr != null) {
            for (i in 0 until webTxArr.length()) {
                val o = webTxArr.optJSONObject(i) ?: continue
                val minorAmt = o.optDouble("amt", 0.0)
                val amt = minorAmt / 100.0
                if (amt <= 0.0) continue
                val typeStr = o.optString("type", "expense").lowercase(Locale.US)
                val entryType = when (typeStr) {
                    "income" -> EntryType.INCOME
                    "transfer" -> EntryType.TRANSFER
                    else -> EntryType.EXPENSE
                }
                val dateStr = o.optString("date", IndiaFinanceEngine.todayIsoDate())
                val rawT = o.optLong("t", 0L)
                val millis = if (rawT > 1_000_000_000_000L) rawT else ymdToMillis(dateStr)
                val parts = FinTrackConstants.formatDateTimeParts(millis)
                val taxTag = o.optString("taxTag", o.optString("tax", "")).takeIf { it.isNotBlank() }
                val reimb = when (val rVal = o.opt("reimb")) {
                    is String -> rVal.takeIf { it == "pending" || it == "claimed" }
                    is Boolean -> if (rVal) "pending" else null
                    else -> null
                }
                val cat = o.optString("cat", if (entryType == EntryType.TRANSFER) "Transfer" else "Other")
                    .ifBlank { "Other" }.take(40)
                val noteStr = o.optString("note", "").trim()
                val merchant = noteStr.ifBlank { cat }.take(100)
                txns.add(
                    Transaction(
                        id = o.optString("id", ""),
                        userId = userId,
                        merchant = merchant,
                        amount = amt.coerceAtMost(10_000_000.0),
                        category = cat,
                        paymentMethod = "Plumb Web",
                        statusTag = entryType.defaultStatusTag,
                        monthKey = parts.monthKey,
                        dateLabel = parts.dateLabel,
                        timeLabel = parts.timeLabel,
                        occurredAtMillis = millis,
                        taxDeductible = taxTag != null,
                        recurring = false,
                        note = noteStr.takeIf { it.isNotBlank() }?.take(300),
                        taxTag = taxTag,
                        reimbStatus = reimb,
                        refNumber = o.optString("ref", "").takeIf { it.isNotBlank() }?.take(40)
                    )
                )
            }
        }

        val budgets = mutableListOf<CategoryBudget>()
        webNode.optJSONObject("budgets")?.let { bObj ->
            val keys = bObj.keys()
            while (keys.hasNext()) {
                val cat = keys.next().trim()
                val lim = bObj.optDouble(cat, 0.0) / 100.0
                if (cat.isNotEmpty() && lim > 0.0) {
                    budgets.add(CategoryBudget(userId = userId, category = cat.take(40), limitAmount = lim))
                }
            }
        }

        val goals = mutableListOf<SavingsGoal>()
        webNode.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val target = if (o.has("targetAmount")) o.optDouble("targetAmount", 0.0) else o.optDouble("target", 0.0) / 100.0
                val saved = if (o.has("savedAmount")) o.optDouble("savedAmount", 0.0) else o.optDouble("saved", 0.0) / 100.0
                val mTarget = if (o.has("monthlyTarget")) {
                    val rawMt = o.optDouble("monthlyTarget", 0.0)
                    if (o.has("targetAmount")) rawMt else rawMt / 100.0
                } else 0.0
                if (name.isNotEmpty() && target > 0.0) {
                    goals.add(
                        SavingsGoal(
                            userId = userId,
                            name = name.take(80),
                            targetAmount = target,
                            savedAmount = saved.coerceAtLeast(0.0),
                            deadline = o.optString("deadline", "").takeIf { it.isNotBlank() },
                            monthlyTarget = mTarget.takeIf { it > 0.0 }
                        )
                    )
                }
            }
        }

        val accounts = mutableListOf<Account>()
        webNode.optJSONArray("accounts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val rawKind = o.optString("kind", "bank")
                val kind = when (rawKind) {
                    "investment", "invest" -> "invest"
                    "bank", "cash", "card", "debt" -> rawKind
                    else -> "bank"
                }
                val bal = if (o.has("balance")) o.optDouble("balance", 0.0) else o.optDouble("bal", 0.0) / 100.0
                val limit = when {
                    o.has("creditLimit") -> o.optDouble("creditLimit", 0.0)
                    o.has("limit") -> o.optDouble("limit", 0.0) / 100.0
                    else -> 0.0
                }
                val rate = if (o.has("interestRate")) o.optDouble("interestRate", 0.0) else o.optDouble("rate", 0.0)
                val ratePerG = if (o.has("ratePerGram")) {
                    val v = o.optDouble("ratePerGram", 0.0)
                    if (o.has("balance")) v else v / 100.0
                } else 0.0
                if (name.isNotEmpty()) {
                    accounts.add(
                        Account(
                            userId = userId,
                            name = name.take(80),
                            kind = kind,
                            balance = bal,
                            creditLimit = limit.takeIf { it > 0.0 },
                            stmtDay = o.optInt("stmtDay", 0).takeIf { it in 1..31 },
                            dueDay = o.optInt("dueDay", 0).takeIf { it in 1..31 },
                            subkind = o.optString("subkind", "").takeIf { it.isNotBlank() },
                            interestRate = rate.takeIf { it > 0.0 },
                            maturityDate = o.optString("maturityDate", "").takeIf { it.isNotBlank() },
                            grams = o.optDouble("grams", 0.0).takeIf { it > 0.0 },
                            ratePerGram = ratePerG.takeIf { it > 0.0 }
                        )
                    )
                }
            }
        }

        val splits = mutableListOf<SplitIou>()
        webNode.optJSONArray("splits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val who = o.optString("who", "").trim()
                val dir = o.optString("direction", o.optString("dir", "owed"))
                    .takeIf { it == "owed" || it == "owe" } ?: "owed"
                val amt = if (o.has("amount")) o.optDouble("amount", 0.0) else o.optDouble("amt", 0.0) / 100.0
                if (who.isNotEmpty() && amt > 0.0) {
                    splits.add(
                        SplitIou(
                            userId = userId,
                            who = who.take(80),
                            direction = dir,
                            amount = amt,
                            dateStr = o.optString("dateStr", o.optString("date", IndiaFinanceEngine.todayIsoDate())),
                            note = o.optString("note", "").takeIf { it.isNotBlank() }?.take(200)
                        )
                    )
                }
            }
        }

        val rules = mutableListOf<AutoRule>()
        webNode.optJSONObject("rules")?.let { rObj ->
            val keys = rObj.keys()
            while (keys.hasNext()) {
                val kw = keys.next().trim()
                val cat = rObj.optString(kw, "").trim()
                if (kw.isNotEmpty() && cat.isNotEmpty()) {
                    rules.add(AutoRule(userId = userId, keyword = kw.take(80), category = cat.take(40)))
                }
            }
        }

        val currCode = webNode.optString("currency", "").takeIf { it.isNotBlank() }
        val currSymbol = currCode?.let { PlumbCurrency.fromCode(it).symbol }
        val langRaw = webNode.optString("lang", "").takeIf { it.isNotBlank() }?.take(2)?.lowercase(Locale.US)

        return ParsedBackupPayload(
            transactions = txns,
            budgets = budgets,
            goals = goals,
            accounts = accounts,
            splits = splits,
            autoRules = rules,
            currencySymbol = currSymbol,
            currencyCode = currCode,
            languageCode = langRaw,
            upiId = webNode.optString("upiId", "").takeIf { it.isNotBlank() },
            rev = webNode.optLong("rev", 1L).coerceAtLeast(1L),
            updatedAt = webNode.optString("updatedAt", "").takeIf { it.isNotBlank() },
            formatLabel = "Plumb Web v3 Backup"
        )
    }

    private fun parseAndroidBackup(root: JSONObject, userId: String): ParsedBackupPayload {
        val txns = mutableListOf<Transaction>()
        val androidTxns = root.optJSONArray("transactions")
        if (androidTxns != null) {
            for (i in 0 until androidTxns.length()) {
                val o = androidTxns.optJSONObject(i) ?: continue
                val amt = o.optDouble("amount", 0.0)
                if (amt <= 0.0) continue
                val millis = o.optLong("occurredAtMillis", System.currentTimeMillis())
                val parts = FinTrackConstants.formatDateTimeParts(millis)
                val taxTag = o.optString("taxTag", "").takeIf { it.isNotBlank() }
                txns.add(
                    Transaction(
                        id = o.optString("id", ""),
                        userId = userId,
                        merchant = o.optString("merchant", "Imported").ifBlank { "Imported" }.take(100),
                        amount = amt.coerceAtMost(10_000_000.0),
                        category = o.optString("category", "Other").ifBlank { "Other" }.take(40),
                        paymentMethod = o.optString("paymentMethod", "Backup").ifBlank { "Backup" }.take(60),
                        statusTag = o.optString("statusTag", "Cleared").ifBlank { "Cleared" }.take(30),
                        monthKey = o.optString("monthKey", parts.monthKey).ifBlank { parts.monthKey },
                        dateLabel = o.optString("dateLabel", parts.dateLabel).ifBlank { parts.dateLabel },
                        timeLabel = o.optString("timeLabel", parts.timeLabel).ifBlank { parts.timeLabel },
                        occurredAtMillis = millis,
                        taxDeductible = o.optBoolean("taxDeductible", false) || taxTag != null,
                        recurring = o.optBoolean("recurring", false),
                        note = o.optString("note", "").takeIf { it.isNotBlank() }?.take(300),
                        taxTag = taxTag,
                        reimbStatus = o.optString("reimbStatus", "").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        val budgets = mutableListOf<CategoryBudget>()
        root.optJSONArray("categoryBudgets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cat = o.optString("category", "").trim()
                val lim = o.optDouble("limitAmount", 0.0)
                if (cat.isNotEmpty() && lim > 0.0) {
                    budgets.add(CategoryBudget(userId = userId, category = cat, limitAmount = lim))
                }
            }
        }

        val goals = mutableListOf<SavingsGoal>()
        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val target = o.optDouble("targetAmount", o.optDouble("target", 0.0) / 100.0)
                val saved = o.optDouble("savedAmount", o.optDouble("saved", 0.0) / 100.0)
                if (name.isNotEmpty() && target > 0.0) {
                    goals.add(
                        SavingsGoal(
                            userId = userId,
                            name = name.take(80),
                            targetAmount = target,
                            savedAmount = saved.coerceAtLeast(0.0),
                            deadline = o.optString("deadline", "").takeIf { it.isNotBlank() },
                            monthlyTarget = o.optDouble("monthlyTarget", 0.0).takeIf { it > 0.0 }
                        )
                    )
                }
            }
        }

        val accounts = mutableListOf<Account>()
        root.optJSONArray("accounts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val rawKind = o.optString("kind", "bank")
                val kind = if (rawKind == "investment") "invest" else rawKind.takeIf { it in setOf("bank", "cash", "invest", "card", "debt") } ?: "bank"
                val bal = if (o.has("balance")) o.optDouble("balance", 0.0) else o.optDouble("bal", 0.0) / 100.0
                if (name.isNotEmpty()) {
                    accounts.add(
                        Account(
                            userId = userId,
                            name = name.take(80),
                            kind = kind,
                            balance = bal,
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

        val splits = mutableListOf<SplitIou>()
        root.optJSONArray("splits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val who = o.optString("who", "").trim()
                val dir = o.optString("direction", o.optString("dir", "owed"))
                    .takeIf { it == "owed" || it == "owe" } ?: "owed"
                val amt = if (o.has("amount")) o.optDouble("amount", 0.0) else o.optDouble("amt", 0.0) / 100.0
                if (who.isNotEmpty() && amt > 0.0) {
                    splits.add(
                        SplitIou(
                            userId = userId,
                            who = who.take(80),
                            direction = dir,
                            amount = amt,
                            dateStr = o.optString("dateStr", o.optString("date", IndiaFinanceEngine.todayIsoDate())),
                            note = o.optString("note", "").takeIf { it.isNotBlank() }?.take(200)
                        )
                    )
                }
            }
        }

        val rules = mutableListOf<AutoRule>()
        root.optJSONArray("autoRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kw = o.optString("keyword", "").trim()
                val cat = o.optString("category", "").trim()
                if (kw.isNotEmpty() && cat.isNotEmpty()) {
                    rules.add(AutoRule(userId = userId, keyword = kw.take(80), category = cat.take(40)))
                }
            }
        }

        val settings = root.optJSONObject("settings")
        return ParsedBackupPayload(
            transactions = txns,
            budgets = budgets,
            goals = goals,
            accounts = accounts,
            splits = splits,
            autoRules = rules,
            currencySymbol = settings?.optString("currencySymbol", "")?.takeIf { it.isNotBlank() },
            currencyCode = settings?.optString("currencyCode", "")?.takeIf { it.isNotBlank() },
            languageCode = settings?.optString("languageCode", "")?.takeIf { it.isNotBlank() },
            upiId = settings?.optString("upiId", "")?.takeIf { it.isNotBlank() },
            formatLabel = "Plumb Android Backup"
        )
    }

    fun millisToYmd(millis: Long): String = ymdFormat.format(Date(millis))

    fun ymdToMillis(ymd: String): Long {
        val parsed = IndiaFinanceEngine.parseYmd(ymd) ?: return System.currentTimeMillis()
        return Calendar.getInstance().apply {
            clear()
            set(parsed.first, parsed.second - 1, parsed.third, 12, 0, 0)
        }.timeInMillis
    }
}
