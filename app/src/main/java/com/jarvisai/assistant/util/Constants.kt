package com.jarvisai.assistant.util

/**
 * Application-wide constants shared across layers.
 * Branding display strings live in res/values/strings.xml for easy rebranding.
 */
object Constants {
    // DataStore names (secrets store is excluded in data_extraction_rules.xml & backup_rules.xml)
    const val PREFERENCES_DATASTORE_NAME = "jarvis_app_preferences"
    const val SECRETS_DATASTORE_NAME = "jarvis_secrets"

    // Database
    const val DATABASE_NAME = "jarvis_ai.db"

    // Supported Voice & UI Languages (BCP-47 tags)
    const val LANG_EN_US = "en-US"
    const val LANG_EN_IN = "en-IN"
    const val LANG_BN_BD = "bn-BD"
    const val LANG_BN_IN = "bn-IN"
    const val LANG_HI_IN = "hi-IN"

    // Notification Channels (used by Phase 6)
    const val CHANNEL_REMINDERS_ID = "jarvis_reminders"
    const val CHANNEL_AUTOMATION_ID = "jarvis_automation"

    // Network Timeouts
    const val HTTP_CONNECT_TIMEOUT_SECONDS = 30L
    const val HTTP_READ_TIMEOUT_SECONDS = 120L
    const val HTTP_WRITE_TIMEOUT_SECONDS = 60L

    // Export Directory inside cacheDir
    const val EXPORTS_SUBDIR = "exports"
}
