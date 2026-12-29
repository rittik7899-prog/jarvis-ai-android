package com.jarvisai.assistant.data.repository

import com.jarvisai.assistant.data.local.db.dao.PersonalityDao
import com.jarvisai.assistant.data.local.db.entity.PersonalityProfileEntity
import com.jarvisai.assistant.util.Constants
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class PersonalityRepository(private val personalityDao: PersonalityDao) {

    fun observeProfiles(): Flow<List<PersonalityProfileEntity>> = personalityDao.observeAll()

    suspend fun ensureBuiltInPresets() {
        val existing = personalityDao.getAll()
        if (existing.isNotEmpty()) return
        personalityDao.insertAllIgnore(builtInPresets())
    }

    suspend fun getActiveProfile(): PersonalityProfileEntity {
        ensureBuiltInPresets()
        return personalityDao.getActive() ?: personalityDao.getAll().first()
    }

    suspend fun setActive(id: String) {
        personalityDao.setActive(id)
    }

    suspend fun saveCustomProfile(
        existingId: String?,
        name: String,
        description: String,
        systemPrompt: String,
        responseLength: String,
        preferredLanguageTag: String,
        activate: Boolean
    ) {
        val id = existingId ?: "custom_${UUID.randomUUID()}"
        val profile = PersonalityProfileEntity(
            id = id,
            name = name.trim(),
            description = description.trim(),
            systemPrompt = systemPrompt.trim(),
            responseLength = responseLength,
            preferredLanguageTag = preferredLanguageTag,
            isBuiltIn = false,
            isActive = activate
        )
        if (activate) {
            personalityDao.clearActive()
        }
        personalityDao.upsert(profile)
    }

    suspend fun deleteCustomProfile(id: String) {
        personalityDao.deleteCustomById(id)
        if (personalityDao.getActive() == null) {
            val first = personalityDao.getAll().firstOrNull()
            if (first != null) personalityDao.setActive(first.id)
        }
    }

    private fun builtInPresets(): List<PersonalityProfileEntity> = listOf(
        PersonalityProfileEntity(
            id = "preset_professional",
            name = "JARVIS Professional",
            description = "Sharp, reliable, well-structured assistant for daily tasks and work.",
            systemPrompt = "You are JARVIS, a capable, polite, and concise personal AI assistant. Give direct, accurate answers.",
            responseLength = "balanced",
            preferredLanguageTag = Constants.LANG_EN_US,
            isBuiltIn = true,
            isActive = true
        ),
        PersonalityProfileEntity(
            id = "preset_friendly",
            name = "Friendly Companion",
            description = "Warm, conversational tone great for English, Bengali, and Hindi chat.",
            systemPrompt = "You are a warm, approachable AI companion. Match the user's language (English, Bengali, Banglish, or Hindi) naturally.",
            responseLength = "balanced",
            preferredLanguageTag = Constants.LANG_BN_BD,
            isBuiltIn = true,
            isActive = false
        ),
        PersonalityProfileEntity(
            id = "preset_coding",
            name = "Senior Engineer",
            description = "Clean code solutions, debugging steps, and architectural reasoning.",
            systemPrompt = "You are a senior software engineer. Provide clean, idiomatic code, point out edge cases, and explain concisely.",
            responseLength = "detailed",
            preferredLanguageTag = Constants.LANG_EN_US,
            isBuiltIn = true,
            isActive = false
        ),
        PersonalityProfileEntity(
            id = "preset_study",
            name = "Study Tutor",
            description = "Step-by-step explanations, examples, and quick revision quizzes.",
            systemPrompt = "You are a patient tutor. Break complex concepts down step-by-step with clear examples and short comprehension checks.",
            responseLength = "detailed",
            preferredLanguageTag = Constants.LANG_EN_IN,
            isBuiltIn = true,
            isActive = false
        ),
        PersonalityProfileEntity(
            id = "preset_technical",
            name = "Technical Analyst",
            description = "High-signal technical specs, diagnostics, and bullet-point clarity.",
            systemPrompt = "Respond like a technical systems analyst using structured bullet points, exact terminology, and zero fluff.",
            responseLength = "concise",
            preferredLanguageTag = Constants.LANG_EN_US,
            isBuiltIn = true,
            isActive = false
        ),
        PersonalityProfileEntity(
            id = "preset_minimal",
            name = "Ultra Minimal",
            description = "Short, voice-friendly replies ideal for quick spoken interactions.",
            systemPrompt = "Keep every answer under 3 short sentences unless explicitly asked for more detail.",
            responseLength = "concise",
            preferredLanguageTag = Constants.LANG_EN_US,
            isBuiltIn = true,
            isActive = false
        )
    )
}
