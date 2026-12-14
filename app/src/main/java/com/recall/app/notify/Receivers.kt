package com.recall.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.recall.app.MainActivity
import com.recall.app.RecallApp
import com.recall.app.backup.BackupFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private const val TAG = "RECALL"

/** Runs [block] off the main thread while keeping the receiver alive. */
private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e(TAG, "Receiver work failed", e)
        } finally {
            pending.finish()
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DAILY -> runAsync {
                Notifier.postDaily(context)
                ReminderScheduler.rearm(context) // arm tomorrow's alarm
            }

            ACTION_SNOOZE -> {
                val id = intent.getLongExtra(MainActivity.EXTRA_TOPIC_ID, -1L)
                if (id > 0) runAsync {
                    (context.applicationContext as RecallApp).repository.snooze(id, 1)
                }
            }
        }
    }

    companion object {
        const val ACTION_DAILY = "com.recall.app.action.DAILY_REMINDER"
        const val ACTION_SNOOZE = "com.recall.app.action.SNOOZE"
    }
}

/**
 * Alarms are cleared by the OS on reboot, app update, and can drift on clock/time-zone changes.
 * This receiver re-arms them in all of those cases.
 */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runAsync {
            ReminderScheduler.rearm(context)
            ReminderScheduler.ensurePeriodicWork(context)
        }
    }
}

/** Safety net: re-arms the alarm, delivers a missed reminder, and writes the daily automatic backup. */
class DailyCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as RecallApp
        return try {
            ReminderScheduler.rearm(applicationContext)
            val s = app.settings.current()
            val todayDate = LocalDate.now()
            val today = todayDate.toEpochDay()
            val reminderTime = LocalTime.of(s.reminderHour, s.reminderMinute)
            if (s.lastSummaryDay != today && !LocalTime.now().isBefore(reminderTime)) {
                Notifier.postDaily(applicationContext)
            }
            if (s.autoBackup && s.lastAutoBackupDay != today) {
                BackupFiles.writeDaily(applicationContext, app.repository.exportJson(), todayDate)
                app.settings.setLastAutoBackupDay(today)
            }
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Daily check failed", e)
            Result.retry()
        }
    }
}
