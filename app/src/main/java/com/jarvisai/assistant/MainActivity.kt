package com.jarvisai.assistant

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvisai.assistant.presentation.navigation.JarvisNavGraph
import com.jarvisai.assistant.presentation.settings.AppSettingsViewModel
import com.jarvisai.assistant.presentation.theme.JarvisAITheme
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    private val appSettingsViewModel: AppSettingsViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Hold native splash only until DataStore resolves onboarding state
        splashScreen.setKeepOnScreenCondition {
            appSettingsViewModel.onboardingCompleted.value == null
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val isDarkTheme by appSettingsViewModel.isDarkTheme.collectAsStateWithLifecycle()

            JarvisAITheme(darkTheme = isDarkTheme) {
                JarvisNavGraph(appSettingsViewModel = appSettingsViewModel)
            }
        }
    }
}
