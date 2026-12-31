package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import com.example.data.EntryType
import com.example.data.entryType
import com.example.viewmodel.FinTrackDashboardData
import com.example.viewmodel.PaceStatus
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

class NotificationSettingsStore internal constructor(
    private val prefs: SharedPreferences
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    fun loadSettings(profileScopeKey: String): NotificationSettings = NotificationSettings(
        dailyCheckInEnabled = prefs.getBoolean("${profileScopeKey}_daily_enabled", false),
        dailyCheckInHour = prefs.getInt("${profileScopeKey}_daily_hour", 21).coerceIn(0, 23),
        dailyCheckInMinute = prefs.getInt("${profileScopeKey}_daily_minute", 0).coerceIn(0, 59),
        weeklySummaryEnabled = prefs.getBoolean("${profileScopeKey}_weekly_enabled", true),
        billRemindersEnabled = prefs.getBoolean("${profileScopeKey}_bills_enabled", true),
        budgetAlertsEnabled = prefs.getBoolean("${profileScopeKey}_budget_alerts_enabled", true),
        monthlyComparisonEnabled = prefs.getBoolean("${profileScopeKey}_monthly_comparison_enabled", false)
    )

    fun saveSettings(profileScopeKey: String, settings: NotificationSettings) {
        val wasEnabled = prefs.getBoolean("${profileScopeKey}_monthly_comparison_enabled", false)
        prefs.edit().apply {
            putString(KEY_ACTIVE_SCOPE, profileScopeKey)
            putBoolean("${profileScopeKey}_daily_enabled", settings.dailyCheckInEnabled)
            putInt("${profileScopeKey}_daily_hour", settings.dailyCheckInHour.coerceIn(0, 23))
            putInt("${profileScopeKey}_daily_minute", settings.dailyCheckInMinute.coerceIn(0, 59))
            putBoolean("${profileScopeKey}_weekly_enabled", settings.weeklySummaryEnabled)
            putBoolean("${profileScopeKey}_bills_enabled", settings.billRemindersEnabled)
            putBoolean("${profileScopeKey}_budget_alerts_enabled", settings.budgetAlertsEnabled)
            putBoolean("${profileScopeKey}_monthly_comparison_enabled", settings.monthlyComparisonEnabled)
            if (settings.monthlyComparisonEnabled && !wasEnabled) {
                putString(
                    "${profileScopeKey}_monthly_armed_from",
                    NotificationLogic.monthKeyForMillis(System.currentTimeMillis())
                )
            } else if (!settings.monthlyComparisonEnabled) {
                remove("${profileScopeKey}_monthly_armed_from")
            }
        }.apply()
    }

    fun getActiveProfileScope(): String =
        prefs.getString(KEY_ACTIVE_SCOPE, "default").orEmpty().ifBlank { "default" }

    fun setActiveProfileScope(profileScopeKey: String) {
        prefs.edit().putString(KEY_ACTIVE_SCOPE, profileScopeKey).apply()
    }

    fun saveSnapshot(profileScopeKey: String, snapshot: NotificationSnapshot) {
        val billsArr = JSONArray().apply {
            snapshot.recurringBills.forEach { b ->
                put(
                    JSONObject().apply {
                        put("merchant", b.merchant)
                        put("category", b.category)
                        put("amount", b.amount)
                        put("dueDayOfMonth", b.dueDayOfMonth)
                    }
                )
            }
        }
        val budgetsArr = JSONArray().apply {
            snapshot.categoryBudgets.forEach { cb ->
                put(
                    JSONObject().apply {
                        put("category", cb.category)
                        put("spent", cb.spent)
                        put("limit", cb.limit)
                    }
                )
            }
        }
        val monthlyTotalsObj = JSONObject().apply {
            snapshot.monthlyExpenseTotals.forEach { (mk, total) -> put(mk, total) }
        }
        val monthlyCountsObj = JSONObject().apply {
            snapshot.monthlyExpenseCounts.forEach { (mk, cnt) -> put(mk, cnt) }
        }
        val obj = JSONObject().apply {
            put("currencySymbol", snapshot.currencySymbol)
            put("privacyBlurEnabled", snapshot.privacyBlurEnabled)
            put("monthKey", snapshot.monthKey)
            put("leftToSpendToday", snapshot.leftToSpendToday)
            put("daysLeftInCycle", snapshot.daysLeftInCycle)
            put("weeklySpent", snapshot.weeklySpent)
            put("weeklyTopCategory", snapshot.weeklyTopCategory.orEmpty())
            put("isAheadOfPace", snapshot.isAheadOfPace)
            put("recurringBills", billsArr)
            put("categoryBudgets", budgetsArr)
            put("monthlyExpenseTotals", monthlyTotalsObj)
            put("monthlyExpenseCounts", monthlyCountsObj)
        }
        prefs.edit()
            .putString(KEY_ACTIVE_SCOPE, profileScopeKey)
            .putString("${profileScopeKey}_snapshot", obj.toString())
            .apply()
    }

    fun loadSnapshot(profileScopeKey: String): NotificationSnapshot? {
        val raw = prefs.getString("${profileScopeKey}_snapshot", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val bills = buildList {
                val arr = o.optJSONArray("recurringBills")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val b = arr.optJSONObject(i) ?: continue
                        add(
                            BillSnapshot(
                                merchant = b.optString("merchant", ""),
                                category = b.optString("category", "Bills"),
                                amount = b.optDouble("amount", 0.0),
                                dueDayOfMonth = b.optInt("dueDayOfMonth", 1)
                            )
                        )
                    }
                }
            }
            val budgets = buildList {
                val arr = o.optJSONArray("categoryBudgets")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val b = arr.optJSONObject(i) ?: continue
                        add(
                            BudgetAlertInput(
                                category = b.optString("category", ""),
                                spent = b.optDouble("spent", 0.0),
                                limit = b.optDouble("limit", 0.0)
                            )
                        )
                    }
                }
            }
            val monthlyTotals = mutableMapOf<String, Double>()
            o.optJSONObject("monthlyExpenseTotals")?.let { mt ->
                val keys = mt.keys()
                while (keys.hasNext()) {
                    val mk = keys.next()
                    monthlyTotals[mk] = mt.optDouble(mk, 0.0)
                }
            }
            val monthlyCounts = mutableMapOf<String, Int>()
            o.optJSONObject("monthlyExpenseCounts")?.let { mc ->
                val keys = mc.keys()
                while (keys.hasNext()) {
                    val mk = keys.next()
                    monthlyCounts[mk] = mc.optInt(mk, 0)
                }
            }
            NotificationSnapshot(
                currencySymbol = o.optString("currencySymbol", "₹").ifBlank { "₹" },
                privacyBlurEnabled = o.optBoolean("privacyBlurEnabled", false),
                monthKey = o.optString("monthKey", ""),
                leftToSpendToday = o.optDouble("leftToSpendToday", 0.0),
                daysLeftInCycle = o.optInt("daysLeftInCycle", 0),
                weeklySpent = o.optDouble("weeklySpent", 0.0),
                weeklyTopCategory = o.optString("weeklyTopCategory", "").takeIf { it.isNotBlank() },
                isAheadOfPace = o.optBoolean("isAheadOfPace", true),
                recurringBills = bills,
                categoryBudgets = budgets,
                monthlyExpenseTotals = monthlyTotals,
                monthlyExpenseCounts = monthlyCounts
            )
        }.getOrNull()
    }

    fun loadSentBudgetKeys(profileScopeKey: String): Set<String> =
        prefs.getStringSet("${profileScopeKey}_sent_budget_keys", emptySet()).orEmpty().toSet()

    fun markBudgetKeysSent(profileScopeKey: String, newKeys: Set<String>) {
        if (newKeys.isEmpty()) return
        val merged = (loadSentBudgetKeys(profileScopeKey) + newKeys).toList().takeLast(MAX_DEDUP_KEYS).toSet()
        prefs.edit().putStringSet("${profileScopeKey}_sent_budget_keys", merged).apply()
    }

    fun loadSentBillKeys(profileScopeKey: String): Set<String> =
        prefs.getStringSet("${profileScopeKey}_sent_bill_keys", emptySet()).orEmpty().toSet()

    fun markBillKeysSent(profileScopeKey: String, newKeys: Set<String>) {
        if (newKeys.isEmpty()) return
        val merged = (loadSentBillKeys(profileScopeKey) + newKeys).toList().takeLast(MAX_DEDUP_KEYS).toSet()
        prefs.edit().putStringSet("${profileScopeKey}_sent_bill_keys", merged).apply()
    }

    fun loadSentMonthlyKeys(profileScopeKey: String): Set<String> =
        prefs.getStringSet("${profileScopeKey}_sent_monthly_keys", emptySet()).orEmpty().toSet()

    fun markMonthlyKeySent(profileScopeKey: String, dedupKey: String) {
        if (dedupKey.isBlank()) return
        val merged = (loadSentMonthlyKeys(profileScopeKey) + dedupKey).toList().takeLast(MAX_MONTHLY_KEYS).toSet()
        prefs.edit().putStringSet("${profileScopeKey}_sent_monthly_keys", merged).apply()
    }

    fun loadMonthlyArmedFrom(profileScopeKey: String): String? =
        prefs.getString("${profileScopeKey}_monthly_armed_from", null)?.takeIf { it.isNotBlank() }

    fun setMonthlyArmedFrom(profileScopeKey: String, monthKey: String?) {
        val editor = prefs.edit()
        if (monthKey.isNullOrBlank()) {
            editor.remove("${profileScopeKey}_monthly_armed_from")
        } else {
            editor.putString("${profileScopeKey}_monthly_armed_from", monthKey)
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "plumb_notifications_v1"
        private const val KEY_ACTIVE_SCOPE = "active_profile_scope"
        private const val MAX_DEDUP_KEYS = 200
        private const val MAX_MONTHLY_KEYS = 36
        private const val MAX_CACHED_MONTHS = 24

        fun buildSnapshotFromDashboard(
            data: FinTrackDashboardData,
            privacyBlur: Boolean,
            nowMillis: Long = System.currentTimeMillis()
        ): NotificationSnapshot {
            val sevenDaysAgo = nowMillis - 7L * 24L * 60L * 60L * 1000L
            val recentExpenses = data.allTransactions.filter {
                it.entryType() == EntryType.EXPENSE && it.occurredAtMillis in sevenDaysAgo..nowMillis
            }
            val weeklySpent = recentExpenses.sumOf { it.amount }
            val weeklyTopCategory = recentExpenses
                .groupBy { it.category }
                .maxByOrNull { (_, txns) -> txns.sumOf { it.amount } }
                ?.key

            val (monthlyTotals, monthlyCounts) = NotificationLogic.aggregateMonthlyExpenses(
                transactions = data.allTransactions,
                maxMonths = MAX_CACHED_MONTHS
            )

            val billMap = LinkedHashMap<String, BillSnapshot>()
            data.recurringTransactions.forEach { tx ->
                val key = tx.merchant.trim().lowercase(Locale.US)
                if (key.isNotBlank() && key !in billMap) {
                    val cal = Calendar.getInstance().apply { timeInMillis = tx.occurredAtMillis }
                    billMap[key] = BillSnapshot(
                        merchant = tx.merchant,
                        category = tx.category,
                        amount = tx.amount,
                        dueDayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, 31)
                    )
                }
            }

            val budgets = data.categoryBudgetRows.mapNotNull { row ->
                val lim = row.limitAmount ?: return@mapNotNull null
                if (lim <= 0.0) return@mapNotNull null
                BudgetAlertInput(
                    category = row.category,
                    spent = row.spent,
                    limit = lim
                )
            }

            return NotificationSnapshot(
                currencySymbol = data.profile.currencySymbol.ifBlank { "₹" },
                privacyBlurEnabled = privacyBlur,
                monthKey = data.pace.selectedMonthKey,
                leftToSpendToday = data.pace.dailySafeAllowance.coerceAtLeast(0.0),
                daysLeftInCycle = data.pace.daysLeft.coerceAtLeast(0),
                weeklySpent = weeklySpent,
                weeklyTopCategory = weeklyTopCategory,
                isAheadOfPace = data.pace.status != PaceStatus.OVER && data.pace.diffFromEvenPace <= 0.0,
                recurringBills = billMap.values.toList(),
                categoryBudgets = budgets,
                monthlyExpenseTotals = monthlyTotals,
                monthlyExpenseCounts = monthlyCounts
            )
        }
    }
}
