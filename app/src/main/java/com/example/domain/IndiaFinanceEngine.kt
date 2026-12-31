package com.example.domain

import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class IndianTaxInput(
    val grossIncome: Double,
    val basicSalary: Double = 0.0,
    val hraReceived: Double = 0.0,
    val rentPaid: Double = 0.0,
    val isMetro: Boolean = true,
    val sec80C: Double = 0.0,
    val sec80D: Double = 0.0,
    val nps80CCD1B: Double = 0.0,
    val otherDeductions: Double = 0.0
)

data class IndianTaxResult(
    val newTaxable: Long,
    val oldTaxable: Long,
    val newTax: Long,
    val oldTax: Long,
    val hraExemption: Long,
    val betterRegime: String, // "new", "old", "tie"
    val savings: Long,
    val newEffectivePct: Double,
    val oldEffectivePct: Double
)

data class MaturityResult(
    val maturity: Long,
    val invested: Long,
    val interest: Long
)

data class EmiResult(
    val monthlyEmi: Double,
    val totalInterest: Double,
    val totalPayable: Double,
    val monthsSavedWithExtra: Int,
    val interestSavedWithExtra: Double
)

data class SipResult(
    val invested: Double,
    val estimatedReturns: Double,
    val totalCorpus: Double
)

data class CardStats(
    val utilPct: Double,
    val highUtil: Boolean,
    val daysToDue: Int?,
    val dueDateStr: String,
    val dueLabel: String,
    val status: String // "ok", "soon", "overdue"
)

data class InvestmentAlert(
    val accountId: String,
    val name: String,
    val subkind: String,
    val maturityDate: String,
    val daysLeft: Int,
    val status: String // "matured", "soon", "ok"
)

data class InvestmentSummary(
    val alerts: List<InvestmentAlert>,
    val goldTotal: Double
)

data class GroupPayer(
    val name: String,
    val paid: Double
)

data class GroupTransfer(
    val from: String,
    val to: String,
    val amount: Double
)

data class GroupSettlementResult(
    val total: Double,
    val perPersonShare: Double,
    val transfers: List<GroupTransfer>
)

data class SplitSummaryItem(
    val who: String,
    val direction: String, // "owed" | "owe"
    val amount: Double,
    val note: String? = null
)

object IndiaFinanceEngine {

    private val NEW_SLABS = listOf(
        400_000.0 to 0.0,
        800_000.0 to 0.05,
        1_200_000.0 to 0.10,
        1_600_000.0 to 0.15,
        2_000_000.0 to 0.20,
        2_400_000.0 to 0.25,
        Double.POSITIVE_INFINITY to 0.30
    )

    private val OLD_SLABS = listOf(
        250_000.0 to 0.0,
        500_000.0 to 0.05,
        1_000_000.0 to 0.20,
        Double.POSITIVE_INFINITY to 0.30
    )

    private fun calcSlabTax(taxable: Double, slabs: List<Pair<Double, Double>>): Double {
        var tax = 0.0
        var prev = 0.0
        for ((limit, rate) in slabs) {
            if (taxable <= prev) break
            val slice = minOf(taxable, limit) - prev
            if (slice > 0.0) tax += slice * rate
            prev = limit
        }
        return tax
    }

    /** Exact FY 2025-26 / 2026-27 Indian Income Tax New vs Old Regime comparison. */
    fun calcIndianTax(input: IndianTaxInput): IndianTaxResult {
        val gross = input.grossIncome.coerceAtLeast(0.0)
        val basic = input.basicSalary.coerceAtLeast(0.0)
        val hraRec = input.hraReceived.coerceAtLeast(0.0)
        val rent = input.rentPaid.coerceAtLeast(0.0)
        val s80c = input.sec80C.coerceAtLeast(0.0)
        val s80d = input.sec80D.coerceAtLeast(0.0)
        val nps = input.nps80CCD1B.coerceAtLeast(0.0)
        val other = input.otherDeductions.coerceAtLeast(0.0)

        // New Regime: ₹75,000 standard deduction + Sec 87A rebate up to ₹12L + marginal relief
        val newStdDed = if (gross > 0.0) minOf(75_000.0, gross) else 0.0
        val newTaxable = (gross - newStdDed).coerceAtLeast(0.0).roundToLong()
        val newSlab = calcSlabTax(newTaxable.toDouble(), NEW_SLABS)
        val newBeforeCess = if (newTaxable > 1_200_000L) {
            minOf(newSlab, (newTaxable - 1_200_000L).toDouble())
        } else {
            0.0
        }
        val newTax = (newBeforeCess * 1.04).roundToLong()

        // Old Regime: ₹50,000 std ded + HRA + 80C(1.5L) + 80D(1L) + NPS(50k) + Other
        val oldStdDed = if (gross > 0.0) minOf(50_000.0, gross) else 0.0
        val hraExemption = minOf(
            hraRec,
            rent - 0.10 * basic,
            (if (input.isMetro) 0.50 else 0.40) * basic
        ).coerceAtLeast(0.0).roundToLong()

        val ded80C = minOf(s80c, 150_000.0)
        val ded80D = minOf(s80d, 100_000.0)
        val dedNPS = minOf(nps, 50_000.0)
        val oldTaxable = (gross - oldStdDed - hraExemption - ded80C - ded80D - dedNPS - other)
            .coerceAtLeast(0.0)
            .roundToLong()
        val oldSlab = calcSlabTax(oldTaxable.toDouble(), OLD_SLABS)
        val oldBeforeCess = if (oldTaxable <= 500_000L) 0.0 else oldSlab
        val oldTax = (oldBeforeCess * 1.04).roundToLong()

        val better = when {
            newTax < oldTax -> "new"
            oldTax < newTax -> "old"
            else -> "tie"
        }
        val savings = abs(newTax - oldTax)
        val newEff = if (gross > 0.0) ((newTax / gross) * 10000.0).roundToLong() / 100.0 else 0.0
        val oldEff = if (gross > 0.0) ((oldTax / gross) * 10000.0).roundToLong() / 100.0 else 0.0

        return IndianTaxResult(
            newTaxable = newTaxable,
            oldTaxable = oldTaxable,
            newTax = newTax,
            oldTax = oldTax,
            hraExemption = hraExemption,
            betterRegime = better,
            savings = savings,
            newEffectivePct = newEff,
            oldEffectivePct = oldEff
        )
    }

    fun calcFdMaturity(principal: Double, ratePct: Double, years: Double, compPerYear: Int = 4): MaturityResult {
        val p = principal.coerceAtLeast(0.0)
        val r = ratePct.coerceAtLeast(0.0) / 100.0
        val y = years.coerceAtLeast(0.0)
        val n = compPerYear.coerceAtLeast(1)
        val pLong = p.roundToLong()
        if (p <= 0.0 || y <= 0.0) return MaturityResult(pLong, pLong, 0L)
        val maturity = (p * (1.0 + r / n).pow(n * y)).roundToLong()
        return MaturityResult(maturity, pLong, (maturity - pLong).coerceAtLeast(0L))
    }

    fun calcRdMaturity(monthly: Double, ratePct: Double, months: Int): MaturityResult {
        val m = monthly.coerceAtLeast(0.0)
        val r = ratePct.coerceAtLeast(0.0) / 100.0
        val n = months.coerceAtLeast(0)
        val invested = (m * n).roundToLong()
        if (m <= 0.0 || n <= 0) return MaturityResult(0L, 0L, 0L)
        var raw = 0.0
        val qRate = 1.0 + r / 4.0
        for (k in 1..n) {
            raw += m * qRate.pow((4.0 * k) / 12.0)
        }
        val maturity = raw.roundToLong()
        return MaturityResult(maturity, invested, (maturity - invested).coerceAtLeast(0L))
    }

    fun calcPpfMaturity(yearly: Double, ratePct: Double = 7.1, years: Int = 15): MaturityResult {
        val yAmt = yearly.coerceAtLeast(0.0)
        val r = ratePct.coerceAtLeast(0.0) / 100.0
        val n = years.coerceAtLeast(0)
        val invested = (yAmt * n).roundToLong()
        if (yAmt <= 0.0 || n <= 0) return MaturityResult(0L, 0L, 0L)
        var bal = 0.0
        repeat(n) { bal = (bal + yAmt) * (1.0 + r) }
        val maturity = bal.roundToLong()
        return MaturityResult(maturity, invested, (maturity - invested).coerceAtLeast(0L))
    }

    fun calcEmi(principal: Double, annualRatePct: Double, months: Int, extraMonthly: Double = 0.0): EmiResult {
        val p = principal.coerceAtLeast(0.0)
        val n = months.coerceAtLeast(1)
        val r = annualRatePct.coerceAtLeast(0.0) / 12.0 / 100.0
        if (p <= 0.0) return EmiResult(0.0, 0.0, 0.0, 0, 0.0)

        val emi = if (r == 0.0) {
            p / n
        } else {
            val f = (1.0 + r).pow(n.toDouble())
            p * r * f / (f - 1.0)
        }
        val totalPay = emi * n
        val totalInt = (totalPay - p).coerceAtLeast(0.0)

        var monthsSaved = 0
        var interestSaved = 0.0
        if (extraMonthly > 0.0) {
            var rem = p
            var actualMonths = 0
            var actualInt = 0.0
            while (rem > 0.01 && actualMonths < n + 120) {
                val monthInt = rem * r
                actualInt += monthInt
                val payment = minOf(rem + monthInt, emi + extraMonthly)
                rem = (rem + monthInt - payment).coerceAtLeast(0.0)
                actualMonths++
            }
            monthsSaved = (n - actualMonths).coerceAtLeast(0)
            interestSaved = (totalInt - actualInt).coerceAtLeast(0.0)
        }

        return EmiResult(
            monthlyEmi = emi,
            totalInterest = totalInt,
            totalPayable = totalPay,
            monthsSavedWithExtra = monthsSaved,
            interestSavedWithExtra = interestSaved
        )
    }

    fun calcSip(monthlyAmount: Double, annualReturnPct: Double, years: Int): SipResult {
        val m = monthlyAmount.coerceAtLeast(0.0)
        val months = (years.coerceAtLeast(1)) * 12
        val r = annualReturnPct.coerceAtLeast(0.0) / 12.0 / 100.0
        val invested = m * months
        if (m <= 0.0) return SipResult(0.0, 0.0, 0.0)
        val corpus = if (r == 0.0) {
            invested
        } else {
            m * (((1.0 + r).pow(months.toDouble()) - 1.0) / r) * (1.0 + r)
        }
        return SipResult(
            invested = invested,
            estimatedReturns = (corpus - invested).coerceAtLeast(0.0),
            totalCorpus = corpus
        )
    }

    fun calcCardStats(
        balance: Double,
        creditLimit: Double?,
        stmtDay: Int?,
        dueDay: Int?,
        todayYmd: String = todayIsoDate()
    ): CardStats {
        val bal = balance.coerceAtLeast(0.0)
        val limit = (creditLimit ?: 0.0).coerceAtLeast(0.0)
        val utilPct = if (limit > 0.0) ((bal / limit) * 1000.0).roundToInt() / 10.0 else 0.0
        val highUtil = utilPct >= 30.0
        val dueDayVal = dueDay ?: 0
        if (dueDayVal !in 1..31) {
            return CardStats(utilPct, highUtil, null, "", "", "ok")
        }

        val (tYear, tMonth, tDay) = parseYmd(todayYmd) ?: return CardStats(utilPct, highUtil, null, "", "", "ok")
        val stmtDayVal = stmtDay ?: 0
        var dueDateStr: String

        if (stmtDayVal in 1..31) {
            val thisMonthStmt = minOf(stmtDayVal, daysInMonth(tYear, tMonth))
            val stmtYM = if (tDay >= thisMonthStmt) tYear to tMonth else addMonths(tYear, tMonth, -1)
            val dueYM = if (dueDayVal > stmtDayVal) stmtYM else addMonths(stmtYM.first, stmtYM.second, 1)
            dueDateStr = makeYmd(dueYM.first, dueYM.second, dueDayVal)
            val days = diffDays(todayYmd, dueDateStr)
            if (days < 0 && bal <= 0.0) {
                val nextDueYM = addMonths(dueYM.first, dueYM.second, 1)
                dueDateStr = makeYmd(nextDueYM.first, nextDueYM.second, dueDayVal)
            }
        } else {
            val thisDue = makeYmd(tYear, tMonth, dueDayVal)
            dueDateStr = if (diffDays(todayYmd, thisDue) >= 0) {
                thisDue
            } else {
                val nextYM = addMonths(tYear, tMonth, 1)
                makeYmd(nextYM.first, nextYM.second, dueDayVal)
            }
        }

        val daysToDue = diffDays(todayYmd, dueDateStr)
        val status = when {
            daysToDue < 0 && bal > 0.0 -> "overdue"
            daysToDue in 0..7 && bal > 0.0 -> "soon"
            else -> "ok"
        }
        val dueLabel = when {
            daysToDue < 0 -> "Overdue by ${-daysToDue}d"
            daysToDue == 0 -> "Due today"
            daysToDue == 1 -> "Due tomorrow"
            else -> "Due in ${daysToDue}d"
        }
        return CardStats(utilPct, highUtil, daysToDue, dueDateStr, dueLabel, status)
    }

    fun calcInvestmentSummary(
        accounts: List<com.example.data.Account>,
        todayYmd: String = todayIsoDate()
    ): InvestmentSummary {
        val alerts = mutableListOf<InvestmentAlert>()
        var goldTotal = 0.0

        accounts.forEach { a ->
            val subkind = (a.subkind ?: a.kind).trim()
            val grams = (a.grams ?: 0.0).coerceAtLeast(0.0)
            val rpg = (a.ratePerGram ?: 0.0).coerceAtLeast(0.0)
            if (grams > 0.0 && rpg > 0.0) {
                goldTotal += grams * rpg
            } else if (subkind.equals("gold", ignoreCase = true) && a.grams == null && a.ratePerGram == null) {
                goldTotal += a.balance.coerceAtLeast(0.0)
            }

            val mat = a.maturityDate?.trim().orEmpty()
            if (parseYmd(mat) != null) {
                val daysLeft = diffDays(todayYmd, mat)
                val status = when {
                    daysLeft < 0 -> "matured"
                    daysLeft <= 30 -> "soon"
                    else -> "ok"
                }
                alerts.add(
                    InvestmentAlert(
                        accountId = a.id,
                        name = a.name,
                        subkind = subkind,
                        maturityDate = mat,
                        daysLeft = daysLeft,
                        status = status
                    )
                )
            }
        }

        return InvestmentSummary(
            alerts = alerts.sortedBy { it.daysLeft },
            goldTotal = goldTotal
        )
    }

    /** Greedy minimal-transfer settlement algorithm matching india-finance.js. */
    fun computeGroupSettlements(entries: List<GroupPayer>): GroupSettlementResult {
        if (entries.isEmpty()) return GroupSettlementResult(0.0, 0.0, emptyList())
        val byName = linkedMapOf<String, Long>()
        entries.forEachIndexed { idx, e ->
            val name = e.name.trim().ifBlank { "Member ${idx + 1}" }
            val paidPaise = (e.paid.coerceAtLeast(0.0) * 100.0).roundToLong()
            byName[name] = (byName[name] ?: 0L) + paidPaise
        }
        val people = byName.entries.map { it.key to it.value }
        val n = people.size
        val totalPaise = people.sumOf { it.second }
        if (n < 2) {
            return GroupSettlementResult(totalPaise / 100.0, totalPaise / 100.0, emptyList())
        }

        val baseShare = totalPaise / n
        val remainder = (totalPaise - baseShare * n).toInt()

        data class Node(val name: String, var amt: Long)
        val creditors = mutableListOf<Node>()
        val debtors = mutableListOf<Node>()
        people.forEachIndexed { i, (name, paid) ->
            val target = baseShare + if (i < remainder) 1L else 0L
            val net = paid - target
            if (net > 0L) creditors.add(Node(name, net))
            else if (net < 0L) debtors.add(Node(name, -net))
        }

        val transfers = mutableListOf<GroupTransfer>()
        while (creditors.isNotEmpty() && debtors.isNotEmpty()) {
            creditors.sortByDescending { it.amt }
            debtors.sortByDescending { it.amt }
            val c = creditors.first()
            val d = debtors.first()
            val amt = minOf(c.amt, d.amt)
            if (amt > 0L) {
                transfers.add(GroupTransfer(from = d.name, to = c.name, amount = amt / 100.0))
            }
            c.amt -= amt
            d.amt -= amt
            if (c.amt <= 0L) creditors.removeAt(0)
            if (d.amt <= 0L) debtors.removeAt(0)
        }

        return GroupSettlementResult(
            total = totalPaise / 100.0,
            perPersonShare = baseShare / 100.0,
            transfers = transfers
        )
    }

    fun formatWhatsAppSplits(
        splits: List<SplitSummaryItem>,
        currencySymbol: String = "₹",
        upiId: String? = null
    ): String {
        val active = splits.filter { it.amount > 0.0 }
        if (active.isEmpty()) return "No open splits or IOUs — all settled!"

        fun fmt(v: Double): String {
            return if (abs(v - v.roundToInt()) < 0.005) {
                "$currencySymbol${String.format(Locale.US, "%,.0f", v)}"
            } else {
                "$currencySymbol${String.format(Locale.US, "%,.2f", v)}"
            }
        }

        var owedToYou = 0.0
        var youOwe = 0.0
        val lines = mutableListOf("*Splits & IOUs Summary*")
        active.forEach { s ->
            val who = s.who.trim().ifBlank { "Friend" }
            val notePart = s.note?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""
            if (s.direction == "owe") {
                youOwe += s.amount
                lines.add("• You owe $who ${fmt(s.amount)}$notePart")
            } else {
                owedToYou += s.amount
                lines.add("• $who owes you ${fmt(s.amount)}$notePart")
            }
        }
        val net = owedToYou - youOwe
        when {
            net > 0.005 -> lines.add("Net balance: +${fmt(net)} (owed to you)")
            net < -0.005 -> lines.add("Net balance: -${fmt(-net)} (you owe)")
            else -> lines.add("Net balance: All even (${fmt(0.0)})")
        }
        val upi = upiId?.trim().orEmpty()
        if (upi.isNotEmpty()) {
            val encodedUpi = URLEncoder.encode(upi, "UTF-8")
            val amtPart = if (net > 0.005) "&am=${String.format(Locale.US, "%.2f", net)}" else ""
            lines.add("Pay via UPI ($upi): upi://pay?pa=$encodedUpi$amtPart&cu=INR")
        }
        return lines.joinToString("\n")
    }

    /** Indian compact currency formatter (₹1.25L, ₹1.5Cr, ₹4.2K) matching india-i18n.js. */
    fun formatCompact(amount: Double, currencySymbol: String = "₹"): String {
        val isInr = currencySymbol == "₹" || currencySymbol.equals("INR", true) || currencySymbol.startsWith("Rs")
        val prefix = if (currencySymbol.equals("INR", true)) "₹" else currencySymbol
        val absVal = abs(amount)
        val sign = if (amount < 0 && absVal >= 0.5) "−" else ""

        fun trimDec(v: Double, maxDec: Int): String {
            return String.format(Locale.US, "%.${maxDec}f", v)
                .replace(Regex("\\.0+$"), "")
                .replace(Regex("(\\.\\d*[1-9])0+$"), "$1")
        }

        return if (isInr) {
            when {
                absVal >= 10_000_000.0 -> "$sign$prefix${trimDec(absVal / 10_000_000.0, 2)}Cr"
                absVal >= 100_000.0 -> "$sign$prefix${trimDec(absVal / 100_000.0, 2)}L"
                absVal >= 1_000.0 -> "$sign$prefix${trimDec(absVal / 1_000.0, 1)}K"
                else -> "$sign$prefix${absVal.roundToLong()}"
            }
        } else {
            when {
                absVal >= 1_000_000_000.0 -> "$sign$prefix${trimDec(absVal / 1_000_000_000.0, 2)}B"
                absVal >= 1_000_000.0 -> "$sign$prefix${trimDec(absVal / 1_000_000.0, 2)}M"
                absVal >= 1_000.0 -> "$sign$prefix${trimDec(absVal / 1_000.0, 1)}K"
                else -> "$sign$prefix${absVal.roundToLong()}"
            }
        }
    }

    /** Current Indian Financial Year month bounds (April 1 – March 31). */
    fun currentIndianFyBounds(): Pair<String, String> {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1 // 1..12
        val fyStartYear = if (m >= 4) y else y - 1
        return "${fyStartYear}-04" to "${fyStartYear + 1}-03"
    }

    fun currentIndianFyLabel(): String {
        val (start, end) = currentIndianFyBounds()
        return "FY ${start.take(4)}–${end.substring(2, 4)}"
    }

    fun todayIsoDate(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun parseYmd(s: String): Triple<Int, Int, Int>? {
        val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(s.trim()) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..daysInMonth(y, m)) return null
        return Triple(y, m, d)
    }

    private fun daysInMonth(year: Int, month1to12: Int): Int {
        return Calendar.getInstance().apply {
            clear()
            set(year, month1to12 - 1, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    private fun makeYmd(year: Int, month1to12: Int, day: Int): String {
        val clamped = day.coerceIn(1, daysInMonth(year, month1to12))
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1to12, clamped)
    }

    private fun addMonths(year: Int, month1to12: Int, delta: Int): Pair<Int, Int> {
        val total = year * 12 + (month1to12 - 1) + delta
        val y = floor(total / 12.0).toInt()
        val m = ((total % 12) + 12) % 12 + 1
        return y to m
    }

    private fun diffDays(fromYmd: String, toYmd: String): Int {
        val f = parseYmd(fromYmd) ?: return 0
        val t = parseYmd(toYmd) ?: return 0
        val c1 = Calendar.getInstance().apply { clear(); set(f.first, f.second - 1, f.third) }
        val c2 = Calendar.getInstance().apply { clear(); set(t.first, t.second - 1, t.third) }
        return ((c2.timeInMillis - c1.timeInMillis) / 86_400_000.0).roundToInt()
    }

    fun roundUpToNearest500(value: Double): Double {
        if (value <= 0.0) return 500.0
        return ceil(value / 500.0) * 500.0
    }
}
