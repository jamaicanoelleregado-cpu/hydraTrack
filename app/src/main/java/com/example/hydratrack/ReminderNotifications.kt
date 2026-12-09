package com.example.hydratrack

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

object ReminderNotifications {
    private const val CHANNEL_ID = "hydratrack_reminders"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Water reminders", NotificationManager.IMPORTANCE_HIGH)
            channel.description = "Reminders to take a water break"
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun show(context: Context) {
        createChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Time to drink water!")
            .setContentText("Take a short break and have some water.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(1001, notification)
    }
}

object ReminderScheduler {
    private const val REQUEST_CODE = 7104
    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, WaterReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, intervalMinutes: Int) {
        val prefs = context.getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        prefs.edit().putInt("interval_minutes", intervalMinutes.coerceIn(1, 1440)).apply()
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val trigger = System.currentTimeMillis() + intervalMinutes.coerceIn(1, 1440) * 60_000L
        val operation = pending(context)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, operation)
            } else {
                alarm.setExact(AlarmManager.RTC_WAKEUP, trigger, operation)
            }
        } catch (_: SecurityException) {
            // Android may defer this fallback when exact-alarm access is not granted.
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, operation)
        }
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pending(context))
    }

    fun isWithinActiveHours(context: Context): Boolean {
        val prefs = context.getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        val mode = prefs.getString("active_mode", "Any time") ?: "Any time"
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return when (mode) {
            "Daytime" -> now in (8 * 60)..(21 * 60)
            "Custom" -> {
                val start = prefs.getInt("start_minutes", 8 * 60)
                val end = prefs.getInt("end_minutes", 22 * 60)
                if (start <= end) now in start..end else now >= start || now <= end
            }
            else -> true
        }
    }
}

class WaterReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("reminders", false)) return
        if (ReminderScheduler.isWithinActiveHours(context)) ReminderNotifications.show(context)
        val interval = prefs.getInt("interval_minutes", 60)
        ReminderScheduler.schedule(context, interval)
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        if (prefs.getBoolean("reminders", false)) {
            ReminderScheduler.schedule(context, prefs.getInt("interval_minutes", 60))
        }
    }
}