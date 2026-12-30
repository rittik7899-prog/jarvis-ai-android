package com.jarvisai.assistant.data.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import com.jarvisai.assistant.data.local.db.dao.AutomationDao
import com.jarvisai.assistant.data.local.db.dao.MemoryDao
import com.jarvisai.assistant.data.local.db.entity.MemoryEntryEntity
import com.jarvisai.assistant.data.local.db.entity.ReminderEntity
import com.jarvisai.assistant.data.remote.WebToolsClient
import com.jarvisai.assistant.domain.action.DeviceCommand
import com.jarvisai.assistant.domain.action.MessagePlatform
import com.jarvisai.assistant.domain.action.SystemSettingTarget
import com.jarvisai.assistant.domain.action.VolumeAction
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val activityName: String = ""
)

data class AudioVolumeSnapshot(
    val media: Int,
    val mediaMax: Int,
    val ring: Int,
    val ringMax: Int,
    val notification: Int,
    val notificationMax: Int,
    val alarm: Int,
    val alarmMax: Int
)

data class CommandExecutionResult(
    val executed: Boolean,
    val message: String
)

/**
 * Executes local device controls, app launches, messaging intents, reminders,
 * and memory saves strictly through official Android APIs.
 */
class DeviceActionController(
    private val context: Context,
    private val automationDao: AutomationDao,
    private val reminderScheduler: ReminderScheduler,
    private val memoryDao: MemoryDao,
    private val webToolsClient: WebToolsClient
) {

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    suspend fun listLaunchableApps(): List<LaunchableApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                LaunchableApp(
                    label = info.loadLabel(pm).toString().trim(),
                    packageName = info.activityInfo.packageName,
                    activityName = info.activityInfo.name.orEmpty()
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    suspend fun executeCommand(command: DeviceCommand): CommandExecutionResult {
        return when (command) {
            is DeviceCommand.OpenApp -> openAppByQuery(command.appQuery)
            is DeviceCommand.SendMessage -> openMessageComposer(command)
            is DeviceCommand.SendEmail -> openEmailComposer(command)
            is DeviceCommand.DialNumber -> openDialer(command.target)
            is DeviceCommand.SetTorch -> {
                val ok = setTorch(command.enabled)
                if (ok) {
                    CommandExecutionResult(
                        true,
                        if (command.enabled) "Flashlight turned ON." else "Flashlight turned OFF."
                    )
                } else {
                    CommandExecutionResult(false, "Flashlight is not available on this device.")
                }
            }
            is DeviceCommand.AdjustVolume -> adjustVolume(command.action)
            is DeviceCommand.OpenSystemSetting -> openSystemSetting(command.target)
            is DeviceCommand.SetReminder -> createQuickReminder(command.delayMinutes, command.title)
            is DeviceCommand.SaveMemory -> saveQuickMemory(command.fact)
            is DeviceCommand.SearchYouTube -> searchYouTube(command.query)
            is DeviceCommand.SearchWeb -> searchWebInBrowser(command.query)
            is DeviceCommand.OpenMap -> openMapForPlace(command.place)
            is DeviceCommand.CheckWeather -> fetchLiveWeather(command.city)
            DeviceCommand.CheckBatteryStatus -> readBatteryTelemetry()
            DeviceCommand.CheckTimeDate -> readCurrentTimeDate()
        }
    }

    suspend fun openAppByQuery(query: String): CommandExecutionResult {
        val cleaned = query.trim()
            .trimEnd('.', '!', '?', ',', ';', ':')
            .lowercase()
            .replace(Regex("""\b(app|the|please|open|launch|start)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleaned.isEmpty()) {
            return CommandExecutionResult(false, "Please tell me which app to open.")
        }

        val candidates = expandAppSynonyms(cleaned)
        val apps = listLaunchableApps()
        val match = findBestAppMatch(apps, candidates)

        if (match == null) {
            if (cleaned == "settings" || cleaned == "setting") {
                return openSystemSetting(SystemSettingTarget.GENERAL)
            }
            return CommandExecutionResult(
                executed = false,
                message = "Could not find an installed app matching \"$query\"."
            )
        }

        val launched = launchApp(match)
        return if (launched) {
            CommandExecutionResult(true, "Opening ${match.label}.")
        } else {
            CommandExecutionResult(false, "Unable to launch ${match.label}.")
        }
    }

    fun launchApp(app: LaunchableApp): Boolean {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
            ?: if (app.activityName.isNotBlank()) {
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setClassName(app.packageName, app.activityName)
                }
            } else {
                null
            }
        if (launchIntent == null) return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching { context.startActivity(launchIntent) }.isSuccess
    }

    fun launchPackage(packageName: String): Boolean {
        return launchApp(LaunchableApp(label = packageName, packageName = packageName))
    }

    private fun findBestAppMatch(apps: List<LaunchableApp>, candidates: List<String>): LaunchableApp? {
        for (q in candidates) {
            val qCompact = q.replace(" ", "")
            apps.firstOrNull { it.label.equals(q, ignoreCase = true) }?.let { return it }
            apps.firstOrNull { it.label.lowercase().replace(" ", "") == qCompact }?.let { return it }
        }
        for (q in candidates) {
            val qCompact = q.replace(" ", "")
            apps.firstOrNull { it.label.lowercase().startsWith(q) }?.let { return it }
            apps.firstOrNull { it.label.lowercase().replace(" ", "").startsWith(qCompact) }?.let { return it }
        }
        for (q in candidates) {
            val qCompact = q.replace(" ", "")
            apps.firstOrNull { it.label.lowercase().contains(q) }?.let { return it }
            apps.firstOrNull { it.label.lowercase().replace(" ", "").contains(qCompact) }?.let { return it }
            apps.firstOrNull { it.packageName.lowercase().contains(qCompact) }?.let { return it }
        }
        return null
    }

    private fun expandAppSynonyms(q: String): List<String> {
        val extras = when (q) {
            "gallery", "photo" -> listOf("photos", "album", "mi gallery")
            "phone", "dialer", "call" -> listOf("phone", "dialer", "contacts")
            "message", "messages", "sms" -> listOf("messages", "messaging", "android.apps.messaging")
            "play store", "playstore", "store" -> listOf("google play store", "play store", "vending")
            "browser", "internet" -> listOf("chrome", "browser", "brave", "firefox")
            "file", "files", "file manager" -> listOf("files", "file manager", "my files")
            "music" -> listOf("yt music", "youtube music", "music", "spotify")
            "calc" -> listOf("calculator")
            "yt" -> listOf("youtube")
            "wa", "whats app" -> listOf("whatsapp")
            "insta" -> listOf("instagram")
            "fb" -> listOf("facebook")
            else -> emptyList()
        }
        return (listOf(q) + extras).distinct()
    }

    private fun openMessageComposer(cmd: DeviceCommand.SendMessage): CommandExecutionResult {
        val digits = cmd.recipient.orEmpty().filter { it.isDigit() || it == '+' }
        val encodedBody = URLEncoder.encode(cmd.body, "UTF-8")

        if (cmd.platform == MessagePlatform.WHATSAPP) {
            val waPackage = listOf("com.whatsapp", "com.whatsapp.w4b")
                .firstOrNull { pkg -> context.packageManager.getLaunchIntentForPackage(pkg) != null }

            if (digits.length >= 7) {
                val waUrl = "https://api.whatsapp.com/send?phone=${digits.trimStart('+')}&text=$encodedBody"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (waPackage != null) setPackage(waPackage)
                }
                if (runCatching { context.startActivity(intent) }.isSuccess) {
                    return CommandExecutionResult(true, "Opening WhatsApp chat for ${cmd.recipient}.")
                }
            }

            if (waPackage != null) {
                val intent = if (cmd.body.isNotBlank()) {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        setPackage(waPackage)
                        putExtra(Intent.EXTRA_TEXT, cmd.body)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    context.packageManager.getLaunchIntentForPackage(waPackage)!!
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (runCatching { context.startActivity(intent) }.isSuccess) {
                    val recipientHint = cmd.recipient?.let { " Choose \"$it\" in WhatsApp." }.orEmpty()
                    return CommandExecutionResult(
                        true,
                        "Opening WhatsApp with your message.${recipientHint}"
                    )
                }
            }
        }

        // Default SMS / Messaging composer (safe official ACTION_SENDTO without SEND_SMS)
        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
            if (cmd.body.isNotBlank()) {
                putExtra("sms_body", cmd.body)
                putExtra(Intent.EXTRA_TEXT, cmd.body)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(smsIntent) }.isSuccess) {
            val note = if (digits.isEmpty() && !cmd.recipient.isNullOrBlank()) {
                " Select \"${cmd.recipient}\" in Messages."
            } else {
                ""
            }
            return CommandExecutionResult(true, "Opening messaging app with your message.$note")
        }

        // Fallback share sheet
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cmd.body)
        }
        val chooser = Intent.createChooser(shareIntent, "Send message with").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(chooser) }.isSuccess) {
            CommandExecutionResult(true, "Opened app chooser to send your message.")
        } else {
            CommandExecutionResult(false, "No messaging app found on this device.")
        }
    }

    private fun openDialer(target: String): CommandExecutionResult {
        val digits = target.filter { it.isDigit() || it == '+' }
        val uri = if (digits.length >= 3) Uri.parse("tel:$digits") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            if (digits.length >= 3) {
                CommandExecutionResult(true, "Opening phone dialer for $digits.")
            } else {
                CommandExecutionResult(true, "Opening phone dialer. Please pick \"$target\" to call.")
            }
        } else {
            CommandExecutionResult(false, "Phone dialer is not available on this device.")
        }
    }

    fun hasFlashlight(): Boolean {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        return runCatching {
            cm.cameraIdList.any { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrDefault(false)
    }

    fun setTorch(enabled: Boolean): Boolean {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        return runCatching {
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(cameraId, enabled)
            _torchEnabled.value = enabled
            true
        }.getOrDefault(false)
    }

    fun getVolumeSnapshot(): AudioVolumeSnapshot {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioVolumeSnapshot(0, 15, 0, 7, 0, 7, 0, 7)
        return AudioVolumeSnapshot(
            media = am.getStreamVolume(AudioManager.STREAM_MUSIC),
            mediaMax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1),
            ring = am.getStreamVolume(AudioManager.STREAM_RING),
            ringMax = am.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1),
            notification = am.getStreamVolume(AudioManager.STREAM_NOTIFICATION),
            notificationMax = am.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION).coerceAtLeast(1),
            alarm = am.getStreamVolume(AudioManager.STREAM_ALARM),
            alarmMax = am.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
        )
    }

    fun setStreamVolume(streamType: Int, value: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(streamType)
        runCatching {
            am.setStreamVolume(streamType, value.coerceIn(0, max), 0)
        }
    }

    private fun adjustVolume(action: VolumeAction): CommandExecutionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return CommandExecutionResult(false, "Audio service unavailable.")
        return runCatching {
            when (action) {
                VolumeAction.UP -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    CommandExecutionResult(true, "Increased media volume.")
                }
                VolumeAction.DOWN -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    CommandExecutionResult(true, "Decreased media volume.")
                }
                VolumeAction.MUTE -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    CommandExecutionResult(true, "Muted media audio.")
                }
                VolumeAction.UNMUTE -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    CommandExecutionResult(true, "Unmuted media audio.")
                }
            }
        }.getOrElse {
            CommandExecutionResult(false, "Could not adjust audio volume.")
        }
    }

    fun canWriteSystemSettings(): Boolean = Settings.System.canWrite(context)

    fun getScreenBrightness(): Int {
        return runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(128).coerceIn(0, 255)
    }

    fun setScreenBrightness(value: Int): Boolean {
        if (!canWriteSystemSettings()) return false
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value.coerceIn(10, 255)
            )
            true
        }.getOrDefault(false)
    }

    fun openWriteSettingsPermission() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openSystemSetting(target: SystemSettingTarget): CommandExecutionResult {
        val intent = when (target) {
            SystemSettingTarget.WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
            SystemSettingTarget.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemSettingTarget.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            SystemSettingTarget.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            SystemSettingTarget.GENERAL -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            CommandExecutionResult(true, "Opened ${target.name.lowercase().replaceFirstChar { it.uppercase() }} settings.")
        } else {
            CommandExecutionResult(false, "Unable to open system settings.")
        }
    }

    private suspend fun createQuickReminder(delayMinutes: Long, title: String): CommandExecutionResult {
        val now = System.currentTimeMillis()
        val triggerAt = now + (delayMinutes * 60_000L)
        val reminder = ReminderEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            message = "Scheduled by JARVIS AI ($delayMinutes min)",
            triggerAtEpochMs = triggerAt,
            repeatIntervalMinutes = 0L,
            isEnabled = true,
            createdAtEpochMs = now
        )
        automationDao.upsertReminder(reminder)
        reminderScheduler.schedule(reminder)
        return CommandExecutionResult(true, "Reminder set: \"$title\" in $delayMinutes minute(s).")
    }

    private suspend fun saveQuickMemory(fact: String): CommandExecutionResult {
        val now = System.currentTimeMillis()
        memoryDao.upsert(
            MemoryEntryEntity(
                id = UUID.randomUUID().toString(),
                keyLabel = fact.take(36),
                content = fact,
                category = "Voice/Chat",
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
        return CommandExecutionResult(true, "Saved to AI Memory: \"$fact\".")
    }

    private fun openEmailComposer(cmd: DeviceCommand.SendEmail): CommandExecutionResult {
        val recipient = cmd.recipient.orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$recipient")).apply {
            putExtra(Intent.EXTRA_TEXT, cmd.body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            CommandExecutionResult(true, "Opening email composer.")
        } else {
            CommandExecutionResult(false, "No email app found on this device.")
        }
    }

    private fun searchYouTube(query: String): CommandExecutionResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            CommandExecutionResult(true, "Searching YouTube for \"$query\".")
        } else {
            CommandExecutionResult(false, "Could not open YouTube search.")
        }
    }

    private fun searchWebInBrowser(query: String): CommandExecutionResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            CommandExecutionResult(true, "Searching the web for \"$query\".")
        } else {
            CommandExecutionResult(false, "No browser found to open web search.")
        }
    }

    private fun openMapForPlace(place: String): CommandExecutionResult {
        val encoded = URLEncoder.encode(place, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(intent) }.isSuccess) {
            CommandExecutionResult(true, "Opening Maps for \"$place\".")
        } else {
            CommandExecutionResult(false, "No maps app installed on this device.")
        }
    }

    private suspend fun fetchLiveWeather(city: String): CommandExecutionResult {
        return when (val res = webToolsClient.fetchWeather(city)) {
            is ResultWrapper.Success -> CommandExecutionResult(true, res.data)
            is ResultWrapper.Error -> CommandExecutionResult(false, res.message)
            ResultWrapper.Loading -> CommandExecutionResult(false, "Loading weather...")
        }
    }

    private fun readBatteryTelemetry(): CommandExecutionResult {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return if (percent >= 0) {
            CommandExecutionResult(
                true,
                "Battery level is $percent% (${if (charging) "charging" else "not charging"})."
            )
        } else {
            CommandExecutionResult(false, "Battery telemetry unavailable.")
        }
    }

    private fun readCurrentTimeDate(): CommandExecutionResult {
        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val dateFmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(now)
        return CommandExecutionResult(true, "It is currently $timeFmt on $dateFmt.")
    }
}
