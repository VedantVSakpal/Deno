package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AssistantOrbState
import com.example.ui.theme.DenoCrimson
import com.example.ui.theme.DenoCyan
import com.example.ui.theme.DenoElectricBlue
import com.example.ui.theme.DenoEmerald
import com.example.ui.theme.DenoIceBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class EnergyParticle(val angleRad: Float, val radiusFactor: Float, val speed: Float, val sizeDp: Float)

/**
 * Animated futuristic JARVIS-inspired DENO energy core.
 * Every color shift, rotation velocity, beam intensity, and waveform amplitude
 * is driven strictly by the live AssistantOrbState and real microphone/TTS audioLevel.
 */
@Composable
fun DenoEnergyCore(
    state: AssistantOrbState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    coreSize: Dp = 260.dp
) {
    val transition = rememberInfiniteTransition(label = "deno_core")
    val spinDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantOrbState.THINKING -> 2600
                    AssistantOrbState.EXECUTING -> 3400
                    AssistantOrbState.LISTENING, AssistantOrbState.SPEAKING -> 6000
                    AssistantOrbState.SLEEPING -> 22000
                    else -> 12000
                },
                easing = LinearEasing
            )
        ),
        label = "spin"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantOrbState.SPEAKING, AssistantOrbState.WAKE_UP -> 900
                    AssistantOrbState.LISTENING -> 1100
                    AssistantOrbState.THINKING -> 1400
                    else -> 2800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val smoothedAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "audio_level"
    )

    val particles = remember {
        List(22) { idx ->
            val angle = (idx * (2f * PI.toFloat()) / 22f)
            val rad = 0.62f + ((idx * 37) % 100) / 310f
            val speed = 0.6f + ((idx * 19) % 100) / 90f
            val dot = 1.8f + (idx % 3) * 0.9f
            EnergyParticle(angle, rad, speed, dot)
        }
    }

    val primaryColor = when (state) {
        AssistantOrbState.ERROR -> DenoCrimson
        AssistantOrbState.COMPLETED -> DenoEmerald
        AssistantOrbState.SLEEPING -> DenoElectricBlue.copy(alpha = 0.45f)
        AssistantOrbState.WAKE_UP -> DenoIceBlue
        else -> DenoCyan
    }
    val secondaryColor = when (state) {
        AssistantOrbState.ERROR -> DenoCrimson.copy(alpha = 0.4f)
        AssistantOrbState.COMPLETED -> DenoEmerald.copy(alpha = 0.45f)
        else -> DenoElectricBlue
    }
    val beamAlpha = when (state) {
        AssistantOrbState.SLEEPING -> 0.08f
        AssistantOrbState.IDLE -> 0.22f
        AssistantOrbState.WAKE_UP -> 0.65f
        AssistantOrbState.SPEAKING -> 0.48f + smoothedAudio * 0.25f
        AssistantOrbState.LISTENING -> 0.36f + smoothedAudio * 0.35f
        AssistantOrbState.THINKING, AssistantOrbState.EXECUTING -> 0.42f
        AssistantOrbState.COMPLETED -> 0.4f
        AssistantOrbState.ERROR -> 0.35f
    }

    Box(
        modifier = modifier
            .size(coreSize)
            .semantics { contentDescription = "DENO energy core status: ${state.label}" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.34f * breathe * (1f + smoothedAudio * 0.14f)

            // Vertical holographic light beam
            val beamWidth = size.minDimension * (0.06f + smoothedAudio * 0.06f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, primaryColor.copy(alpha = beamAlpha * 0.6f), Color.Transparent),
                    startX = center.x - beamWidth * 2f,
                    endX = center.x + beamWidth * 2f
                ),
                topLeft = Offset(center.x - beamWidth * 2f, 0f),
                size = Size(beamWidth * 4f, size.height)
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        primaryColor.copy(alpha = beamAlpha),
                        primaryColor.copy(alpha = beamAlpha),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(center.x - 1.5.dp.toPx(), 0f),
                size = Size(3.dp.toPx(), size.height)
            )

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (state == AssistantOrbState.SLEEPING) 0.16f else 0.36f),
                        secondaryColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            // Outer dashed telemetry ring
            val outerR = size.minDimension * 0.45f
            rotate(degrees = spinDeg * 0.5f, pivot = center) {
                val segments = 12
                val sweep = 18f
                repeat(segments) { i ->
                    drawArc(
                        color = primaryColor.copy(alpha = if (i % 3 == 0) 0.72f else 0.28f),
                        startAngle = i * (360f / segments),
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(center.x - outerR, center.y - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating arc reactor ring
            val midR = size.minDimension * 0.37f
            rotate(degrees = -spinDeg, pivot = center) {
                drawArc(
                    color = secondaryColor.copy(alpha = 0.85f),
                    startAngle = 15f,
                    sweepAngle = 125f,
                    useCenter = false,
                    topLeft = Offset(center.x - midR, center.y - midR),
                    size = Size(midR * 2f, midR * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.9f),
                    startAngle = 195f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(center.x - midR, center.y - midR),
                    size = Size(midR * 2f, midR * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Reactive voice waveform spikes around core
            if (state == AssistantOrbState.LISTENING || state == AssistantOrbState.SPEAKING || state == AssistantOrbState.EXECUTING) {
                val spikeCount = 36
                val ringR = size.minDimension * 0.29f
                val phaseRad = spinDeg * (PI.toFloat() / 180f)
                repeat(spikeCount) { i ->
                    val theta = (i * 2f * PI.toFloat() / spikeCount)
                    val wave = 0.35f + 0.65f * kotlin.math.abs(sin(theta * 3f + phaseRad * 2f))
                    val len = (4.dp.toPx() + 18.dp.toPx() * smoothedAudio * wave).coerceAtLeast(3.dp.toPx())
                    val start = Offset(center.x + cos(theta) * ringR, center.y + sin(theta) * ringR)
                    val end = Offset(center.x + cos(theta) * (ringR + len), center.y + sin(theta) * (ringR + len))
                    drawLine(
                        color = primaryColor.copy(alpha = 0.78f),
                        start = start,
                        end = end,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Floating energy particles
            val spinRad = spinDeg * (PI.toFloat() / 180f)
            particles.forEach { p ->
                val theta = p.angleRad + spinRad * p.speed
                val r = size.minDimension * 0.5f * p.radiusFactor
                val px = center.x + cos(theta) * r
                val py = center.y + sin(theta) * r
                drawCircle(
                    color = primaryColor.copy(alpha = if (state == AssistantOrbState.SLEEPING) 0.22f else 0.68f),
                    radius = p.sizeDp.dp.toPx(),
                    center = Offset(px, py)
                )
            }

            // Inner glowing glass core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (state == AssistantOrbState.SLEEPING) 0.32f else 0.92f),
                        primaryColor.copy(alpha = if (state == AssistantOrbState.SLEEPING) 0.35f else 0.85f),
                        secondaryColor.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 0.82f
                ),
                radius = baseRadius * 0.82f,
                center = center
            )

            // Crisp diamond emblem inside the core (matches launcher icon)
            val dH = size.minDimension * 0.145f * breathe
            val dW = size.minDimension * 0.095f * breathe
            val diamond = Path().apply {
                moveTo(center.x, center.y - dH)
                lineTo(center.x + dW, center.y)
                lineTo(center.x, center.y + dH)
                lineTo(center.x - dW, center.y)
                close()
            }
            drawPath(diamond, color = Color.White.copy(alpha = 0.9f))
            drawPath(
                diamond,
                color = primaryColor,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}
