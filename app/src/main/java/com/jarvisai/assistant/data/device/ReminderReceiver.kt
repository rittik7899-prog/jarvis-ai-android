package com.jarvisai.assistant.data.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvisai.assistant.data.local.db.dao.AutomationDao
import com.jarvisai.assistant.data.local.db.entity.NotificationLogEntity
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.UUID

class ReminderReceiver : BroadcastReceiver(), KoinComponent {

    private val automationDao: AutomationDao by inject()
    private val reminderScheduler: ReminderScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_REMINDER) return
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "JARVIS Reminder"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Scheduled reminder alert"

        NotificationHelper.postNotification(
            context = context,
            id = reminderId.hashCode(),
            title = title,
            body = message,
            channelId = Constants.CHANNEL_REMINDERS_ID
        )

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                automationDao.insertNotificationLog(
                    NotificationLogEntity(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        body = message,
                        channelId = Constants.CHANNEL_REMINDERS_ID,
                        createdAtEpochMs = now
                    )
                )

                val existing = automationDao.getReminderById(reminderId)
                if (existing != null) {
                    if (existing.repeatIntervalMinutes > 0L) {
                        val nextTrigger = now + (existing.repeatIntervalMinutes * 60_000L)
                        val updated = existing.copy(triggerAtEpochMs = nextTrigger)
                        automationDao.upsertReminder(updated)
                        reminderScheduler.schedule(updated)
                    } else {
                        automationDao.upsertReminder(existing.copy(isEnabled = false))
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.jarvisai.assistant.ACTION_TRIGGER_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
    }
}
