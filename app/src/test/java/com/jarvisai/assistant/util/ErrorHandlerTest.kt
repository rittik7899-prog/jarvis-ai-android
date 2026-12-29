package com.jarvisai.assistant.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorHandlerTest {

    @Test
    fun `redacts API keys and bearer tokens from error messages`() {
        val raw = "Failed calling https://example.com?key=AIzaSyAbCdEfGhIjKlMnOpQrSt with Bearer tok_1234567890 and sk-proj1234567890"
        val redacted = ErrorHandler.redactPotentialSecrets(raw)
        assertFalse(redacted.contains("AIzaSyAbCdEfGhIjKlMnOpQrSt"))
        assertFalse(redacted.contains("tok_1234567890"))
        assertFalse(redacted.contains("sk-proj1234567890"))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun `maps 401 HTTP code cleanly`() {
        val msg = ErrorHandler.fromHttpCode(401, "Invalid sk-secret12345678")
        assertTrue(msg.contains("401"))
        assertFalse(msg.contains("sk-secret12345678"))
    }
}
