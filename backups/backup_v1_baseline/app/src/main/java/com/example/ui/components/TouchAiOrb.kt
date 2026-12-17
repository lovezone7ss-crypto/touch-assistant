package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import com.example.ui.theme.CosmicBlack
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.WarningAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR_OR_OFFLINE
}

@Composable
fun TouchAiOrb(
    state: OrbState,
    audioRmsLevel: Float = 0f,
    size: Dp = 178.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "orb_transition")

    val primaryDuration = when (state) {
        OrbState.IDLE -> 7200
        OrbState.LISTENING -> 3400
        OrbState.PROCESSING -> 1800
        OrbState.SPEAKING -> 2600
        OrbState.ERROR_OR_OFFLINE -> 9000
    }

    val rotation1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = primaryDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1_rot"
    )

    val rotation2 by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (primaryDuration * 1.28f).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2_rot"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == OrbState.PROCESSING) 900 else 2200,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val voiceAmplitude by animateFloatAsState(
        targetValue = when (state) {
            OrbState.LISTENING -> (audioRmsLevel.coerceIn(0f, 1f) * 0.22f) + 0.06f
            OrbState.SPEAKING -> 0.14f
            OrbState.PROCESSING -> 0.10f
            else -> 0f
        },
        animationSpec = tween(140),
        label = "voice_amp"
    )

    val ringColors1 = when (state) {
        OrbState.ERROR_OR_OFFLINE -> listOf(WarningAmber, ErrorCrimson, NeonPink, WarningAmber)
        OrbState.LISTENING -> listOf(ElectricBlue, CyanGlow, NeonPink, ElectricBlue)
        OrbState.PROCESSING -> listOf(NeonPink, NeonPurple, ElectricBlue, SkyBlue, NeonPink)
        OrbState.SPEAKING -> listOf(CyanGlow, SkyBlue, NeonPink, CyanGlow)
        OrbState.IDLE -> listOf(NeonPink, ElectricBlue, NeonPurple, NeonPink)
    }

    val ringColors2 = when (state) {
        OrbState.ERROR_OR_OFFLINE -> listOf(ErrorCrimson, WarningAmber, ErrorCrimson)
        OrbState.LISTENING -> listOf(NeonPink, SkyBlue, NeonPurple, NeonPink)
        OrbState.PROCESSING -> listOf(ElectricBlue, NeonPink, NeonPurple, ElectricBlue)
        OrbState.SPEAKING -> listOf(NeonPurple, ElectricBlue, NeonPink, NeonPurple)
        OrbState.IDLE -> listOf(ElectricBlue, NeonPurple, NeonPink, ElectricBlue)
    }

    val glowAlpha = when (state) {
        OrbState.IDLE -> 0.34f
        OrbState.LISTENING -> 0.56f
        OrbState.PROCESSING -> 0.65f
        OrbState.SPEAKING -> 0.60f
        OrbState.ERROR_OR_OFFLINE -> 0.35f
    }

    val interactionSource = remember { MutableInteractionSource() }
    val clickableModifier = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = ElectricBlue),
                role = Role.Button,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(clickableModifier)
            .semantics {
                contentDescription = "Touch AI Orb status ${state.name.lowercase()}"
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = this.size.minDimension * 0.35f

            // Ambient horizontal wave glow matching Part 2 .wave-glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColors1.first().copy(alpha = glowAlpha * 0.55f),
                        ringColors1[1].copy(alpha = glowAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = this.size.minDimension * 0.50f * pulse
                ),
                radius = this.size.minDimension * 0.50f * pulse,
                center = center
            )

            // Outer soft glow ring
            val ringRadius = baseRadius * (1f + voiceAmplitude * 0.4f)

            rotate(degrees = rotation1, pivot = center) {
                val organicPath1 = buildOrganicRingPath(
                    center = center,
                    radius = ringRadius * 1.04f,
                    wobble = if (state == OrbState.IDLE) 0.06f else 0.11f + voiceAmplitude * 0.25f,
                    phase = 0f
                )
                drawPath(
                    path = organicPath1,
                    brush = Brush.sweepGradient(colors = ringColors1, center = center),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    alpha = 0.25f
                )
                drawPath(
                    path = organicPath1,
                    brush = Brush.sweepGradient(colors = ringColors1, center = center),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    alpha = 0.96f
                )
            }

            rotate(degrees = rotation2, pivot = center) {
                val organicPath2 = buildOrganicRingPath(
                    center = center,
                    radius = ringRadius * 0.98f,
                    wobble = if (state == OrbState.IDLE) 0.07f else 0.12f + voiceAmplitude * 0.22f,
                    phase = 1.6f
                )
                drawPath(
                    path = organicPath2,
                    brush = Brush.sweepGradient(colors = ringColors2, center = center),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                    alpha = 0.78f
                )
            }

            // Inner obsidian core sphere matching .ring-3
            val coreRadius = baseRadius * 0.84f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CosmicBlack.copy(alpha = 0.98f),
                        CosmicBlack.copy(alpha = 0.94f),
                        NeonPurple.copy(alpha = 0.22f),
                        ElectricBlue.copy(alpha = 0.18f)
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            // Subtle inner energy rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        ringColors1.first().copy(alpha = 0.45f),
                        ringColors1[1].copy(alpha = 0.45f)
                    )
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Dynamic voice waveform inside core when LISTENING or SPEAKING
            if (state == OrbState.LISTENING || state == OrbState.SPEAKING) {
                val waveCount = 7
                val barSpacing = (coreRadius * 1.1f) / waveCount
                val startX = center.x - ((waveCount - 1) * barSpacing) / 2f
                for (i in 0 until waveCount) {
                    val phaseShift = (rotation1 / 57.2958f) * 2.2f + i * 0.8f
                    val waveHeight = coreRadius * (0.16f + (0.34f + voiceAmplitude) * kotlin.math.abs(sin(phaseShift)))
                    val x = startX + i * barSpacing
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(ringColors1.first(), ringColors1[1])
                        ),
                        start = Offset(x, center.y - waveHeight),
                        end = Offset(x, center.y + waveHeight),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun buildOrganicRingPath(
    center: Offset,
    radius: Float,
    wobble: Float,
    phase: Float
): Path {
    val path = Path()
    val steps = 48
    for (i in 0..steps) {
        val angle = (i.toFloat() / steps) * (2f * PI.toFloat())
        val modulation = 1f + wobble * sin(angle * 2f + phase) * cos(angle + phase * 0.5f)
        val r = radius * modulation
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
