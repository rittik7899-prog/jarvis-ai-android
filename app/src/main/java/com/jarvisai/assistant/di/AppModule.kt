package com.jarvisai.assistant.di

import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.presentation.dashboard.DashboardViewModel
import com.jarvisai.assistant.presentation.settings.AppSettingsViewModel
import com.jarvisai.assistant.util.DeviceStatusProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Core Koin dependency injection module.
 * Phase 2–6 modules (Security, Room, Networking, Providers, Voice, Tools, Workers)
 * will be registered alongside this module cleanly.
 */
val appModule = module {
    single { AppPreferences(androidContext()) }
    single { DeviceStatusProvider(androidContext()) }

    viewModel { AppSettingsViewModel(get()) }
    viewModel { DashboardViewModel(get(), get()) }
}
