package com.recall.app.notify

import android.Manifest
import android.annotation.SuppressLint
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
import com.recall.app.MainActivity
import com.recall.app.R
import com.recall.app.RecallApp
import com.recall.app.data.TopicEntity
import com.recall.app.data.nextRevisionNumber
import java.time.LocalDate
import java.time.LocalTime

object Notifier {
    const val CHANNEL_SUMMARY = "daily_summary"
    const val CHANNEL_TOPICS = "topic_reminders"
    private const val GROUP = "com.recall.app.REVISIONS"
    private const val SUMMARY_ID = 1
    private const val MAX_INDIVIDUAL = 5

    fun topicNotificationId(topicId: Long): Int = 10_000 + (topicId % 1_000_000_000L).toInt()

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SUMMARY, "Daily revision summary", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "One reminder each day with the topics due for revision."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TOPICS, "Individual topic reminders", NotificationManager.IMPORTANCE_LOW).apply {
                description = "One quiet notification per due topic (up to five), if enabled in Settings."
            },
        )
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Posts today's reminder once per day. Missed topics are never dropped: everything with
     * nextDue <= today is included until it is revised, snoozed or rescheduled.
     */
    suspend fun postDaily(context: Context, force: Boolean = false) {
        val app = context.applicationContext as RecallApp
        val today = LocalDate.now().toEpochDay()
        val settings = app.settings.current()
        if (!force && settings.lastSummaryDay == today) return
        val due = app.repository.topicDao.dueOnOrBefore(today)
        app.settings.setLastSummaryDay(today)
        if (due.isEmpty()) {
            if (force) postNothingDue(context)
            return
        }
        post(context, due, today, settings.individualReminders)
    }

    @SuppressLint("MissingPermission") // checked by canPost()
    private fun post(context: Context, due: List<TopicEntity>, today: Long, individual: Boolean) {
        if (!canPost(context)) return
        val nm = NotificationManagerCompat.from(context)
        val overdue = due.count { it.nextDue < today }
        val n = due.size
        val title = "${greeting()}! You have $n ${if (n == 1) "topic" else "topics"} waiting for revision today."
        val text = if (overdue > 0) "$overdue overdue · start with ${due.first().name}" else "Start with ${due.first().name}"

        val inbox = NotificationCompat.InboxStyle().setBigContentTitle(title)
        due.take(6).forEach { inbox.addLine(line(it, today)) }
        if (n > 6) inbox.setSummaryText("+${n - 6} more")

        val summary = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(inbox)
            .setNumber(n)
            .setContentIntent(openApp(context, null))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setGroup(GROUP)
            .setGroupSummary(individual)
            .setOnlyAlertOnce(true)
            .build()
        nm.notify(SUMMARY_ID, summary)

        if (individual) {
            due.take(MAX_INDIVIDUAL).forEach { t ->
                val notif = NotificationCompat.Builder(context, CHANNEL_TOPICS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(t.name)
                    .setContentText(line(t, today))
                    .setContentIntent(openApp(context, t.id))
                    .setAutoCancel(true)
                    .setGroup(GROUP)
                    .setSilent(true)
                    .addAction(0, "Snooze 1 day", snoozeIntent(context, t.id))
                    .build()
                nm.notify(topicNotificationId(t.id), notif)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNothingDue(context: Context) {
        if (!canPost(context)) return
        val notif = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Notifications are working")
            .setContentText("Nothing is due today. RECALL will remind you when a revision is due.")
            .setContentIntent(openApp(context, null))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(SUMMARY_ID, notif)
    }

    fun line(t: TopicEntity, today: Long): String {
        val prefix = if (t.subject.isNotBlank()) "${t.subject}: ${t.name}" else t.name
        val late = today - t.nextDue
        val status = when {
            late <= 0 -> "is due today"
            late == 1L -> "is 1 day overdue"
            else -> "is $late days overdue"
        }
        return "$prefix — Revision ${t.nextRevisionNumber} $status."
    }

    fun cancelTopic(context: Context, topicId: Long) {
        NotificationManagerCompat.from(context).cancel(topicNotificationId(topicId))
    }

    fun cancelSummary(context: Context) {
        NotificationManagerCompat.from(context).cancel(SUMMARY_ID)
    }

    private fun greeting(): String {
        val h = LocalTime.now().hour
        return when {
            h < 12 -> "Good morning"
            h < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    private fun openApp(context: Context, topicId: Long?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (topicId != null) putExtra(MainActivity.EXTRA_TOPIC_ID, topicId)
        }
        val requestCode = topicId?.let { topicNotificationId(it) } ?: 0
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun snoozeIntent(context: Context, topicId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE
            putExtra(MainActivity.EXTRA_TOPIC_ID, topicId)
        }
        return PendingIntent.getBroadcast(
            context, topicNotificationId(topicId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
