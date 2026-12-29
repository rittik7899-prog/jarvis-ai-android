package com.jarvisai.assistant.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jarvisai.assistant.presentation.dashboard.DashboardScreen
import com.jarvisai.assistant.presentation.dashboard.DashboardViewModel
import com.jarvisai.assistant.presentation.onboarding.OnboardingScreen
import com.jarvisai.assistant.presentation.settings.AboutScreen
import com.jarvisai.assistant.presentation.settings.AppSettingsViewModel
import com.jarvisai.assistant.presentation.settings.PrivacyPolicyScreen
import com.jarvisai.assistant.presentation.settings.SettingsScreen
import com.jarvisai.assistant.presentation.splash.SplashScreen
import org.koin.androidx.compose.koinViewModel

@Composable
fun JarvisNavGraph(
    appSettingsViewModel: AppSettingsViewModel,
    navController: NavHostController = rememberNavController()
) {
    val onboardingCompleted by appSettingsViewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val isDarkTheme by appSettingsViewModel.isDarkTheme.collectAsStateWithLifecycle()
    val preferredLanguage by appSettingsViewModel.preferredLanguage.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
        enterTransition = {
            fadeIn(animationSpec = tween(260)) + slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(280),
                initialOffset = { it / 10 }
            )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(220))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(240)) + slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(260),
                initialOffset = { it / 10 }
            )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(200))
        }
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                isOnboardingCompleted = onboardingCompleted,
                onNavigateToOnboarding = {
                    navController.navigate(Screen.Onboarding.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToDashboard = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onComplete = {
                    appSettingsViewModel.completeOnboarding()
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Dashboard.route) {
            val dashboardViewModel: DashboardViewModel = koinViewModel()
            val uiState by dashboardViewModel.uiState.collectAsStateWithLifecycle()

            DashboardScreen(
                uiState = uiState,
                onCycleCoreState = dashboardViewModel::cycleCorePreviewState,
                onSelectCoreState = dashboardViewModel::selectCorePreviewState,
                onResetCoreState = dashboardViewModel::resetCoreStateToLive,
                onOpenChat = { navController.navigate(Screen.Chat.route) },
                onOpenVoice = { navController.navigate(Screen.Voice.route) },
                onOpenTools = { navController.navigate(Screen.Tools.route) },
                onOpenProviders = { navController.navigate(Screen.Providers.route) },
                onOpenPersonality = { navController.navigate(Screen.Personality.route) },
                onOpenMemory = { navController.navigate(Screen.Memory.route) },
                onOpenDeviceUtilities = { navController.navigate(Screen.DeviceUtilities.route) },
                onOpenAutomation = { navController.navigate(Screen.Automation.route) },
                onOpenHistory = { navController.navigate(Screen.History.route) },
                onOpenNotifications = { navController.navigate(Screen.Notifications.route) },
                onOpenSettings = { navController.navigate(Screen.Settings.route) }
            )
        }

        composable(Screen.Providers.route) {
            ModuleStatusScreen(
                title = "AI Providers & API Keys",
                phaseLabel = "PHASE 2",
                description = "Unified BYOK provider management backed by Android Keystore AES-256-GCM encryption and Room persistence.",
                icon = Icons.Rounded.Key,
                plannedCapabilities = listOf(
                    "OpenAI Chat Completions, Google Gemini, Anthropic Claude & Custom OpenAI-compatible endpoints",
                    "Optional user-configured backend proxy URL with zero hardcoded shared secrets",
                    "Add, edit, delete, switch default, and test live provider connectivity",
                    "Non-secret JSON config export & import (API keys excluded)"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Chat.route) {
            ModuleStatusScreen(
                title = "AI Chat",
                phaseLabel = "PHASE 3",
                description = "Full streaming AI conversation engine using OkHttp SSE with rich Markdown rendering and code blocks.",
                icon = Icons.Rounded.ChatBubbleOutline,
                plannedCapabilities = listOf(
                    "Real-time SSE token streaming with stop generation, retry & regenerate controls",
                    "Markdown rendering with styled code blocks, copy actions & timestamps",
                    "Custom system prompt override & English/Bengali/Hindi prompt support",
                    "Mic & attachment integration wired to Voice and AI Tools"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.History.route) {
            ModuleStatusScreen(
                title = "Conversation History",
                phaseLabel = "PHASE 3",
                description = "Persistent Room-backed archive of all conversations with fast local search, rename, and deletion.",
                icon = Icons.Rounded.History,
                plannedCapabilities = listOf(
                    "List, search, rename, pin, and delete conversations",
                    "Resume any thread seamlessly in AI Chat",
                    "Per-conversation provider/model badge and timestamps"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Personality.route) {
            ModuleStatusScreen(
                title = "Personality & Profiles",
                phaseLabel = "PHASE 3",
                description = "Switch AI behavior presets or craft custom assistant profiles tailored to your workflow.",
                icon = Icons.Rounded.Psychology,
                plannedCapabilities = listOf(
                    "Built-in presets: Professional, Friendly, Technical, Study, Coding, Minimal",
                    "Custom profiles with name, language, response length & system instructions",
                    "Active profile applied automatically to Chat & Voice requests"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Voice.route) {
            ModuleStatusScreen(
                title = "Voice Assistant",
                phaseLabel = "PHASE 4",
                description = "Full-screen AI Core voice interface powered by Android SpeechRecognizer and TextToSpeech.",
                icon = Icons.Rounded.GraphicEq,
                plannedCapabilities = listOf(
                    "Live reactive waveform visualizer & 6-state AI Core synchronization",
                    "Push-to-talk and continuous conversational modes with error recovery",
                    "Multilingual switcher: English (US/IN), Bengali (BD/IN), and Hindi (IN)",
                    "TTS voice selector with speed, pitch, volume, stop & replay controls"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Tools.route) {
            ModuleStatusScreen(
                title = "AI Tools Hub",
                phaseLabel = "PHASE 5",
                description = "Six focused AI productivity tools leveraging your active BYOK provider with capability badges.",
                icon = Icons.Rounded.AutoAwesome,
                plannedCapabilities = listOf(
                    "PDF Analyzer using on-device pdfbox-android text extraction",
                    "Image Analyzer with base64 upload (auto-badged for vision-capable models)",
                    "Multilingual Translator (EN / BN / HI + custom target languages)",
                    "Writing Assistant, Coding Assistant & Study Assistant"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.DeviceUtilities.route) {
            ModuleStatusScreen(
                title = "Device Utilities",
                phaseLabel = "PHASE 6",
                description = "Privacy-safe hardware and system utilities built solely on official Android APIs.",
                icon = Icons.Rounded.Build,
                plannedCapabilities = listOf(
                    "Flashlight toggle (CameraManager torch mode) & battery/device diagnostics",
                    "Volume sliders & screen brightness via ACTION_MANAGE_WRITE_SETTINGS",
                    "Safe app launcher via intent queries (no QUERY_ALL_PACKAGES)",
                    "Direct shortcuts to Android system settings"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Automation.route) {
            ModuleStatusScreen(
                title = "Automation & Reminders",
                phaseLabel = "PHASE 6",
                description = "Reliable background scheduling via WorkManager, AlarmManager, and BroadcastReceiver.",
                icon = Icons.Rounded.Alarm,
                plannedCapabilities = listOf(
                    "Scheduled one-time and recurring reminders with exact/inexact alarm fallback",
                    "Custom multi-step routines triggered manually or on schedule",
                    "Automatic reminder reschedule after device reboot"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Notifications.route) {
            ModuleStatusScreen(
                title = "Notifications",
                phaseLabel = "PHASE 6",
                description = "Central log for reminder alerts, routine completions, and Android notification channel controls.",
                icon = Icons.Rounded.Notifications,
                plannedCapabilities = listOf(
                    "Reminder & automation notification history stored in Room",
                    "Direct shortcut to system notification channel preferences",
                    "Runtime POST_NOTIFICATIONS status and quick grant flow"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Memory.route) {
            ModuleStatusScreen(
                title = "AI Memory",
                phaseLabel = "PHASE 6",
                description = "Strictly opt-in, user-controlled local preferences and context. Never stores secrets automatically.",
                icon = Icons.Rounded.Memory,
                plannedCapabilities = listOf(
                    "Global enable/disable toggle for injecting memory into prompts",
                    "View, add, edit, delete individual entries, or clear all memory",
                    "Plain non-secret JSON export via Android FileProvider"
                ),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                isDarkTheme = isDarkTheme,
                preferredLanguageTag = preferredLanguage,
                onToggleDarkTheme = appSettingsViewModel::setDarkTheme,
                onSelectLanguage = appSettingsViewModel::setPreferredLanguage,
                onOpenProviders = { navController.navigate(Screen.Providers.route) },
                onOpenPrivacyPolicy = { navController.navigate(Screen.PrivacyPolicy.route) },
                onOpenAbout = { navController.navigate(Screen.About.route) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PrivacyPolicy.route) {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
        }

        composable(Screen.About.route) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
