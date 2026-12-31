package com.example.notifications

import com.example.data.EntryType
import com.example.data.Transaction
import com.example.data.entryType
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

enum class NotificationTarget(val extraValue: String) {
    OVERVIEW("overview"),
    BUDGETS("budgets"),
    BILLS("bills"),
    SETTINGS_NOTIFICATIONS("settings_notifications");

    companion object {
        const val EXTRA_KEY = "plumb_notification_target"

        fun fromExtra(raw: String?): NotificationTarget? =
            entries.firstOrNull { it.extraValue.equals(raw, ignoreCase = true) }
    }
}

data class NotificationSettings(
    val dailyCheckInEnabled: Boolean = false,
    val dailyCheckInHour: Int = 21,
    val dailyCheckInMinute: Int = 0,
    val weeklySummaryEnabled: Boolean = true,
    val billRemindersEnabled: Boolean = true,
    val budgetAlertsEnabled: Boolean = true,
    val monthlyComparisonEnabled: Boolean = false
)

enum class BudgetAlertThreshold(val percent: Int) {
    WARNING_80(80),
    EXCEEDED_100(100)
}

data class BudgetAlertInput(
    val category: String,
    val spent: Double,
    val limit: Double
)

data class BudgetAlertEvent(
    val category: String,
    val monthKey: String,
    val threshold: BudgetAlertThreshold,
    val spent: Double,
    val limit: Double,
    val percentUsed: Int
)

data class BudgetEvaluationResult(
    val events: List<BudgetAlertEvent>,
    val keysToMarkSent: Set<String>
)

enum class BillTiming(val keySuffix: String) {
    DUE_TOMORROW("tomorrow"),
    DUE_TODAY("today")
}

data class BillSnapshot(
    val merchant: String,
    val category: String,
    val amount: Double,
    val dueDayOfMonth: Int
)

data class BillReminderEvent(
    val bill: BillSnapshot,
    val timing: BillTiming,
    val dedupKey: String
)

data class NotificationSnapshot(
    val currencySymbol: String = "₹",
    val privacyBlurEnabled: Boolean = false,
    val monthKey: String = "",
    val leftToSpendToday: Double = 0.0,
    val daysLeftInCycle: Int = 0,
    val weeklySpent: Double = 0.0,
    val weeklyTopCategory: String? = null,
    val isAheadOfPace: Boolean = true,
    val recurringBills: List<BillSnapshot> = emptyList(),
    val categoryBudgets: List<BudgetAlertInput> = emptyList(),
    val monthlyExpenseTotals: Map<String, Double> = emptyMap(),
    val monthlyExpenseCounts: Map<String, Int> = emptyMap()
)

data class MonthlyExpenseSummary(
    val completedMonthKey: String,
    val previousMonthKey: String,
    val completedMonthExpense: Double,
    val previousMonthExpense: Double,
    val absoluteChange: Double,
    val percentChange: Double?,
    val completedCount: Int,
    val previousCount: Int
)

data class NotificationMessage(
    val title: String,
    val body: String,
    val target: NotificationTarget
)

object NotificationLogic {

    fun budgetAlertKey(
        monthKey: String,
        category: String,
        threshold: BudgetAlertThreshold
    ): String {
        val cleanMonth = monthKey.trim().lowercase(Locale.US)
        val cleanCat = category.trim().lowercase(Locale.US)
        return "budget_${cleanMonth}_${cleanCat}_${threshold.percent}"
    }

    /**
     * Evaluates category budgets against 80% and 100% limits.
     * - Fires once at >= 80% and once at >= 100% per category per month.
     * - Never repeats for the same category + threshold in the same month.
     * - If a category jumps directly past 100%, fires the 100% alert and marks both 80% and 100%
     *   handled so a stale 80% alert does not fire later in the same month.
     */
    fun evaluateBudgetAlerts(
        budgets: List<BudgetAlertInput>,
        monthKey: String,
        alreadySentKeys: Set<String>
    ): BudgetEvaluationResult {
        if (monthKey.isBlank()) return BudgetEvaluationResult(emptyList(), emptySet())

        val events = mutableListOf<BudgetAlertEvent>()
        val keysToMark = mutableSetOf<String>()

        budgets.forEach { item ->
            if (item.category.isBlank() || item.limit <= 0.0 || item.spent <= 0.0) return@forEach
            val ratio = item.spent / item.limit
            val pct = floor(ratio * 100.0 + 1e-9).roundToInt()

            val key80 = budgetAlertKey(monthKey, item.category, BudgetAlertThreshold.WARNING_80)
            val key100 = budgetAlertKey(monthKey, item.category, BudgetAlertThreshold.EXCEEDED_100)

            when {
                ratio >= 1.0 - 1e-9 -> {
                    if (key100 !in alreadySentKeys && key100 !in keysToMark) {
                        events.add(
                            BudgetAlertEvent(
                                category = item.category,
                                monthKey = monthKey,
                                threshold = BudgetAlertThreshold.EXCEEDED_100,
                                spent = item.spent,
                                limit = item.limit,
                                percentUsed = pct.coerceAtLeast(100)
                            )
                        )
                        keysToMark.add(key100)
                        keysToMark.add(key80)
                    }
                }
                ratio >= 0.8 - 1e-9 -> {
                    if (key80 !in alreadySentKeys && key80 !in keysToMark) {
                        events.add(
                            BudgetAlertEvent(
                                category = item.category,
                                monthKey = monthKey,
                                threshold = BudgetAlertThreshold.WARNING_80,
                                spent = item.spent,
                                limit = item.limit,
                                percentUsed = pct.coerceIn(80, 99)
                            )
                        )
                        keysToMark.add(key80)
                    }
                }
            }
        }

        return BudgetEvaluationResult(events = events, keysToMarkSent = keysToMark)
    }

    /**
     * Evaluates recurring bills due today or tomorrow (including month rollover).
     */
    fun evaluateBillReminders(
        bills: List<BillSnapshot>,
        today: Calendar,
        alreadySentKeys: Set<String>
    ): List<BillReminderEvent> {
        val todayCal = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tomorrowCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
        val todayMaxDay = todayCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val todayStamp = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            todayCal.get(Calendar.YEAR),
            todayCal.get(Calendar.MONTH) + 1,
            todayDay
        )

        val tomorrowDay = tomorrowCal.get(Calendar.DAY_OF_MONTH)
        val tomorrowMaxDay = tomorrowCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val seen = mutableSetOf<String>()
        val results = mutableListOf<BillReminderEvent>()

        bills.forEach { bill ->
            val rawDay = bill.dueDayOfMonth.coerceIn(1, 31)
            val clampedTodayDue = rawDay.coerceAtMost(todayMaxDay)
            val clampedTomorrowDue = rawDay.coerceAtMost(tomorrowMaxDay)
            val normMerchant = bill.merchant.trim().lowercase(Locale.US)
            if (normMerchant.isBlank()) return@forEach

            val timing = when {
                clampedTodayDue == todayDay -> BillTiming.DUE_TODAY
                clampedTomorrowDue == tomorrowDay -> BillTiming.DUE_TOMORROW
                else -> null
            } ?: return@forEach

            val dedupKey = "bill_${todayStamp}_${normMerchant}_${timing.keySuffix}"
            if (dedupKey !in alreadySentKeys && seen.add(dedupKey)) {
                results.add(BillReminderEvent(bill = bill, timing = timing, dedupKey = dedupKey))
            }
        }

        return results
    }

    // --- Privacy-Blur-Aware Copy Builders ---

    fun buildDailyCheckInMessage(
        leftToSpendToday: Double,
        daysLeftInCycle: Int,
        currencySymbol: String,
        privacyBlur: Boolean
    ): NotificationMessage {
        if (privacyBlur) {
            return NotificationMessage(
                title = "Daily check-in",
                body = "Your daily spending check-in is ready. Open Plumb to check your pace.",
                target = NotificationTarget.OVERVIEW
            )
        }
        val safeAmt = formatCompactAmount(leftToSpendToday.coerceAtLeast(0.0), currencySymbol)
        val daysText = if (daysLeftInCycle == 1) "1 day left" else "$daysLeftInCycle days left"
        return NotificationMessage(
            title = "Daily check-in",
            body = "$safeAmt left to spend today · $daysText in this cycle.",
            target = NotificationTarget.OVERVIEW
        )
    }

    fun buildWeeklySummaryMessage(
        spentThisWeek: Double,
        topCategory: String?,
        isAheadOfPace: Boolean,
        currencySymbol: String,
        privacyBlur: Boolean
    ): NotificationMessage {
        if (privacyBlur) {
            return NotificationMessage(
                title = "Weekly summary",
                body = "Your Sunday spending recap is ready. Open Plumb to review this week.",
                target = NotificationTarget.OVERVIEW
            )
        }
        val spentText = formatCompactAmount(spentThisWeek.coerceAtLeast(0.0), currencySymbol)
        val topPart = topCategory?.takeIf { it.isNotBlank() }?.let { " · Top: $it" } ?: ""
        val pacePart = if (isAheadOfPace) "Ahead of pace." else "Behind pace."
        return NotificationMessage(
            title = "Weekly summary",
            body = "Spent $spentText this week$topPart · $pacePart",
            target = NotificationTarget.OVERVIEW
        )
    }

    fun buildBillReminderMessage(
        event: BillReminderEvent,
        currencySymbol: String,
        privacyBlur: Boolean
    ): NotificationMessage {
        val whenWord = if (event.timing == BillTiming.DUE_TODAY) "today" else "tomorrow"
        if (privacyBlur) {
            return NotificationMessage(
                title = "Upcoming bill reminder",
                body = "A recurring bill is due $whenWord. Open Plumb to review your bills.",
                target = NotificationTarget.BILLS
            )
        }
        val amtText = formatCompactAmount(event.bill.amount, currencySymbol)
        return NotificationMessage(
            title = if (event.timing == BillTiming.DUE_TODAY) "Bill due today" else "Bill due tomorrow",
            body = "${event.bill.merchant} ($amtText) is due $whenWord.",
            target = NotificationTarget.BILLS
        )
    }

    fun buildBudgetAlertMessage(
        event: BudgetAlertEvent,
        currencySymbol: String,
        privacyBlur: Boolean
    ): NotificationMessage {
        if (privacyBlur) {
            val body = if (event.threshold == BudgetAlertThreshold.EXCEEDED_100) {
                "A category budget has reached its monthly limit. Open Plumb to review."
            } else {
                "A category budget is nearing its monthly limit. Open Plumb to review."
            }
            return NotificationMessage(
                title = "Budget alert",
                body = body,
                target = NotificationTarget.BUDGETS
            )
        }
        val spentStr = formatCompactAmount(event.spent, currencySymbol)
        val limitStr = formatCompactAmount(event.limit, currencySymbol)
        return if (event.threshold == BudgetAlertThreshold.EXCEEDED_100) {
            NotificationMessage(
                title = "${event.category} budget reached",
                body = "${event.category} passed 100% of its $limitStr limit ($spentStr spent).",
                target = NotificationTarget.BUDGETS
            )
        } else {
            NotificationMessage(
                title = "${event.category} at ${event.percentUsed}% of budget",
                body = "You've spent $spentStr of your $limitStr ${event.category} limit this month.",
                target = NotificationTarget.BUDGETS
            )
        }
    }

    fun buildTestNotificationMessage(privacyBlur: Boolean): NotificationMessage {
        return NotificationMessage(
            title = "Plumb notifications are working",
            body = if (privacyBlur) {
                "Test alert received. Amounts stay hidden while Privacy blur is on."
            } else {
                "Daily check-ins, weekly recaps, bill reminders, and budget alerts are ready."
            },
            target = NotificationTarget.SETTINGS_NOTIFICATIONS
        )
    }

    fun formatTime12Hour(hour24: Int, minute: Int): String {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val suffix = if (h >= 12) "PM" else "AM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
    }

    fun computeInitialDelayMillisForDaily(
        nowMillis: Long,
        targetHour: Int,
        targetMinute: Int
    ): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
            set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }

    fun computeInitialDelayMillisForSundayEvening(
        nowMillis: Long,
        hour: Int = 19,
        minute: Int = 0
    ): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }

    private fun formatCompactAmount(amount: Double, currencySymbol: String): String {
        val useIndian = currencySymbol == "₹" || currencySymbol.equals("INR", ignoreCase = true)
        return "$currencySymbol${com.example.viewmodel.FinTrackViewModel.formatAmount(amount, useIndianGrouping = useIndian)}"
    }

    // --- Month-End Spending Comparison (On-Device Only, No Network) ---

    private val MONTH_KEY_REGEX = Regex("""^\d{4}-(0[1-9]|1[0-2])$""")

    fun isValidMonthKey(raw: String): Boolean = MONTH_KEY_REGEX.matches(raw.trim())

    fun monthKeyForMillis(
        timeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { this.timeInMillis = timeMillis }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        if (!isValidMonthKey(monthKey)) return monthKeyForMillis(System.currentTimeMillis())
        val parts = monthKey.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthLabel(monthKey: String): String {
        if (!isValidMonthKey(monthKey)) return monthKey
        val parts = monthKey.split("-")
        val year = parts[0].toInt()
        val month = parts[1].toInt()
        val names = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return "${names[month - 1]} $year"
    }

    fun monthlyComparisonDedupKey(completedMonthKey: String): String =
        "monthly_comparison_${completedMonthKey.trim()}"

    /**
     * Aggregates true EXPENSE totals and counts per calendar month key (YYYY-MM).
     * Strictly excludes INCOME and TRANSFER using Plumb's real [com.example.data.entryType] definition.
     */
    fun aggregateMonthlyExpenses(
        transactions: List<com.example.data.Transaction>,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault(),
        maxMonths: Int = 24
    ): Pair<Map<String, Double>, Map<String, Int>> {
        val totals = sortedMapOf<String, Double>()
        val counts = sortedMapOf<String, Int>()
        transactions.forEach { tx ->
            if (tx.entryType() != EntryType.EXPENSE) return@forEach
            if (tx.amount <= 0.0) return@forEach
            val mk = tx.monthKey.trim().takeIf { isValidMonthKey(it) }
                ?: monthKeyForMillis(tx.occurredAtMillis, timeZone)
            totals[mk] = (totals[mk] ?: 0.0) + tx.amount
            counts[mk] = (counts[mk] ?: 0) + 1
        }
        if (totals.size <= maxMonths) {
            return totals to counts
        }
        val keepKeys = totals.keys.toList().takeLast(maxMonths).toSet()
        return totals.filterKeys { it in keepKeys } to counts.filterKeys { it in keepKeys }
    }

    /**
     * Computes just-completed calendar month true expense versus the preceding calendar month
     * from a list of real ledger transactions. Correctly handles January / year rollover.
     */
    fun computeMonthlyComparison(
        transactions: List<com.example.data.Transaction>,
        referenceTimeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): MonthlyExpenseSummary {
        val (totals, counts) = aggregateMonthlyExpenses(
            transactions = transactions,
            timeZone = timeZone,
            maxMonths = Int.MAX_VALUE
        )
        return computeMonthlyComparisonFromAggregates(
            monthlyTotals = totals,
            monthlyCounts = counts,
            referenceTimeMillis = referenceTimeMillis,
            timeZone = timeZone
        )
    }

    fun computeMonthlyComparisonFromAggregates(
        monthlyTotals: Map<String, Double>,
        monthlyCounts: Map<String, Int>,
        referenceTimeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): MonthlyExpenseSummary {
        val currentMonthKey = monthKeyForMillis(referenceTimeMillis, timeZone)
        val completedKey = shiftMonthKey(currentMonthKey, -1)
        val previousKey = shiftMonthKey(completedKey, -1)
        val completedExpense = (monthlyTotals[completedKey] ?: 0.0).coerceAtLeast(0.0)
        val previousExpense = (monthlyTotals[previousKey] ?: 0.0).coerceAtLeast(0.0)
        val absChange = completedExpense - previousExpense
        val pctChange = if (previousExpense > 0.0) {
            ((completedExpense - previousExpense) / previousExpense) * 100.0
        } else {
            null
        }
        return MonthlyExpenseSummary(
            completedMonthKey = completedKey,
            previousMonthKey = previousKey,
            completedMonthExpense = completedExpense,
            previousMonthExpense = previousExpense,
            absoluteChange = absChange,
            percentChange = pctChange,
            completedCount = monthlyCounts[completedKey] ?: 0,
            previousCount = monthlyCounts[previousKey] ?: 0
        )
    }

    /**
     * Returns the completed month key to dispatch if enabled, armed, and not already sent.
     * Supports automatic catch-up after reboot or Doze while guaranteeing idempotency.
     */
    fun shouldDispatchMonthlyComparison(
        nowMillis: Long,
        enabled: Boolean,
        alreadySentKeys: Set<String>,
        armedFromMonthKey: String? = null,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String? {
        if (!enabled) return null
        val currentMonthKey = monthKeyForMillis(nowMillis, timeZone)
        val completedKey = shiftMonthKey(currentMonthKey, -1)
        // If opted in mid-month (armedFrom = "2026-12"), wait until "2026-12" completes (Jan 1+).
        if (!armedFromMonthKey.isNullOrBlank() && isValidMonthKey(armedFromMonthKey) && completedKey < armedFromMonthKey) {
            return null
        }
        val dedupKey = monthlyComparisonDedupKey(completedKey)
        return if (dedupKey in alreadySentKeys) null else completedKey
    }

    /**
     * Public lock-screen-safe message — NEVER includes rupee totals, percentages, or ledger data.
     */
    fun buildMonthlyComparisonPublicMessage(): NotificationMessage = NotificationMessage(
        title = "Monthly spending report",
        body = "Your completed month comparison is ready. Unlock to view.",
        target = NotificationTarget.OVERVIEW
    )

    fun buildMonthlyComparisonMessage(
        summary: MonthlyExpenseSummary,
        currencySymbol: String,
        privacyBlur: Boolean
    ): NotificationMessage {
        val completedLabel = formatMonthLabel(summary.completedMonthKey)
        val previousLabel = formatMonthLabel(summary.previousMonthKey)
        if (privacyBlur) {
            return NotificationMessage(
                title = "$completedLabel spending report",
                body = "Your comparison of $completedLabel vs $previousLabel is ready. Open Plumb to view.",
                target = NotificationTarget.OVERVIEW
            )
        }
        val completedStr = formatCompactAmount(summary.completedMonthExpense, currencySymbol)
        val previousStr = formatCompactAmount(summary.previousMonthExpense, currencySymbol)
        val body = when {
            summary.completedMonthExpense <= 0.0 && summary.previousMonthExpense <= 0.0 -> {
                "No expenses recorded in $completedLabel or $previousLabel. Tap to review your ledger."
            }
            summary.previousMonthExpense <= 0.0 -> {
                "$completedLabel: $completedStr vs $previousStr in $previousLabel (+$completedStr, no prior baseline)."
            }
            else -> {
                val sign = when {
                    summary.absoluteChange > 0.005 -> "+"
                    summary.absoluteChange < -0.005 -> "-"
                    else -> ""
                }
                val diffStr = "$sign${formatCompactAmount(kotlin.math.abs(summary.absoluteChange), currencySymbol)}"
                val pctRounded = (summary.percentChange ?: 0.0).roundToInt()
                val pctStr = when {
                    pctRounded > 0 -> "+$pctRounded%"
                    pctRounded < 0 -> "$pctRounded%"
                    else -> "0%"
                }
                "$completedLabel: $completedStr vs $previousStr in $previousLabel ($diffStr, $pctStr)."
            }
        }
        return NotificationMessage(
            title = "$completedLabel vs $previousLabel spending",
            body = body,
            target = NotificationTarget.OVERVIEW
        )
    }

    /**
     * Computes delay in milliseconds until the next local 1st-of-month morning (default 09:00).
     * Handles December -> January rollover cleanly.
     */
    fun computeInitialDelayMillisForFirstOfMonthMorning(
        nowMillis: Long,
        targetHour: Int = 9,
        targetMinute: Int = 0,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        val target = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
            set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.MONTH, 1)
            }
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }
}
