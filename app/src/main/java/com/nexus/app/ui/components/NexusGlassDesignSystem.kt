package com.nexus.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.nexus.app.ui.theme.LocalGlassBackdrop
import com.nexus.app.ui.theme.LocalGlassEnabled
import com.nexus.app.ui.theme.NexusGlassBackdropState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nexus.app.domain.attention.AttentionSeverity
import androidx.compose.ui.unit.sp
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.isReducedMotionEnabled
import com.nexus.app.ui.theme.nexusSafeHorizontalInsets
import com.nexus.app.ui.theme.rememberNexusLayoutMetrics
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Aplica resposta tátil (HapticFeedback) e compressão elástica estilo iOS ao tocar.
 */
fun Modifier.nexusTactileClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.968f,
    hapticEnabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reducedMotion) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "NexusTactileScale"
    )
    val pressAlpha = when {
        !enabled -> 0.48f
        isPressed -> 0.84f
        else -> 1f
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            alpha = pressAlpha
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button
        ) {
            if (hapticEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
}

/**
 * Variante com suporte a toque longo (long-press) e feedback háptico diferenciado.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.nexusTactileCombinedClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.968f,
    hapticEnabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "NexusTactileCombinedScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .combinedClickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onLongClick = if (onLongClick != null) {
                {
                    if (hapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onLongClick()
                }
            } else {
                null
            },
            onClick = {
                if (hapticEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

/**
 * Esfera de pontos em halftone monocromático (assinatura visual do NEXUS) com respiração contínua
 * que respeita a preferência de movimento reduzido do sistema.
 */
@Composable
fun NexusHalftoneSphere(
    modifier: Modifier = Modifier,
    spacingDp: Dp = 11.dp,
    maxDotRadiusDp: Dp = 4.1.dp,
    minDotRadiusDp: Dp = 0.65.dp,
    animateBreathing: Boolean = true,
    dotColor: Color? = null,
    cycleDurationMs: Int = 5200,
    waveAmplitude: Float = 0.085f
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val effectiveAnimate = animateBreathing && !reducedMotion
    val resolvedColor = dotColor ?: if (palette.isDark) Color.White else Color(0xFF121417)

    val phaseState: State<Float> = if (effectiveAnimate) {
        val transition = rememberInfiniteTransition(label = "HalftoneBreath")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleDurationMs.coerceAtLeast(600), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "HalftonePhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val isDark = palette.isDark

    Spacer(
        modifier = modifier.drawWithCache {
            val radius = size.minDimension / 2f
            val spacingPx = spacingDp.toPx().coerceAtLeast(4f)
            val maxDotPx = maxDotRadiusDp.toPx()
            val minDotPx = minDotRadiusDp.toPx()
            val baseAlpha = if (isDark) 0.92f else 0.55f
            val maxAlpha = if (isDark) 0.96f else 0.62f

            if (radius <= 0f) {
                return@drawWithCache onDrawBehind {}
            }

            val cx = size.width / 2f
            val cy = size.height / 2f
            val steps = (radius / spacingPx).toInt() + 1
            val gridSpan = steps * 2 + 1
            val capacity = gridSpan * gridSpan
            val xs = FloatArray(capacity)
            val ys = FloatArray(capacity)
            val norms = FloatArray(capacity)
            val f135 = FloatArray(capacity)
            val f110 = FloatArray(capacity)
            var count = 0

            for (row in -steps..steps) {
                val y = cy + row * spacingPx
                val xOffset = if (row % 2 == 0) 0f else spacingPx * 0.5f
                val dy = y - cy
                for (col in -steps..steps) {
                    val x = cx + col * spacingPx + xOffset
                    val dx = x - cx
                    val dist = sqrt(dx * dx + dy * dy)
                    val norm = dist / radius
                    if (norm < 1f) {
                        val falloff = (1f - norm).coerceIn(0f, 1f)
                        xs[count] = x
                        ys[count] = y
                        norms[count] = norm
                        f135[count] = falloff.toDouble().pow(1.35).toFloat()
                        f110[count] = falloff.toDouble().pow(1.1).toFloat()
                        count++
                    }
                }
            }

            onDrawBehind {
                val phase = phaseState.value
                for (i in 0 until count) {
                    val wave = if (effectiveAnimate) {
                        sin((phase - norms[i] * 4.4f).toDouble()).toFloat() * waveAmplitude
                    } else {
                        0f
                    }
                    val factor = (f135[i] + wave).coerceIn(0f, 1.05f)
                    val dotRadius = (minDotPx + (maxDotPx - minDotPx) * factor).coerceAtLeast(minDotPx)
                    val alpha = (baseAlpha * f110[i] + wave * 0.35f).coerceIn(0.03f, maxAlpha)
                    drawCircle(
                        color = resolvedColor.copy(alpha = alpha),
                        radius = dotRadius,
                        center = Offset(xs[i], ys[i])
                    )
                }
            }
        }
    )
}

/**
 * Fundo ambiente fixo com múltiplas esferas Halftone Orbit respirando em camadas sutis,
 * dando profundidade real para os cartões translúcidos e barras em vidro passarem por cima.
 */
@Composable
fun NexusAmbientHalftoneBackground(
    modifier: Modifier = Modifier,
    seed: Int = 0
) {
    val palette = LocalNexusPalette.current
    val topAlpha = if (palette.isDark) 0.78f else 0.65f
    val midAlpha = if (palette.isDark) 0.28f else 0.20f
    val bottomAlpha = if (palette.isDark) 0.34f else 0.24f
    val yShift = ((seed % 3) - 1) * 26

    Box(modifier = modifier.fillMaxSize()) {
        NexusHalftoneSphere(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 58.dp, y = (-12 + yShift / 2).dp)
                .size(220.dp)
                .alpha(topAlpha),
            spacingDp = 11.dp,
            maxDotRadiusDp = 3.9.dp,
            minDotRadiusDp = 0.6.dp,
            animateBreathing = true
        )

        NexusHalftoneSphere(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-72).dp, y = (-28 + yShift).dp)
                .size(204.dp)
                .alpha(midAlpha),
            spacingDp = 11.5.dp,
            maxDotRadiusDp = 3.6.dp,
            minDotRadiusDp = 0.55.dp,
            animateBreathing = true
        )

        NexusHalftoneSphere(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 68.dp, y = (24 - yShift / 2).dp)
                .size(252.dp)
                .alpha(bottomAlpha),
            spacingDp = 12.dp,
            maxDotRadiusDp = 4.0.dp,
            minDotRadiusDp = 0.6.dp,
            animateBreathing = true
        )
    }
}

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(resolution, float2(1.0));
    float2 centered = uv - 0.5;
    float edgeX = smoothstep(0.32, 0.5, abs(centered.x));
    float edgeY = smoothstep(0.28, 0.5, abs(centered.y));
    float edge = clamp(max(edgeX, edgeY), 0.0, 1.0);

    float2 offset = centered * edge * 18.0;
    float2 chroma = centered * edge * 3.5;

    half r = content.eval(fragCoord - offset - chroma).r;
    half g = content.eval(fragCoord - offset).g;
    half b = content.eval(fragCoord - offset + chroma).b;
    half a = content.eval(fragCoord - offset).a;

    float rim = smoothstep(0.42, 0.5, max(abs(centered.x), abs(centered.y)));
    half3 color = half3(r, g, b) + half3(rim * 0.08);
    return half4(color, a);
}
"""

internal fun appleSpecularBorderBrush(isDark: Boolean = true): Brush = if (isDark) {
    Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.72f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.34f)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
} else {
    Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.62f),
            Color(0xFF9EA5B0).copy(alpha = 0.32f),
            Color(0xFF9EA5B0).copy(alpha = 0.42f)
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

@Composable
internal fun AppleGlassBackdropLayer(
    backdrop: NexusGlassBackdropState,
    modifier: Modifier = Modifier
) {
    var elementOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                elementOriginInRoot = coords.positionInRoot()
            }
            .graphicsLayer {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                    shader.setFloatUniform("resolution", size.width, size.height)
                    val blurEffect = RenderEffect.createBlurEffect(6f, 6f, Shader.TileMode.CLAMP)
                    val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                    renderEffect = RenderEffect.createChainEffect(lensEffect, blurEffect).asComposeRenderEffect()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    renderEffect = RenderEffect.createBlurEffect(10f, 10f, Shader.TileMode.CLAMP).asComposeRenderEffect()
                }
            }
            .drawBehind {
                val dx = backdrop.contentOriginInRoot.x - elementOriginInRoot.x
                val dy = backdrop.contentOriginInRoot.y - elementOriginInRoot.y
                translate(left = dx, top = dy) {
                    drawLayer(backdrop.layer)
                }
            }
    )
}

@Composable
internal fun rememberAppleGlassFillBrush(isDark: Boolean, elevated: Boolean = false): Brush =
    remember(isDark, elevated) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (elevated) 0.16f else 0.12f),
                    Color.White.copy(alpha = 0.03f),
                    Color.White.copy(alpha = if (elevated) 0.10f else 0.07f)
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (elevated) 0.70f else 0.62f),
                    Color(0xFFE7EAEE).copy(alpha = if (elevated) 0.58f else 0.50f)
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        }
    }

@Composable
internal fun Modifier.appleGlassSurface(
    shape: Shape,
    isDark: Boolean,
    elevated: Boolean = false
): Modifier {
    val fillBrush = rememberAppleGlassFillBrush(isDark = isDark, elevated = elevated)

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(
            width = 1.dp,
            brush = appleSpecularBorderBrush(isDark = isDark),
            shape = shape
        )
}

/**
 * Superfície translúcida monocromática com gradiente especular e borda hairline de 1dp.
 */
@Composable
fun NexusGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val isGlassEnabled = LocalGlassEnabled.current
    val backdrop = LocalGlassBackdrop.current
    val useAppleGlass = isGlassEnabled
    val fillBrush = remember(palette.isDark, elevated) {
        if (palette.isDark) {
            val topAlpha = if (elevated) 0.13f else 0.085f
            val bottomAlpha = if (elevated) 0.72f else 0.80f
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color(0xFF141417).copy(alpha = 0.64f),
                    Color(0xFF0A0A0C).copy(alpha = bottomAlpha)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFFE7EAEE).copy(alpha = 0.82f)
                )
            )
        }
    }

    val borderBrush = remember(palette.isDark, elevated) {
        if (palette.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (elevated) 0.28f else 0.18f),
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.03f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color(0xFFB0B6BF).copy(alpha = 0.55f)
                )
            )
        }
    }

    val interactiveModifier = if (onClick != null) {
        modifier
            .clip(shape)
            .nexusTactileClickable(onClick = onClick)
    } else {
        modifier.clip(shape)
    }

    Box(
        modifier = interactiveModifier.then(
            if (useAppleGlass) {
                Modifier.appleGlassSurface(
                    shape = shape,
                    isDark = palette.isDark,
                    elevated = elevated
                )
            } else {
                Modifier
                    .background(fillBrush, shape)
                    .border(BorderStroke(1.dp, borderBrush), shape)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Pílula translúcida estilo vidro fosco para filtros, badges, ações rápidas e barras compactas.
 */
@Composable
fun NexusGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val isGlassEnabled = LocalGlassEnabled.current
    val backdrop = LocalGlassBackdrop.current
    val useAppleGlass = isGlassEnabled && !selected
    val shape = CircleShape
    val bgBrush = remember(palette.isDark, selected) {
        if (selected) {
            val fill = if (palette.isDark) Color.White else palette.highlight
            Brush.linearGradient(listOf(fill, fill.copy(alpha = 0.92f)))
        } else if (palette.isDark) {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color(0xFF141416).copy(alpha = 0.65f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.84f),
                    Color(0xFFD8DCE2).copy(alpha = 0.78f)
                )
            )
        }
    }

    val borderColor = when {
        selected -> Color.Transparent
        palette.isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color(0xFFB0B6BF).copy(alpha = 0.7f)
    }

    val metrics = rememberNexusLayoutMetrics()
    val baseMod = if (onClick != null) {
        modifier
            .defaultMinSize(minWidth = metrics.minTouchTarget, minHeight = metrics.minTouchTarget)
            .clip(shape)
            .semantics { this.selected = selected }
            .nexusTactileClickable(pressedScale = 0.95f, onClick = onClick)
    } else {
        modifier.clip(shape)
    }

    Row(
        modifier = baseMod
            .then(
                if (useAppleGlass) {
                    Modifier.appleGlassSurface(
                        shape = shape,
                        isDark = palette.isDark
                    )
                } else {
                    Modifier
                        .background(bgBrush, shape)
                        .then(
                            if (!selected) Modifier.border(BorderStroke(1.dp, borderColor), shape) else Modifier
                        )
                }
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
    )
}

/**
 * Estrela de 4 pontas minimalista para acionar o Gemini Smart Input.
 */
@Composable
fun NexusGeminiSparkleIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = LocalNexusPalette.current.highlight
) {
    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f
                val path = Path().apply {
                    moveTo(cx, 0f)
                    quadraticTo(cx, cy, w, cy)
                    quadraticTo(cx, cy, cx, h)
                    quadraticTo(cx, cy, 0f, cy)
                    quadraticTo(cx, cy, cx, 0f)
                    close()
                }
                onDrawBehind {
                    drawPath(path = path, color = tint)
                }
            }
    )
}

data class FloatingDockTabItem<T>(
    val id: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val attentionSeverity: AttentionSeverity = AttentionSeverity.NONE
)

/**
 * Controle segmentado em cápsula Glass monocromática com animação tátil.
 */
@Composable
fun <T> NexusGlassSegmentedControl(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val palette = LocalNexusPalette.current
    val isGlassEnabled = LocalGlassEnabled.current
    val backdrop = LocalGlassBackdrop.current
    val useAppleGlass = isGlassEnabled
    val trackColor = if (palette.isDark) Color(0xFF141416).copy(alpha = 0.84f) else palette.surfaceElevated.copy(alpha = 0.88f)
    val borderColor = if (palette.isDark) Color.White.copy(alpha = 0.16f) else palette.border

    val metrics = rememberNexusLayoutMetrics()
    val minSegmentHeight = if (compact) 40.dp else 44.dp
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(
                if (useAppleGlass) {
                    Modifier.appleGlassSurface(
                        shape = CircleShape,
                        isDark = palette.isDark
                    )
                } else {
                    Modifier
                        .background(trackColor, CircleShape)
                        .border(BorderStroke(1.dp, borderColor), CircleShape)
                }
            )
            .padding(if (compact) 3.dp else 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (metrics.isUltraCompactPhone) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = minSegmentHeight)
                        .clip(CircleShape)
                        .semantics { this.selected = isSelected }
                        .nexusTactileClickable(pressedScale = 0.96f) { onSelect(option) }
                        .background(
                            color = if (isSelected) palette.highlight else Color.Transparent,
                            shape = CircleShape
                        )
                        .padding(
                            horizontal = if (metrics.isUltraCompactPhone || compact) 8.dp else 12.dp,
                            vertical = if (compact) 8.dp else 10.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(option),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = (if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge).copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) {
                            if (palette.isDark) palette.background else Color.White
                        } else {
                            palette.textSecondary
                        }
                    )
                }
            }
        }
    }
}

/**
 * Barra de navegação flutuante em vidro fosco monocromático (somente ícones) + botão orbital à direita.
 */
@Composable
fun <T> NexusFloatingGlassDock(
    tabs: List<FloatingDockTabItem<T>>,
    selectedTab: T,
    onSelectTab: (T) -> Unit,
    onQuickAction: () -> Unit,
    modifier: Modifier = Modifier,
    useGeminiOrb: Boolean = false
) {
    val palette = LocalNexusPalette.current
    val isGlassEnabled = LocalGlassEnabled.current
    val backdrop = LocalGlassBackdrop.current
    val useAppleGlass = isGlassEnabled
    val dockBrush = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF222226).copy(alpha = 0.84f),
                    Color(0xFF0C0C0E).copy(alpha = 0.92f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFFE3E6EB).copy(alpha = 0.94f)
                )
            )
        }
    }
    val dockBorder = remember(palette.isDark) {
        if (palette.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.26f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White,
                    Color(0xFFB0B6BF).copy(alpha = 0.65f)
                )
            )
        }
    }

    val metrics = rememberNexusLayoutMetrics()
    val dockHeight = if (metrics.isShortLandscape) 52.dp else 58.dp
    val orbSize = if (metrics.isShortLandscape) 52.dp else 56.dp
    val outerHorizontalPad = if (metrics.isUltraCompactPhone) 10.dp else 14.dp
    val outerVerticalPad = if (metrics.isShortLandscape) 6.dp else 12.dp
    val dockOrbGap = if (metrics.isUltraCompactPhone) 8.dp else 10.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .nexusSafeHorizontalInsets()
            .navigationBarsPadding()
            .padding(horizontal = outerHorizontalPad, vertical = outerVerticalPad),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            horizontalArrangement = Arrangement.spacedBy(dockOrbGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dockShape = RoundedCornerShape(dockHeight / 2)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(dockHeight)
                    .shadow(
                        elevation = if (useAppleGlass) 12.dp else 0.dp,
                        shape = dockShape,
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.45f)
                    )
                    .clip(dockShape)
            ) {
                if (useAppleGlass && backdrop != null) {
                    AppleGlassBackdropLayer(
                        backdrop = backdrop,
                        modifier = Modifier.matchParentSize()
                    )
                }
                val glassFill = if (useAppleGlass) {
                    rememberAppleGlassFillBrush(isDark = palette.isDark, elevated = true)
                } else {
                    dockBrush
                }
                val glassBorder = if (useAppleGlass) appleSpecularBorderBrush(isDark = palette.isDark) else dockBorder
                Row(
                    modifier = Modifier
                        .matchParentSize()
                        .background(glassFill, dockShape)
                        .border(BorderStroke(1.dp, glassBorder), dockShape)
                        .padding(horizontal = if (metrics.isUltraCompactPhone) 4.dp else 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    tabs.forEach { tab ->
                        val isSelected = tab.id == selectedTab
                        val itemShape = RoundedCornerShape(24.dp)
                        val itemModifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(itemShape)
                            .semantics { selected = isSelected }
                            .nexusTactileClickable(pressedScale = 0.93f) { onSelectTab(tab.id) }
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(
                                            if (palette.isDark) Color.White.copy(alpha = 0.18f)
                                            else palette.highlight.copy(alpha = 0.14f),
                                            itemShape
                                        )
                                        .border(
                                            BorderStroke(
                                                1.dp,
                                                if (palette.isDark) Color.White.copy(alpha = 0.28f)
                                                else palette.highlight.copy(alpha = 0.30f)
                                            ),
                                            itemShape
                                        )
                                } else {
                                    Modifier
                                }
                            )

                        Box(
                            modifier = itemModifier,
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                val hasAlert = tab.attentionSeverity != AttentionSeverity.NONE
                                val alertColor = tab.attentionSeverity.toSemanticColor(palette)
                                val resolvedTint = when {
                                    isSelected -> palette.highlight
                                    hasAlert -> alertColor
                                    else -> palette.textSecondary
                                }
                                Box(contentAlignment = Alignment.Center) {
                                    AnimatedAttentionIcon(
                                        imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                                        contentDescription = tab.label,
                                        tint = resolvedTint,
                                        severity = tab.attentionSeverity,
                                        motion = AttentionIconMotion.PULSE,
                                        size = if (metrics.isShortLandscape) 20.dp else 21.dp,
                                        peakScale = 1.09f
                                    )
                                    if (hasAlert) {
                                        AttentionPulseDot(
                                            severity = tab.attentionSeverity,
                                            palette = palette,
                                            size = 4.5.dp,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 3.dp, y = (-2).dp)
                                        )
                                    }
                                }
                                if (!metrics.isShortLandscape && isSelected) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = palette.highlight,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Botão orbital tátil destacado à direita (zona do polegar)
            if (useAppleGlass) {
                val orbFill = rememberAppleGlassFillBrush(isDark = palette.isDark, elevated = true)
                Box(
                    modifier = Modifier
                        .size(orbSize)
                        .shadow(
                            elevation = 12.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.35f),
                            spotColor = Color.Black.copy(alpha = 0.45f)
                        )
                        .clip(CircleShape)
                        .nexusTactileClickable(pressedScale = 0.92f, onClick = onQuickAction),
                    contentAlignment = Alignment.Center
                ) {
                    if (backdrop != null) {
                        AppleGlassBackdropLayer(
                            backdrop = backdrop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(orbFill, CircleShape)
                            .border(1.dp, appleSpecularBorderBrush(isDark = palette.isDark), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (useGeminiOrb) {
                            NexusGeminiSparkleIcon(size = 22.dp, tint = palette.highlight)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Cadastro rápido",
                                tint = palette.highlight,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .size(orbSize)
                        .nexusTactileClickable(pressedScale = 0.92f, onClick = onQuickAction),
                    shape = CircleShape,
                    color = palette.highlight,
                    contentColor = if (palette.isDark) palette.background else Color.White,
                    shadowElevation = 10.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (useGeminiOrb) {
                            NexusGeminiSparkleIcon(
                                size = 22.dp,
                                tint = if (palette.isDark) palette.background else Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Cadastro rápido",
                                tint = if (palette.isDark) palette.background else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
