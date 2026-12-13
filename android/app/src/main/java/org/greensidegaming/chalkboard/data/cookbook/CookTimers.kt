package org.greensidegaming.chalkboard.data.cookbook

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

data class SavedTimer(val endAtMillis: Long, val totalSeconds: Long, val text: String) {
    /** Rounds up, so 0 means the time has really passed. */
    fun secondsLeft(now: Long): Long = ((endAtMillis - now + 999) / 1_000).coerceAtLeast(0)

    fun encode(): String = "$endAtMillis|$totalSeconds|$text"

    companion object {
        fun decode(raw: String): SavedTimer? {
            val parts = raw.split('|', limit = 3)
            if (parts.size != 3) return null
            return SavedTimer(parts[0].toLongOrNull() ?: return null, parts[1].toLongOrNull() ?: return null, parts[2])
        }
    }
}

/**
 * Cooking timers. Saved to disk and rung by AlarmManager, so they keep running when the
 * recipe or the whole app is closed. The alarm repeats until someone stops it.
 */
object CookTimers {
    private const val RUNNING = "cook_running"
    private const val ALARM = "cook_alarm"
    private const val FIRE = "org.greensidegaming.chalkboard.TIMER_FIRE"
    private const val STOP = "org.greensidegaming.chalkboard.TIMER_STOP"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        // The old channel played one short sound and channel sounds cannot be changed.
        nm.deleteNotificationChannel("cook_timers")
        nm.createNotificationChannel(NotificationChannel(RUNNING, "Running cooking timers", NotificationManager.IMPORTANCE_LOW))
        val alarm = NotificationChannel(ALARM, "Cooking timer alarm", NotificationManager.IMPORTANCE_HIGH)
        alarm.setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            // Alarm usage rings even when the ringer is silenced.
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
        )
        alarm.enableVibration(true)
        alarm.vibrationPattern = longArrayOf(0, 600, 400)
        nm.createNotificationChannel(alarm)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("cook_timers", Context.MODE_PRIVATE)

    fun all(context: Context): Map<String, SavedTimer> =
        prefs(context).all.mapNotNull { (id, raw) -> SavedTimer.decode(raw as String)?.let { id to it } }.toMap()

    fun start(context: Context, id: String, seconds: Long, text: String) {
        val timer = SavedTimer(System.currentTimeMillis() + seconds * 1_000, seconds, text)
        prefs(context).edit().putString(id, timer.encode()).apply()
        schedule(context, id, timer)
    }

    /** Cancels a running timer or silences a ringing one. */
    fun stop(context: Context, id: String) {
        prefs(context).edit().remove(id).apply()
        context.getSystemService(AlarmManager::class.java).cancel(broadcast(context, FIRE, id))
        context.getSystemService(NotificationManager::class.java).cancel(id, 0)
    }

    private fun schedule(context: Context, id: String, timer: SavedTimer) {
        val am = context.getSystemService(AlarmManager::class.java)
        val fire = broadcast(context, FIRE, id)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(timer.endAtMillis, openApp(context)), fire)
        } else {
            // Android 12 lets the user revoke exact alarms; late is better than never.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timer.endAtMillis, fire)
        }
        val running = NotificationCompat.Builder(context, RUNNING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Timer running")
            .setContentText(timer.text)
            .setWhen(timer.endAtMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setContentIntent(openApp(context))
            .addAction(0, "Cancel", broadcast(context, STOP, id))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, 0, running)
    }

    private fun ring(context: Context, id: String) {
        val timer = all(context)[id] ?: return
        val notification = NotificationCompat.Builder(context, ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Timer done - check your food")
            .setContentText(timer.text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .setDeleteIntent(broadcast(context, STOP, id))
            .addAction(0, "Stop alarm", broadcast(context, STOP, id))
            .build()
        // Repeats the sound until the notification is stopped, tapped or looked at.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        val nm = context.getSystemService(NotificationManager::class.java)
        // Cancel first: updating the silent countdown in place would not move it to the alarm channel reliably.
        nm.cancel(id, 0)
        nm.notify(id, 0, notification)
    }

    private fun broadcast(context: Context, action: String, id: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        // The data URI keeps each timer's PendingIntent separate.
        Intent(context, Receiver::class.java).setAction(action).setData(Uri.fromParts("timer", id, null)),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    class Receiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.data?.schemeSpecificPart
            when (intent.action) {
                FIRE -> ring(context, id ?: return)
                STOP -> stop(context, id ?: return)
                // A reboot or app update drops alarms; overdue ones ring straight away.
                Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                    all(context).forEach { (timerId, timer) -> schedule(context, timerId, timer) }
            }
        }
    }
}
