package com.jarvisai.assistant.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jarvisai.assistant.presentation.automation.AutomationScreen
import com.jarvisai.assistant.presentation.automation.AutomationViewModel
import com.jarvisai.assistant.presentation.chat.ChatScreen
import com.jarvisai.assistant.presentation.chat.ChatViewModel
import com.jarvisai.assistant.presentation.dashboard.DashboardScreen
import com.jarvisai.assistant.presentation.dashboard.DashboardViewModel
import com.jarvisai.assistant.presentation.history.HistoryScreen
import com.jarvisai.assistant.presentation.history.HistoryViewModel
import com.jarvisai.assistant.presentation.memory.MemoryScreen
import com.jarvisai.assistant.presentation.memory.MemoryViewModel
import com.jarvisai.assistant.presentation.notifications.NotificationsScreen
import com.jarvisai.assistant.presentation.notifications.NotificationsViewModel
import com.jarvisai.assistant.presentation.onboarding.OnboardingScreen
import com.jarvisai.assistant.presentation.personality.PersonalityScreen
import com.jarvisai.assistant.presentation.personality.PersonalityViewModel
import com.jarvisai.assistant.presentation.providers.ProvidersScreen
import com.jarvisai.assistant.presentation.providers.ProvidersViewModel
import com.jarvisai.assistant.presentation.settings.AboutScreen
import com.jarvisai.assistant.presentation.settings.AppSettingsViewModel
import com.jarvisai.assistant.presentation.settings.PrivacyPolicyScreen
import com.jarvisai.assistant.presentation.settings.SettingsScreen
import com.jarvisai.assistant.presentation.splash.SplashScreen
import com.jarvisai.assistant.presentation.tools.ToolsScreen
import com.jarvisai.assistant.presentation.tools.ToolsViewModel
import com.jarvisai.assistant.presentation.utilities.DeviceUtilitiesScreen
import com.jarvisai.assistant.presentation.utilities.DeviceUtilitiesViewModel
import com.jarvisai.assistant.presentation.voice.VoiceScreen
import com.jarvisai.assistant.presentation.voice.VoiceViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun JarvisNavGraph(
    appSettingsViewModel: AppSettingsViewModel,
    navController: NavHostController = rememberNavController()
) {
    val onboardingCompleted by appSettingsViewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val isDarkTheme by appSettingsViewModel.isDarkTheme.collectAsStateWithLifecycle()
    val preferredLanguage by appSettingsViewModel.preferredLanguage.collectAsStateWithLifecycle()
    val autoFallbackFreeAi by appSettingsViewModel.autoFallbackFreeAi.collectAsStateWithLifecycle()
    val hudSfxEnabled by appSettingsViewModel.hudSfxEnabled.collectAsStateWithLifecycle()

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
            val torchEnabled by dashboardViewModel.torchEnabled.collectAsStateWithLifecycle()

            DashboardScreen(
                uiState = uiState,
                torchEnabled = torchEnabled,
                onToggleTorch = dashboardViewModel::toggleTorch,
                onCycleCoreState = dashboardViewModel::cycleCorePreviewState,
                onSelectCoreState = dashboardViewModel::selectCorePreviewState,
                onResetCoreState = dashboardViewModel::resetCoreStateToLive,
                onOpenChat = { navController.navigate(Screen.Chat.createRoute()) },
                onSendQuickPrompt = { prompt ->
                    navController.navigate(Screen.Chat.createRoute(initialPrompt = prompt))
                },
                onOpenRecentChat = { id -> navController.navigate(Screen.Chat.createRoute(conversationId = id)) },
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
            val providersViewModel: ProvidersViewModel = koinViewModel()
            ProvidersScreen(
                viewModel = providersViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Chat.route,
            arguments = listOf(
                navArgument("conversationId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("initialPrompt") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val chatViewModel: ChatViewModel = koinViewModel()
            val convId = backStackEntry.arguments?.getString("conversationId")
            val initialPrompt = backStackEntry.arguments?.getString("initialPrompt")
            ChatScreen(
                viewModel = chatViewModel,
                conversationId = convId,
                initialPrompt = initialPrompt,
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(Screen.Providers.route) },
                onOpenHistory = { navController.navigate(Screen.History.route) },
                onOpenVoice = { navController.navigate(Screen.Voice.route) },
                onOpenPersonality = { navController.navigate(Screen.Personality.route) }
            )
        }

        composable(Screen.History.route) {
            val historyViewModel: HistoryViewModel = koinViewModel()
            HistoryScreen(
                viewModel = historyViewModel,
                onOpenConversation = { id ->
                    navController.navigate(Screen.Chat.createRoute(conversationId = id)) {
                        popUpTo(Screen.Dashboard.route)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Personality.route) {
            val personalityViewModel: PersonalityViewModel = koinViewModel()
            PersonalityScreen(
                viewModel = personalityViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Voice.route) {
            val voiceViewModel: VoiceViewModel = koinViewModel()
            VoiceScreen(
                viewModel = voiceViewModel,
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(Screen.Providers.route) }
            )
        }

        composable(Screen.Tools.route) {
            val toolsViewModel: ToolsViewModel = koinViewModel()
            ToolsScreen(
                viewModel = toolsViewModel,
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(Screen.Providers.route) }
            )
        }

        composable(Screen.DeviceUtilities.route) {
            val utilitiesViewModel: DeviceUtilitiesViewModel = koinViewModel()
            DeviceUtilitiesScreen(
                viewModel = utilitiesViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Automation.route) {
            val automationViewModel: AutomationViewModel = koinViewModel()
            AutomationScreen(
                viewModel = automationViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Notifications.route) {
            val notificationsViewModel: NotificationsViewModel = koinViewModel()
            NotificationsScreen(
                viewModel = notificationsViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Memory.route) {
            val memoryViewModel: MemoryViewModel = koinViewModel()
            MemoryScreen(
                viewModel = memoryViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                isDarkTheme = isDarkTheme,
                preferredLanguageTag = preferredLanguage,
                autoFallbackFreeAi = autoFallbackFreeAi,
                hudSfxEnabled = hudSfxEnabled,
                onToggleDarkTheme = appSettingsViewModel::setDarkTheme,
                onSelectLanguage = appSettingsViewModel::setPreferredLanguage,
                onToggleAutoFallbackFreeAi = appSettingsViewModel::setAutoFallbackFreeAi,
                onToggleHudSfx = appSettingsViewModel::setHudSfxEnabled,
                onOpenProviders = { navController.navigate(Screen.Providers.route) },
                onOpenMemory = { navController.navigate(Screen.Memory.route) },
                onOpenNotifications = { navController.navigate(Screen.Notifications.route) },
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
