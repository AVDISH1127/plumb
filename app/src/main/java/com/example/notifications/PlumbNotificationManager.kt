package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object PlumbNotificationManager {

    const val CHANNEL_DAILY_CHECKIN = "plumb_daily_checkin"
    const val CHANNEL_WEEKLY_SUMMARY = "plumb_weekly_summary"
    const val CHANNEL_BILL_REMINDERS = "plumb_bill_reminders"
    const val CHANNEL_BUDGET_ALERTS = "plumb_budget_alerts"
    const val CHANNEL_MONTHLY_REPORT = "plumb_monthly_report"

    private const val NOTIF_ID_DAILY = 3001
    private const val NOTIF_ID_WEEKLY = 3002
    private const val NOTIF_ID_TEST = 3003
    private const val NOTIF_ID_MONTHLY = 3004
    private const val NOTIF_ID_BILL_BASE = 3100
    private const val NOTIF_ID_BUDGET_BASE = 3200

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_DAILY_CHECKIN,
                "Daily Check-In",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily spending pace and days left in your monthly cycle."
            },
            NotificationChannel(
                CHANNEL_WEEKLY_SUMMARY,
                "Weekly Summary",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Sunday evening recap of weekly spending, top category, and pace."
            },
            NotificationChannel(
                CHANNEL_BILL_REMINDERS,
                "Bills & Subscriptions",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminders the day before and on the due date of recurring bills."
            },
            NotificationChannel(
                CHANNEL_BUDGET_ALERTS,
                "Budget Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "One-time alerts when a category passes 80% or 100% of its monthly limit."
            },
            NotificationChannel(
                CHANNEL_MONTHLY_REPORT,
                "Monthly Spending Report",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Once-per-month comparison of completed calendar month expenses vs the month prior."
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }
        )
        nm.createNotificationChannels(channels)
    }

    fun needsRuntimePermission(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        message: NotificationMessage,
        lockscreenPublicMessage: NotificationMessage? = null
    ): Boolean {
        createChannels(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationTarget.EXTRA_KEY, message.target.extraValue)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(
                if (channelId == CHANNEL_BUDGET_ALERTS) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )

        if (lockscreenPublicMessage != null) {
            val publicNotif = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(lockscreenPublicMessage.title)
                .setContentText(lockscreenPublicMessage.body)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicNotif)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendTestNotification(context: Context, privacyBlur: Boolean): Boolean {
        val msg = NotificationLogic.buildTestNotificationMessage(privacyBlur)
        return postNotification(context, CHANNEL_DAILY_CHECKIN, NOTIF_ID_TEST, msg)
    }

    fun dispatchDailyCheckIn(context: Context, profileScopeKey: String) {
        val store = NotificationSettingsStore(context)
        val settings = store.loadSettings(profileScopeKey)
        if (!settings.dailyCheckInEnabled) return
        val snapshot = store.loadSnapshot(profileScopeKey) ?: return
        val msg = NotificationLogic.buildDailyCheckInMessage(
            leftToSpendToday = snapshot.leftToSpendToday,
            daysLeftInCycle = snapshot.daysLeftInCycle,
            currencySymbol = snapshot.currencySymbol,
            privacyBlur = snapshot.privacyBlurEnabled
        )
        postNotification(context, CHANNEL_DAILY_CHECKIN, NOTIF_ID_DAILY, msg)
    }

    fun dispatchWeeklySummary(context: Context, profileScopeKey: String) {
        val store = NotificationSettingsStore(context)
        val settings = store.loadSettings(profileScopeKey)
        if (!settings.weeklySummaryEnabled) return
        val snapshot = store.loadSnapshot(profileScopeKey) ?: return
        val msg = NotificationLogic.buildWeeklySummaryMessage(
            spentThisWeek = snapshot.weeklySpent,
            topCategory = snapshot.weeklyTopCategory,
            isAheadOfPace = snapshot.isAheadOfPace,
            currencySymbol = snapshot.currencySymbol,
            privacyBlur = snapshot.privacyBlurEnabled
        )
        postNotification(context, CHANNEL_WEEKLY_SUMMARY, NOTIF_ID_WEEKLY, msg)
    }

    fun evaluateAndDispatchBills(
        context: Context,
        profileScopeKey: String,
        today: Calendar = Calendar.getInstance()
    ) {
        val store = NotificationSettingsStore(context)
        val settings = store.loadSettings(profileScopeKey)
        if (!settings.billRemindersEnabled) return
        val snapshot = store.loadSnapshot(profileScopeKey) ?: return
        val alreadySent = store.loadSentBillKeys(profileScopeKey)
        val dueEvents = NotificationLogic.evaluateBillReminders(
            bills = snapshot.recurringBills,
            today = today,
            alreadySentKeys = alreadySent
        )
        if (dueEvents.isEmpty()) return

        val postedKeys = mutableSetOf<String>()
        dueEvents.forEach { ev ->
            val msg = NotificationLogic.buildBillReminderMessage(
                event = ev,
                currencySymbol = snapshot.currencySymbol,
                privacyBlur = snapshot.privacyBlurEnabled
            )
            val id = NOTIF_ID_BILL_BASE + (abs(ev.dedupKey.hashCode()) % 90)
            if (postNotification(context, CHANNEL_BILL_REMINDERS, id, msg)) {
                postedKeys.add(ev.dedupKey)
            }
        }
        store.markBillKeysSent(profileScopeKey, postedKeys)
    }

    fun evaluateAndDispatchBudgetAlerts(
        context: Context,
        profileScopeKey: String,
        snapshotOverride: NotificationSnapshot? = null
    ) {
        val store = NotificationSettingsStore(context)
        val settings = store.loadSettings(profileScopeKey)
        if (!settings.budgetAlertsEnabled) return
        val snapshot = snapshotOverride ?: store.loadSnapshot(profileScopeKey) ?: return
        if (snapshot.monthKey.isBlank()) return

        val alreadySent = store.loadSentBudgetKeys(profileScopeKey)
        val evaluation = NotificationLogic.evaluateBudgetAlerts(
            budgets = snapshot.categoryBudgets,
            monthKey = snapshot.monthKey,
            alreadySentKeys = alreadySent
        )
        if (evaluation.events.isEmpty()) return

        var anyPosted = false
        evaluation.events.forEach { ev ->
            val msg = NotificationLogic.buildBudgetAlertMessage(
                event = ev,
                currencySymbol = snapshot.currencySymbol,
                privacyBlur = snapshot.privacyBlurEnabled
            )
            val id = NOTIF_ID_BUDGET_BASE + (abs("${ev.category}_${ev.threshold.percent}".hashCode()) % 90)
            if (postNotification(context, CHANNEL_BUDGET_ALERTS, id, msg)) {
                anyPosted = true
            }
        }
        if (anyPosted) {
            store.markBudgetKeysSent(profileScopeKey, evaluation.keysToMarkSent)
        }
    }

    /**
     * Evaluates and posts the idempotent on-device month-end spending comparison notification
     * using cached monthly expense aggregates (no network, no exact alarms).
     * Automatically catches up if the phone was off or in Doze on the 1st morning.
     */
    fun evaluateAndDispatchMonthlyComparison(
        context: Context,
        profileScopeKey: String,
        snapshotOverride: NotificationSnapshot? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Boolean {
        val store = NotificationSettingsStore(context)
        val settings = store.loadSettings(profileScopeKey)
        if (!settings.monthlyComparisonEnabled) return false

        val alreadySent = store.loadSentMonthlyKeys(profileScopeKey)
        val armedFrom = store.loadMonthlyArmedFrom(profileScopeKey)
        val completedMonthKey = NotificationLogic.shouldDispatchMonthlyComparison(
            nowMillis = nowMillis,
            enabled = true,
            alreadySentKeys = alreadySent,
            armedFromMonthKey = armedFrom,
            timeZone = timeZone
        ) ?: return false

        val snapshot = snapshotOverride ?: store.loadSnapshot(profileScopeKey) ?: return false
        val summary = NotificationLogic.computeMonthlyComparisonFromAggregates(
            monthlyTotals = snapshot.monthlyExpenseTotals,
            monthlyCounts = snapshot.monthlyExpenseCounts,
            referenceTimeMillis = nowMillis,
            timeZone = timeZone
        )
        val privateMsg = NotificationLogic.buildMonthlyComparisonMessage(
            summary = summary,
            currencySymbol = snapshot.currencySymbol,
            privacyBlur = snapshot.privacyBlurEnabled
        )
        val publicMsg = NotificationLogic.buildMonthlyComparisonPublicMessage()
        val posted = postNotification(
            context = context,
            channelId = CHANNEL_MONTHLY_REPORT,
            notificationId = NOTIF_ID_MONTHLY,
            message = privateMsg,
            lockscreenPublicMessage = publicMsg
        )
        if (posted) {
            store.markMonthlyKeySent(profileScopeKey, NotificationLogic.monthlyComparisonDedupKey(completedMonthKey))
        }
        return posted
    }
}

class PlumbReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = NotificationSettingsStore(applicationContext)
        val scopeKey = inputData.getString(KEY_PROFILE_SCOPE).orEmpty().ifBlank {
            store.getActiveProfileScope()
        }
        when (inputData.getString(KEY_WORK_KIND)) {
            KIND_DAILY -> PlumbNotificationManager.dispatchDailyCheckIn(applicationContext, scopeKey)
            KIND_WEEKLY -> PlumbNotificationManager.dispatchWeeklySummary(applicationContext, scopeKey)
            KIND_BILLS_BUDGETS -> {
                PlumbNotificationManager.evaluateAndDispatchBills(applicationContext, scopeKey)
                PlumbNotificationManager.evaluateAndDispatchBudgetAlerts(applicationContext, scopeKey)
            }
            KIND_MONTHLY_REPORT -> {
                PlumbNotificationManager.evaluateAndDispatchMonthlyComparison(applicationContext, scopeKey)
            }
        }
        return Result.success()
    }

    companion object {
        const val KEY_WORK_KIND = "plumb_work_kind"
        const val KEY_PROFILE_SCOPE = "plumb_profile_scope"
        const val KIND_DAILY = "daily_checkin"
        const val KIND_WEEKLY = "weekly_summary"
        const val KIND_BILLS_BUDGETS = "bills_and_budgets"
        const val KIND_MONTHLY_REPORT = "monthly_report"
    }
}

object PlumbWorkScheduler {

    private const val UNIQUE_DAILY = "plumb_work_daily_checkin"
    private const val UNIQUE_WEEKLY = "plumb_work_weekly_summary"
    private const val UNIQUE_BILLS_BUDGETS = "plumb_work_bills_budgets"
    private const val UNIQUE_MONTHLY_REPORT = "plumb_work_monthly_report"

    fun syncSchedules(
        context: Context,
        profileScopeKey: String,
        settings: NotificationSettings
    ) {
        val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        val now = System.currentTimeMillis()

        // 1. Daily check-in at user-selected hour:minute (default 21:00 / 9 PM)
        if (settings.dailyCheckInEnabled) {
            val delayMs = NotificationLogic.computeInitialDelayMillisForDaily(
                nowMillis = now,
                targetHour = settings.dailyCheckInHour,
                targetMinute = settings.dailyCheckInMinute
            )
            val dailyReq = PeriodicWorkRequestBuilder<PlumbReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder()
                        .putString(PlumbReminderWorker.KEY_WORK_KIND, PlumbReminderWorker.KIND_DAILY)
                        .putString(PlumbReminderWorker.KEY_PROFILE_SCOPE, profileScopeKey)
                        .build()
                )
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_DAILY,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                dailyReq
            )
        } else {
            wm.cancelUniqueWork(UNIQUE_DAILY)
        }

        // 2. Weekly summary on Sunday evening (19:00 / 7 PM)
        if (settings.weeklySummaryEnabled) {
            val delayMs = NotificationLogic.computeInitialDelayMillisForSundayEvening(nowMillis = now)
            val weeklyReq = PeriodicWorkRequestBuilder<PlumbReminderWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder()
                        .putString(PlumbReminderWorker.KEY_WORK_KIND, PlumbReminderWorker.KIND_WEEKLY)
                        .putString(PlumbReminderWorker.KEY_PROFILE_SCOPE, profileScopeKey)
                        .build()
                )
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WEEKLY,
                ExistingPeriodicWorkPolicy.UPDATE,
                weeklyReq
            )
        } else {
            wm.cancelUniqueWork(UNIQUE_WEEKLY)
        }

        // 3. Periodic bill & budget threshold check (every 12 hours)
        if (settings.billRemindersEnabled || settings.budgetAlertsEnabled) {
            val monitorReq = PeriodicWorkRequestBuilder<PlumbReminderWorker>(12, TimeUnit.HOURS)
                .setInputData(
                    Data.Builder()
                        .putString(PlumbReminderWorker.KEY_WORK_KIND, PlumbReminderWorker.KIND_BILLS_BUDGETS)
                        .putString(PlumbReminderWorker.KEY_PROFILE_SCOPE, profileScopeKey)
                        .build()
                )
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_BILLS_BUDGETS,
                ExistingPeriodicWorkPolicy.UPDATE,
                monitorReq
            )
        } else {
            wm.cancelUniqueWork(UNIQUE_BILLS_BUDGETS)
        }

        // 4. Month-end spending comparison: persistent daily check aligned to 09:00 local time.
        // Using a 24h periodic WorkManager check (no exact alarm permission) handles 28/29/30/31-day
        // months, January/year rollover, and reboot/Doze catch-up, while dedup guarantees once per month.
        if (settings.monthlyComparisonEnabled) {
            val delayMs = NotificationLogic.computeInitialDelayMillisForDaily(
                nowMillis = now,
                targetHour = 9,
                targetMinute = 0
            )
            val monthlyReq = PeriodicWorkRequestBuilder<PlumbReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    Data.Builder()
                        .putString(PlumbReminderWorker.KEY_WORK_KIND, PlumbReminderWorker.KIND_MONTHLY_REPORT)
                        .putString(PlumbReminderWorker.KEY_PROFILE_SCOPE, profileScopeKey)
                        .build()
                )
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_MONTHLY_REPORT,
                ExistingPeriodicWorkPolicy.UPDATE,
                monthlyReq
            )
        } else {
            wm.cancelUniqueWork(UNIQUE_MONTHLY_REPORT)
        }
    }
}
