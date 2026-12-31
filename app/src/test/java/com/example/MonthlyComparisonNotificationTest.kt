package com.example

import com.example.data.PlumbReleaseCatalog
import com.example.data.Transaction
import com.example.notifications.NotificationLogic
import com.example.notifications.NotificationSettings
import com.example.notifications.NotificationSettingsStore
import com.example.notifications.NotificationSnapshot
import com.example.notifications.NotificationTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class MonthlyComparisonNotificationTest {

    private val ist: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private fun localMillis(year: Int, month1Based: Int, day: Int, hour: Int = 9, minute: Int = 0): Long {
        return Calendar.getInstance(ist).apply {
            clear()
            set(year, month1Based - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun txn(
        id: String,
        amount: Double,
        category: String,
        statusTag: String = "Cleared",
        monthKey: String,
        occurredAtMillis: Long = localMillis(2026, 12, 15)
    ) = Transaction(
        id = id,
        amount = amount,
        category = category,
        merchant = "Merchant $id",
        statusTag = statusTag,
        monthKey = monthKey,
        occurredAtMillis = occurredAtMillis
    )

    @Test
    fun `excludes income and transfers and computes exact totals and percentage change`() {
        val txns = listOf(
            // Completed month: Dec 2026 (true expenses = 12,000 + 3,000 = 15,000)
            txn("e1", 12_000.0, "Housing", "Cleared", "2026-12"),
            txn("e2", 3_000.0, "Groceries", "Cleared", "2026-12"),
            txn("i1", 90_000.0, "Salary", "Income", "2026-12"),
            txn("i2", 5_000.0, "Freelance", "Cleared", "2026-12"), // Income by category
            txn("t1", 20_000.0, "Transfer", "Transfer", "2026-12"),
            txn("t2", 8_000.0, "Other", "Transfer", "2026-12"),     // Transfer by statusTag
            txn("z1", 0.0, "Other", "Cleared", "2026-12"),          // Zero ignored

            // Previous month: Nov 2026 (true expenses = 10,000 + 2,500 = 12,500)
            txn("p1", 10_000.0, "Housing", "Cleared", "2026-11"),
            txn("p2", 2_500.0, "Bills", "Cleared", "2026-11"),
            txn("pi", 85_000.0, "Salary", "Income", "2026-11"),
            txn("pt", 15_000.0, "Transfer", "Transfer", "2026-11"),

            // Unrelated month (Oct 2026) and in-progress month (Jan 2027) must be ignored
            txn("o1", 99_999.0, "Shopping", "Cleared", "2026-10"),
            txn("j1", 44_444.0, "Food out", "Cleared", "2027-01")
        )

        val jan1Morning = localMillis(2027, 1, 1, 9, 0)
        val summary = NotificationLogic.computeMonthlyComparison(txns, jan1Morning, ist)

        assertEquals("2026-12", summary.completedMonthKey)
        assertEquals("2026-11", summary.previousMonthKey)
        assertEquals(15_000.0, summary.completedMonthExpense, 0.001)
        assertEquals(12_500.0, summary.previousMonthExpense, 0.001)
        assertEquals(2_500.0, summary.absoluteChange, 0.001)
        assertNotNull(summary.percentChange)
        assertEquals(20.0, summary.percentChange!!, 0.001)
        assertEquals(2, summary.completedCount)
        assertEquals(2, summary.previousCount)

        val msg = NotificationLogic.buildMonthlyComparisonMessage(summary, "₹", privacyBlur = false)
        assertEquals(NotificationTarget.OVERVIEW, msg.target)
        assertTrue(msg.title.contains("Dec 2026"))
        assertTrue(msg.body.contains("₹15,000"))
        assertTrue(msg.body.contains("₹12,500"))
        assertTrue(msg.body.contains("+₹2,500"))
        assertTrue(msg.body.contains("+20%"))
    }

    @Test
    fun `handles January and year rollover properly`() {
        val txns = listOf(
            txn("d1", 8_000.0, "Groceries", monthKey = "2026-12"),
            txn("j1", 6_000.0, "Groceries", monthKey = "2027-01")
        )

        val feb1 = localMillis(2027, 2, 1, 9, 5)
        val summary = NotificationLogic.computeMonthlyComparison(txns, feb1, ist)
        assertEquals("2027-01", summary.completedMonthKey)
        assertEquals("2026-12", summary.previousMonthKey)
        assertEquals(6_000.0, summary.completedMonthExpense, 0.001)
        assertEquals(8_000.0, summary.previousMonthExpense, 0.001)
        assertEquals(-2_000.0, summary.absoluteChange, 0.001)
        assertEquals(-25.0, summary.percentChange!!, 0.001)

        val msg = NotificationLogic.buildMonthlyComparisonMessage(summary, "₹", privacyBlur = false)
        assertTrue(msg.body.contains("-₹2,000"))
        assertTrue(msg.body.contains("-25%"))
    }

    @Test
    fun `handles zero previous spending and empty data without NaN or Infinity`() {
        val jan1 = localMillis(2027, 1, 1, 9, 0)

        // Case A: zero prior, positive completed
        val onlyCompleted = NotificationLogic.computeMonthlyComparison(
            listOf(txn("c1", 12_500.0, "Shopping", monthKey = "2026-12")),
            jan1,
            ist
        )
        assertNull(onlyCompleted.percentChange)
        val msgA = NotificationLogic.buildMonthlyComparisonMessage(onlyCompleted, "₹", privacyBlur = false)
        assertTrue(msgA.body.contains("₹12,500"))
        assertTrue(msgA.body.contains("no prior baseline"))
        assertFalse(msgA.body.contains("NaN"))
        assertFalse(msgA.body.contains("Infinity"))

        // Case B: both zero (no data)
        val empty = NotificationLogic.computeMonthlyComparison(emptyList(), jan1, ist)
        assertEquals(0.0, empty.completedMonthExpense, 0.001)
        assertEquals(0.0, empty.previousMonthExpense, 0.001)
        assertNull(empty.percentChange)
        val msgB = NotificationLogic.buildMonthlyComparisonMessage(empty, "₹", privacyBlur = false)
        assertTrue(msgB.body.contains("No expenses recorded"))
        assertFalse(msgB.body.contains("NaN"))

        // Case C: positive prior, zero completed
        val zeroCompleted = NotificationLogic.computeMonthlyComparison(
            listOf(txn("p1", 5_000.0, "Bills", monthKey = "2026-11")),
            jan1,
            ist
        )
        assertEquals(-100.0, zeroCompleted.percentChange!!, 0.001)
        val msgC = NotificationLogic.buildMonthlyComparisonMessage(zeroCompleted, "₹", privacyBlur = false)
        assertTrue(msgC.body.contains("-₹5,000"))
        assertTrue(msgC.body.contains("-100%"))
    }

    @Test
    fun `lockscreen public message and privacy blur hide all financial details`() {
        val publicMsg = NotificationLogic.buildMonthlyComparisonPublicMessage()
        assertFalse(publicMsg.title.contains("₹"))
        assertFalse(publicMsg.body.contains("₹"))
        assertFalse(publicMsg.body.any { it.isDigit() })
        assertFalse(publicMsg.body.contains("%"))

        val summary = NotificationLogic.computeMonthlyComparison(
            listOf(
                txn("c1", 25_000.0, "Housing", monthKey = "2026-12"),
                txn("p1", 20_000.0, "Housing", monthKey = "2026-11")
            ),
            localMillis(2027, 1, 1, 9, 0),
            ist
        )
        val blurred = NotificationLogic.buildMonthlyComparisonMessage(summary, "₹", privacyBlur = true)
        assertFalse(blurred.body.contains("₹"))
        assertFalse(blurred.body.contains("25,000"))
        assertFalse(blurred.body.contains("20,000"))
        assertFalse(blurred.body.contains("%"))
    }

    @Test
    fun `monthly comparison is opt-in by default and persists per profile with aggregates`() {
        val store = NotificationSettingsStore(InMemorySharedPreferences())
        assertFalse(store.loadSettings("profile_a").monthlyComparisonEnabled)

        store.saveSettings("profile_a", NotificationSettings(monthlyComparisonEnabled = true))
        store.saveSettings("profile_b", NotificationSettings(monthlyComparisonEnabled = false))
        assertTrue(store.loadSettings("profile_a").monthlyComparisonEnabled)
        assertFalse(store.loadSettings("profile_b").monthlyComparisonEnabled)

        val snap = NotificationSnapshot(
            currencySymbol = "₹",
            privacyBlurEnabled = false,
            monthKey = "2026-12",
            monthlyExpenseTotals = mapOf("2026-11" to 10_000.0, "2026-12" to 14_000.0),
            monthlyExpenseCounts = mapOf("2026-11" to 4, "2026-12" to 6)
        )
        store.saveSnapshot("profile_a", snap)
        val loaded = store.loadSnapshot("profile_a")
        assertNotNull(loaded)
        assertEquals(14_000.0, loaded!!.monthlyExpenseTotals["2026-12"]!!, 0.001)
        assertEquals(6, loaded.monthlyExpenseCounts["2026-12"])
    }

    @Test
    fun `duplicate prevention, mid-month opt-in arming, and reboot catch-up work deterministically`() {
        val sent = mutableSetOf<String>()
        val dec29 = localMillis(2026, 12, 29, 10, 0)
        val jan1 = localMillis(2027, 1, 1, 9, 0)
        val jan3AfterReboot = localMillis(2027, 1, 3, 14, 0)
        val feb1 = localMillis(2027, 2, 1, 9, 0)

        // Disabled -> never fires
        assertNull(NotificationLogic.shouldDispatchMonthlyComparison(jan1, enabled = false, alreadySentKeys = sent, armedFromMonthKey = "2026-12", timeZone = ist))

        // Mid-month opt-in on Dec 29 (armedFrom = "2026-12") -> must NOT fire stale Nov report
        assertNull(NotificationLogic.shouldDispatchMonthlyComparison(dec29, enabled = true, alreadySentKeys = sent, armedFromMonthKey = "2026-12", timeZone = ist))

        // On Jan 1 morning -> fires for completed "2026-12"
        val firstDispatch = NotificationLogic.shouldDispatchMonthlyComparison(jan1, enabled = true, alreadySentKeys = sent, armedFromMonthKey = "2026-12", timeZone = ist)
        assertEquals("2026-12", firstDispatch)
        sent.add(NotificationLogic.monthlyComparisonDedupKey(firstDispatch!!))

        // Repeat check later on Jan 1 or Jan 3 -> suppressed (idempotent)
        assertNull(NotificationLogic.shouldDispatchMonthlyComparison(jan3AfterReboot, enabled = true, alreadySentKeys = sent, armedFromMonthKey = "2026-12", timeZone = ist))

        // Catch-up scenario: if Jan 1 was missed (phone off/Doze), Jan 3 fires once for "2026-12"
        val catchUp = NotificationLogic.shouldDispatchMonthlyComparison(jan3AfterReboot, enabled = true, alreadySentKeys = emptySet(), armedFromMonthKey = "2026-12", timeZone = ist)
        assertEquals("2026-12", catchUp)

        // Next month rollover (Feb 1) -> fires fresh for "2027-01"
        val febDispatch = NotificationLogic.shouldDispatchMonthlyComparison(feb1, enabled = true, alreadySentKeys = sent, armedFromMonthKey = "2026-12", timeZone = ist)
        assertEquals("2027-01", febDispatch)
    }

    @Test
    fun `first-of-month morning delay rolls from December into January cleanly`() {
        val dec28Evening = localMillis(2026, 12, 28, 20, 0)
        val delayMs = NotificationLogic.computeInitialDelayMillisForFirstOfMonthMorning(
            nowMillis = dec28Evening,
            targetHour = 9,
            targetMinute = 0,
            timeZone = ist
        )
        val targetCal = Calendar.getInstance(ist).apply { timeInMillis = dec28Evening + delayMs }
        assertEquals(2027, targetCal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, targetCal.get(Calendar.MONTH))
        assertEquals(1, targetCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, targetCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, targetCal.get(Calendar.MINUTE))
    }

    @Test
    fun `v4 What's New catalog includes month-end spending comparison`() {
        val v4 = PlumbReleaseCatalog.currentRelease(4)
        assertEquals(4, v4.versionCode)
        assertTrue(v4.highlights.any { it.title.contains("Month-end", ignoreCase = true) })
    }
}
