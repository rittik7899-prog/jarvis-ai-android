package com.jarvisai.assistant.data.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvisai.assistant.data.local.db.dao.AutomationDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class BootReceiver : BroadcastReceiver(), KoinComponent {

    private val automationDao: AutomationDao by inject()
    private val reminderScheduler: ReminderScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminders = automationDao.getEnabledReminders()
                val now = System.currentTimeMillis()
                reminders.forEach { reminder ->
                    if (reminder.triggerAtEpochMs > now) {
                        reminderScheduler.schedule(reminder)
                    } else if (reminder.repeatIntervalMinutes > 0L) {
                        val next = now + reminder.repeatIntervalMinutes * 60_000L
                        val updated = reminder.copy(triggerAtEpochMs = next)
                        automationDao.upsertReminder(updated)
                        reminderScheduler.schedule(updated)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
