package com.jarvisai.assistant.domain.action

enum class MessagePlatform {
    SMS_OR_DEFAULT,
    WHATSAPP
}

enum class VolumeAction {
    UP,
    DOWN,
    MUTE,
    UNMUTE
}

enum class SystemSettingTarget {
    WIFI,
    BLUETOOTH,
    DISPLAY,
    NOTIFICATIONS,
    GENERAL
}

sealed interface DeviceCommand {
    data class OpenApp(val appQuery: String) : DeviceCommand
    data class SendMessage(
        val platform: MessagePlatform,
        val recipient: String?,
        val body: String
    ) : DeviceCommand
    data class DialNumber(val target: String) : DeviceCommand
    data class SetTorch(val enabled: Boolean) : DeviceCommand
    data class AdjustVolume(val action: VolumeAction) : DeviceCommand
    data class OpenSystemSetting(val target: SystemSettingTarget) : DeviceCommand
    data class SetReminder(val delayMinutes: Long, val title: String) : DeviceCommand
    data class SaveMemory(val fact: String) : DeviceCommand
}

/**
 * Pure Kotlin natural-language intent parser for local Android device commands
 * across English, Banglish, Bengali, and Hindi phrasing.
 */
object DeviceCommandParser {

    private val bnUnicodeAliases = mapOf(
        "হোয়াটসঅ্যাপ" to "whatsapp",
        "হোয়াটসঅ্যাপ" to "whatsapp",
        "ইউটিউব" to "youtube",
        "ক্যামেরা" to "camera",
        "সেটিংস" to "settings",
        "ক্রোম" to "chrome",
        "ক্যালকুলেটর" to "calculator",
        "গ্যালারি" to "gallery",
        "ফোন" to "phone",
        "মেসেজ" to "messages",
        "টেলিগ্রাম" to "telegram",
        "ইনস্টাগ্রাম" to "instagram",
        "ফেসবুক" to "facebook",
        "ম্যাপস" to "maps",
        "জিমেইল" to "gmail"
    )

    fun parse(rawInput: String): DeviceCommand? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()

        parseTorch(lower)?.let { return it }
        parseVolume(lower)?.let { return it }
        parseSystemSetting(lower)?.let { return it }
        parseReminder(text, lower)?.let { return it }
        parseSaveMemory(text, lower)?.let { return it }
        parseSendMessage(text, lower)?.let { return it }
        parseDial(text, lower)?.let { return it }
        parseOpenApp(text, lower)?.let { return it }

        return null
    }

    private fun parseTorch(lower: String): DeviceCommand? {
        val mentionsLight = lower.contains("flashlight") || lower.contains("torch") ||
            lower.contains("টর্চ") || lower.contains("লাইট") ||
            (lower.contains("light") && (lower.contains("turn on") || lower.contains("turn off") ||
                lower.contains("on koro") || lower.contains("off koro") ||
                lower.contains("chalu") || lower.contains("bondho")))
        if (!mentionsLight) return null

        return when {
            lower.contains("off") || lower.contains("bondho") || lower.contains("band") ||
                lower.contains("বন্ধ") || lower.contains("নিভাও") -> DeviceCommand.SetTorch(false)
            lower.contains("on") || lower.contains("chalu") || lower.contains("jalao") ||
                lower.contains("জ্বালাও") || lower.contains("চালু") -> DeviceCommand.SetTorch(true)
            else -> null
        }
    }

    private fun parseVolume(lower: String): DeviceCommand? {
        return when {
            lower.contains("unmute") || lower.contains("sound on") ->
                DeviceCommand.AdjustVolume(VolumeAction.UNMUTE)
            lower == "mute" || lower.contains("mute volume") || lower.contains("silent koro") ||
                lower.contains("sound off") ->
                DeviceCommand.AdjustVolume(VolumeAction.MUTE)
            lower.contains("volume up") || lower.contains("increase volume") ||
                lower.contains("sound barao") || lower.contains("volume barao") ->
                DeviceCommand.AdjustVolume(VolumeAction.UP)
            lower.contains("volume down") || lower.contains("decrease volume") ||
                lower.contains("lower volume") || lower.contains("sound komao") ||
                lower.contains("volume komao") ->
                DeviceCommand.AdjustVolume(VolumeAction.DOWN)
            else -> null
        }
    }

    private fun parseSystemSetting(lower: String): DeviceCommand? {
        if (!lower.contains("setting") && !lower.contains("সেটিংস")) return null
        return when {
            lower.contains("wifi") || lower.contains("wi-fi") ->
                DeviceCommand.OpenSystemSetting(SystemSettingTarget.WIFI)
            lower.contains("bluetooth") ->
                DeviceCommand.OpenSystemSetting(SystemSettingTarget.BLUETOOTH)
            lower.contains("display") || lower.contains("brightness") ->
                DeviceCommand.OpenSystemSetting(SystemSettingTarget.DISPLAY)
            lower.contains("notification") ->
                DeviceCommand.OpenSystemSetting(SystemSettingTarget.NOTIFICATIONS)
            else -> DeviceCommand.OpenSystemSetting(SystemSettingTarget.GENERAL)
        }
    }

    private fun parseReminder(original: String, lower: String): DeviceCommand? {
        val isReminder = lower.contains("remind me") || lower.contains("set reminder") ||
            lower.contains("set a reminder") || lower.contains("reminder dao") ||
            lower.contains("reminder set")
        if (!isReminder) return null

        val minuteRegex = Regex("""(\d+)\s*(?:minute|minutes|min|mins|মিনিট)""")
        val hourRegex = Regex("""(\d+)\s*(?:hour|hours|hr|hrs|ঘণ্টা|ঘন্টা)""")

        val minutes = minuteRegex.find(lower)?.groupValues?.get(1)?.toLongOrNull()
        val hours = hourRegex.find(lower)?.groupValues?.get(1)?.toLongOrNull()
        val totalMinutes = ((hours ?: 0L) * 60L) + (minutes ?: 0L)
        if (totalMinutes <= 0L) return null

        var title = original
            .replace(Regex("""(?i)\b(remind me|set a? reminder|in \d+\s*(minutes?|mins?|hours?|hrs?)|for \d+\s*(minutes?|mins?|hours?|hrs?)|\d+\s*(minute|min)\s*por|reminder\s*(dao|set|koro)|to)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (title.isBlank()) {
            title = "JARVIS Reminder"
        }
        return DeviceCommand.SetReminder(delayMinutes = totalMinutes, title = title)
    }

    private fun parseSaveMemory(original: String, lower: String): DeviceCommand? {
        val prefixes = listOf(
            "remember that ",
            "remember: ",
            "remember ",
            "save memory ",
            "mone rakho ",
            "মনে রাখো "
        )
        val matched = prefixes.firstOrNull { lower.startsWith(it) } ?: return null
        val fact = original.substring(matched.length).trim()
        if (fact.length < 3) return null
        return DeviceCommand.SaveMemory(fact)
    }

    private fun parseSendMessage(original: String, lower: String): DeviceCommand? {
        val isWhatsapp = lower.contains("whatsapp") || lower.contains("হোয়াটসঅ্যাপ") || lower.contains("হোয়াটসঅ্যাপ")
        val isMessageIntent = lower.contains("send message") || lower.contains("send a message") ||
            lower.contains("send sms") || lower.contains("send text") ||
            lower.startsWith("message ") || lower.startsWith("sms ") ||
            lower.contains("message pathao") || lower.contains("message koro") ||
            lower.contains("sms pathao") || lower.contains("sms koro") ||
            lower.contains("মেসেজ পাঠাও") || lower.contains("মেসেজ করো") ||
            (isWhatsapp && (lower.contains("message") || lower.contains("send") ||
                lower.contains("pathao") || lower.contains("koro") || lower.contains("bol")))

        if (!isMessageIntent) return null

        val platform = if (isWhatsapp) MessagePlatform.WHATSAPP else MessagePlatform.SMS_OR_DEFAULT

        // Pattern 1: "send [whatsapp] message to <recipient> saying/that/: <body>"
        val toSayingRegex = Regex(
            """(?i)(?:send\s+(?:a\s+)?(?:whatsapp\s+)?(?:message|sms|text)\s+to|whatsapp\s+to|message\s+to|sms\s+to|whatsapp)\s+([+\d\w\s]{2,30}?)\s+(?:saying|that|:|-)\s+(.+)$"""
        )
        toSayingRegex.find(original)?.let { match ->
            val recipient = match.groupValues[1].trim()
            val body = match.groupValues[2].trim()
            if (body.isNotEmpty()) {
                return DeviceCommand.SendMessage(platform, recipient, body)
            }
        }

        // Pattern 2: Banglish "<recipient> ke [whatsapp] message/sms koro/pathao <body>"
        val banglishToRegex = Regex(
            """(?i)^([+\d\w\s]{2,30}?)\s+ke\s+(?:whatsapp\s+)?(?:message|sms)\s+(?:koro|pathao|dao)\s+(.+)$"""
        )
        banglishToRegex.find(original)?.let { match ->
            return DeviceCommand.SendMessage(
                platform = platform,
                recipient = match.groupValues[1].trim(),
                body = match.groupValues[2].trim()
            )
        }

        // Pattern 3: Phone number + message ("sms 9876543210 hello" or "message 9876543210 hi")
        val phoneMsgRegex = Regex(
            """(?i)(?:send\s+(?:whatsapp\s+)?(?:message|sms)\s+(?:to\s+)?|whatsapp\s+|message\s+|sms\s+)(\+?\d[\d\-\s]{6,15}\d)\s+(.+)$"""
        )
        phoneMsgRegex.find(original)?.let { match ->
            return DeviceCommand.SendMessage(
                platform = platform,
                recipient = match.groupValues[1].replace(Regex("""[\s\-]"""), ""),
                body = match.groupValues[2].trim()
            )
        }

        // Pattern 4: Direct body without explicit recipient ("message pathao hello", "send message hello")
        val stripped = original
            .replace(Regex("""(?i)\b(send\s+a?\s*|whatsapp\s+|message\s+|sms\s+|text\s+|pathao\s*|koro\s*|dao\s*|মেসেজ\s*|পাঠাও\s*|করো\s*)+"""), " ")
            .trim()
        return DeviceCommand.SendMessage(
            platform = platform,
            recipient = null,
            body = stripped
        )
    }

    private fun parseDial(original: String, lower: String): DeviceCommand? {
        val enDial = Regex("""(?i)^(?:call|dial|phone)\s+(.+)$""").find(original)
        if (enDial != null) {
            val target = enDial.groupValues[1].trim()
            if (target.isNotEmpty()) return DeviceCommand.DialNumber(target)
        }
        val bnDial = Regex("""(?i)^(.+?)\s+(?:ke\s+)?(?:call|phone)\s+(?:koro|dao|lagao)$""").find(original)
        if (bnDial != null) {
            val target = bnDial.groupValues[1].trim()
            if (target.isNotEmpty()) return DeviceCommand.DialNumber(target)
        }
        if (lower.startsWith("call ") && original.length > 5) {
            return DeviceCommand.DialNumber(original.substring(5).trim())
        }
        return null
    }

    private fun parseOpenApp(original: String, lower: String): DeviceCommand? {
        // English prefix: "open X", "launch X", "start X"
        val enRegex = Regex("""(?i)^(?:please\s+)?(?:open|launch|start)\s+(?:the\s+)?(.+?)(?:\s+app)?$""")
        enRegex.find(original)?.let { match ->
            val rawTarget = match.groupValues[1].trim()
            if (rawTarget.isNotEmpty() && !rawTarget.contains("file", ignoreCase = true)) {
                return DeviceCommand.OpenApp(normalizeAlias(rawTarget))
            }
        }

        // Banglish/Hindi/Bengali suffix: "X kholo", "X open koro", "X chalu koro", "X খোলো", "X চালু করো"
        val suffixRegex = Regex(
            """^(.+?)\s+(?:app\s+)?(?:open\s+koro|open\s+karo|chalu\s+koro|chalu\s+karo|chalao|kholo|khule\s+dao|খোলো|খুলে\s+দাও|চালু\s+করো)$""",
            RegexOption.IGNORE_CASE
        )
        suffixRegex.find(original)?.let { match ->
            val rawTarget = match.groupValues[1].trim()
            if (rawTarget.isNotEmpty()) {
                return DeviceCommand.OpenApp(normalizeAlias(rawTarget))
            }
        }

        // Bengali prefix: "খোলো X"
        if (lower.startsWith("খোলো ")) {
            val rawTarget = original.substring("খোলো ".length).trim()
            if (rawTarget.isNotEmpty()) {
                return DeviceCommand.OpenApp(normalizeAlias(rawTarget))
            }
        }

        return null
    }

    private fun normalizeAlias(raw: String): String {
        val trimmed = raw.trim()
        bnUnicodeAliases.forEach { (bn, en) ->
            if (trimmed.contains(bn)) return en
        }
        return trimmed
    }
}
