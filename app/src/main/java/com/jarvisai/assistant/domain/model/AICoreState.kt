package com.jarvisai.assistant.domain.model

/**
 * Six visual and behavioral states rendered by the animated circular AI Core.
 */
enum class AICoreState(val displayName: String, val statusLabel: String) {
    IDLE("Idle", "STANDBY"),
    LISTENING("Listening", "LISTENING"),
    THINKING("Thinking", "PROCESSING"),
    SPEAKING("Speaking", "TRANSMITTING"),
    ERROR("Error", "FAULT"),
    OFFLINE("Offline", "OFFLINE");

    fun nextPreviewState(): AICoreState {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}
