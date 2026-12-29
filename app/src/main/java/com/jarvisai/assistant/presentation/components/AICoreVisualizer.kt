package com.jarvisai.assistant.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvisai.assistant.R
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.presentation.theme.ErrorRed
import com.jarvisai.assistant.presentation.theme.JarvisTheme
import com.jarvisai.assistant.presentation.theme.NeonCyan
import com.jarvisai.assistant.presentation.theme.NeonGreen
import com.jarvisai.assistant.presentation.theme.OfflineSlate
import com.jarvisai.assistant.presentation.theme.WarningAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated circular JARVIS AI Core supporting 6 smooth states:
 * Idle, Listening, Thinking, Speaking, Error, and Offline.
 *
 * @param state Current core state.
 * @param modifier Modifier for sizing/layout.
 * @param size Diameter of the visualizer canvas.
 * @param audioLevel Optional normalized mic/speech amplitude (0f..1f) used in Listening/Speaking modes.
 * @param onClick Optional click handler (e.g., cycle preview state on Dashboard or trigger voice).
 */
@Composable
fun AICoreVisualizer(
    state: AICoreState,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    audioLevel: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    val ext = JarvisTheme.extendedColors

    val targetPrimary = when (state) {
        AICoreState.IDLE -> if (ext.isDark) NeonCyan else ext.cyan
        AICoreState.LISTENING -> if (ext.isDark) NeonGreen else ext.green
        AICoreState.THINKING -> if (ext.isDark) NeonCyan else ext.cyan
        AICoreState.SPEAKING -> if (ext.isDark) Color(0xFF3DF5FF) else ext.cyan
        AICoreState.ERROR -> ErrorRed
        AICoreState.OFFLINE -> OfflineSlate
    }

    val targetSecondary = when (state) {
        AICoreState.IDLE -> if (ext.isDark) NeonGreen.copy(alpha = 0.7f) else ext.green.copy(alpha = 0.7f)
        AICoreState.LISTENING -> if (ext.isDark) NeonCyan else ext.cyan
        AICoreState.THINKING -> if (ext.isDark) NeonGreen else ext.green
        AICoreState.SPEAKING -> if (ext.isDark) NeonGreen else ext.green
        AICoreState.ERROR -> WarningAmber
        AICoreState.OFFLINE -> OfflineSlate.copy(alpha = 0.45f)
    }

    val primaryColor by animateColorAsState(
        targetValue = targetPrimary,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "corePrimaryColor"
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondary,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "coreSecondaryColor"
    )

    val coreIntensity by animateFloatAsState(
        targetValue = when (state) {
            AICoreState.OFFLINE -> 0.25f
            AICoreState.IDLE -> 0.65f
            AICoreState.LISTENING -> 0.90f
            AICoreState.THINKING -> 0.95f
            AICoreState.SPEAKING -> 1.0f
            AICoreState.ERROR -> 0.85f
        },
        animationSpec = tween(durationMillis = 400),
        label = "coreIntensity"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "coreAudioLevel"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "aiCoreTransition")

    val slowRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowRotation"
    )

    val fastRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fastRotation"
    )

    val counterRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counterRotation"
    )

    val breathePulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathePulse"
    )

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val sonarProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonarProgress"
    )

    val errorFlash by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "errorFlash"
    )

    val accessibilityLabel = stringResource(R.string.cd_ai_core, state.displayName)
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = accessibilityLabel
                if (onClick != null) role = Role.Button
            }
            .then(clickModifier)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = minDim * 0.44f

            val outerAngle = when (state) {
                AICoreState.THINKING -> fastRotation
                AICoreState.LISTENING -> slowRotation * 1.5f
                AICoreState.SPEAKING -> slowRotation * 1.8f
                AICoreState.ERROR -> if (errorFlash > 0.65f) 4f else -4f
                AICoreState.OFFLINE -> 0f
                AICoreState.IDLE -> slowRotation
            }

            val middleAngle = when (state) {
                AICoreState.THINKING -> counterRotation * 1.4f
                AICoreState.SPEAKING -> counterRotation
                AICoreState.LISTENING -> counterRotation * 0.8f
                AICoreState.OFFLINE -> 0f
                else -> counterRotation * 0.4f
            }

            val glowScale = when (state) {
                AICoreState.IDLE -> 0.88f + breathePulse * 0.14f
                AICoreState.LISTENING -> 0.92f + breathePulse * 0.12f + smoothLevel * 0.16f
                AICoreState.THINKING -> 0.94f + breathePulse * 0.12f
                AICoreState.SPEAKING -> 0.95f + breathePulse * 0.10f + smoothLevel * 0.22f
                AICoreState.ERROR -> 0.88f + errorFlash * 0.16f
                AICoreState.OFFLINE -> 0.72f
            }

            // 1. Ambient radial halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = (0.34f * coreIntensity).coerceIn(0f, 0.5f)),
                        primaryColor.copy(alpha = (0.10f * coreIntensity).coerceIn(0f, 0.25f)),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.18f * glowScale
                ),
                radius = baseRadius * 1.18f * glowScale,
                center = center
            )

            // 2. Listening sonar expanding rings
            if (state == AICoreState.LISTENING) {
                for (waveIdx in 0..1) {
                    val p = (sonarProgress + waveIdx * 0.5f) % 1f
                    val ringRadius = baseRadius * (0.56f + p * 0.56f + smoothLevel * 0.08f)
                    val alpha = (1f - p) * 0.55f
                    drawCircle(
                        color = primaryColor.copy(alpha = alpha),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = minDim * 0.012f)
                    )
                }
            }

            // 3. Outer telemetry perimeter ring
            val outerRingRadius = baseRadius * 0.98f
            when (state) {
                AICoreState.OFFLINE -> {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.45f),
                        radius = outerRingRadius,
                        center = center,
                        style = Stroke(
                            width = minDim * 0.012f,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(minDim * 0.045f, minDim * 0.032f),
                                0f
                            )
                        )
                    )
                }
                AICoreState.ERROR -> {
                    rotate(degrees = outerAngle, pivot = center) {
                        val arcRect = Size(outerRingRadius * 2f, outerRingRadius * 2f)
                        val topLeft = Offset(center.x - outerRingRadius, center.y - outerRingRadius)
                        val strokeWidth = minDim * 0.024f
                        listOf(0f, 120f, 240f).forEach { start ->
                            drawArc(
                                color = primaryColor.copy(alpha = 0.35f + errorFlash * 0.65f),
                                startAngle = start,
                                sweepAngle = 86f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcRect,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
                else -> {
                    rotate(degrees = outerAngle, pivot = center) {
                        val arcRect = Size(outerRingRadius * 2f, outerRingRadius * 2f)
                        val topLeft = Offset(center.x - outerRingRadius, center.y - outerRingRadius)
                        val strokeWidth = minDim * 0.020f
                        drawArc(
                            color = primaryColor.copy(alpha = 0.9f * coreIntensity),
                            startAngle = 0f,
                            sweepAngle = 72f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRect,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = secondaryColor.copy(alpha = 0.85f * coreIntensity),
                            startAngle = 92f,
                            sweepAngle = 56f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRect,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor.copy(alpha = 0.72f * coreIntensity),
                            startAngle = 172f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRect,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor.copy(alpha = 0.55f * coreIntensity),
                            startAngle = 282f,
                            sweepAngle = 54f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRect,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // 4. Graduated dial tick marks (24 precision ticks)
            val tickInner = baseRadius * 0.83f
            val tickOuter = baseRadius * 0.89f
            for (i in 0 until 24) {
                val angleRad = Math.toRadians((i * 15.0) + middleAngle * 0.25)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val isMajor = i % 6 == 0
                val start = Offset(
                    center.x + cosA * tickInner,
                    center.y + sinA * tickInner
                )
                val end = Offset(
                    center.x + cosA * if (isMajor) tickOuter + minDim * 0.012f else tickOuter,
                    center.y + sinA * if (isMajor) tickOuter + minDim * 0.012f else tickOuter
                )
                drawLine(
                    color = (if (isMajor) secondaryColor else primaryColor)
                        .copy(alpha = (if (isMajor) 0.78f else 0.34f) * coreIntensity),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) minDim * 0.014f else minDim * 0.007f,
                    cap = StrokeCap.Round
                )
            }

            // 5. Harmonic speaking corona waveform
            if (state == AICoreState.SPEAKING) {
                val bars = 36
                val coronaBase = baseRadius * 0.62f
                val maxAmp = baseRadius * (0.14f + smoothLevel * 0.14f)
                for (i in 0 until bars) {
                    val theta = (i.toFloat() / bars) * (2f * PI).toFloat()
                    val harmonic = 0.5f + 0.5f * sin(theta * 6f + wavePhase * 2f) *
                        cos(theta * 3f - wavePhase)
                    val barLen = maxAmp * (0.35f + harmonic * 0.65f)
                    val start = Offset(
                        center.x + cos(theta) * coronaBase,
                        center.y + sin(theta) * coronaBase
                    )
                    val end = Offset(
                        center.x + cos(theta) * (coronaBase + barLen),
                        center.y + sin(theta) * (coronaBase + barLen)
                    )
                    drawLine(
                        color = if (i % 2 == 0) primaryColor.copy(alpha = 0.9f)
                        else secondaryColor.copy(alpha = 0.8f),
                        start = start,
                        end = end,
                        strokeWidth = minDim * 0.012f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 6. Middle counter-rotating orbital ring & thinking nodes
            val midRadius = baseRadius * 0.68f
            rotate(degrees = middleAngle, pivot = center) {
                val arcRect = Size(midRadius * 2f, midRadius * 2f)
                val topLeft = Offset(center.x - midRadius, center.y - midRadius)
                val strokeWidth = minDim * 0.015f
                drawCircle(
                    color = primaryColor.copy(alpha = 0.16f * coreIntensity),
                    radius = midRadius,
                    center = center,
                    style = Stroke(width = minDim * 0.006f)
                )
                drawArc(
                    color = secondaryColor.copy(alpha = 0.85f * coreIntensity),
                    startAngle = 20f,
                    sweepAngle = if (state == AICoreState.THINKING) 110f else 68f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRect,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.80f * coreIntensity),
                    startAngle = 200f,
                    sweepAngle = if (state == AICoreState.THINKING) 110f else 68f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcRect,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (state == AICoreState.THINKING) {
                    drawOrbitingNodes(
                        center = center,
                        radius = midRadius,
                        color = secondaryColor,
                        nodeRadius = minDim * 0.022f
                    )
                }
            }

            // 7. Inner dark housing disc
            val housingRadius = baseRadius * 0.50f
            drawCircle(
                color = if (ext.isDark) Color(0xFF040A0F) else Color(0xFF0B1C24),
                radius = housingRadius,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.50f * coreIntensity),
                radius = housingRadius,
                center = center,
                style = Stroke(width = minDim * 0.010f)
            )

            // 8. Luminous reactor core nucleus
            val nucleusPulse = when (state) {
                AICoreState.IDLE -> 0.88f + breathePulse * 0.16f
                AICoreState.LISTENING -> 0.94f + breathePulse * 0.10f + smoothLevel * 0.22f
                AICoreState.THINKING -> 0.90f + breathePulse * 0.18f
                AICoreState.SPEAKING -> 0.92f + breathePulse * 0.12f + smoothLevel * 0.25f
                AICoreState.ERROR -> 0.85f + errorFlash * 0.22f
                AICoreState.OFFLINE -> 0.65f
            }
            val coreRadius = baseRadius * 0.36f * nucleusPulse.coerceIn(0.5f, 1.25f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (state == AICoreState.OFFLINE) 0.25f else 0.95f),
                        primaryColor.copy(alpha = 0.90f * coreIntensity),
                        primaryColor.copy(alpha = 0.25f * coreIntensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )
        }
    }
}

private fun DrawScope.drawOrbitingNodes(
    center: Offset,
    radius: Float,
    color: Color,
    nodeRadius: Float
) {
    listOf(0.0, 120.0, 240.0).forEach { deg ->
        val rad = Math.toRadians(deg)
        val pos = Offset(
            center.x + cos(rad).toFloat() * radius,
            center.y + sin(rad).toFloat() * radius
        )
        drawCircle(
            color = color.copy(alpha = 0.35f),
            radius = nodeRadius * 1.9f,
            center = pos
        )
        drawCircle(
            color = Color.White,
            radius = nodeRadius * 0.72f,
            center = pos
        )
    }
}
