package com.jarvisai.assistant.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jarvisai.assistant.BuildConfig
import com.jarvisai.assistant.R
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.presentation.components.AICoreVisualizer
import com.jarvisai.assistant.presentation.components.JarvisCard
import com.jarvisai.assistant.presentation.components.JarvisTopBar
import com.jarvisai.assistant.presentation.components.StatusPill
import com.jarvisai.assistant.presentation.theme.JarvisTheme

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ext = JarvisTheme.extendedColors

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.safeDrawingPadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            JarvisTopBar(title = "About", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AICoreVisualizer(
                    state = AICoreState.IDLE,
                    size = 132.dp
                )

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                StatusPill(
                    label = "V${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    dotColor = ext.cyan
                )

                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Architecture & Stack",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.cyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Native Kotlin + Jetpack Compose (Material 3)\n" +
                            "• MVVM + Clean Architecture (Single-module)\n" +
                            "• Koin DI • Room (KSP) • Preferences DataStore\n" +
                            "• OkHttp 4 SSE Streaming + Kotlinx Serialization\n" +
                            "• Android Keystore AES-256-GCM Secret Encryption\n" +
                            "• WorkManager & AlarmManager Reminders",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                JarvisCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Branding & Open Release Notice",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.green
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "The working UI name is stored in res/values/strings.xml so you can easily customize the app name and branding prior to public Play Store publication to avoid trademark conflicts. No hidden paywalls or mock subscriptions are included.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
