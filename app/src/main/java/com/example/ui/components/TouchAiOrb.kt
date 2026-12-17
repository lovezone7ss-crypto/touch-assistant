package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CosmicBlack
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR_OR_OFFLINE,
    BACKGROUND_LISTENING
}

@Composable
fun TouchAiOrb(
    state: OrbState,
    audioRmsLevel: Float = 0f,
    size: Dp = 184.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isActiveMotion = state == OrbState.LISTENING ||
        state == OrbState.PROCESSING ||
        state == OrbState.SPEAKING

    val primaryAccentTarget = when (state) {
        OrbState.IDLE -> ElectricBlue
        OrbState.LISTENING -> CyanGlow
        OrbState.PROCESSING -> NeonPurple
        OrbState.SPEAKING -> SkyBlue
        OrbState.BACKGROUND_LISTENING -> SuccessGreen
        OrbState.ERROR_OR_OFFLINE -> ErrorCrimson
    }
    val secondaryAccentTarget = when (state) {
        OrbState.IDLE -> NeonPurple
        OrbState.LISTENING -> ElectricBlue
        OrbState.PROCESSING -> CyanGlow
        OrbState.SPEAKING -> NeonPink
        OrbState.BACKGROUND_LISTENING -> CyanGlow
        OrbState.ERROR_OR_OFFLINE -> WarningAmber
    }

    val primaryAccent by animateColorAsState(
        targetValue = primaryAccentTarget,
        animationSpec = tween(420),
        label = "orb_primary_color"
    )
    val secondaryAccent by animateColorAsState(
        targetValue = secondaryAccentTarget,
        animationSpec = tween(420),
        label = "orb_secondary_color"
    )

    // Battery-conscious animations: active states use smooth infinite motion,
    // while Idle / Error use a gentle low-frequency breath instead of constant spin.
    val transition = rememberInfiniteTransition(label = "orb_transition")

    val breathPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.PROCESSING -> 1100
                    OrbState.LISTENING, OrbState.SPEAKING -> 1400
                    OrbState.BACKGROUND_LISTENING -> 2600
                    else -> 3600
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )

    val activeSpin by if (isActiveMotion) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == OrbState.PROCESSING) 2100 else 3600,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_spin"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val voiceAmplitude by animateFloatAsState(
        targetValue = when (state) {
            OrbState.LISTENING -> (audioRmsLevel.coerceIn(0f, 1f) * 0.25f) + 0.08f
            OrbState.SPEAKING -> 0.14f + (breathPhase * 0.07f)
            OrbState.PROCESSING -> 0.10f
            OrbState.BACKGROUND_LISTENING -> 0.04f
            else -> 0f
        },
        animationSpec = tween(150),
        label = "orb_amp"
    )

    val auraAlpha by animateFloatAsState(
        targetValue = when (state) {
            OrbState.IDLE -> 0.26f + (breathPhase * 0.10f)
            OrbState.LISTENING -> 0.56f
            OrbState.PROCESSING -> 0.64f
            OrbState.SPEAKING -> 0.58f
            OrbState.BACKGROUND_LISTENING -> 0.34f + (breathPhase * 0.14f)
            OrbState.ERROR_OR_OFFLINE -> 0.36f
        },
        animationSpec = tween(320),
        label = "orb_aura_alpha"
    )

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
            val minDim = this.size.minDimension
            val baseRadius = minDim * 0.33f
            val ringRadius = baseRadius * (1f + voiceAmplitude * 0.35f)

            // 1. Bilateral ambient electric glow extending cleanly on left & right sides
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = auraAlpha * 0.58f),
                        secondaryAccent.copy(alpha = auraAlpha * 0.28f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * (0.47f + breathPhase * 0.03f)
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // Symmetrical bilateral aura arcs extending around both sides of the orb
            drawBilateralElectricAuras(
                center = center,
                radius = ringRadius * 1.18f,
                primary = primaryAccent,
                secondary = secondaryAccent,
                alpha = auraAlpha,
                breath = breathPhase
            )

            // 2. Layered outer ring system
            if (isActiveMotion) {
                rotate(degrees = activeSpin, pivot = center) {
                    val dynamicPath = buildOrganicRingPath(
                        center = center,
                        radius = ringRadius * 1.05f,
                        wobble = 0.08f + voiceAmplitude * 0.18f,
                        phase = 0f
                    )
                    drawPath(
                        path = dynamicPath,
                        brush = Brush.sweepGradient(
                            listOf(primaryAccent, secondaryAccent, NeonPink, primaryAccent),
                            center = center
                        ),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                        alpha = 0.22f
                    )
                    drawPath(
                        path = dynamicPath,
                        brush = Brush.sweepGradient(
                            listOf(primaryAccent, secondaryAccent, NeonPink, primaryAccent),
                            center = center
                        ),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                        alpha = 0.95f
                    )
                }

                rotate(degrees = -activeSpin * 0.75f, pivot = center) {
                    val counterPath = buildOrganicRingPath(
                        center = center,
                        radius = ringRadius * 0.98f,
                        wobble = 0.07f + voiceAmplitude * 0.14f,
                        phase = 1.5f
                    )
                    drawPath(
                        path = counterPath,
                        brush = Brush.sweepGradient(
                            listOf(secondaryAccent, primaryAccent, secondaryAccent),
                            center = center
                        ),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        alpha = 0.76f
                    )
                }
            } else {
                // Lightweight geometric rings for Idle / Background Listening / Error
                val outerRadius = ringRadius * (1.03f + breathPhase * 0.025f)
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(primaryAccent, secondaryAccent, primaryAccent),
                        center = center
                    ),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = 2.4.dp.toPx()),
                    alpha = 0.85f
                )
                drawCircle(
                    color = secondaryAccent,
                    radius = ringRadius * 0.95f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx()),
                    alpha = 0.48f
                )
            }

            // 3. Deep obsidian-navy energy core
            val coreRadius = baseRadius * 0.84f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DeepNavy,
                        CosmicBlack,
                        primaryAccent.copy(alpha = 0.20f)
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )

            drawCircle(
                brush = Brush.linearGradient(
                    listOf(primaryAccent.copy(alpha = 0.65f), secondaryAccent.copy(alpha = 0.55f))
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // 4. Center Identity / Visualization
            when (state) {
                OrbState.LISTENING, OrbState.SPEAKING -> {
                    val waveCount = 7
                    val barSpacing = (coreRadius * 1.05f) / waveCount
                    val startX = center.x - ((waveCount - 1) * barSpacing) / 2f
                    for (i in 0 until waveCount) {
                        val phaseShift = (activeSpin / 57.2958f) * 2.1f + i * 0.78f
                        val waveHeight = coreRadius * (0.16f + (0.30f + voiceAmplitude) * abs(sin(phaseShift)))
                        val x = startX + i * barSpacing
                        drawLine(
                            brush = Brush.verticalGradient(listOf(primaryAccent, secondaryAccent)),
                            start = Offset(x, center.y - waveHeight),
                            end = Offset(x, center.y + waveHeight),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                else -> {
                    // Crisp Touch AI Geometric Monogram ("T" neural prism core)
                    drawTouchAiEmblem(
                        center = center,
                        coreRadius = coreRadius,
                        primary = primaryAccent,
                        secondary = secondaryAccent,
                        pulse = breathPhase
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawBilateralElectricAuras(
    center: Offset,
    radius: Float,
    primary: Color,
    secondary: Color,
    alpha: Float,
    breath: Float
) {
    val spread = radius * (1.02f + breath * 0.04f)
    val arcBox = Size(spread * 2f, spread * 2f)
    val topLeft = Offset(center.x - spread, center.y - spread)

    // Left electric aura arc
    drawArc(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, primary.copy(alpha = alpha * 0.85f), secondary.copy(alpha = alpha * 0.85f), Color.Transparent)
        ),
        startAngle = 142f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = topLeft,
        size = arcBox,
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
    )
    // Right electric aura arc
    drawArc(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, primary.copy(alpha = alpha * 0.85f), secondary.copy(alpha = alpha * 0.85f), Color.Transparent)
        ),
        startAngle = -38f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = topLeft,
        size = arcBox,
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawTouchAiEmblem(
    center: Offset,
    coreRadius: Float,
    primary: Color,
    secondary: Color,
    pulse: Float
) {
    val diamondR = coreRadius * (0.58f + pulse * 0.03f)
    val diamondPath = Path().apply {
        moveTo(center.x, center.y - diamondR)
        lineTo(center.x + diamondR, center.y)
        lineTo(center.x, center.y + diamondR)
        lineTo(center.x - diamondR, center.y)
        close()
    }
    drawPath(
        path = diamondPath,
        brush = Brush.linearGradient(listOf(primary.copy(alpha = 0.55f), secondary.copy(alpha = 0.45f))),
        style = Stroke(width = 1.4.dp.toPx())
    )

    // Crisp central "T" Touch AI monogram
    val barHalfW = coreRadius * 0.34f
    val topY = center.y - coreRadius * 0.24f
    val bottomY = center.y + coreRadius * 0.30f
    val emblemBrush = Brush.linearGradient(listOf(primary, secondary))

    drawLine(
        brush = emblemBrush,
        start = Offset(center.x - barHalfW, topY),
        end = Offset(center.x + barHalfW, topY),
        strokeWidth = 3.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        brush = emblemBrush,
        start = Offset(center.x, topY),
        end = Offset(center.x, bottomY),
        strokeWidth = 3.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Center energy spark dot
    drawCircle(
        color = primary,
        radius = 2.6.dp.toPx(),
        center = Offset(center.x, topY)
    )
}

private fun buildOrganicRingPath(
    center: Offset,
    radius: Float,
    wobble: Float,
    phase: Float
): Path {
    val path = Path()
    val steps = 40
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
