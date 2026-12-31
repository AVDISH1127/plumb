package com.example

import com.example.notifications.BillReminderEvent
import com.example.notifications.BillSnapshot
import com.example.notifications.BillTiming
import com.example.notifications.BudgetAlertInput
import com.example.notifications.BudgetAlertThreshold
import com.example.notifications.NotificationLogic
import com.example.notifications.NotificationSettings
import com.example.notifications.NotificationSettingsStore
import com.example.notifications.NotificationTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NotificationLogicTest {

    @Test
    fun `default notification settings have daily check-in off at 9pm and others on`() {
        val store = NotificationSettingsStore(InMemorySharedPreferences())

        val defaults = store.loadSettings("fresh_profile_scope")
        assertFalse(defaults.dailyCheckInEnabled)
        assertEquals(21, defaults.dailyCheckInHour)
        assertEquals(0, defaults.dailyCheckInMinute)
        assertTrue(defaults.weeklySummaryEnabled)
        assertTrue(defaults.billRemindersEnabled)
        assertTrue(defaults.budgetAlertsEnabled)
    }

    @Test
    fun `notification settings persist independently per profile`() {
        val store = NotificationSettingsStore(InMemorySharedPreferences())

        val personal = NotificationSettings(
            dailyCheckInEnabled = true,
            dailyCheckInHour = 20,
            dailyCheckInMinute = 30,
            weeklySummaryEnabled = false,
            billRemindersEnabled = true,
            budgetAlertsEnabled = true
        )
        val family = NotificationSettings(
            dailyCheckInEnabled = false,
            dailyCheckInHour = 19,
            dailyCheckInMinute = 15,
            weeklySummaryEnabled = true,
            billRemindersEnabled = false,
            budgetAlertsEnabled = false
        )

        store.saveSettings("profile_personal", personal)
        store.saveSettings("profile_family", family)

        assertEquals(personal, store.loadSettings("profile_personal"))
        assertEquals(family, store.loadSettings("profile_family"))
    }

    @Test
    fun `budget alerts do not fire below 80 percent`() {
        val res = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(
                BudgetAlertInput(category = "Food & Dining", spent = 7999.0, limit = 10000.0),
                BudgetAlertInput(category = "Transport", spent = 0.0, limit = 5000.0),
                BudgetAlertInput(category = "Unset", spent = 500.0, limit = 0.0)
            ),
            monthKey = "2026-12",
            alreadySentKeys = emptySet()
        )
        assertTrue(res.events.isEmpty())
        assertTrue(res.keysToMarkSent.isEmpty())
    }

    @Test
    fun `budget alert fires once at 80 percent, never repeats in same month, fires once at 100 percent, resets next month`() {
        val sent = mutableSetOf<String>()

        // 1. Crosses 80% -> fires WARNING_80 once
        val at80 = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Food & Dining", spent = 8000.0, limit = 10000.0)),
            monthKey = "2026-12",
            alreadySentKeys = sent
        )
        assertEquals(1, at80.events.size)
        assertEquals(BudgetAlertThreshold.WARNING_80, at80.events.first().threshold)
        assertEquals(80, at80.events.first().percentUsed)
        sent.addAll(at80.keysToMarkSent)

        // 2. Moves to 92% in the same month -> does NOT repeat 80% alert
        val at92 = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Food & Dining", spent = 9200.0, limit = 10000.0)),
            monthKey = "2026-12",
            alreadySentKeys = sent
        )
        assertTrue(at92.events.isEmpty())

        // 3. Crosses 100% in the same month -> fires EXCEEDED_100 once
        val at100 = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Food & Dining", spent = 10000.0, limit = 10000.0)),
            monthKey = "2026-12",
            alreadySentKeys = sent
        )
        assertEquals(1, at100.events.size)
        assertEquals(BudgetAlertThreshold.EXCEEDED_100, at100.events.first().threshold)
        sent.addAll(at100.keysToMarkSent)

        // 4. Moves to 135% in the same month -> does NOT repeat 100% alert
        val at135 = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Food & Dining", spent = 13500.0, limit = 10000.0)),
            monthKey = "2026-12",
            alreadySentKeys = sent
        )
        assertTrue(at135.events.isEmpty())

        // 5. Next month ("2027-01") -> 80% alert fires fresh again
        val nextMonth = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Food & Dining", spent = 8500.0, limit = 10000.0)),
            monthKey = "2027-01",
            alreadySentKeys = sent
        )
        assertEquals(1, nextMonth.events.size)
        assertEquals(BudgetAlertThreshold.WARNING_80, nextMonth.events.first().threshold)
    }

    @Test
    fun `budget jumping straight past 100 percent fires 100 percent and suppresses stale 80 percent in same month`() {
        val sent = mutableSetOf<String>()

        val jump = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Shopping", spent = 5500.0, limit = 5000.0)),
            monthKey = "2026-12",
            alreadySentKeys = sent
        )
        assertEquals(1, jump.events.size)
        assertEquals(BudgetAlertThreshold.EXCEEDED_100, jump.events.first().threshold)
        sent.addAll(jump.keysToMarkSent)

        // Even if a refund brings spending back to 85% in the same month, 80% should not fire retroactively
        val afterRefund = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Shopping", spent = 4250.0, limit = 5000.0)),
            monthKey = "2026-12",
            alreadySentKeys = sent
        )
        assertTrue(afterRefund.events.isEmpty())
    }

    @Test
    fun `bill reminders fire day before and day of, handle month rollover, and deduplicate`() {
        val bills = listOf(
            BillSnapshot(merchant = "Netflix", category = "Subscriptions", amount = 649.0, dueDayOfMonth = 1),
            BillSnapshot(merchant = "Electricity", category = "Bills", amount = 2400.0, dueDayOfMonth = 31),
            BillSnapshot(merchant = "Gym", category = "Health", amount = 1500.0, dueDayOfMonth = 15)
        )

        // Dec 31: Electricity is due TODAY, Netflix (due 1st) is due TOMORROW (Jan 1)
        val dec31 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val events = NotificationLogic.evaluateBillReminders(bills, dec31, emptySet())
        assertEquals(2, events.size)
        assertTrue(events.any { it.bill.merchant == "Electricity" && it.timing == BillTiming.DUE_TODAY })
        assertTrue(events.any { it.bill.merchant == "Netflix" && it.timing == BillTiming.DUE_TOMORROW })

        // Re-running same day with sent keys produces zero duplicates
        val sentKeys = events.map { it.dedupKey }.toSet()
        val repeat = NotificationLogic.evaluateBillReminders(bills, dec31, sentKeys)
        assertTrue(repeat.isEmpty())

        // Feb 28 (non-leap year): bill due on 31st clamps to Feb 28 -> DUE_TODAY
        val feb28 = Calendar.getInstance().apply {
            set(2026, Calendar.FEBRUARY, 28, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val febEvents = NotificationLogic.evaluateBillReminders(bills, feb28, emptySet())
        assertTrue(febEvents.any { it.bill.merchant == "Electricity" && it.timing == BillTiming.DUE_TODAY })
        assertTrue(febEvents.any { it.bill.merchant == "Netflix" && it.timing == BillTiming.DUE_TOMORROW })
    }

    @Test
    fun `privacy blur hides all amounts and currency symbols across every notification type`() {
        val currency = "₹"

        val dailyBlurred = NotificationLogic.buildDailyCheckInMessage(
            leftToSpendToday = 1450.0,
            daysLeftInCycle = 9,
            currencySymbol = currency,
            privacyBlur = true
        )
        assertFalse(dailyBlurred.body.contains("₹"))
        assertFalse(dailyBlurred.body.contains("1,450"))
        assertEquals(NotificationTarget.OVERVIEW, dailyBlurred.target)

        val dailyClear = NotificationLogic.buildDailyCheckInMessage(
            leftToSpendToday = 1450.0,
            daysLeftInCycle = 9,
            currencySymbol = currency,
            privacyBlur = false
        )
        assertTrue(dailyClear.body.contains("₹1,450"))
        assertTrue(dailyClear.body.contains("9 days left"))

        val weeklyBlurred = NotificationLogic.buildWeeklySummaryMessage(
            spentThisWeek = 6200.0,
            topCategory = "Groceries",
            isAheadOfPace = true,
            currencySymbol = currency,
            privacyBlur = true
        )
        assertFalse(weeklyBlurred.body.contains("₹"))
        assertFalse(weeklyBlurred.body.contains("6,200"))
        assertEquals(NotificationTarget.OVERVIEW, weeklyBlurred.target)

        val weeklyClear = NotificationLogic.buildWeeklySummaryMessage(
            spentThisWeek = 6200.0,
            topCategory = "Groceries",
            isAheadOfPace = false,
            currencySymbol = currency,
            privacyBlur = false
        )
        assertTrue(weeklyClear.body.contains("₹6,200"))
        assertTrue(weeklyClear.body.contains("Groceries"))
        assertTrue(weeklyClear.body.contains("Behind pace"))

        val billEvent = BillReminderEvent(
            bill = BillSnapshot("Fiber Internet", "Bills", 999.0, 10),
            timing = BillTiming.DUE_TOMORROW,
            dedupKey = "bill_2026-12-09_fiber internet_tomorrow"
        )
        val billBlurred = NotificationLogic.buildBillReminderMessage(billEvent, currency, privacyBlur = true)
        assertFalse(billBlurred.body.contains("₹"))
        assertFalse(billBlurred.body.contains("999"))
        assertEquals(NotificationTarget.BILLS, billBlurred.target)

        val budgetEval = NotificationLogic.evaluateBudgetAlerts(
            budgets = listOf(BudgetAlertInput("Food", 8500.0, 10000.0)),
            monthKey = "2026-12",
            alreadySentKeys = emptySet()
        ).events.first()
        val budgetBlurred = NotificationLogic.buildBudgetAlertMessage(budgetEval, currency, privacyBlur = true)
        assertFalse(budgetBlurred.title.contains("85"))
        assertFalse(budgetBlurred.body.contains("₹"))
        assertFalse(budgetBlurred.body.contains("8,500"))
        assertEquals(NotificationTarget.BUDGETS, budgetBlurred.target)

        val testBlurred = NotificationLogic.buildTestNotificationMessage(privacyBlur = true)
        assertEquals(NotificationTarget.SETTINGS_NOTIFICATIONS, testBlurred.target)
        assertTrue(testBlurred.body.contains("Privacy blur"))
    }

    @Test
    fun `formatTime12Hour formats default 9pm and edge times cleanly`() {
        assertEquals("9:00 PM", NotificationLogic.formatTime12Hour(21, 0))
        assertEquals("12:00 AM", NotificationLogic.formatTime12Hour(0, 0))
        assertEquals("12:30 PM", NotificationLogic.formatTime12Hour(12, 30))
        assertEquals("8:05 AM", NotificationLogic.formatTime12Hour(8, 5))
    }

    @Test
    fun `dedup keys persist across NotificationSettingsStore reads`() {
        val store = NotificationSettingsStore(InMemorySharedPreferences())
        val key80 = NotificationLogic.budgetAlertKey("2026-12", "Food", BudgetAlertThreshold.WARNING_80)
        store.markBudgetKeysSent("profile_a", setOf(key80))

        assertTrue(key80 in store.loadSentBudgetKeys("profile_a"))
        assertFalse(key80 in store.loadSentBudgetKeys("profile_b"))
    }
}
