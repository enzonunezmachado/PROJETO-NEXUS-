package com.nexus.app.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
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
}
