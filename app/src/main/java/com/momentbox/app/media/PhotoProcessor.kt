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
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.WidgetConfig
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bulletproof offline multi-photo storage with disk auto-discovery fallback,
 * in-memory RGB_565 widget bitmap cache (~284KB — 67% below Binder limits, zero disk re-reads
 * during lyric updates), real zoom/pan crop, and pill-dot indicators.
 */
object PhotoProcessor {
    const val LEGACY_SOURCE_FILE = "widget_source_photo.jpg"
    private const val ART_FILE = "widget_album_art.jpg"
    private const val MAX_SOURCE_DIM = 1080
    const val MAX_PHOTOS = 8
    const val WIDGET_PHOTO_W = 520
    const val WIDGET_PHOTO_H = 274

    @Volatile
    private var cachedWidgetPhotoKey: String? = null

    @Volatile
    private var cachedWidgetPhotoBitmap: Bitmap? = null

    /**
     * Resolves valid saved photo filenames. Even if DataStore is temporarily empty due to
     * an Activity recreation race, automatically recovers any saved widget_photo_*.jpg on disk!
     */
    fun resolvePhotoFiles(context: Context, config: WidgetConfig): List<String> {
        val valid = config.photoFiles.filter { File(context.filesDir, it).exists() }
        if (valid.isNotEmpty()) return valid

        val discovered = context.filesDir
            .listFiles { f -> f.isFile && f.name.startsWith("widget_photo_") && f.name.endsWith(".jpg") && f.length() > 0L }
            ?.sortedBy { it.name }
            ?.map { it.name }
            .orEmpty()
        if (discovered.isNotEmpty()) return discovered.take(MAX_PHOTOS)

        val legacy = File(context.filesDir, LEGACY_SOURCE_FILE)
        return if (legacy.exists() && legacy.length() > 0L) listOf(LEGACY_SOURCE_FILE) else emptyList()
    }

    fun addPhotos(
        context: Context,
        uris: List<Uri>,
        existingFiles: List<String>
    ): List<String> {
        val current = existingFiles.filter { File(context.filesDir, it).exists() }.toMutableList()
        if (current.isEmpty()) {
            val onDisk = context.filesDir
                .listFiles { f -> f.isFile && f.name.startsWith("widget_photo_") && f.name.endsWith(".jpg") && f.length() > 0L }
                ?.sortedBy { it.name }
                ?.map { it.name }
                .orEmpty()
            current.addAll(onDisk)
        }
        if (current.isEmpty()) {
            val legacy = File(context.filesDir, LEGACY_SOURCE_FILE)
            if (legacy.exists() && legacy.length() > 0L) current.add(LEGACY_SOURCE_FILE)
        }

        val stamp = System.currentTimeMillis()
        for ((idx, uri) in uris.withIndex()) {
            if (current.size >= MAX_PHOTOS) break
            val targetName = "widget_photo_${stamp}_$idx.jpg"
            if (saveUriToFile(context, uri, targetName)) {
                current.add(targetName)
            }
        }
        invalidateCache()
        return current.distinct().take(MAX_PHOTOS)
    }

    fun deletePhotoFile(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        val f = File(context.filesDir, fileName)
        if (f.exists()) f.delete()
        invalidateCache()
    }

    fun invalidateCache() {
        cachedWidgetPhotoKey = null
        cachedWidgetPhotoBitmap = null
    }

    private fun saveUriToFile(context: Context, uri: Uri, fileName: String): Boolean {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false
            if (rawBytes.isEmpty()) return false

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_SOURCE_DIM) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: return false

            val outFile = File(context.filesDir, fileName)
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                fos.fd.sync()
            }
            decoded.recycle()
            outFile.exists() && outFile.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    fun loadThumbnail(context: Context, fileName: String, targetDim: Int = 180): Bitmap? {
        val file = File(context.filesDir, fileName)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > targetDim * 2) {
                sample *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) {
            null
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
            // Keep widget resilient
        }
    }

    /**
     * Renders the widget photo using RGB_565 (~284KB) and caches it in memory when unchanged,
     * so every full RemoteViews update includes the photo with zero disk overhead and never
     * hits Binder size limits or HyperOS partial-update bitmap wipes.
     */
    @Synchronized
    fun renderEditorialPhoto(
        context: Context,
        config: WidgetConfig,
        width: Int = WIDGET_PHOTO_W,
        height: Int = WIDGET_PHOTO_H,
        useCache: Boolean = true
    ): Bitmap {
        val safeW = width.coerceIn(240, 640)
        val safeH = height.coerceIn(140, 360)

        val files = resolvePhotoFiles(context, config)
        val totalPhotos = files.size
        val activeIdx = if (totalPhotos > 0) config.activePhotoIndex.coerceIn(0, totalPhotos - 1) else 0
        val activeFileName = files.getOrNull(activeIdx).orEmpty()
        val activeFile = if (activeFileName.isNotEmpty()) File(context.filesDir, activeFileName) else null
        val fileMtime = if (activeFile != null && activeFile.exists()) activeFile.lastModified() else 0L

        val cacheKey = "$safeW|$safeH|$activeFileName|$fileMtime|$totalPhotos|${config.zoom}|${config.panX}|${config.panY}|${config.dimPercent}|${config.palette.id}"
        if (useCache && cacheKey == cachedWidgetPhotoKey) {
            cachedWidgetPhotoBitmap?.takeIf { !it.isRecycled }?.let { return it }
        }

        // RGB_565 uses 2 bytes/pixel instead of 4 (~284KB at 520x274) — fast & Binder-safe
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.RGB_565)
        val canvas = Canvas(output)

        if (activeFile != null && activeFile.exists()) {
            val src = BitmapFactory.decodeFile(activeFile.absolutePath)
            if (src != null) {
                drawZoomedPannedBitmap(canvas, src, safeW, safeH, config.zoom, config.panX, config.panY)
                src.recycle()
            } else {
                drawFallbackGradient(canvas, safeW, safeH, config.palette)
            }
        } else {
            drawFallbackGradient(canvas, safeW, safeH, config.palette)
        }

        if (config.dimPercent > 0) {
            val flatAlpha = ((config.dimPercent / 100f) * 0.55f * 255f).roundToInt().coerceIn(0, 180)
            val flatPaint = Paint().apply { color = Color.argb(flatAlpha, 0, 0, 0) }
            canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), flatPaint)
        }

        if (totalPhotos >= 2) {
            val gradH = safeH * 0.22f
            val bottomShader = LinearGradient(
                0f,
                safeH - gradH,
                0f,
                safeH.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(115, 0, 0, 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                0f,
                safeH - gradH,
                safeW.toFloat(),
                safeH.toFloat(),
                Paint().apply { shader = bottomShader }
            )
        }

        if (useCache) {
            cachedWidgetPhotoKey = cacheKey
            cachedWidgetPhotoBitmap = output
        }
        return output
    }

    fun renderDotsStrip(count: Int, activeIdx: Int, activeColor: Int): Bitmap {
        val safeCount = count.coerceIn(2, MAX_PHOTOS)
        val safeActive = activeIdx.coerceIn(0, safeCount - 1)
        val dotH = 14f
        val activeW = 34f
        val idleW = 14f
        val gap = 10f
        val totalW = (activeW + (safeCount - 1) * idleW + (safeCount - 1) * gap).roundToInt().coerceAtLeast(40)
        val bmp = Bitmap.createBitmap(totalW, dotH.roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var x = 0f
        for (i in 0 until safeCount) {
            val w = if (i == safeActive) activeW else idleW
            paint.color = if (i == safeActive) activeColor else Color.argb(115, 255, 255, 255)
            canvas.drawRoundRect(RectF(x, 0f, x + w, dotH), dotH / 2f, dotH / 2f, paint)
            x += w + gap
        }
        return bmp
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

        val baseCropW: Float
        val baseCropH: Float
        if (srcAspect > dstAspect) {
            baseCropH = src.height.toFloat()
            baseCropW = baseCropH * dstAspect
        } else {
            baseCropW = src.width.toFloat()
            baseCropH = baseCropW / dstAspect
        }

        val clampedZoom = zoom.coerceIn(1.0f, 2.0f)
        val cropW = baseCropW / clampedZoom
        val cropH = baseCropH / clampedZoom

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
        canvas.drawBitmap(
            src,
            srcRect,
            dstRect,
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        )
    }

    private fun drawFallbackGradient(
        canvas: Canvas,
        width: Int,
        height: Int,
        palette: EditorialPalette
    ) {
        val topColor = when (palette) {
            EditorialPalette.NAVY -> Color.parseColor("#1E3A5F")
            EditorialPalette.FOREST -> Color.parseColor("#14532D")
            EditorialPalette.SLATE -> Color.parseColor("#27272A")
            EditorialPalette.ESPRESSO -> Color.parseColor("#3E2C22")
        }
        val shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(topColor, palette.cardHex, Color.parseColor("#09090B")),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.shader = shader })
    }
}
