package com.jarvisai.assistant.data.repository

import android.content.Context
import android.media.AudioManager
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.device.NotificationHelper
import com.jarvisai.assistant.data.device.ReminderScheduler
import com.jarvisai.assistant.data.local.db.dao.AutomationDao
import com.jarvisai.assistant.data.local.db.entity.NotificationLogEntity
import com.jarvisai.assistant.data.local.db.entity.ReminderEntity
import com.jarvisai.assistant.data.local.db.entity.RoutineEntity
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class RoutineStep(
    val type: String, // "TORCH_ON", "TORCH_OFF", "NOTIFY", "OPEN_APP", "MEDIA_VOLUME"
    val arg: String = ""
)

class AutomationRepository(
    private val context: Context,
    private val automationDao: AutomationDao,
    private val reminderScheduler: ReminderScheduler,
    private val deviceActionController: DeviceActionController
) {

    private val json = Json { ignoreUnknownKeys = true }

    fun observeReminders(): Flow<List<ReminderEntity>> = automationDao.observeReminders()

    fun observeRoutines(): Flow<List<RoutineEntity>> = automationDao.observeRoutines()

    fun observeNotificationLogs(): Flow<List<NotificationLogEntity>> =
        automationDao.observeNotificationLogs()

    suspend fun ensureDefaultRoutines() {
        if (automationDao.getRoutines().isNotEmpty()) return
        val defaults = listOf(
            RoutineEntity(
                id = "routine_night_torch",
                name = "Night Torch Toggle",
                description = "Turn on flashlight and post a confirmation alert.",
                actionsJson = json.encodeToString(
                    listOf(
                        RoutineStep("TORCH_ON"),
                        RoutineStep("NOTIFY", "Night Torch routine activated")
                    )
                ),
                isEnabled = true
            ),
            RoutineEntity(
                id = "routine_quiet_focus",
                name = "Focus Audio Mode",
                description = "Lower media volume for focused work and log alert.",
                actionsJson = json.encodeToString(
                    listOf(
                        RoutineStep("MEDIA_VOLUME", "2"),
                        RoutineStep("NOTIFY", "Focus Audio Mode active")
                    )
                ),
                isEnabled = true
            )
        )
        automationDao.insertRoutinesIgnore(defaults)
    }

    suspend fun saveReminder(
        title: String,
        message: String,
        delayMinutes: Long,
        repeatIntervalMinutes: Long
    ) {
        val now = System.currentTimeMillis()
        val triggerAt = now + (delayMinutes.coerceAtLeast(1L) * 60_000L)
        val reminder = ReminderEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "JARVIS Reminder" },
            message = message.trim().ifEmpty { "Scheduled reminder" },
            triggerAtEpochMs = triggerAt,
            repeatIntervalMinutes = repeatIntervalMinutes.coerceAtLeast(0L),
            isEnabled = true,
            createdAtEpochMs = now
        )
        automationDao.upsertReminder(reminder)
        reminderScheduler.schedule(reminder)
    }

    suspend fun toggleReminder(reminder: ReminderEntity, enabled: Boolean) {
        val now = System.currentTimeMillis()
        val updated = if (enabled && reminder.triggerAtEpochMs <= now) {
            reminder.copy(isEnabled = true, triggerAtEpochMs = now + 60_000L)
        } else {
            reminder.copy(isEnabled = enabled)
        }
        automationDao.upsertReminder(updated)
        if (enabled) {
            reminderScheduler.schedule(updated)
        } else {
            reminderScheduler.cancel(updated.id)
        }
    }

    suspend fun deleteReminder(id: String) {
        reminderScheduler.cancel(id)
        automationDao.deleteReminderById(id)
    }

    suspend fun createRoutine(name: String, description: String, steps: List<RoutineStep>) {
        automationDao.upsertRoutine(
            RoutineEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                description = description.trim(),
                actionsJson = json.encodeToString(steps),
                isEnabled = true
            )
        )
    }

    suspend fun runRoutine(routine: RoutineEntity): String {
        val steps = runCatching { json.decodeFromString<List<RoutineStep>>(routine.actionsJson) }
            .getOrDefault(emptyList())
        val outcomes = mutableListOf<String>()

        steps.forEach { step ->
            when (step.type) {
                "TORCH_ON" -> {
                    val ok = deviceActionController.setTorch(true)
                    outcomes += if (ok) "Flashlight ON" else "Flashlight unavailable"
                }
                "TORCH_OFF" -> {
                    deviceActionController.setTorch(false)
                    outcomes += "Flashlight OFF"
                }
                "MEDIA_VOLUME" -> {
                    val level = step.arg.toIntOrNull() ?: 5
                    deviceActionController.setStreamVolume(AudioManager.STREAM_MUSIC, level)
                    outcomes += "Media volume set to $level"
                }
                "OPEN_APP" -> {
                    val res = deviceActionController.openAppByQuery(step.arg)
                    outcomes += res.message
                }
                "NOTIFY" -> {
                    val msg = step.arg.ifBlank { "Routine \"${routine.name}\" completed." }
                    NotificationHelper.postNotification(
                        context = context,
                        id = routine.id.hashCode(),
                        title = routine.name,
                        body = msg,
                        channelId = Constants.CHANNEL_AUTOMATION_ID
                    )
                    automationDao.insertNotificationLog(
                        NotificationLogEntity(
                            id = UUID.randomUUID().toString(),
                            title = routine.name,
                            body = msg,
                            channelId = Constants.CHANNEL_AUTOMATION_ID,
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                    )
                    outcomes += msg
                }
            }
        }

        automationDao.upsertRoutine(routine.copy(lastRunEpochMs = System.currentTimeMillis()))
        return outcomes.joinToString(" • ").ifBlank { "Routine \"${routine.name}\" executed." }
    }

    suspend fun deleteRoutine(id: String) = automationDao.deleteRoutineById(id)

    suspend fun clearNotificationLogs() = automationDao.clearNotificationLogs()
}
