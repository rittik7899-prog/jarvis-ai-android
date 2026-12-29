package com.jarvisai.assistant.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class JarvisExtendedColors(
    val cyan: Color,
    val green: Color,
    val warning: Color,
    val offline: Color,
    val cardBorder: Color,
    val cardGlow: Color,
    val subtleText: Color,
    val isDark: Boolean
)

val LocalJarvisColors = staticCompositionLocalOf {
    JarvisExtendedColors(
        cyan = NeonCyan,
        green = NeonGreen,
        warning = WarningAmber,
        offline = OfflineSlate,
        cardBorder = DarkOutline,
        cardGlow = DarkOutlineGlow,
        subtleText = DarkTextMuted,
        isDark = true
    )
}

private val AmoledDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = AmoledBlack,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = NeonGreen,
    onSecondary = AmoledBlack,
    secondaryContainer = NeonGreenContainer,
    onSecondaryContainer = NeonGreen,
    tertiary = NeonCyanDim,
    onTertiary = AmoledBlack,
    background = AmoledBlack,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceElevated,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = DarkSurfaceElevated,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF1F2630),
    outline = DarkOutline,
    outlineVariant = DarkOutlineGlow,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorRedContainer,
    onErrorContainer = ErrorRed
)

private val HighContrastLightColorScheme = lightColorScheme(
    primary = LightCyan,
    onPrimary = Color.White,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = Color(0xFF003B42),
    secondary = LightGreen,
    onSecondary = Color.White,
    secondaryContainer = LightGreenContainer,
    onSecondaryContainer = Color(0xFF00381E),
    tertiary = LightCyan,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceHigh,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDFE7EE),
    outline = LightOutline,
    outlineVariant = Color(0xFFDAE4EC),
    error = LightErrorRed,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightErrorRed
)

private val DarkExtendedColors = JarvisExtendedColors(
    cyan = NeonCyan,
    green = NeonGreen,
    warning = WarningAmber,
    offline = OfflineSlate,
    cardBorder = DarkOutline,
    cardGlow = DarkOutlineGlow,
    subtleText = DarkTextMuted,
    isDark = true
)

private val LightExtendedColors = JarvisExtendedColors(
    cyan = LightCyan,
    green = LightGreen,
    warning = Color(0xFFB76E00),
    offline = Color(0xFF6B7785),
    cardBorder = LightOutline,
    cardGlow = Color(0xFF9CD4DB),
    subtleText = Color(0xFF64748B),
    isDark = false
)

object JarvisTheme {
    val extendedColors: JarvisExtendedColors
        @Composable
        get() = LocalJarvisColors.current
}

@Composable
fun JarvisAITheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AmoledDarkColorScheme else HighContrastLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalJarvisColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = JarvisTypography,
            shapes = JarvisShapes,
            content = content
        )
    }
}
