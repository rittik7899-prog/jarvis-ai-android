package com.jarvisai.assistant.domain.action

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentActionParserTest {

    @Test
    fun `extracts multiple action tags and strips them cleanly`() {
        val raw = "Sure! Opening YouTube now. [[ACTION:OPEN_APP|youtube]] [[ACTION:TORCH|on]]"
        val parsed = AgentActionParser.extractAndStrip(raw)

        assertEquals("Sure! Opening YouTube now.", parsed.cleanText)
        assertEquals(2, parsed.commands.size)
        assertTrue(parsed.commands[0] is DeviceCommand.OpenApp)
        assertEquals("youtube", (parsed.commands[0] as DeviceCommand.OpenApp).appQuery)
        assertEquals(DeviceCommand.SetTorch(true), parsed.commands[1])
    }

    @Test
    fun `extracts WhatsApp and reminder actions`() {
        val raw = "Sending message.\n[[ACTION:SEND_WHATSAPP|Rahul|Ami 5 min e aschi]]\n[[ACTION:REMINDER|10|Call mom]]"
        val parsed = AgentActionParser.extractAndStrip(raw)

        assertEquals("Sending message.", parsed.cleanText)
        assertEquals(2, parsed.commands.size)
        val msg = parsed.commands[0] as DeviceCommand.SendMessage
        assertEquals(MessagePlatform.WHATSAPP, msg.platform)
        assertEquals("Rahul", msg.recipient)
        assertEquals("Ami 5 min e aschi", msg.body)

        val rem = parsed.commands[1] as DeviceCommand.SetReminder
        assertEquals(10L, rem.delayMinutes)
        assertEquals("Call mom", rem.title)
    }
}
