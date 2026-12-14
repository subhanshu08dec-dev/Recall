package com.recall.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.recall.app.RecallApp
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Two independent layers so reminders arrive even if one is restricted by the OS:
 * 1. An exact (or, if not permitted, inexact) AlarmManager alarm at the chosen time each day.
 * 2. A WorkManager job every few hours that re-arms the alarm and posts the day's reminder
 *    if the alarm was missed (e.g. after a force-stop or aggressive battery saving).
 */
object ReminderScheduler {
    private const val REQUEST_DAILY = 100
    private const val WORK_NAME = "recall-daily-check"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    fun nextTrigger(hour: Int, minute: Int, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        var t = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusDays(1)
        return t
    }

    suspend fun rearm(context: Context) {
        val s = (context.applicationContext as RecallApp).settings.current()
        schedule(context, s.reminderHour, s.reminderMinute)
    }

    fun schedule(context: Context, hour: Int, minute: Int) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = dailyIntent(context)
        val at = nextTrigger(hour, minute).toInstant().toEpochMilli()
        am.cancel(pi)
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun ensurePeriodicWork(context: Context) {
        val req = PeriodicWorkRequestBuilder<DailyCheckWorker>(4, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    private fun dailyIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DAILY)
        return PendingIntent.getBroadcast(
            context, REQUEST_DAILY, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
