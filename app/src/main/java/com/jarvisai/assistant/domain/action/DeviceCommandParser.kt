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
    data class SendEmail(
        val recipient: String?,
        val body: String
    ) : DeviceCommand
    data class DialNumber(val target: String) : DeviceCommand
    data class SetTorch(val enabled: Boolean) : DeviceCommand
    data class AdjustVolume(val action: VolumeAction) : DeviceCommand
    data class OpenSystemSetting(val target: SystemSettingTarget) : DeviceCommand
    data class SetReminder(val delayMinutes: Long, val title: String) : DeviceCommand
    data class SaveMemory(val fact: String) : DeviceCommand
    data class SearchYouTube(val query: String) : DeviceCommand
    data class SearchWeb(val query: String) : DeviceCommand
    data class OpenMap(val place: String) : DeviceCommand
    data class CheckWeather(val city: String) : DeviceCommand
    data object CheckBatteryStatus : DeviceCommand
    data object CheckTimeDate : DeviceCommand
}

/**
 * Natural-language intent parser for local Android device commands across
 * English, Banglish, Bengali, and Hindi phrasing.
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
        "জিমেইল" to "gmail",
        "প্লে স্টোর" to "play store"
    )

    fun parse(rawInput: String): DeviceCommand? {
        val cleaned = cleanSpeechNoise(rawInput)
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase()

        parseTorch(lower)?.let { return it }
        parseVolume(lower)?.let { return it }
        parseBatteryOrTime(lower)?.let { return it }
        parseWeather(cleaned, lower)?.let { return it }
        parseYouTubeSearch(cleaned, lower)?.let { return it }
        parseWebSearch(cleaned, lower)?.let { return it }
        parseMapNavigation(cleaned, lower)?.let { return it }
        parseSystemSetting(lower)?.let { return it }
        parseReminder(cleaned, lower)?.let { return it }
        parseSaveMemory(cleaned, lower)?.let { return it }
        parseSendEmail(cleaned, lower)?.let { return it }
        parseSendMessage(cleaned, lower)?.let { return it }
        parseDial(cleaned, lower)?.let { return it }
        parseOpenApp(cleaned, lower)?.let { return it }

        return null
    }

    private fun cleanSpeechNoise(raw: String): String {
        var s = raw.trim()
            .trimEnd('.', '!', '?', ',', ';', ':', '"', '\'')
            .trim()

        val leadingNoise = Regex(
            """(?i)^(?:hey\s+jarvis|ok\s+jarvis|jarvis|hello\s+jarvis|please|can\s+you|could\s+you|would\s+you|amake|amar\s+jonno|ekbar|bhai|bro)[,\s]+"""
        )
        repeat(3) {
            s = leadingNoise.replace(s, "").trim()
        }
        val trailingNoise = Regex("""(?i)\s+(?:please|for\s+me|right\s+now|now|bhai|bro|to|na)$""")
        repeat(2) {
            s = trailingNoise.replace(s, "").trim()
        }
        return s.trimEnd('.', '!', '?', ',').trim()
    }

    private fun parseTorch(lower: String): DeviceCommand? {
        val mentionsLight = lower.contains("flashlight") || lower.contains("torch") ||
            lower.contains("টর্চ") || lower.contains("লাইট") ||
            (lower.contains("light") && (lower.contains("turn on") || lower.contains("turn off") ||
                lower.contains("on kor") || lower.contains("off kor") ||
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

    private fun parseBatteryOrTime(lower: String): DeviceCommand? {
        if ((lower.contains("battery") || lower.contains("ব্যাটারি")) &&
            (lower.contains("status") || lower.contains("level") || lower.contains("percent") ||
                lower.contains("koto") || lower.contains("check") || lower.contains("কত"))
        ) {
            return DeviceCommand.CheckBatteryStatus
        }
        if (lower == "time" || lower == "date" ||
            lower.contains("what time is it") || lower.contains("what's the time") ||
            lower.contains("current time") || lower.contains("time koto") ||
            lower.contains("ajker date") || lower.contains("কটা বাজে") || lower.contains("সময় কত")
        ) {
            return DeviceCommand.CheckTimeDate
        }
        return null
    }

    private fun parseWeather(original: String, lower: String): DeviceCommand? {
        if (!lower.contains("weather") && !lower.contains("আবহাওয়া")) return null
        val match = Regex("""(?i)(?:weather|আবহাওয়া)\s+(?:in|of|at|for|kemon)?\s*(.+)$""").find(original)
        val city = match?.groupValues?.get(1)?.trim().orEmpty()
            .replace(Regex("""(?i)\b(today|now|ajker|kemon)\b"""), "")
            .trim()
            .ifEmpty { "Kolkata" }
        return DeviceCommand.CheckWeather(city)
    }

    private fun parseYouTubeSearch(original: String, lower: String): DeviceCommand? {
        val en = Regex("""(?i)^(?:search\s+youtube\s+(?:for\s+)?|play\s+(.+?)\s+on\s+youtube)$""").find(original)
        if (en != null) {
            val q = (en.groupValues[1].ifBlank {
                original.substringAfter("youtube", "").replace(Regex("""(?i)^\s*for\s+"""), "")
            }).trim()
            if (q.isNotBlank()) return DeviceCommand.SearchYouTube(q)
        }
        if (lower.startsWith("search youtube ")) {
            val q = original.substring("search youtube ".length).replace(Regex("""(?i)^for\s+"""), "").trim()
            if (q.isNotBlank()) return DeviceCommand.SearchYouTube(q)
        }
        val bn = Regex("""(?i)^youtube\s+e\s+(.+?)\s+(?:search\s+koro|chalao|play\s+koro)$""").find(original)
        if (bn != null) {
            val q = bn.groupValues[1].trim()
            if (q.isNotBlank()) return DeviceCommand.SearchYouTube(q)
        }
        return null
    }

    private fun parseWebSearch(original: String, lower: String): DeviceCommand? {
        val en = Regex("""(?i)^(?:search\s+(?:google|the\s+web|web)\s+(?:for\s+)?|google\s+search\s+)(.+)$""").find(original)
        if (en != null) {
            val q = en.groupValues[1].trim()
            if (q.isNotBlank()) return DeviceCommand.SearchWeb(q)
        }
        if (lower.startsWith("google ") && original.length > 7) {
            return DeviceCommand.SearchWeb(original.substring(7).trim())
        }
        return null
    }

    private fun parseMapNavigation(original: String, lower: String): DeviceCommand? {
        val match = Regex("""(?i)^(?:navigate\s+to|directions\s+to|open\s+map\s+(?:of|for)|map\s+of)\s+(.+)$""").find(original)
        if (match != null) {
            val place = match.groupValues[1].trim()
            if (place.isNotBlank()) return DeviceCommand.OpenMap(place)
        }
        return null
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

    private fun parseSendEmail(original: String, lower: String): DeviceCommand? {
        if (!lower.startsWith("send email") && !lower.startsWith("email ")) return null
        val emailRegex = Regex("""([A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,})""")
        val email = emailRegex.find(original)?.groupValues?.get(1)
        val body = original
            .replace(Regex("""(?i)^(?:send\s+)?email\s+(?:to\s+)?"""), "")
            .let { if (email != null) it.replace(email, "") else it }
            .replace(Regex("""(?i)^(?:saying|body|:)\s*"""), "")
            .trim()
        return DeviceCommand.SendEmail(recipient = email, body = body)
    }

    private fun parseSendMessage(original: String, lower: String): DeviceCommand? {
        val isWhatsapp = lower.contains("whatsapp") || lower.contains("হোয়াটসঅ্যাপ") || lower.contains("হোয়াটসঅ্যাপ")
        val isMessageIntent = lower.contains("send message") || lower.contains("send a message") ||
            lower.contains("send sms") || lower.contains("send text") ||
            lower.startsWith("message ") || lower.startsWith("sms ") ||
            lower.contains("message pathao") || lower.contains("message koro") ||
            lower.contains("message kor") || lower.contains("sms pathao") ||
            lower.contains("sms koro") || lower.contains("মেসেজ পাঠাও") ||
            lower.contains("মেসেজ করো") ||
            (isWhatsapp && (lower.contains("message") || lower.contains("send") ||
                lower.contains("pathao") || lower.contains("koro") ||
                lower.contains("kor") || lower.contains("bol") || lower.contains("to ")))

        if (!isMessageIntent) return null

        val platform = if (isWhatsapp) MessagePlatform.WHATSAPP else MessagePlatform.SMS_OR_DEFAULT

        // 1. "send [whatsapp] message to <recipient> saying/that/: <body>"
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

        // 2. Banglish "<recipient> ke [whatsapp] message/sms koro/pathao/dao <body>"
        val banglishToRegex = Regex(
            """(?i)^([+\d\w\s]{2,30}?)\s+ke\s+(?:whatsapp\s+)?(?:message|sms)\s+(?:koro|kor|pathao|dao)\s*(.*)$"""
        )
        banglishToRegex.find(original)?.let { match ->
            return DeviceCommand.SendMessage(
                platform = platform,
                recipient = match.groupValues[1].trim(),
                body = match.groupValues[2].trim()
            )
        }

        // 3. Phone number + message ("sms 9876543210 hello" or "send message to 9876543210 hi")
        val phoneMsgRegex = Regex(
            """(?i)(?:send\s+(?:a\s+)?(?:whatsapp\s+)?(?:message|sms)\s+(?:to\s+)?|whatsapp\s+(?:to\s+)?|message\s+(?:to\s+)?|sms\s+(?:to\s+)?)(\+?\d[\d\-\s]{6,15}\d)\s*(.*)$"""
        )
        phoneMsgRegex.find(original)?.let { match ->
            return DeviceCommand.SendMessage(
                platform = platform,
                recipient = match.groupValues[1].replace(Regex("""[\s\-]"""), ""),
                body = match.groupValues[2].trim()
            )
        }

        // 4. "send [whatsapp] message to <name>" (with optional single-word name and optional body without 'saying')
        val toNameRegex = Regex(
            """(?i)^(?:send\s+(?:a\s+)?(?:whatsapp\s+)?(?:message|sms|text)\s+to|whatsapp\s+to|message\s+to|sms\s+to)\s+([A-Za-z]+)(?:\s+(.+))?$"""
        )
        toNameRegex.find(original)?.let { match ->
            return DeviceCommand.SendMessage(
                platform = platform,
                recipient = match.groupValues[1].trim(),
                body = match.groupValues[2].trim()
            )
        }

        val stripped = original
            .replace(Regex("""(?i)\b(send\s+a?\s*|whatsapp\s+|message\s+|sms\s+|text\s+|pathao\s*|koro\s*|kor\s*|dao\s*|মেসেজ\s*|পাঠাও\s*|করো\s*)+"""), " ")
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
        val bnDial = Regex("""(?i)^(.+?)\s+(?:ke\s+)?(?:call|phone)\s+(?:koro|kor|dao|lagao)$""").find(original)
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
        val enRegex = Regex(
            """(?i)^(?:open\s+koro|open\s+kor|open\s+kro|chalu\s+koro|chalu\s+kor|open|launch|start|kholo|khulo)\s+(?:the\s+)?(.+?)(?:\s+(?:app|ta|ti))?$"""
        )
        enRegex.find(original)?.let { match ->
            val rawTarget = cleanAppTarget(match.groupValues[1])
            if (rawTarget.isNotEmpty() && !rawTarget.contains("file", ignoreCase = true)) {
                return DeviceCommand.OpenApp(normalizeAlias(rawTarget))
            }
        }

        val suffixRegex = Regex(
            """^(.+?)\s+(?:(?:app|ta|ti)\s+)?(?:open\s+kore\s+dao|open\s+koro|open\s+kor|open\s+kro|open\s+karo|open|chalu\s+koro|chalu\s+kor|chalu\s+karo|chalu|chalao|khule\s+dao|khule\s+de|kholo|khulo|khul|খোলো|খুলে\s+দাও|চালু\s+করো|ওপেন\s+করো)$""",
            RegexOption.IGNORE_CASE
        )
        suffixRegex.find(original)?.let { match ->
            val rawTarget = cleanAppTarget(match.groupValues[1])
            if (rawTarget.isNotEmpty()) {
                return DeviceCommand.OpenApp(normalizeAlias(rawTarget))
            }
        }

        if (lower.startsWith("খোলো ")) {
            val rawTarget = cleanAppTarget(original.substring("খোলো ".length))
            if (rawTarget.isNotEmpty()) {
                return DeviceCommand.OpenApp(normalizeAlias(rawTarget))
            }
        }

        return null
    }

    private fun cleanAppTarget(raw: String): String {
        return raw.trim()
            .replace(Regex("""(?i)\b(app|ta|ti|the)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun normalizeAlias(raw: String): String {
        val trimmed = raw.trim()
        bnUnicodeAliases.forEach { (bn, en) ->
            if (trimmed.contains(bn)) return en
        }
        return trimmed
    }
}
