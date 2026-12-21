package com.nexus.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.attention.AttentionSeverity
import com.nexus.app.ui.theme.NexusPalette
import com.nexus.app.ui.theme.isReducedMotionEnabled

enum class AttentionIconMotion {
    NONE,
    PULSE,
    BELL_SWING,
    LIFT_VERTICAL,
    BREATH_ALPHA
}

fun AttentionSeverity.toSemanticColor(palette: NexusPalette): Color = when (this) {
    AttentionSeverity.CRITICAL -> Color(0xFFEF4444)
    AttentionSeverity.WARNING -> Color(0xFFF59E0B)
    AttentionSeverity.MAINTENANCE -> Color(0xFF38BDF8)
    AttentionSeverity.NONE -> palette.textPrimary
}

private fun AttentionSeverity.cycleDurationMillis(): Int = when (this) {
    AttentionSeverity.CRITICAL -> 2600
    AttentionSeverity.WARNING -> 3600
    AttentionSeverity.MAINTENANCE -> 4500
    AttentionSeverity.NONE -> 3600
}

/**
 * 3 pontinhos horizontais do botão `•••`:
 * - Estado calmo: brancos e 100% parados (zero animação instanciada).
 * - Com sinal: cor semântica de maior prioridade + onda horizontal calma (pausa longa entre ciclos).
 */
@Composable
fun AnimatedMoreDots(
    severity: AttentionSeverity,
    isOpen: Boolean,
    palette: NexusPalette,
    modifier: Modifier = Modifier,
    dotSize: Dp = 4.dp,
    dotGap: Dp = 3.dp
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val active = severity != AttentionSeverity.NONE && !isOpen
    val dotColor = when {
        isOpen -> palette.background
        active -> severity.toSemanticColor(palette)
        else -> palette.textPrimary
    }

    if (!active || reducedMotion) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(dotGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
        return
    }

    val cycleMs = severity.cycleDurationMillis()
    val transition = rememberInfiniteTransition(label = "MoreDotsWave")
    val dot0Y by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = cycleMs
                0f at 0
                -3f at 110
                0f at 220
                0f at cycleMs
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "Dot0Y"
    )
    val dot1Y by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = cycleMs
                0f at 0
                0f at 120
                -3f at 230
                0f at 340
                0f at cycleMs
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "Dot1Y"
    )
    val dot2Y by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = cycleMs
                0f at 0
                0f at 240
                -3f at 350
                0f at 460
                0f at cycleMs
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "Dot2Y"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(dotGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .graphicsLayer { translationY = dot0Y.dp.toPx() }
                .clip(CircleShape)
                .background(dotColor)
        )
        Box(
            modifier = Modifier
                .size(dotSize)
                .graphicsLayer { translationY = dot1Y.dp.toPx() }
                .clip(CircleShape)
                .background(dotColor)
        )
        Box(
            modifier = Modifier
                .size(dotSize)
                .graphicsLayer { translationY = dot2Y.dp.toPx() }
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}

/**
 * Ícone folha com micro-animação calma lida exclusivamente em `graphicsLayer` (zero recomposição).
 * Não instancia `InfiniteTransition` quando calmo ou com animações reduzidas.
 */
@Composable
fun AnimatedAttentionIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    severity: AttentionSeverity,
    motion: AttentionIconMotion,
    size: Dp,
    modifier: Modifier = Modifier,
    peakScale: Float = 1.12f
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val shouldAnimate = severity != AttentionSeverity.NONE && motion != AttentionIconMotion.NONE && !reducedMotion

    if (!shouldAnimate) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
        return
    }

    val cycleMs = severity.cycleDurationMillis()
    val transition = rememberInfiniteTransition(label = "AttnIcon")
    val animModifier = when (motion) {
        AttentionIconMotion.BELL_SWING -> {
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = cycleMs
                        0f at 0
                        -12f at 130
                        12f at 260
                        -8f at 390
                        8f at 520
                        -3f at 650
                        0f at 780
                        0f at cycleMs
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "BellSwing"
            )
            Modifier.graphicsLayer {
                rotationZ = angle
                transformOrigin = TransformOrigin(0.5f, 0.15f)
            }
        }
        AttentionIconMotion.PULSE -> {
            val scale by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = cycleMs
                        1f at 0
                        peakScale at 220
                        1f at 460
                        1f at cycleMs
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "IconPulse"
            )
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        }
        AttentionIconMotion.LIFT_VERTICAL -> {
            val offsetY by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = cycleMs
                        0f at 0
                        -2.5f at 180
                        0f at 380
                        0f at cycleMs
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "IconLift"
            )
            Modifier.graphicsLayer {
                translationY = offsetY.dp.toPx()
            }
        }
        AttentionIconMotion.BREATH_ALPHA -> {
            val alpha by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = cycleMs
                        1f at 0
                        0.48f at 420
                        1f at 860
                        1f at cycleMs
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "IconBreath"
            )
            Modifier.graphicsLayer { this.alpha = alpha }
        }
        AttentionIconMotion.NONE -> Modifier
    }

    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .then(animModifier)
    )
}

/**
 * Bolinha indicadora com respiração suave quando ativa.
 */
@Composable
fun AttentionPulseDot(
    severity: AttentionSeverity,
    palette: NexusPalette,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    if (severity == AttentionSeverity.NONE) return
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val color = severity.toSemanticColor(palette)

    if (reducedMotion) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
        return
    }

    val cycleMs = severity.cycleDurationMillis()
    val transition = rememberInfiniteTransition(label = "AttnDot")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = cycleMs
                1f at 0
                0.45f at 420
                1f at 860
                1f at cycleMs
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "DotAlpha"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(color)
    )
}
