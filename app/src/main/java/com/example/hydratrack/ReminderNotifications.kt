package com.example.hydratrack

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.Calendar
import java.util.concurrent.TimeUnit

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

class WaterReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("reminders", false)) return Result.success()

        val mode = prefs.getString("active_mode", "Any time") ?: "Any time"
        val calendar = Calendar.getInstance()
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val allowed = when (mode) {
            "Daytime" -> now in (8 * 60)..(21 * 60)
            "Custom" -> {
                val start = prefs.getInt("start_minutes", 8 * 60)
                val end = prefs.getInt("end_minutes", 22 * 60)
                if (start <= end) now in start..end else now >= start || now <= end
            }
            else -> true
        }
        if (allowed) ReminderNotifications.show(applicationContext)
        return Result.success()
    }
}

object ReminderScheduler {
    private const val WORK_NAME = "hydratrack_custom_interval_reminder"

    fun schedule(context: Context, intervalMinutes: Int) {
        val safeMinutes = intervalMinutes.coerceIn(15, 1440)
        val request = PeriodicWorkRequestBuilder<WaterReminderWorker>(safeMinutes.toLong(), TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
