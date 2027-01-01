package com.smartsave.unaitas

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.*
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Daily check around 6 pm; notifies on Mondays, the 5th and the 20th. */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val today = LocalDate.now(NAIROBI)
        if (!Insights.isReviewDay(today)) return Result.success()
        val plan = Insights.plan(DepositStore(applicationContext).all(), SettingsStore(applicationContext).load().target, today)
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("save", "Saving reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            applicationContext, 0, Intent(applicationContext, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val note = android.app.Notification.Builder(applicationContext, "save")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time to save")
            .setContentText("This week's target: ${ksh(plan.weekly)}")
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { manager.notify(1, note) } // Fails quietly if notifications are off.
        return Result.success()
    }

    companion object {
        fun set(context: Context, enabled: Boolean) {
            val work = WorkManager.getInstance(context)
            if (!enabled) { work.cancelUniqueWork("reminder"); return }
            val now = ZonedDateTime.now(NAIROBI)
            var next = now.toLocalDate().atTime(18, 0).atZone(NAIROBI)
            if (!next.isAfter(now)) next = next.plusDays(1)
            work.enqueueUniquePeriodicWork(
                "reminder", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES).build(),
            )
        }
    }
}
