package com.jarvisai.assistant.data.device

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
import com.jarvisai.assistant.MainActivity
import com.jarvisai.assistant.R
import com.jarvisai.assistant.util.Constants

/**
 * Manages official Android notification channels and posts reminder/automation notifications.
 */
object NotificationHelper {

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val remindersChannel = NotificationChannel(
            Constants.CHANNEL_REMINDERS_ID,
            "JARVIS Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled reminders and alarms from JARVIS AI"
            enableVibration(true)
        }

        val automationChannel = NotificationChannel(
            Constants.CHANNEL_AUTOMATION_ID,
            "JARVIS Automation",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Routine execution updates and system alerts"
        }

        manager.createNotificationChannel(remindersChannel)
        manager.createNotificationChannel(automationChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postNotification(
        context: Context,
        id: Int,
        title: String,
        body: String,
        channelId: String = Constants.CHANNEL_REMINDERS_ID
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_splash_core)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }.isSuccess
    }
}
