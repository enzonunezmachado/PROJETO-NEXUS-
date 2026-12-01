package com.nexus.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.nexus.app.ui.theme.LocalNexusPalette
import com.nexus.app.ui.theme.NexusVisualPreferencesStore
import com.nexus.app.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class AmbientGlowPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val sceneBoost: Float = 1.0f
)

object EventAmbientGlowExtractor {
    private const val HUE_BINS = 24
    private val cache = ConcurrentHashMap<String, AmbientGlowPalette>()

    private class HueHistogram {
        val weights = FloatArray(HUE_BINS)
        val sumR = FloatArray(HUE_BINS)
        val sumG = FloatArray(HUE_BINS)
        val sumB = FloatArray(HUE_BINS)

        fun add(bin: Int, weight: Float, rNorm: Float, gNorm: Float, bNorm: Float) {
            val idx = bin.coerceIn(0, HUE_BINS - 1)
            weights[idx] += weight
            sumR[idx] += rNorm * weight
            sumG[idx] += gNorm * weight
            sumB[idx] += bNorm * weight
        }

        fun pickBest(minScore: Float = 0.01f, excludeNearBin: Int? = null): ResolvedCluster? {
            var bestBin = -1
            var bestScore = 0f
            for (i in 0 until HUE_BINS) {
                if (excludeNearBin != null) {
                    val dist = min(abs(i - excludeNearBin), HUE_BINS - abs(i - excludeNearBin))
                    if (dist <= 2) continue
                }
                val prev = (i + HUE_BINS - 1) % HUE_BINS
                val next = (i + 1) % HUE_BINS
                val smoothed = weights[i] + 0.30f * weights[prev] + 0.30f * weights[next]
                if (smoothed > bestScore) {
                    bestScore = smoothed
                    bestBin = i
                }
            }
            if (bestBin < 0 || bestScore < minScore) return null

            val prev = (bestBin + HUE_BINS - 1) % HUE_BINS
            val next = (bestBin + 1) % HUE_BINS
            val wCenter = weights[bestBin]
            val wPrev = weights[prev] * 0.45f
            val wNext = weights[next] * 0.45f
            val totalW = wCenter + wPrev + wNext
            if (totalW <= 0.0001f) return null

            val r = (sumR[bestBin] + sumR[prev] * 0.45f + sumR[next] * 0.45f) / totalW
            val g = (sumG[bestBin] + sumG[prev] * 0.45f + sumG[next] * 0.45f) / totalW
            val b = (sumB[bestBin] + sumB[prev] * 0.45f + sumB[next] * 0.45f) / totalW
            return ResolvedCluster(
                bin = bestBin,
                score = bestScore,
                color = Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
            )
        }
    }

    private data class ResolvedCluster(
        val bin: Int,
        val score: Float,
        val color: Color
    )

    fun fallbackPaletteForEvent(fallbackTitle: String): AmbientGlowPalette {
        val norm = Normalizer.normalize(fallbackTitle.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return when {
            listOf("praia", "mar", "litoral", "ilha", "beach", "rio", "agua", "oceano").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFF0EA5E9),
                    secondary = Color(0xFF06B6D4),
                    tertiary = Color(0xFF14B8A6)
                )
            listOf("bariloche", "neve", "frio", "inverno", "montanha", "serra", "ski", "patagonia").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFF38BDF8),
                    secondary = Color(0xFF60A5FA),
                    tertiary = Color(0xFF93C5FD)
                )
            listOf("show", "festival", "rock", "festa", "balada", "concert", "music", "dj", "teatro").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFFA855F7),
                    secondary = Color(0xFFEC4899),
                    tertiary = Color(0xFFEF4444)
                )
            listOf("cafe", "almoco", "jantar", "vo", "familia", "aniversario", "natal").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFFF59E0B),
                    secondary = Color(0xFFEA580C),
                    tertiary = Color(0xFF94A3B8)
                )
            else -> AmbientGlowPalette(
                primary = Color(0xFF64748B),
                secondary = Color(0xFF94A3B8),
                tertiary = Color(0xFF475569)
            )
        }
    }

    suspend fun resolvePalette(
        context: Context,
        coverUri: String?,
        fallbackTitle: String
    ): AmbientGlowPalette {
        val cleanUri = coverUri?.trim().orEmpty()
        if (cleanUri.isEmpty()) return fallbackPaletteForEvent(fallbackTitle)

        val cacheKey = "v2|$cleanUri"
        cache[cacheKey]?.let { return it }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val modelData: Any = if (cleanUri.startsWith("/")) File(cleanUri) else cleanUri
                val request = ImageRequest.Builder(context)
                    .data(modelData)
                    .allowHardware(false)
                    .size(64, 64)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                extractFromBitmap(bitmap, fallbackTitle)
            }.getOrNull()
        }

        val resolved = extracted ?: fallbackPaletteForEvent(fallbackTitle)
        cache[cacheKey] = resolved
        return resolved
    }

    internal fun extractFromBitmap(bitmap: Bitmap, fallbackTitle: String): AmbientGlowPalette {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return fallbackPaletteForEvent(fallbackTitle)
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return extractFromArgbPixels(pixels, width, height, fallbackTitle)
    }

    /**
     * Extração zonal estilo Ambilight:
     * - Prioriza fontes emissivas de luz/cor (v² × chroma) para que pontos luminosos em cenas escuras
     *   (ex: árvore de Natal dourada à esquerda + janela azul à direita) não sejam engolidos pelo fundo escuro.
     * - Amostra zonas espaciais (esquerda, direita e centro/base) para projetar cada cor atrás do respectivo lado.
     */
    internal fun extractFromArgbPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        fallbackTitle: String
    ): AmbientGlowPalette {
        if (width <= 0 || height <= 0 || pixels.size < width * height) {
            return fallbackPaletteForEvent(fallbackTitle)
        }

        val leftHist = HueHistogram()
        val rightHist = HueHistogram()
        val bottomHist = HueHistogram()
        val globalHist = HueHistogram()

        var neutralR = 0f
        var neutralG = 0f
        var neutralB = 0f
        var neutralW = 0f

        var opaqueCount = 0
        var darkCount = 0

        val stepX = max(1, width / 32)
        val stepY = max(1, height / 32)

        var y = 0
        while (y < height) {
            val yNorm = if (height > 1) y.toFloat() / (height - 1).toFloat() else 0.5f
            val rowOffset = y * width
            var x = 0
            while (x < width) {
                val pixel = pixels[rowOffset + x]
                val a = (pixel ushr 24) and 0xFF
                if (a >= 128) {
                    opaqueCount++
                    val rNorm = ((pixel ushr 16) and 0xFF) / 255f
                    val gNorm = ((pixel ushr 8) and 0xFF) / 255f
                    val bNorm = (pixel and 0xFF) / 255f

                    val maxC = max(rNorm, max(gNorm, bNorm))
                    val minC = min(rNorm, min(gNorm, bNorm))
                    val chroma = maxC - minC
                    val sat = if (maxC <= 0.001f) 0f else chroma / maxC
                    val luma = 0.299f * rNorm + 0.587f * gNorm + 0.114f * bNorm

                    if (luma < 0.28f) {
                        darkCount++
                    }

                    val xNorm = if (width > 1) x.toFloat() / (width - 1).toFloat() else 0.5f

                    // Fontes emissivas cromáticas (preserva núcleos luminosos até luma=0.97 desde que tenham matiz)
                    val isClippedNeutralWhite = luma > 0.97f && sat < 0.12f
                    if (maxC >= 0.18f && chroma >= 0.10f && sat >= 0.12f && !isClippedNeutralWhite) {
                        var hue6 = when {
                            chroma <= 0.0001f -> 0f
                            maxC == rNorm -> (gNorm - bNorm) / chroma
                            maxC == gNorm -> ((bNorm - rNorm) / chroma) + 2f
                            else -> ((rNorm - gNorm) / chroma) + 4f
                        }
                        if (hue6 < 0f) hue6 += 6f
                        val bin = ((hue6 / 6f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)

                        // Energia radiante: brilho² × riqueza cromática
                        val emissiveWeight = (maxC * maxC) * (0.35f + chroma * 1.75f) * 100f
                        globalHist.add(bin, emissiveWeight, rNorm, gNorm, bNorm)

                        if (xNorm <= 0.48f) {
                            val edgeBoost = 0.85f + 0.45f * (1f - (xNorm / 0.48f))
                            leftHist.add(bin, emissiveWeight * edgeBoost, rNorm, gNorm, bNorm)
                        }
                        if (xNorm >= 0.52f) {
                            val edgeBoost = 0.85f + 0.45f * ((xNorm - 0.52f) / 0.48f)
                            rightHist.add(bin, emissiveWeight * edgeBoost, rNorm, gNorm, bNorm)
                        }
                        if (yNorm >= 0.30f && xNorm in 0.15f..0.85f) {
                            bottomHist.add(bin, emissiveWeight, rNorm, gNorm, bNorm)
                        }
                    } else if (maxC in 0.20f..0.92f) {
                        val nw = maxC * 2f
                        neutralR += rNorm * nw
                        neutralG += gNorm * nw
                        neutralB += bNorm * nw
                        neutralW += nw
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (opaqueCount == 0) return fallbackPaletteForEvent(fallbackTitle)

        val darkRatio = darkCount.toFloat() / opaqueCount.toFloat()
        // Compensação automática de contraste para fotos noturnas/escuras com pontos de luz localizados
        val autoDarkSceneBoost = (1.0f + ((darkRatio - 0.35f) / 0.50f).coerceIn(0f, 1f) * 0.36f)

        val globalFirst = globalHist.pickBest(minScore = 0.5f)
        if (globalFirst != null) {
            val minZoneEnergy = max(0.35f, globalFirst.score * 0.05f)
            val leftCluster = leftHist.pickBest(minScore = minZoneEnergy) ?: globalFirst
            val rightCluster = rightHist.pickBest(minScore = minZoneEnergy)
                ?: globalHist.pickBest(minScore = minZoneEnergy, excludeNearBin = leftCluster.bin)
                ?: leftCluster
            val bottomCluster = bottomHist.pickBest(minScore = minZoneEnergy)

            val primaryEmissive = boostToEmissiveLight(leftCluster.color)
            val secondaryEmissive = boostToEmissiveLight(rightCluster.color)
            val tertiaryEmissive = if (bottomCluster != null) {
                boostToEmissiveLight(bottomCluster.color)
            } else {
                Color(
                    red = (primaryEmissive.red + secondaryEmissive.red) * 0.5f,
                    green = (primaryEmissive.green + secondaryEmissive.green) * 0.5f,
                    blue = (primaryEmissive.blue + secondaryEmissive.blue) * 0.5f,
                    alpha = 1f
                )
            }

            return AmbientGlowPalette(
                primary = primaryEmissive,
                secondary = secondaryEmissive,
                tertiary = tertiaryEmissive,
                sceneBoost = autoDarkSceneBoost
            )
        }

        if (neutralW > 0.01f) {
            val nr = (neutralR / neutralW).coerceIn(0f, 1f)
            val ng = (neutralG / neutralW).coerceIn(0f, 1f)
            val nb = (neutralB / neutralW).coerceIn(0f, 1f)
            val lifted = boostToEmissiveLight(Color(nr, ng, nb, 1f))
            return AmbientGlowPalette(
                primary = lifted,
                secondary = lifted.copy(alpha = 0.92f),
                tertiary = lifted.copy(alpha = 0.85f),
                sceneBoost = autoDarkSceneBoost
            )
        }

        return fallbackPaletteForEvent(fallbackTitle)
    }

    /**
     * Normaliza uma cor extraída para se comportar como luz emitida sobre preto OLED (#050505),
     * preservando o matiz original e elevando brilho (Value) e vivacidade cromática.
     */
    internal fun boostToEmissiveLight(color: Color): Color {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        if (maxC <= 0.001f) return Color(0.76f, 0.79f, 0.85f, 1f)

        val sat = delta / maxC
        if (sat < 0.10f) {
            val targetV = maxC.coerceIn(0.70f, 0.86f)
            return Color(targetV, targetV, (targetV + 0.03f).coerceAtMost(1f), 1f)
        }

        var hue6 = when {
            delta <= 0.0001f -> 0f
            maxC == r -> (g - b) / delta
            maxC == g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }
        if (hue6 < 0f) hue6 += 6f

        val boostedSat = (sat * 1.22f + 0.08f).coerceIn(0.46f, 0.96f)
        val boostedVal = max(maxC * 1.15f, 0.92f).coerceIn(0.90f, 0.98f)

        val c = boostedVal * boostedSat
        val x = c * (1f - abs((hue6 % 2f) - 1f))
        val m = boostedVal - c
        val sector = hue6.toInt().coerceIn(0, 5)
        val r1: Float
        val g1: Float
        val b1: Float
        when (sector) {
            0 -> { r1 = c; g1 = x; b1 = 0f }
            1 -> { r1 = x; g1 = c; b1 = 0f }
            2 -> { r1 = 0f; g1 = c; b1 = x }
            3 -> { r1 = 0f; g1 = x; b1 = c }
            4 -> { r1 = x; g1 = 0f; b1 = c }
            else -> { r1 = c; g1 = 0f; b1 = x }
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    fun desaturateForMonochrome(color: Color): Color {
        val luma = (0.299f * color.red + 0.587f * color.green + 0.114f * color.blue)
            .coerceIn(0.58f, 0.88f)
        return Color(luma, luma, (luma + 0.03f).coerceAtMost(1f), color.alpha)
    }
}

private fun DrawScope.drawEllipticalGlow(
    color: Color,
    peakAlpha: Float,
    center: Offset,
    radiusX: Float,
    radiusY: Float
) {
    val clampedAlpha = peakAlpha.coerceIn(0f, 0.92f)
    if (clampedAlpha <= 0.005f || radiusX <= 1f || radiusY <= 1f) return
    val baseRadius = max(radiusX, radiusY)
    val sx = radiusX / baseRadius
    val sy = radiusY / baseRadius
    withTransform({
        translate(center.x, center.y)
        scale(sx, sy, Offset.Zero)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to color.copy(alpha = clampedAlpha),
                0.34f to color.copy(alpha = clampedAlpha * 0.72f),
                0.64f to color.copy(alpha = clampedAlpha * 0.34f),
                0.86f to color.copy(alpha = clampedAlpha * 0.10f),
                1.00f to Color.Transparent,
                center = Offset.Zero,
                radius = baseRadius
            ),
            radius = baseRadius,
            center = Offset.Zero
        )
    }
}

@Composable
fun EventAmbientGlowContainer(
    coverUri: String?,
    fallbackTitle: String,
    isMonochromeCover: Boolean,
    modifier: Modifier = Modifier,
    eventGlowBoost: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    if (!visualPrefs.ambientGlowEnabled || !palette.isDark || eventGlowBoost <= 0.02f) {
        Box(modifier = modifier, content = content)
        return
    }

    var glowPalette by remember(coverUri, fallbackTitle) {
        mutableStateOf(EventAmbientGlowExtractor.fallbackPaletteForEvent(fallbackTitle))
    }

    LaunchedEffect(coverUri, fallbackTitle) {
        glowPalette = EventAmbientGlowExtractor.resolvePalette(context, coverUri, fallbackTitle)
    }

    val effectivePalette = remember(glowPalette, isMonochromeCover, visualPrefs.ambientGlowMonochromeForMonoCovers) {
        if (isMonochromeCover && visualPrefs.ambientGlowMonochromeForMonoCovers) {
            AmbientGlowPalette(
                primary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.primary),
                secondary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.secondary),
                tertiary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.tertiary),
                sceneBoost = glowPalette.sceneBoost
            )
        } else {
            glowPalette
        }
    }

    val breathProgress = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "AmbientGlowBreath")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AmbientGlowPhase"
        )
        animated
    } else {
        0.5f
    }

    val combinedIntensity = (
        visualPrefs.ambientGlowScale *
            eventGlowBoost *
            effectivePalette.sceneBoost
        ).coerceIn(0.15f, 3.40f)
    val breathAlpha = 0.88f + breathProgress * 0.16f

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier.matchParentSize()
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val padPx = 5.dp.toPx()
            val cardLeft = padPx
            val cardRight = (w - padPx).coerceAtLeast(cardLeft + 1f)
            val cardTop = padPx
            val cardBottom = (h - padPx).coerceAtLeast(cardTop + 1f)
            val cardW = cardRight - cardLeft
            val cardH = cardBottom - cardTop

            val shiftX = (breathProgress - 0.5f) * cardW * 0.025f
            val shiftY = (0.5f - breathProgress) * cardH * 0.025f

            val spreadMul = (0.86f + 0.20f * combinedIntensity).coerceIn(0.82f, 1.42f)
            val haloReach = 22.dp.toPx() * spreadMul

            val edgeAlpha = (0.44f * combinedIntensity * breathAlpha).coerceIn(0.06f, 0.88f)
            val topAlpha = (edgeAlpha * 0.90f).coerceIn(0.05f, 0.84f)
            val bottomAlpha = (edgeAlpha * 0.72f).coerceIn(0.04f, 0.72f)

            // 1. Faixa Ambilight esquerda (ex: árvore de Natal dourada à esquerda da foto)
            drawEllipticalGlow(
                color = effectivePalette.primary,
                peakAlpha = edgeAlpha,
                center = Offset(cardLeft + 3.dp.toPx(), cardTop + cardH * 0.42f + shiftY),
                radiusX = haloReach,
                radiusY = cardH * 0.54f + haloReach * 0.45f
            )

            // 2. Faixa Ambilight superior-esquerda
            drawEllipticalGlow(
                color = effectivePalette.primary,
                peakAlpha = topAlpha,
                center = Offset(cardLeft + cardW * 0.27f + shiftX, cardTop + 4.dp.toPx()),
                radiusX = cardW * 0.36f + haloReach * 0.40f,
                radiusY = haloReach * 0.95f
            )

            // 3. Faixa Ambilight direita (ex: luzes azuis/ciano à direita da foto)
            drawEllipticalGlow(
                color = effectivePalette.secondary,
                peakAlpha = (edgeAlpha * 0.97f).coerceAtMost(0.88f),
                center = Offset(cardRight - 3.dp.toPx(), cardTop + cardH * 0.44f - shiftY),
                radiusX = haloReach,
                radiusY = cardH * 0.54f + haloReach * 0.45f
            )

            // 4. Faixa Ambilight superior-direita
            drawEllipticalGlow(
                color = effectivePalette.secondary,
                peakAlpha = (topAlpha * 0.96f).coerceAtMost(0.84f),
                center = Offset(cardRight - cardW * 0.27f - shiftX, cardTop + 4.dp.toPx()),
                radiusX = cardW * 0.36f + haloReach * 0.40f,
                radiusY = haloReach * 0.95f
            )

            // 5. Underglow inferior integrando o cartão ao fundo OLED
            drawEllipticalGlow(
                color = effectivePalette.tertiary,
                peakAlpha = bottomAlpha,
                center = Offset(w * 0.50f - shiftX * 0.5f, cardBottom - 3.dp.toPx()),
                radiusX = cardW * 0.48f + haloReach * 0.35f,
                radiusY = haloReach * 0.90f
            )
        }

        Box(modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp)) {
            content()
        }
    }
}
