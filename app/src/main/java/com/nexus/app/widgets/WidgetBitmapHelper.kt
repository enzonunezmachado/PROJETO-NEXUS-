package com.nexus.app.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Carrega, redimensiona (downsample) e pre-arredonda capas locais de eventos
 * para uso seguro em RemoteViews (Jetpack Glance), respeitando o limite de memoria do Launcher.
 */
object WidgetBitmapHelper {

    suspend fun loadRoundedCoverBitmap(
        context: Context,
        coverUri: String?,
        targetWidthPx: Int,
        targetHeightPx: Int,
        cornerRadiusPx: Float,
        monochrome: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (coverUri.isNullOrBlank() || targetWidthPx <= 0 || targetHeightPx <= 0) return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openUriStream(context, coverUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(
                srcWidth = bounds.outWidth,
                srcHeight = bounds.outHeight,
                reqWidth = targetWidthPx,
                reqHeight = targetHeightPx
            )
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = openUriStream(context, coverUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val output = Bitmap.createBitmap(targetWidthPx, targetHeightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)

            val scale = max(
                targetWidthPx.toFloat() / decoded.width.toFloat(),
                targetHeightPx.toFloat() / decoded.height.toFloat()
            )
            val dx = (targetWidthPx - decoded.width * scale) / 2f
            val dy = (targetHeightPx - decoded.height * scale) / 2f

            val shader = BitmapShader(decoded, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            shader.setLocalMatrix(matrix)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
                if (monochrome) {
                    colorFilter = ColorMatrixColorFilter(
                        ColorMatrix().apply { setSaturation(0f) }
                    )
                }
            }
            val rect = RectF(0f, 0f, targetWidthPx.toFloat(), targetHeightPx.toFloat())
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, paint)

            if (decoded != output) {
                decoded.recycle()
            }
            output
        }.getOrNull()
    }

    private fun openUriStream(context: Context, rawUri: String): InputStream? {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) return null
        val parsed = Uri.parse(trimmed)
        return when (parsed.scheme?.lowercase()) {
            null, "" -> {
                val file = File(trimmed)
                if (file.exists() && file.canRead()) file.inputStream() else null
            }
            "file" -> {
                val path = parsed.path ?: return null
                val file = File(path)
                if (file.exists() && file.canRead()) file.inputStream() else null
            }
            else -> context.contentResolver.openInputStream(parsed)
        }
    }

    private fun computeInSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (srcHeight > reqHeight || srcWidth > reqWidth) {
            val halfHeight = srcHeight / 2
            val halfWidth = srcWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return max(1, min(inSampleSize, 16))
    }

    /**
     * Renderiza um mini-grafico sparkline leve para widgets de mercado.
     */
    fun renderSparklineBitmap(
        values: List<Double>,
        widthPx: Int,
        heightPx: Int,
        strokeColorArgb: Int,
        fillTopArgb: Int
    ): Bitmap? {
        if (values.size < 2 || widthPx <= 0 || heightPx <= 0) return null
        val sampled = if (values.size > 36) {
            val step = values.size.toFloat() / 36f
            List(36) { idx -> values[min((idx * step).toInt(), values.lastIndex)] }
        } else {
            values
        }
        val minV = sampled.minOrNull() ?: return null
        val maxV = sampled.maxOrNull() ?: return null
        val span = max(maxV - minV, 1e-9)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val padX = widthPx * 0.05f
        val padY = heightPx * 0.14f
        val drawW = widthPx - padX * 2f
        val drawH = heightPx - padY * 2f

        val linePath = Path()
        val fillPath = Path()
        sampled.forEachIndexed { idx, v ->
            val x = padX + (idx.toFloat() / (sampled.lastIndex).toFloat()) * drawW
            val normY = ((v - minV) / span).toFloat()
            val y = padY + (1f - normY) * drawH
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, heightPx.toFloat())
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(padX + drawW, heightPx.toFloat())
        fillPath.close()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                padY,
                0f,
                heightPx.toFloat(),
                fillTopArgb,
                0x00000000,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fillPath, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2.2f, heightPx * 0.065f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = strokeColorArgb
        }
        canvas.drawPath(linePath, strokePaint)
        return bitmap
    }

    /**
     * Renderiza uma miniatura da esfera Halftone Orbit do NEXUS para a barra da IA.
     */
    fun renderHalftoneOrbBitmap(
        sizePx: Int,
        dotColorArgb: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = sizePx / 2f
        val maxRadius = sizePx * 0.44f
        val step = sizePx / 7.5f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = dotColorArgb
        }
        var y = center - maxRadius
        while (y <= center + maxRadius + 0.5f) {
            var x = center - maxRadius
            while (x <= center + maxRadius + 0.5f) {
                val dist = hypot(x - center, y - center)
                if (dist <= maxRadius) {
                    val norm = 1f - (dist / maxRadius)
                    val dotRadius = max(1f, step * 0.36f * (0.35f + norm * 0.75f))
                    paint.alpha = ((0.28f + norm * 0.72f) * 255).toInt().coerceIn(40, 255)
                    canvas.drawCircle(x, y, dotRadius, paint)
                }
                x += step
            }
            y += step
        }
        return bitmap
    }
}
