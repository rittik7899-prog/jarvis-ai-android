package com.jarvisai.assistant.data.remote

import com.jarvisai.assistant.domain.model.ProviderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiStreamParserTest {

    @Test
    fun `extracts OpenAI SSE delta and ignores DONE`() {
        val line = """{"choices":[{"delta":{"content":"Hello"}}]}"""
        assertEquals("Hello", AiStreamParser.extractDeltaFromSseData(ProviderType.OPENAI, line))
        assertNull(AiStreamParser.extractDeltaFromSseData(ProviderType.OPENAI, "[DONE]"))
    }

    @Test
    fun `extracts Gemini SSE text delta`() {
        val line = """{"candidates":[{"content":{"parts":[{"text":"Namaskar"}]}}]}"""
        assertEquals("Namaskar", AiStreamParser.extractDeltaFromSseData(ProviderType.GEMINI, line))
    }

    @Test
    fun `extracts Anthropic content_block_delta`() {
        val line = """{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"World"}}"""
        assertEquals("World", AiStreamParser.extractDeltaFromSseData(ProviderType.ANTHROPIC, line))
    }
}
