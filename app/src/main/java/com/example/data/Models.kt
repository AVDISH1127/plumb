package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class EntryType(val label: String, val defaultStatusTag: String) {
    EXPENSE("Expense", "Cleared"),
    INCOME("Income", "Income"),
    TRANSFER("Transfer", "Transfer")
}

enum class PlumbAccent(val id: String, val label: String, val lightHex: Long, val darkHex: Long) {
    TEAL("teal", "Plumb Teal", 0xFF0B5C57, 0xFF5FC4BA),
    OCEAN("ocean", "Ocean Cobalt", 0xFF1A5699, 0xFF69B0F5),
    FOREST("forest", "Forest Sage", 0xFF23683E, 0xFF6ED394),
    TERRACOTTA("terracotta", "Terracotta", 0xFFA64B2A, 0xFFF09A7A),
    INDIGO("indigo", "Royal Indigo", 0xFF474399, 0xFFA39FF5),
    BERRY("berry", "Berry Rose", 0xFF8C335E, 0xFFE88CB5);

    companion object {
        const val CUSTOM_PREFIX = "custom:"

        fun fromId(id: String?): PlumbAccent = entries.firstOrNull { it.id == id } ?: TEAL

        fun isCustomId(id: String?): Boolean = parseCustomHex(id) != null

        fun customId(argbOrRgb: Long): String {
            val rgb = argbOrRgb and 0xFFFFFFL
            return String.format(Locale.US, "%s#%06X", CUSTOM_PREFIX, rgb)
        }

        fun parseCustomHex(id: String?): Long? {
            if (id.isNullOrBlank()) return null
            val raw = when {
                id.startsWith(CUSTOM_PREFIX, ignoreCase = true) -> id.removeRange(0, CUSTOM_PREFIX.length)
                id.startsWith("#") -> id
                else -> return null
            }.trim().removePrefix("#")
            if (raw.length != 6) return null
            val parsed = raw.toLongOrNull(16) ?: return null
            return 0xFF000000L or parsed
        }

        fun formatHexLabel(argbOrRgb: Long): String {
            val rgb = argbOrRgb and 0xFFFFFFL
            return String.format(Locale.US, "#%06X", rgb)
        }

        fun displayLabel(id: String?): String {
            val custom = parseCustomHex(id)
            return if (custom != null) {
                "Custom (${formatHexLabel(custom)})"
            } else {
                fromId(id).label
            }
        }
    }
}

enum class PlumbBackgroundStyle(val id: String, val label: String) {
    SOFT_MESH("soft_mesh", "Soft Mesh"),
    AURORA("aurora", "Aurora"),
    CRISP_PAPER("crisp_paper", "Crisp Paper"),
    LEDGER_GRID("ledger_grid", "Ledger Grid"),
    WARM_LINEN("warm_linen", "Warm Linen");

    companion object {
        fun fromId(id: String?): PlumbBackgroundStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SOFT_MESH
    }
}

enum class PlumbCardSurface(val id: String, val label: String) {
    TRANSLUCENT_GLASS("translucent_glass", "Translucent glass"),
    CRISP_SOLID("crisp_solid", "Crisp solid");

    companion object {
        fun fromId(id: String?): PlumbCardSurface =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TRANSLUCENT_GLASS
    }
}

enum class PlumbCurrency(val code: String, val symbol: String, val label: String) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    AUD("AUD", "A$", "Australian Dollar (A$)"),
    CAD("CAD", "C$", "Canadian Dollar (C$)"),
    SGD("SGD", "S$", "Singapore Dollar (S$)"),
    AED("AED", "AED ", "UAE Dirham (AED)");

    companion object {
        fun fromCode(code: String?): PlumbCurrency = entries.firstOrNull { it.code.equals(code, true) } ?: INR
    }
}

enum class PlumbLanguage(val code: String, val label: String) {
    EN("en", "English"),
    HI("hi", "हिन्दी (Hindi)"),
    ES("es", "Español"),
    FR("fr", "Français"),
    DE("de", "Deutsch"),
    AR("ar", "العربية");

    companion object {
        fun fromCode(code: String?): PlumbLanguage = entries.firstOrNull { it.code.equals(code, true) } ?: EN
    }
}

enum class AccountKind(val key: String, val label: String, val isLiability: Boolean) {
    BANK("bank", "Bank", false),
    CASH("cash", "Cash", false),
    INVEST("invest", "Investment", false),
    CARD("card", "Credit Card", true),
    DEBT("debt", "Loan / Debt", true);

    companion object {
        fun fromKey(key: String?): AccountKind = entries.firstOrNull { it.key.equals(key, true) } ?: BANK
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Plumb Member",
    val email: String? = null,
    val monthlyBudgetLimit: Double = 42000.0,
    val currencySymbol: String = "₹",
    val currencyCode: String? = "INR",
    val languageCode: String? = "en",
    val accentId: String? = "teal",
    val upiId: String? = null,
    val mixNeeds: Int? = 50,
    val mixWants: Int? = 30,
    val mixSaved: Int? = 20,
    val customCategories: List<String> = emptyList(),
    val seededDemoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Transaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val merchant: String = "",
    val amount: Double = 0.0,
    val category: String = "Groceries",
    val paymentMethod: String = "UPI · GPay",
    val statusTag: String = "Cleared",
    val monthKey: String = "",
    val dateLabel: String = "",
    val timeLabel: String = "12:00 PM",
    val occurredAtMillis: Long = System.currentTimeMillis(),
    val taxDeductible: Boolean = false,
    val recurring: Boolean = false,
    val note: String? = null,
    val taxTag: String? = null, // "", "80C", "80D", "NPS", "HRA", "Business"
    val reimbStatus: String? = null, // "", "pending", "claimed"
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val refNumber: String? = null,
    val importSource: String? = null,
    val importPage: Int? = null,
    val importRowIndex: Int? = null,
    val importRawLine: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val limitAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val deadline: String? = null,
    val monthlyTarget: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Account(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val kind: String = "bank", // bank, cash, invest, card, debt
    val balance: Double = 0.0,
    val creditLimit: Double? = null,
    val stmtDay: Int? = null,
    val dueDay: Int? = null,
    val subkind: String? = null, // FD, RD, PPF, Mutual Fund, Stocks, Gold, Other
    val interestRate: Double? = null,
    val maturityDate: String? = null, // YYYY-MM-DD
    val grams: Double? = null,
    val ratePerGram: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveBalance(): Double {
        return if (kind == "invest" && subkind.equals("Gold", true) && (grams ?: 0.0) > 0.0 && (ratePerGram ?: 0.0) > 0.0) {
            (grams ?: 0.0) * (ratePerGram ?: 0.0)
        } else {
            balance
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SplitIou(
    @DocumentId val id: String = "",
    val userId: String = "",
    val who: String = "",
    val direction: String = "owed", // "owed" (they owe me) | "owe" (I owe them)
    val amount: Double = 0.0,
    val dateStr: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutoRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val keyword: String = "",
    val category: String = "Other",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun Transaction.isSampleEntry(): Boolean = id.startsWith(FinTrackConstants.SEED_TXN_PREFIX)
fun CategoryBudget.isSampleEntry(): Boolean = id.startsWith(FinTrackConstants.SEED_BUDGET_PREFIX)
fun SavingsGoal.isSampleEntry(): Boolean = id.startsWith(FinTrackConstants.SEED_GOAL_PREFIX)
fun Account.isSampleEntry(): Boolean = id.startsWith(FinTrackConstants.SEED_ACCOUNT_PREFIX)
fun SplitIou.isSampleEntry(): Boolean = id.startsWith(FinTrackConstants.SEED_SPLIT_PREFIX)

fun Transaction.entryType(): EntryType {
    return when {
        statusTag.equals("Income", ignoreCase = true) ||
            FinTrackConstants.INCOME_CATEGORIES.any { it.equals(category, ignoreCase = true) } -> EntryType.INCOME
        statusTag.equals("Transfer", ignoreCase = true) ||
            category.equals("Transfer", ignoreCase = true) -> EntryType.TRANSFER
        else -> EntryType.EXPENSE
    }
}

fun Transaction.resolvedTaxTag(): String? {
    if (!taxTag.isNullOrBlank()) return taxTag
    if (statusTag.contains("80C", true)) return "80C"
    if (statusTag.contains("80D", true) || statusTag.contains("HSA", true)) return "80D"
    if (statusTag.contains("NPS", true)) return "NPS"
    if (statusTag.contains("HRA", true) || (note?.contains("HRA", true) == true)) return "HRA"
    return if (taxDeductible) "80C" else null
}

data class FormattedDateTimeParts(
    val monthKey: String,
    val dateLabel: String,
    val timeLabel: String
)

object FinTrackConstants {
    const val SEED_TXN_PREFIX = "seed_txn_"
    const val SEED_BUDGET_PREFIX = "seed_budget_"
    const val SEED_GOAL_PREFIX = "seed_goal_"
    const val SEED_ACCOUNT_PREFIX = "seed_acct_"
    const val SEED_SPLIT_PREFIX = "seed_split_"

    val TAX_TAGS = listOf("80C", "80D", "NPS", "HRA", "Business")
    val INVEST_SUBKINDS = listOf("FD", "RD", "PPF", "Mutual Fund", "Stocks", "Gold", "Other")

    val EXPENSE_CATEGORIES = listOf(
        "Housing",
        "Groceries",
        "Food out",
        "Transport",
        "Bills",
        "Health",
        "Shopping",
        "Fun",
        "Education",
        "Other"
    )

    val INCOME_CATEGORIES = listOf(
        "Salary",
        "Freelance",
        "Allowance",
        "Gift",
        "Other income"
    )

    val NEEDS_CATEGORIES = setOf(
        "Housing",
        "Groceries",
        "Grocery",
        "Bills",
        "Health",
        "Transport",
        "Education"
    )

    val PAYMENT_METHODS = listOf(
        "UPI · GPay",
        "UPI · PhonePe",
        "UPI · Paytm",
        "HDFC Bank",
        "Credit Card",
        "Cash"
    )

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return currentMonthKey()
        val year = parts[0].toIntOrNull() ?: return currentMonthKey()
        val month = parts[1].toIntOrNull() ?: return currentMonthKey()
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(monthKey: String): Int {
        val parts = monthKey.split("-")
        if (parts.size != 2) return 30
        val year = parts[0].toIntOrNull() ?: return 30
        val month = parts[1].toIntOrNull() ?: return 30
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfWeekMondayZero(monthKey: String): Int {
        val parts = monthKey.split("-")
        if (parts.size != 2) return 0
        val year = parts[0].toIntOrNull() ?: return 0
        val month = parts[1].toIntOrNull() ?: return 0
        val dow = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }.get(Calendar.DAY_OF_WEEK)
        return (dow + 5) % 7
    }

    fun monthDisplayName(monthKey: String): String {
        if (monthKey == "ALL") return "All months"
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val formatter = SimpleDateFormat("MMMM yyyy", Locale.US)
            val parsed = parser.parse(monthKey)
            if (parsed != null) formatter.format(parsed) else monthKey
        } catch (_: Exception) {
            monthKey
        }
    }

    fun shortMonthName(monthKey: String): String {
        if (monthKey == "ALL") return "All"
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val formatter = SimpleDateFormat("MMM", Locale.US)
            val parsed = parser.parse(monthKey)
            if (parsed != null) formatter.format(parsed) else monthKey
        } catch (_: Exception) {
            monthKey
        }
    }

    fun formatDateTimeParts(epochMillis: Long): FormattedDateTimeParts {
        val date = Date(epochMillis)
        val locale = Locale.US
        val monthKey = SimpleDateFormat("yyyy-MM", locale).format(date)
        val timeLabel = SimpleDateFormat("hh:mm a", locale).format(date)

        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val monthDay = SimpleDateFormat("MMM dd", locale).format(date)
        val dateLabel = when {
            isSameDay(cal, today) -> "Today, $monthDay"
            isSameDay(cal, yesterday) -> "Yesterday, $monthDay"
            else -> SimpleDateFormat("EEE, MMM dd", locale).format(date)
        }
        return FormattedDateTimeParts(monthKey, dateLabel, timeLabel)
    }

    fun categoryBudgetDocId(category: String): String {
        val slug = category.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "other" }
        return "cat_$slug"
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun millisFor(monthKey: String, day: Int, hour: Int, minute: Int): Long {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)
        val maxDay = daysInMonth(monthKey)
        val safeDay = day.coerceIn(1, maxDay)
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, safeDay, hour, minute, 0)
        }.timeInMillis
    }

    fun buildInitialSeedTransactions(userId: String): List<Transaction> {
        val curMonth = currentMonthKey()
        val prevMonth = shiftMonth(curMonth, -1)
        val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

        fun buildEntry(
            monthKey: String,
            day: Int,
            hour: Int,
            minute: Int,
            merchant: String,
            amount: Double,
            category: String,
            paymentMethod: String,
            statusTag: String = "Cleared",
            taxDeductible: Boolean = false,
            taxTag: String? = null,
            reimbStatus: String? = null,
            recurring: Boolean = false,
            note: String? = null
        ): Transaction {
            val ms = millisFor(monthKey, day, hour, minute)
            val parts = formatDateTimeParts(ms)
            return Transaction(
                userId = userId,
                merchant = merchant,
                amount = amount,
                category = category,
                paymentMethod = paymentMethod,
                statusTag = statusTag,
                monthKey = parts.monthKey,
                dateLabel = parts.dateLabel,
                timeLabel = parts.timeLabel,
                occurredAtMillis = ms,
                taxDeductible = taxDeductible || !taxTag.isNullOrBlank(),
                recurring = recurring,
                note = note,
                taxTag = taxTag,
                reimbStatus = reimbStatus
            )
        }

        val capped = { d: Int -> d.coerceAtMost(todayDay.coerceAtLeast(1)) }

        return listOf(
            buildEntry(curMonth, 1, 9, 30, "Monthly Salary", 62000.0, "Salary", "HDFC Bank", statusTag = "Income", recurring = true, note = "Direct deposit"),
            buildEntry(curMonth, capped(12), 16, 15, "Design Sprint Retainer", 8500.0, "Freelance", "UPI · GPay", statusTag = "Income", note = "UI consultation"),
            buildEntry(curMonth, 2, 10, 0, "Apartment Rent", 15000.0, "Housing", "HDFC Bank", statusTag = "Recurring", taxDeductible = true, taxTag = "HRA", recurring = true, note = "Monthly rent · HRA eligible"),
            buildEntry(curMonth, capped(4), 18, 25, "DMart & Fresh Produce", 3480.0, "Groceries", "UPI · PhonePe", note = "Weekly groceries & staples"),
            buildEntry(curMonth, capped(6), 11, 5, "BESCOM & ACT Fibernet", 2650.0, "Bills", "UPI · GPay", statusTag = "Recurring", recurring = true, note = "Electricity & fiber broadband"),
            buildEntry(curMonth, capped(8), 20, 40, "Third Wave & Dinner", 1240.0, "Food out", "UPI · GPay", note = "Coffee & evening meal"),
            buildEntry(curMonth, capped(10), 9, 15, "Airport Cab · Client Visit", 1420.0, "Transport", "UPI · Paytm", reimbStatus = "pending", note = "Office travel reimbursement"),
            buildEntry(curMonth, capped(13), 14, 10, "Apollo Pharmacy & Lab", 1850.0, "Health", "Credit Card", statusTag = "80D / HSA", taxDeductible = true, taxTag = "80D", note = "Preventive checkup"),
            buildEntry(curMonth, capped(16), 19, 0, "Blinkit Pantry Restock", 2190.0, "Groceries", "UPI · GPay", note = "Fruits, milk & dry goods"),
            buildEntry(curMonth, capped(19), 21, 15, "BookMyShow & Streaming", 1180.0, "Fun", "Credit Card", note = "Weekend movie & music"),
            buildEntry(curMonth, capped(22), 13, 20, "Uniqlo Essentials", 2890.0, "Shopping", "Credit Card", note = "Work shirts & socks"),
            buildEntry(curMonth, todayDay, 8, 50, "Filter Coffee & Breakfast", 340.0, "Food out", "UPI · GPay", note = "Morning cafe stop"),
            // Previous month entries
            buildEntry(prevMonth, 1, 9, 30, "Monthly Salary", 62000.0, "Salary", "HDFC Bank", statusTag = "Income", recurring = true, note = "Direct deposit"),
            buildEntry(prevMonth, 2, 10, 0, "Apartment Rent", 15000.0, "Housing", "HDFC Bank", statusTag = "Recurring", taxDeductible = true, taxTag = "HRA", recurring = true, note = "Monthly rent"),
            buildEntry(prevMonth, 8, 17, 45, "BigBasket Monthly", 5900.0, "Groceries", "UPI · PhonePe", note = "Monthly pantry order"),
            buildEntry(prevMonth, 14, 10, 15, "BESCOM & ACT Fibernet", 2680.0, "Bills", "UPI · GPay", statusTag = "Recurring", recurring = true, note = "Utilities"),
            buildEntry(prevMonth, 21, 19, 30, "Weekend Dining & Transit", 4420.0, "Food out", "Credit Card", note = "Friends dinner & cabs")
        )
    }

    fun buildInitialCategoryBudgets(userId: String): List<CategoryBudget> = listOf(
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}housing", userId = userId, category = "Housing", limitAmount = 15000.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}groceries", userId = userId, category = "Groceries", limitAmount = 7500.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}food_out", userId = userId, category = "Food out", limitAmount = 4500.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}transport", userId = userId, category = "Transport", limitAmount = 3500.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}bills", userId = userId, category = "Bills", limitAmount = 4000.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}health", userId = userId, category = "Health", limitAmount = 2500.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}shopping", userId = userId, category = "Shopping", limitAmount = 3000.0),
        CategoryBudget(id = "${SEED_BUDGET_PREFIX}fun", userId = userId, category = "Fun", limitAmount = 2000.0)
    )

    fun buildInitialSavingsGoals(userId: String): List<SavingsGoal> = listOf(
        SavingsGoal(
            id = "${SEED_GOAL_PREFIX}1",
            userId = userId,
            name = "Emergency Fund",
            targetAmount = 150000.0,
            savedAmount = 92000.0,
            deadline = "2027-06-30",
            monthlyTarget = 10000.0
        ),
        SavingsGoal(
            id = "${SEED_GOAL_PREFIX}2",
            userId = userId,
            name = "Ladakh Road Trip",
            targetAmount = 45000.0,
            savedAmount = 24500.0,
            deadline = "2027-03-15",
            monthlyTarget = 5000.0
        )
    )

    fun buildInitialAccounts(userId: String): List<Account> {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 18) }
        val soonMaturity = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return listOf(
            Account(
                id = "${SEED_ACCOUNT_PREFIX}bank",
                userId = userId,
                name = "HDFC Savings",
                kind = "bank",
                balance = 148500.0
            ),
            Account(
                id = "${SEED_ACCOUNT_PREFIX}cash",
                userId = userId,
                name = "Cash Wallet",
                kind = "cash",
                balance = 6500.0
            ),
            Account(
                id = "${SEED_ACCOUNT_PREFIX}fd",
                userId = userId,
                name = "SBI 1-Yr Fixed Deposit",
                kind = "invest",
                balance = 100000.0,
                subkind = "FD",
                interestRate = 7.1,
                maturityDate = soonMaturity
            ),
            Account(
                id = "${SEED_ACCOUNT_PREFIX}gold",
                userId = userId,
                name = "Sovereign Gold",
                kind = "invest",
                balance = 82000.0,
                subkind = "Gold",
                grams = 10.0,
                ratePerGram = 8200.0
            ),
            Account(
                id = "${SEED_ACCOUNT_PREFIX}card",
                userId = userId,
                name = "HDFC Millennia Card",
                kind = "card",
                balance = 14200.0,
                creditLimit = 100000.0,
                stmtDay = 12,
                dueDay = 2
            )
        )
    }

    fun buildInitialSplits(userId: String): List<SplitIou> {
        val today = com.example.domain.IndiaFinanceEngine.todayIsoDate()
        return listOf(
            SplitIou(
                id = "${SEED_SPLIT_PREFIX}1",
                userId = userId,
                who = "Rohan",
                direction = "owed",
                amount = 1450.0,
                dateStr = today,
                note = "Weekend dinner split"
            ),
            SplitIou(
                id = "${SEED_SPLIT_PREFIX}2",
                userId = userId,
                who = "Meera",
                direction = "owe",
                amount = 620.0,
                dateStr = today,
                note = "Concert tickets"
            )
        )
    }
}
