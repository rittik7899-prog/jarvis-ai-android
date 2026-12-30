package com.jarvisai.assistant.di

import androidx.room.Room
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.device.ReminderScheduler
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.local.db.JarvisDatabase
import com.jarvisai.assistant.data.remote.AiClient
import com.jarvisai.assistant.data.remote.WebToolsClient
import com.jarvisai.assistant.data.repository.AutomationRepository
import com.jarvisai.assistant.data.repository.ChatRepository
import com.jarvisai.assistant.data.repository.MemoryRepository
import com.jarvisai.assistant.data.repository.PersonalityRepository
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.data.security.EncryptedSecretsStore
import com.jarvisai.assistant.presentation.automation.AutomationViewModel
import com.jarvisai.assistant.presentation.chat.ChatViewModel
import com.jarvisai.assistant.presentation.dashboard.DashboardViewModel
import com.jarvisai.assistant.presentation.history.HistoryViewModel
import com.jarvisai.assistant.presentation.memory.MemoryViewModel
import com.jarvisai.assistant.presentation.notifications.NotificationsViewModel
import com.jarvisai.assistant.presentation.personality.PersonalityViewModel
import com.jarvisai.assistant.presentation.providers.ProvidersViewModel
import com.jarvisai.assistant.presentation.settings.AppSettingsViewModel
import com.jarvisai.assistant.presentation.tools.ToolsViewModel
import com.jarvisai.assistant.presentation.utilities.DeviceUtilitiesViewModel
import com.jarvisai.assistant.presentation.voice.VoiceViewModel
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.DeviceStatusProvider
import com.jarvisai.assistant.util.HudSoundEffects
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Unified Koin dependency injection module for all Phases (1–6).
 */
val appModule = module {
    // Preferences, Sound & Encrypted Secrets
    single { AppPreferences(androidContext()) }
    single { EncryptedSecretsStore(androidContext()) }
    single { DeviceStatusProvider(androidContext()) }
    single { HudSoundEffects(get()) }

    // Room Database & DAOs
    single {
        Room.databaseBuilder(
            androidContext(),
            JarvisDatabase::class.java,
            Constants.DATABASE_NAME
        ).fallbackToDestructiveMigration().build()
    }
    single { get<JarvisDatabase>().providerDao() }
    single { get<JarvisDatabase>().conversationDao() }
    single { get<JarvisDatabase>().personalityDao() }
    single { get<JarvisDatabase>().memoryDao() }
    single { get<JarvisDatabase>().automationDao() }

    // Remote AI, Web Tools & Device Action Controllers
    single { AiClient() }
    single { WebToolsClient() }
    single { ReminderScheduler(androidContext()) }
    single { DeviceActionController(androidContext(), get(), get(), get(), get()) }

    // Repositories
    single { ProviderRepository(androidContext(), get(), get(), get(), get()) }
    single { PersonalityRepository(get()) }
    single { MemoryRepository(androidContext(), get()) }
    single { AutomationRepository(androidContext(), get(), get(), get()) }
    single { ChatRepository(androidContext(), get(), get(), get(), get(), get(), get(), get()) }

    // ViewModels
    viewModel { AppSettingsViewModel(get()) }
    viewModel { DashboardViewModel(get(), get(), get(), get(), get()) }
    viewModel { ProvidersViewModel(get()) }
    viewModel { ChatViewModel(androidContext(), get(), get(), get(), get(), get(), get()) }
    viewModel { HistoryViewModel(get()) }
    viewModel { PersonalityViewModel(get()) }
    viewModel { VoiceViewModel(androidContext(), get(), get(), get(), get(), get()) }
    viewModel { ToolsViewModel(androidContext(), get(), get(), get()) }
    viewModel { DeviceUtilitiesViewModel(get()) }
    viewModel { AutomationViewModel(get()) }
    viewModel { NotificationsViewModel(get(), get()) }
    viewModel { MemoryViewModel(get(), get()) }
}
