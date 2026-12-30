package com.jarvisai.assistant.domain.action

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceCommandParserTest {

    @Test
    fun `parses English and Banglish open app commands`() {
        val yt = DeviceCommandParser.parse("Open YouTube")
        assertTrue(yt is DeviceCommand.OpenApp)
        assertEquals("YouTube", (yt as DeviceCommand.OpenApp).appQuery)

        val wa = DeviceCommandParser.parse("whatsapp kholo")
        assertTrue(wa is DeviceCommand.OpenApp)
        assertEquals("whatsapp", (wa as DeviceCommand.OpenApp).appQuery)

        val bn = DeviceCommandParser.parse("হোয়াটসঅ্যাপ খোলো")
        assertTrue(bn is DeviceCommand.OpenApp)
        assertEquals("whatsapp", (bn as DeviceCommand.OpenApp).appQuery)

        val natural = DeviceCommandParser.parse("Hey JARVIS, please open Play Store.")
        assertTrue(natural is DeviceCommand.OpenApp)
        assertEquals("Play Store", (natural as DeviceCommand.OpenApp).appQuery)

        val banglishSuffix = DeviceCommandParser.parse("YouTube open")
        assertTrue(banglishSuffix is DeviceCommand.OpenApp)
        assertEquals("YouTube", (banglishSuffix as DeviceCommand.OpenApp).appQuery)

        val shortBanglish = DeviceCommandParser.parse("amake camera khule dao")
        assertTrue(shortBanglish is DeviceCommand.OpenApp)
        assertEquals("camera", (shortBanglish as DeviceCommand.OpenApp).appQuery)
    }

    @Test
    fun `parses WhatsApp, SMS, and Email commands`() {
        val wa = DeviceCommandParser.parse("Send WhatsApp message to Rahul saying I am on the way")
        assertTrue(wa is DeviceCommand.SendMessage)
        val waCmd = wa as DeviceCommand.SendMessage
        assertEquals(MessagePlatform.WHATSAPP, waCmd.platform)
        assertEquals("Rahul", waCmd.recipient)
        assertEquals("I am on the way", waCmd.body)

        val sms = DeviceCommandParser.parse("sms 9876543210 Call me back")
        assertTrue(sms is DeviceCommand.SendMessage)
        val smsCmd = sms as DeviceCommand.SendMessage
        assertEquals(MessagePlatform.SMS_OR_DEFAULT, smsCmd.platform)
        assertEquals("9876543210", smsCmd.recipient)
        assertEquals("Call me back", smsCmd.body)

        val bn = DeviceCommandParser.parse("message pathao Good morning")
        assertTrue(bn is DeviceCommand.SendMessage)
        assertEquals("Good morning", (bn as DeviceCommand.SendMessage).body)

        val email = DeviceCommandParser.parse("Send email to test@example.com saying Project ready")
        assertTrue(email is DeviceCommand.SendEmail)
        assertEquals("test@example.com", (email as DeviceCommand.SendEmail).recipient)
    }

    @Test
    fun `parses weather, YouTube search, web search, maps, battery, and time`() {
        val weather = DeviceCommandParser.parse("Weather in Kolkata")
        assertTrue(weather is DeviceCommand.CheckWeather)
        assertEquals("Kolkata", (weather as DeviceCommand.CheckWeather).city)

        val ytSearch = DeviceCommandParser.parse("Search YouTube for lo-fi music")
        assertTrue(ytSearch is DeviceCommand.SearchYouTube)
        assertEquals("lo-fi music", (ytSearch as DeviceCommand.SearchYouTube).query)

        val webSearch = DeviceCommandParser.parse("Search Google for Kotlin coroutines")
        assertTrue(webSearch is DeviceCommand.SearchWeb)
        assertEquals("Kotlin coroutines", (webSearch as DeviceCommand.SearchWeb).query)

        val map = DeviceCommandParser.parse("Navigate to Howrah Station")
        assertTrue(map is DeviceCommand.OpenMap)
        assertEquals("Howrah Station", (map as DeviceCommand.OpenMap).place)

        assertEquals(DeviceCommand.CheckBatteryStatus, DeviceCommandParser.parse("battery koto"))
        assertEquals(DeviceCommand.CheckTimeDate, DeviceCommandParser.parse("what time is it"))
    }

    @Test
    fun `parses torch, volume, reminder, and memory commands`() {
        assertEquals(DeviceCommand.SetTorch(true), DeviceCommandParser.parse("Turn on flashlight"))
        assertEquals(DeviceCommand.SetTorch(false), DeviceCommandParser.parse("torch bondho koro"))
        assertEquals(DeviceCommand.AdjustVolume(VolumeAction.UP), DeviceCommandParser.parse("volume up"))
        assertEquals(DeviceCommand.AdjustVolume(VolumeAction.MUTE), DeviceCommandParser.parse("mute volume"))

        val reminder = DeviceCommandParser.parse("Remind me in 15 minutes to drink water")
        assertTrue(reminder is DeviceCommand.SetReminder)
        assertEquals(15L, (reminder as DeviceCommand.SetReminder).delayMinutes)

        val mem = DeviceCommandParser.parse("Remember that my favorite language is Bengali")
        assertTrue(mem is DeviceCommand.SaveMemory)
        assertEquals("my favorite language is Bengali", (mem as DeviceCommand.SaveMemory).fact)
    }

    @Test
    fun `returns null for regular AI chat questions`() {
        assertNull(DeviceCommandParser.parse("Explain how black holes form"))
        assertNull(DeviceCommandParser.parse("Write a Kotlin coroutine example"))
    }
}
