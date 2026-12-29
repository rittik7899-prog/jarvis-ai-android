package com.jarvisai.assistant.presentation.navigation

/**
 * Type-safe string route definitions for all JARVIS AI Navigation Compose destinations.
 */
sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Onboarding : Screen("onboarding")
    data object Dashboard : Screen("dashboard")
    data object Chat : Screen("chat")
    data object Voice : Screen("voice")
    data object Providers : Screen("providers")
    data object Tools : Screen("tools")
    data object Personality : Screen("personality")
    data object Memory : Screen("memory")
    data object DeviceUtilities : Screen("device_utilities")
    data object Automation : Screen("automation")
    data object History : Screen("history")
    data object Notifications : Screen("notifications")
    data object Settings : Screen("settings")
    data object PrivacyPolicy : Screen("privacy_policy")
    data object About : Screen("about")
}
