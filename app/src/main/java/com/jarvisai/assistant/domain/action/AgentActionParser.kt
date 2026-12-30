package com.jarvisai.assistant.domain.action

data class ParsedAgentResponse(
    val cleanText: String,
    val commands: List<DeviceCommand>
)

/**
 * Extracts structured [[ACTION:...]] directives emitted by an AI model
 * and strips the raw tags from the visible/spoken assistant response.
 */
object AgentActionParser {

    private val tagRegex = Regex("""\[\[ACTION:([A-Z_]+)\|([^\]]*)]]""")

    fun extractAndStrip(rawReply: String): ParsedAgentResponse {
        val commands = mutableListOf<DeviceCommand>()
        val matches = tagRegex.findAll(rawReply).toList()

        matches.forEach { match ->
            val type = match.groupValues[1].trim()
            val payload = match.groupValues[2].trim()
            val parts = payload.split("|").map { it.trim() }

            when (type) {
                "OPEN_APP" -> {
                    val app = parts.firstOrNull().orEmpty()
                    if (app.isNotBlank()) commands.add(DeviceCommand.OpenApp(app))
                }
                "SEND_WHATSAPP" -> {
                    val recipient = parts.getOrNull(0)?.takeIf { it.isNotBlank() }
                    val body = parts.getOrNull(1).orEmpty()
                    commands.add(DeviceCommand.SendMessage(MessagePlatform.WHATSAPP, recipient, body))
                }
                "SEND_SMS" -> {
                    val recipient = parts.getOrNull(0)?.takeIf { it.isNotBlank() }
                    val body = parts.getOrNull(1).orEmpty()
                    commands.add(DeviceCommand.SendMessage(MessagePlatform.SMS_OR_DEFAULT, recipient, body))
                }
                "DIAL" -> {
                    val target = parts.firstOrNull().orEmpty()
                    if (target.isNotBlank()) commands.add(DeviceCommand.DialNumber(target))
                }
                "TORCH" -> {
                    val arg = parts.firstOrNull()?.lowercase().orEmpty()
                    commands.add(DeviceCommand.SetTorch(arg == "on" || arg == "true"))
                }
                "YOUTUBE" -> {
                    val q = parts.firstOrNull().orEmpty()
                    if (q.isNotBlank()) commands.add(DeviceCommand.SearchYouTube(q))
                }
                "WEB_SEARCH" -> {
                    val q = parts.firstOrNull().orEmpty()
                    if (q.isNotBlank()) commands.add(DeviceCommand.SearchWeb(q))
                }
                "MAP" -> {
                    val place = parts.firstOrNull().orEmpty()
                    if (place.isNotBlank()) commands.add(DeviceCommand.OpenMap(place))
                }
                "REMINDER" -> {
                    val mins = parts.getOrNull(0)?.toLongOrNull()?.coerceAtLeast(1L) ?: 5L
                    val title = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "JARVIS Reminder"
                    commands.add(DeviceCommand.SetReminder(mins, title))
                }
            }
        }

        val clean = tagRegex.replace(rawReply, "")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()

        return ParsedAgentResponse(cleanText = clean, commands = commands)
    }
}
