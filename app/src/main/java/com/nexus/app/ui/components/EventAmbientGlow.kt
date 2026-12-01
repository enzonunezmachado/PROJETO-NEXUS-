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
import kotlin.math.max
import kotlin.math.min

data class AmbientGlowPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
)

object EventAmbientGlowExtractor {
    private val cache = ConcurrentHashMap<String, AmbientGlowPalette>()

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

        cache[cleanUri]?.let { return it }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val modelData: Any = if (cleanUri.startsWith("/")) File(cleanUri) else cleanUri
                val request = ImageRequest.Builder(context)
                    .data(modelData)
                    .allowHardware(false)
                    .size(48, 48)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                extractFromBitmap(bitmap, fallbackTitle)
            }.getOrNull()
        }

        val resolved = extracted ?: fallbackPaletteForEvent(fallbackTitle)
        cache[cleanUri] = resolved
        return resolved
    }

    internal fun extractFromBitmap(bitmap: Bitmap, fallbackTitle: String): AmbientGlowPalette {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return fallbackPaletteForEvent(fallbackTitle)

        val buckets = mutableMapOf<Int, Int>()
        val bucketColors = mutableMapOf<Int, Triple<Long, Long, Long>>()
        val stepX = max(1, width / 16)
        val stepY = max(1, height / 16)

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                val a = (pixel ushr 24) and 0xFF
                if (a >= 128) {
                    val r = (pixel ushr 16) and 0xFF
                    val g = (pixel ushr 8) and 0xFF
                    val b = pixel and 0xFF
                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                    val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()

                    // Ignora preto/branco puros e valoriza regiões com cor presente
                    if (luma in 0.08f..0.90f) {
                        val weight = 1 + (sat * 6f).toInt()
                        val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
                        buckets[key] = (buckets[key] ?: 0) + weight
                        val prev = bucketColors[key] ?: Triple(0L, 0L, 0L)
                        bucketColors[key] = Triple(
                            prev.first + r.toLong() * weight,
                            prev.second + g.toLong() * weight,
                            prev.third + b.toLong() * weight
                        )
                    }
                }
                x += stepX
            }
            y += stepY
        }

        val sortedKeys = buckets.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(5)

        if (sortedKeys.isEmpty()) return fallbackPaletteForEvent(fallbackTitle)

        val resolvedColors = sortedKeys.mapNotNull { key ->
            val count = buckets[key]?.toFloat() ?: return@mapNotNull null
            val sums = bucketColors[key] ?: return@mapNotNull null
            val r = (sums.first / count).toInt().coerceIn(0, 255)
            val g = (sums.second / count).toInt().coerceIn(0, 255)
            val b = (sums.third / count).toInt().coerceIn(0, 255)
            Color(r, g, b)
        }

        val fallback = fallbackPaletteForEvent(fallbackTitle)
        val primary = resolvedColors.getOrNull(0) ?: fallback.primary
        val secondary = resolvedColors.getOrNull(1) ?: primary.copy(alpha = 0.85f)
        val tertiary = resolvedColors.getOrNull(2) ?: secondary

        return AmbientGlowPalette(
            primary = primary,
            secondary = secondary,
            tertiary = tertiary
        )
    }

    fun desaturateForMonochrome(color: Color): Color {
        val luma = (0.299f * color.red + 0.587f * color.green + 0.114f * color.blue)
            .coerceIn(0.45f, 0.85f)
        return Color(luma, luma, (luma + 0.03f).coerceAtMost(1f), color.alpha)
    }
}

@Composable
fun EventAmbientGlowContainer(
    coverUri: String?,
    fallbackTitle: String,
    isMonochromeCover: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalNexusPalette.current
    val context = LocalContext.current
    val visualPrefs by NexusVisualPreferencesStore.state.collectAsStateWithLifecycle()
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    if (!visualPrefs.ambientGlowEnabled || !palette.isDark) {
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
                tertiary = EventAmbientGlowExtractor.desaturateForMonochrome(glowPalette.tertiary)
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

    val intensityMul = visualPrefs.ambientGlowIntensity.alphaMultiplier
    val breathAlpha = 0.86f + breathProgress * 0.19f

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier.matchParentSize()
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val shiftX = (breathProgress - 0.5f) * w * 0.04f
            val shiftY = (0.5f - breathProgress) * h * 0.03f

            val pAlpha = (0.30f * intensityMul * breathAlpha).coerceIn(0.05f, 0.46f)
            val sAlpha = (0.24f * intensityMul * breathAlpha).coerceIn(0.04f, 0.38f)
            val tAlpha = (0.18f * intensityMul * breathAlpha).coerceIn(0.03f, 0.30f)

            val c1 = Offset(w * 0.24f + shiftX, h * 0.28f + shiftY)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        effectivePalette.primary.copy(alpha = pAlpha),
                        effectivePalette.primary.copy(alpha = pAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = c1,
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = c1
            )

            val c2 = Offset(w * 0.78f - shiftX, h * 0.44f - shiftY)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        effectivePalette.secondary.copy(alpha = sAlpha),
                        effectivePalette.secondary.copy(alpha = sAlpha * 0.32f),
                        Color.Transparent
                    ),
                    center = c2,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c2
            )

            val c3 = Offset(w * 0.52f, h * 0.78f + shiftY * 0.6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        effectivePalette.tertiary.copy(alpha = tAlpha),
                        Color.Transparent
                    ),
                    center = c3,
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = c3
            )
        }

        Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            content()
        }
    }
}
