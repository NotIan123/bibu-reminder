package com.gugu.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Escalating reminders: at the due time, +1h, +3h, and a last call at 23:00.
 * Unlike iOS, the text is decided when the alarm fires, so it always knows whether
 * the task is already done and what the real streak is.
 */
object Reminders {
    private const val CHANNEL = "gugu.reminders"
    private const val ACTION_REMIND = "com.gugu.reminder.REMIND"
    private const val ACTION_TICK = "com.gugu.reminder.TICK"
    private const val TICK_CODE = 1

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Bibu 的提醒", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "到点、1 小时、3 小时后和 23:00 的提醒" }
        )
    }

    /** Cancel everything we set, then schedule today's and tomorrow's alarms again. */
    fun reschedule(context: Context) {
        val repo = TaskRepository(context)
        val am = context.getSystemService(AlarmManager::class.java)
        repo.alarmCodes.forEach { code -> am.cancel(remindIntent(context, code.toInt(), null, null)) }

        val now = LocalDateTime.now()
        val codes = mutableSetOf<String>()
        for (offset in 0..1L) {
            val day = now.toLocalDate().plusDays(offset)
            for (task in repo.load()) {
                if (!task.isScheduled(day) || task.isDone(day)) continue
                for ((mood, at) in fireTimes(task, day)) {
                    if (!at.isAfter(now)) continue
                    val code = GuiltCopy.stableHash("${task.id}$day${mood.key}")
                    val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    // Inexact but Doze-proof; needs no "exact alarm" permission.
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis,
                        remindIntent(context, code, task.id, mood))
                    codes += code.toString()
                }
            }
        }
        repo.alarmCodes = codes
        scheduleWidgetTick(context)
    }

    /** Moods depend on the clock, so nudge the widget every ~15 minutes. */
    private fun scheduleWidgetTick(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(context, TICK_CODE,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
            AlarmManager.INTERVAL_FIFTEEN_MINUTES, pi)
    }

    private fun fireTimes(task: HabitTask, day: LocalDate): List<Pair<Mood, LocalDateTime>> {
        val due = task.due(day)
        val lastCall = day.atTime(23, 0)
        val steps = listOf(Mood.NUDGE to 0L, Mood.WORRIED to 60L, Mood.PANIC to 180L)
            .map { (m, mins) -> m to due.plusMinutes(mins) }
            .filter { it.second.isBefore(lastCall) }
        return if (due.isBefore(lastCall)) steps + (Mood.MELTDOWN to lastCall) else steps
    }

    private fun remindIntent(context: Context, code: Int, taskId: String?, mood: Mood?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND)
        if (taskId != null && mood != null) intent.putExtra("taskId", taskId).putExtra("mood", mood.name)
        return PendingIntent.getBroadcast(context, code, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Builds and posts one reminder, or nothing if the task got done meanwhile. */
    fun notify(context: Context, task: HabitTask, mood: Mood, test: Boolean = false) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(context)
        val repo = TaskRepository(context)
        val today = LocalDate.now()
        val streak = task.streak(today)
        val seed = if (test) System.nanoTime().toString() else "${task.id}$today${mood.key}"
        // After a skipped day, the first reminder talks about the skip (and whether it can be made up).
        val status = task.streakStatus(today)
        val voice = if (mood == Mood.NUDGE && status.hasMissed) Mood.BAILED else mood
        val text = GuiltCopy.line(voice, task, streak, repo.nickname, status = status, seed = seed)
        val sticker: android.graphics.Bitmap? = Avatar.bitmap(context, voice, seed, 512)

        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("${GuiltCopy.notificationTitles[mood] ?: "Bibu"} ${task.emoji}")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (sticker != null) {
            builder.setLargeIcon(sticker)
                .setStyle(NotificationCompat.BigPictureStyle().bigPicture(sticker).bigLargeIcon(null as android.graphics.Bitmap?)
                    .setSummaryText(text))
        }
        NotificationManagerCompat.from(context).notify(task.id.hashCode(), builder.build())
    }

    fun handle(context: Context, intent: Intent, pending: BroadcastReceiver.PendingResult) {
        if (intent.action == ACTION_REMIND) {
            val task = TaskRepository(context).load().firstOrNull { it.id == intent.getStringExtra("taskId") }
            val mood = intent.getStringExtra("mood")?.let { runCatching { Mood.valueOf(it) }.getOrNull() }
            if (task != null && mood != null && !task.isDone(LocalDate.now())) notify(context, task, mood)
            reschedule(context) // keep a rolling two-day window
        }
        // Both reminders and the 15-minute tick refresh the widget's mood.
        CoroutineScope(Dispatchers.Default).launch {
            try { GuguWidget.refresh(context) } finally { pending.finish() }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.handle(context.applicationContext, intent, goAsync())
    }
}

/** After a reboot or an app update: alarms are gone and the widget is blank. Restore both. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        Reminders.reschedule(app)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { GuguWidget.refresh(app) } finally { pending.finish() }
        }
    }
}
