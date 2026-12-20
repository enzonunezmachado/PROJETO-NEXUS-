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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * Representa a contribuição luminosa extraída de uma imagem para o ambiente (Image Glow).
 * As cores já são calibradas para difusão atmosférica elegante sobre fundo escuro OLED (#050505),
 * evitando saturação neon ou escurecimento lamacento.
 */
data class AmbientGlowPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val ambientPresence: Float = 1.0f
)

/**
 * Fonte luminosa derivada de uma imagem para alimentar a atmosfera difusa do background da tela.
 */
data class AmbientLightSource(
    val id: String,
    val coverUri: String,
    val fallbackTitle: String,
    val isMonochrome: Boolean = false,
    val intensityBoost: Float = 1f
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
                val smoothed = weights[i] + 0.35f * weights[prev] + 0.35f * weights[next]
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
                    primary = Color(0xFF2E8BC0),
                    secondary = Color(0xFF2896A6),
                    tertiary = Color(0xFF2A9D8F)
                )
            listOf("bariloche", "neve", "frio", "inverno", "montanha", "serra", "ski", "patagonia").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFF4A9AD4),
                    secondary = Color(0xFF5B8FD9),
                    tertiary = Color(0xFF7BA7DE)
                )
            listOf("show", "festival", "rock", "festa", "balada", "concert", "music", "dj", "teatro").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFF8E54C7),
                    secondary = Color(0xFFC2528B),
                    tertiary = Color(0xFFBF5252)
                )
            listOf("cafe", "almoco", "jantar", "vo", "familia", "aniversario", "natal").any { norm.contains(it) } ->
                AmbientGlowPalette(
                    primary = Color(0xFFD1963B),
                    secondary = Color(0xFFC46D3B),
                    tertiary = Color(0xFF7D8FA3)
                )
            else -> AmbientGlowPalette(
                primary = Color(0xFF64748B),
                secondary = Color(0xFF8393A7),
                tertiary = Color(0xFF4F5E73)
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

        val cacheKey = "v3|$cleanUri"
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
     * Extrai a contribuição luminosa (Image Glow) da imagem:
     * - Elementos luminosos em fundos escuros (ex: árvore dourada central em fundo noturno) são
     *   capturados pela sua energia luminosa sem serem apagados pelos pixels escuros de fundo.
     * - Regiões amplas e sobrepostas produzem transições suaves pelo ambiente.
     * - As cores extraídas são calibradas com saturação e brilho contidos, sem aspecto neon.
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

        val upperLeftHist = HueHistogram()
        val upperRightHist = HueHistogram()
        val lowerCenterHist = HueHistogram()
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
                    val isClippedNeutralWhite = luma > 0.96f && sat < 0.10f

                    if (maxC >= 0.18f && chroma >= 0.08f && sat >= 0.10f && !isClippedNeutralWhite) {
                        var hue6 = when {
                            chroma <= 0.0001f -> 0f
                            maxC == rNorm -> (gNorm - bNorm) / chroma
                            maxC == gNorm -> ((bNorm - rNorm) / chroma) + 2f
                            else -> ((rNorm - gNorm) / chroma) + 4f
                        }
                        if (hue6 < 0f) hue6 += 6f
                        val bin = ((hue6 / 6f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)

                        val luminousWeight = (0.20f + maxC * maxC * 1.35f) * (0.30f + chroma * 1.65f) * 100f
                        globalHist.add(bin, luminousWeight, rNorm, gNorm, bNorm)

                        // Regiões amplas e sobrepostas (0.0..0.62 e 0.38..1.0) para que tanto objetos
                        // centrais quanto luzes laterais gerem atmosfera contínua e difusa
                        if (xNorm <= 0.62f) {
                            val wLeft = 1.15f - 0.45f * (xNorm / 0.62f)
                            upperLeftHist.add(bin, luminousWeight * wLeft, rNorm, gNorm, bNorm)
                        }
                        if (xNorm >= 0.38f) {
                            val wRight = 0.70f + 0.45f * ((xNorm - 0.38f) / 0.62f)
                            upperRightHist.add(bin, luminousWeight * wRight, rNorm, gNorm, bNorm)
                        }
                        if (yNorm >= 0.25f) {
                            lowerCenterHist.add(bin, luminousWeight, rNorm, gNorm, bNorm)
                        }
                    } else if (maxC in 0.18f..0.92f) {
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
        // Presença ambiental suave para fotos escuras com ponto de luz central/localizado
        val presence = (1.0f + ((darkRatio - 0.38f) / 0.52f).coerceIn(0f, 1f) * 0.24f)

        val globalFirst = globalHist.pickBest(minScore = 0.4f)
        if (globalFirst != null) {
            val minRegionScore = max(0.30f, globalFirst.score * 0.06f)
            val cLeft = upperLeftHist.pickBest(minScore = minRegionScore) ?: globalFirst
            val cRight = upperRightHist.pickBest(minScore = minRegionScore)
                ?: globalHist.pickBest(minScore = minRegionScore, excludeNearBin = cLeft.bin)
                ?: cLeft
            val cBottom = lowerCenterHist.pickBest(minScore = minRegionScore)

            val primaryTone = calibrateAtmosphericTone(cLeft.color)
            val secondaryTone = calibrateAtmosphericTone(cRight.color)
            val tertiaryTone = if (cBottom != null) {
                calibrateAtmosphericTone(cBottom.color)
            } else {
                blendColors(primaryTone, secondaryTone, 0.5f)
            }

            return AmbientGlowPalette(
                primary = primaryTone,
                secondary = secondaryTone,
                tertiary = tertiaryTone,
                ambientPresence = presence
            )
        }

        if (neutralW > 0.01f) {
            val nr = (neutralR / neutralW).coerceIn(0f, 1f)
            val ng = (neutralG / neutralW).coerceIn(0f, 1f)
            val nb = (neutralB / neutralW).coerceIn(0f, 1f)
            val lifted = calibrateAtmosphericTone(Color(nr, ng, nb, 1f))
            return AmbientGlowPalette(
                primary = lifted,
                secondary = lifted.copy(alpha = 0.92f),
                tertiary = lifted.copy(alpha = 0.86f),
                ambientPresence = presence
            )
        }

        return fallbackPaletteForEvent(fallbackTitle)
    }

    /**
     * Calibra um matiz extraído para difusão atmosférica sobre preto OLED:
     * eleva tons muito escuros para que irradiem luz suave no ambiente, mas limita
     * a saturação máxima (<= 0.72f) e o brilho (<= 0.84f) para evitar qualquer aspecto neon.
     */
    internal fun calibrateAtmosphericTone(color: Color): Color {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        if (maxC <= 0.001f) return Color(0.68f, 0.71f, 0.76f, 1f)

        val sat = delta / maxC
        if (sat < 0.09f) {
            val targetV = maxC.coerceIn(0.62f, 0.78f)
            return Color(targetV, targetV, (targetV + 0.02f).coerceAtMost(1f), 1f)
        }

        var hue6 = when {
            delta <= 0.0001f -> 0f
            maxC == r -> (g - b) / delta
            maxC == g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }
        if (hue6 < 0f) hue6 += 6f

        val targetSat = (sat * 0.88f + 0.08f).coerceIn(0.24f, 0.72f)
        val targetVal = (0.58f + maxC * 0.26f).coerceIn(0.66f, 0.84f)

        val c = targetVal * targetSat
        val x = c * (1f - abs((hue6 % 2f) - 1f))
        val m = targetVal - c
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
            .coerceIn(0.50f, 0.78f)
        return Color(luma, luma, (luma + 0.02f).coerceAtMost(1f), color.alpha)
    }

    private fun blendColors(a: Color, b: Color, fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * t,
            green = a.green + (b.green - a.green) * t,
            blue = a.blue + (b.blue - a.blue) * t,
            alpha = 1f
        )
    }
}

/**
 * Camada de Ambient Glow integrada diretamente ao background da tela:
 * espalha a contribuição luminosa das imagens de forma ampla e difusa pelo plano de fundo (#050505),
 * sem depender de bordas ou contornos dos cartões e sem emitir brilho quando não há imagens ativas.
 */
@Composable
fun NexusAmbientBackgroundLayer(
    sources: List<AmbientLightSource>,
    modifier: Modifier = Modifier
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val activeSources = remember(sources) {
        sources.filter { it.coverUri.isNotBlank() && it.intensityBoost > 0.02f }.take(4)
    }

    if (!visualPrefs.ambientGlowEnabled || !palette.isDark || activeSources.isEmpty()) {
        return
    }

    val resolvedMap = remember { mutableStateMapOf<String, AmbientGlowPalette>() }

    LaunchedEffect(activeSources) {
        activeSources.forEach { src ->
            if (!resolvedMap.containsKey(src.coverUri)) {
                resolvedMap[src.coverUri] = EventAmbientGlowExtractor.resolvePalette(
                    context = context,
                    coverUri = src.coverUri,
                    fallbackTitle = src.fallbackTitle
                )
            }
        }
    }

    val breathState: State<Float> = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "NexusBgAmbientBreath")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "NexusBgAmbientPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }

    val globalScale = visualPrefs.ambientGlowScale
    val monoForMonoCovers = visualPrefs.ambientGlowMonochromeForMonoCovers

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val breathProgress = breathState.value
        val breathAlpha = 0.90f + breathProgress * 0.14f
        val maxDim = max(w, h)
        val count = activeSources.size
        val driftX = (breathProgress - 0.5f) * w * 0.03f
        val driftY = (0.5f - breathProgress) * h * 0.03f

        activeSources.forEachIndexed { index, src ->
            val rawPal = resolvedMap[src.coverUri] ?: return@forEachIndexed
            val pal = if (src.isMonochrome && monoForMonoCovers) {
                AmbientGlowPalette(
                    primary = EventAmbientGlowExtractor.desaturateForMonochrome(rawPal.primary),
                    secondary = EventAmbientGlowExtractor.desaturateForMonochrome(rawPal.secondary),
                    tertiary = EventAmbientGlowExtractor.desaturateForMonochrome(rawPal.tertiary),
                    ambientPresence = rawPal.ambientPresence
                )
            } else {
                rawPal
            }

            val influence = (globalScale * src.intensityBoost * pal.ambientPresence).coerceIn(0.15f, 2.20f)
            val spread = (0.50f + 0.08f * influence).coerceIn(0.46f, 0.72f) * maxDim
            val baseAlpha = (0.055f * influence * breathAlpha / max(1f, count * 0.62f)).coerceIn(0.02f, 0.085f)

            val anchor = when (count) {
                1 -> Offset(w * 0.50f, h * 0.36f)
                2 -> if (index == 0) Offset(w * 0.30f, h * 0.34f) else Offset(w * 0.72f, h * 0.52f)
                else -> when (index) {
                    0 -> Offset(w * 0.24f, h * 0.32f)
                    1 -> Offset(w * 0.74f, h * 0.34f)
                    2 -> Offset(w * 0.28f, h * 0.72f)
                    else -> Offset(w * 0.74f, h * 0.72f)
                }
            }

            val cPrimary = Offset(anchor.x - w * 0.08f + driftX, anchor.y + driftY)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to pal.primary.copy(alpha = baseAlpha),
                    0.35f to pal.primary.copy(alpha = baseAlpha * 0.62f),
                    0.70f to pal.primary.copy(alpha = baseAlpha * 0.22f),
                    1.00f to Color.Transparent,
                    center = cPrimary,
                    radius = spread
                ),
                radius = spread,
                center = cPrimary
            )

            val cSecondary = Offset(anchor.x + w * 0.10f - driftX, anchor.y + h * 0.06f - driftY)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to pal.secondary.copy(alpha = baseAlpha * 0.88f),
                    0.35f to pal.secondary.copy(alpha = baseAlpha * 0.54f),
                    0.70f to pal.secondary.copy(alpha = baseAlpha * 0.18f),
                    1.00f to Color.Transparent,
                    center = cSecondary,
                    radius = spread * 0.94f
                ),
                radius = spread * 0.94f,
                center = cSecondary
            )
        }
    }
}

/**
 * Difusão atmosférica ampla associada a um cartão com fotografia:
 * restaura os campos radiais largos e suaves centrados no interior da imagem (sem faixas de borda
 * nem contornos luminosos), espalhando luz suavemente pelo background ao redor.
 */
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

    if (!visualPrefs.ambientGlowEnabled || !palette.isDark || coverUri.isNullOrBlank() || eventGlowBoost <= 0.02f) {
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
                ambientPresence = glowPalette.ambientPresence
            )
        } else {
            glowPalette
        }
    }

    val breathState: State<Float> = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "AmbientGlowBreath")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AmbientGlowPhase"
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }

    val influence = (
        visualPrefs.ambientGlowScale *
            eventGlowBoost *
            effectivePalette.ambientPresence
        ).coerceIn(0.15f, 2.80f)

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier.matchParentSize()
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val breathProgress = breathState.value
            val breathAlpha = 0.86f + breathProgress * 0.18f
            val shiftX = (breathProgress - 0.5f) * w * 0.04f
            val shiftY = (0.5f - breathProgress) * h * 0.03f

            // O controle de intensidade expande suavemente o alcance da difusão pelo ambiente
            // e calibra a luminosidade sem criar contorno concentrado na borda do card
            val reachScale = (0.92f + 0.16f * influence).coerceIn(0.84f, 1.34f)
            val baseSpan = max(w, h * 1.15f)

            val pAlpha = (0.24f * influence * breathAlpha).coerceIn(0.04f, 0.42f)
            val sAlpha = (0.20f * influence * breathAlpha).coerceIn(0.03f, 0.36f)
            val tAlpha = (0.15f * influence * breathAlpha).coerceIn(0.02f, 0.28f)

            val r1 = baseSpan * 0.68f * reachScale
            val c1 = Offset(w * 0.26f + shiftX, h * 0.30f + shiftY)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to effectivePalette.primary.copy(alpha = pAlpha),
                    0.30f to effectivePalette.primary.copy(alpha = pAlpha * 0.62f),
                    0.60f to effectivePalette.primary.copy(alpha = pAlpha * 0.26f),
                    0.85f to effectivePalette.primary.copy(alpha = pAlpha * 0.07f),
                    1.00f to Color.Transparent,
                    center = c1,
                    radius = r1
                ),
                radius = r1,
                center = c1
            )

            val r2 = baseSpan * 0.64f * reachScale
            val c2 = Offset(w * 0.76f - shiftX, h * 0.42f - shiftY)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to effectivePalette.secondary.copy(alpha = sAlpha),
                    0.30f to effectivePalette.secondary.copy(alpha = sAlpha * 0.58f),
                    0.60f to effectivePalette.secondary.copy(alpha = sAlpha * 0.24f),
                    0.85f to effectivePalette.secondary.copy(alpha = sAlpha * 0.06f),
                    1.00f to Color.Transparent,
                    center = c2,
                    radius = r2
                ),
                radius = r2,
                center = c2
            )

            val r3 = baseSpan * 0.62f * reachScale
            val c3 = Offset(w * 0.52f, h * 0.74f + shiftY * 0.6f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to effectivePalette.tertiary.copy(alpha = tAlpha),
                    0.42f to effectivePalette.tertiary.copy(alpha = tAlpha * 0.42f),
                    0.78f to effectivePalette.tertiary.copy(alpha = tAlpha * 0.10f),
                    1.00f to Color.Transparent,
                    center = c3,
                    radius = r3
                ),
                radius = r3,
                center = c3
            )
        }

        Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            content()
        }
    }
}
