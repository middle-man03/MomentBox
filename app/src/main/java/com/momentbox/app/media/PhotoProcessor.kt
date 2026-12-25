package com.momentbox.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import com.momentbox.app.data.WidgetConfig
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Handles offline image copying, downscaling, real zoom/pan crop, and scrim rendering
 * so the home screen widget bitmap always stays well below Android's ~1MB Binder limit.
 */
object PhotoProcessor {
    private const val SOURCE_FILE = "widget_source_photo.jpg"
    private const val ART_FILE = "widget_album_art.jpg"
    private const val MAX_SOURCE_DIM = 1080
    private const val WIDGET_BITMAP_W = 720
    private const val WIDGET_BITMAP_H = 380

    fun saveSourcePhoto(context: Context, uri: Uri): Boolean {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_SOURCE_DIM) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: return false

            val outFile = File(context.filesDir, SOURCE_FILE)
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            decoded.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveAlbumArt(context: Context, bitmap: Bitmap?) {
        val outFile = File(context.filesDir, ART_FILE)
        if (bitmap == null) {
            if (outFile.exists()) outFile.delete()
            return
        }
        try {
            val scaled = Bitmap.createScaledBitmap(bitmap, 128, 128, true)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
        } catch (_: Exception) {
            // Keep widget resilient even if album art fails to save
        }
    }

    fun loadAlbumArt(context: Context): Bitmap? {
        val file = File(context.filesDir, ART_FILE)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun loadSourcePreviewBitmap(context: Context): Bitmap? {
        val file = File(context.filesDir, SOURCE_FILE)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    fun renderWidgetBackground(
        context: Context,
        config: WidgetConfig,
        width: Int = WIDGET_BITMAP_W,
        height: Int = WIDGET_BITMAP_H
    ): Bitmap {
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val srcFile = File(context.filesDir, SOURCE_FILE)

        if (config.hasCustomPhoto && srcFile.exists()) {
            val src = BitmapFactory.decodeFile(srcFile.absolutePath)
            if (src != null) {
                drawZoomedPannedBitmap(canvas, src, width, height, config.zoom, config.panX, config.panY)
                src.recycle()
            } else {
                drawFallbackGradient(canvas, width, height)
            }
        } else {
            drawFallbackGradient(canvas, width, height)
        }

        // Base dim scrim
        val flatAlpha = ((config.dimPercent / 100f) * 0.65f * 255f).roundToInt().coerceIn(0, 220)
        val flatPaint = Paint().apply { color = Color.argb(flatAlpha, 0, 0, 0) }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), flatPaint)

        // Smart edge gradient scrim so top/bottom text stays legible while center faces stay bright
        val edgeShader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(
                Color.argb(150, 0, 0, 0),
                Color.argb(8, 0, 0, 0),
                Color.argb(8, 0, 0, 0),
                Color.argb(180, 0, 0, 0)
            ),
            floatArrayOf(0f, 0.36f, 0.64f, 1f),
            Shader.TileMode.CLAMP
        )
        val edgePaint = Paint().apply { shader = edgeShader }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), edgePaint)

        return output
    }

    private fun drawZoomedPannedBitmap(
        canvas: Canvas,
        src: Bitmap,
        dstW: Int,
        dstH: Int,
        zoom: Float,
        panX: Float,
        panY: Float
    ) {
        val dstAspect = dstW.toFloat() / dstH.toFloat()
        val srcAspect = src.width.toFloat() / src.height.toFloat()

        // Base centerCrop rect
        val baseCropW: Float
        val baseCropH: Float
        if (srcAspect > dstAspect) {
            baseCropH = src.height.toFloat()
            baseCropW = baseCropH * dstAspect
        } else {
            baseCropW = src.width.toFloat()
            baseCropH = baseCropW / dstAspect
        }

        // Apply real zoom
        val clampedZoom = zoom.coerceIn(1.0f, 2.0f)
        val cropW = baseCropW / clampedZoom
        val cropH = baseCropH / clampedZoom

        // Apply pan X & pan Y inside remaining slack
        val maxLeft = (src.width - cropW).coerceAtLeast(0f)
        val maxTop = (src.height - cropH).coerceAtLeast(0f)
        val left = (maxLeft * panX.coerceIn(0f, 1f)).roundToInt()
        val top = (maxTop * panY.coerceIn(0f, 1f)).roundToInt()

        val srcRect = Rect(
            left,
            top,
            (left + cropW).roundToInt().coerceAtMost(src.width),
            (top + cropH).roundToInt().coerceAtMost(src.height)
        )
        val dstRect = RectF(0f, 0f, dstW.toFloat(), dstH.toFloat())
        canvas.drawBitmap(src, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    private fun drawFallbackGradient(canvas: Canvas, width: Int, height: Int) {
        val shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(
                Color.parseColor("#14532D"),
                Color.parseColor("#0B1712"),
                Color.parseColor("#09090B")
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.shader = shader })
    }
}
