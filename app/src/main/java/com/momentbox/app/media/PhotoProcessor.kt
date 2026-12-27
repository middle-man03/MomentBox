package com.momentbox.app.media

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.ThemeArchetype
import com.momentbox.app.data.WidgetConfig
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * True 1.5K HD Retina Photo Pipeline for Xiaomi 15T Pro (1220px wide, 446 ppi):
 * - Preserves up to 2560px source resolution in full 32-bit ARGB_8888 with EXIF rotation correction
 *   and near-lossless 96% JPEG encoding.
 * - Renders widget output at full 1280px 32-bit ARGB_8888 and delivers it to RemoteViews via
 *   FileProvider content:// URI (~140 bytes over Binder IPC -> zero 1MB Binder bottleneck, zero blur!).
 * - Also renders the authentic Vinyl Sleeve + Grooved Record composite for Vinyl themes (03 & 13).
 */
object PhotoProcessor {
    const val FILE_PROVIDER_AUTHORITY = "com.momentbox.app.fileprovider"
    const val LEGACY_SOURCE_FILE = "widget_source_photo.jpg"
    private const val ART_FILE = "widget_album_art.jpg"
    private const val RENDER_DIR = "widget_renders"

    // 2560px source keeps >5.6x more pixels than the old 1080px cap so 1.5x-2.0x zoom stays razor-sharp!
    private const val MAX_SOURCE_DIM = 2560
    const val MAX_PHOTOS = 8

    // Full 1.5K native widget render dimensions (matches Xiaomi 15T Pro 1220px physical screen width!)
    const val HD_WIDGET_W = 1280
    const val HD_WIDGET_H = 680
    const val HD_GLASS_W = 1280
    const val HD_GLASS_H = 860
    const val HD_VINYL_W = 760
    const val HD_VINYL_H = 640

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
            if (saveUriToFileHd(context, uri, targetName)) {
                current.add(targetName)
            }
        }
        return current.distinct().take(MAX_PHOTOS)
    }

    fun deletePhotoFile(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        val f = File(context.filesDir, fileName)
        if (f.exists()) f.delete()
    }

    private fun saveUriToFileHd(context: Context, uri: Uri, fileName: String): Boolean {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false
            if (rawBytes.isEmpty()) return false

            val exifOrientation = try {
                ExifInterface(ByteArrayInputStream(rawBytes))
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            // Only subsample by powers of 2 while the NEXT halved dimension is still >= MAX_SOURCE_DIM!
            // Never subsample below 2560px!
            var sampleSize = 1
            while (max(bounds.outWidth / (sampleSize * 2), bounds.outHeight / (sampleSize * 2)) >= MAX_SOURCE_DIM) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val rawDecoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return false

            val oriented = applyExifOrientation(rawDecoded, exifOrientation)
            if (oriented !== rawDecoded) rawDecoded.recycle()

            val maxDim = max(oriented.width, oriented.height)
            val finalBitmap = if (maxDim > MAX_SOURCE_DIM) {
                val ratio = MAX_SOURCE_DIM.toFloat() / maxDim.toFloat()
                val targetW = (oriented.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (oriented.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
                    if (it !== oriented) oriented.recycle()
                }
            } else {
                oriented
            }

            val outFile = File(context.filesDir, fileName)
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 96, fos)
                fos.fd.sync()
            }
            finalBitmap.recycle()
            outFile.exists() && outFile.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return src
        }
        return try {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        } catch (_: Exception) {
            src
        }
    }

    fun loadThumbnail(context: Context, fileName: String, targetDim: Int = 260): Bitmap? {
        val file = File(context.filesDir, fileName)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (max(bounds.outWidth / (sample * 2), bounds.outHeight / (sample * 2)) >= targetDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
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
            val scaled = Bitmap.createScaledBitmap(bitmap, 160, 160, true)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
        } catch (_: Exception) {
        }
    }

    /**
     * Produces a FileProvider content:// URI pointing to a cached 1280px 32-bit ARGB_8888 HD render
     * (or 760x640 transparent PNG for Vinyl Sleeve Split themes), granting read access to all
     * home screen launchers. When unchanged (e.g. during lyric ticks), returns the existing URI in <1ms!
     */
    @Synchronized
    fun renderWidgetPhotoUri(context: Context, config: WidgetConfig): Uri? {
        return try {
            val dir = File(context.filesDir, RENDER_DIR)
            if (!dir.exists()) dir.mkdirs()

            val files = resolvePhotoFiles(context, config)
            val totalPhotos = files.size
            val activeIdx = if (totalPhotos > 0) config.activePhotoIndex.coerceIn(0, totalPhotos - 1) else 0
            val activeName = files.getOrNull(activeIdx).orEmpty()
            val activeFile = if (activeName.isNotEmpty()) File(context.filesDir, activeName) else null
            val mtime = if (activeFile != null && activeFile.exists()) activeFile.lastModified() else 0L
            val fsize = if (activeFile != null && activeFile.exists()) activeFile.length() else 0L

            val isVinyl = config.palette.archetype == ThemeArchetype.VINYL_SPLIT
            val isGlass = config.palette.archetype == ThemeArchetype.SMOKE_GLASS
            val targetW = when {
                isVinyl -> HD_VINYL_W
                isGlass -> HD_GLASS_W
                else -> HD_WIDGET_W
            }
            val targetH = when {
                isVinyl -> HD_VINYL_H
                isGlass -> HD_GLASS_H
                else -> HD_WIDGET_H
            }

            val rawKey = "v104|${config.palette.id}|$targetW|$targetH|$activeName|$mtime|$fsize|$totalPhotos|${config.zoom}|${config.panX}|${config.panY}|${config.dimPercent}"
            val digest = MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray(Charsets.UTF_8))
            val hash = digest.joinToString("") { "%02x".format(it) }.take(20)
            val ext = if (isVinyl) "png" else "jpg"
            val outFile = File(dir, "hd_${hash}.$ext")

            if (!outFile.exists() || outFile.length() == 0L) {
                val bmp = if (isVinyl) {
                    renderVinylCompositeBitmap(context, config, targetW, targetH)
                } else {
                    renderEditorialPhoto(context, config, targetW, targetH)
                }
                val tmpFile = File(dir, "tmp_${hash}.$ext")
                FileOutputStream(tmpFile).use { fos ->
                    if (isVinyl) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    } else {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 96, fos)
                    }
                    fos.fd.sync()
                }
                bmp.recycle()
                tmpFile.renameTo(outFile)
                pruneOldRenders(dir, keepNewest = 12)
            }

            val uri = FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, outFile)
            val uriStr = uri.toString()
            if (grantedUris.add(uriStr)) {
                grantReadToLaunchers(context, uri)
                if (grantedUris.size > 24) {
                    grantedUris.clear()
                    grantedUris.add(uriStr)
                }
            }
            uri
        } catch (_: Exception) {
            null
        }
    }

    private val grantedUris: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    private fun pruneOldRenders(dir: File, keepNewest: Int) {
        val list = dir.listFiles { f -> f.isFile && f.name.startsWith("hd_") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (list.size > keepNewest) {
            list.drop(keepNewest).forEach { it.delete() }
        }
    }

    private fun grantReadToLaunchers(context: Context, uri: Uri) {
        val packages = LinkedHashSet<String>().apply {
            add("com.miui.home")
            add("com.mi.android.globallauncher")
            add("com.android.systemui")
        }
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = context.packageManager.queryIntentActivities(
                homeIntent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            for (info in resolved) {
                info.activityInfo?.packageName?.let { packages.add(it) }
            }
        } catch (_: Exception) {
        }

        for (pkg in packages) {
            try {
                context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Renders full 32-bit ARGB_8888 high-definition photo for both in-app Studio preview
     * (1080x570) and widget FileProvider output (1280x680 / 1280x860).
     */
    fun renderEditorialPhoto(
        context: Context,
        config: WidgetConfig,
        width: Int = 1080,
        height: Int = 570
    ): Bitmap {
        val safeW = width.coerceIn(320, 1440)
        val safeH = height.coerceIn(180, 1000)
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val files = resolvePhotoFiles(context, config)
        val totalPhotos = files.size
        val activeIdx = if (totalPhotos > 0) config.activePhotoIndex.coerceIn(0, totalPhotos - 1) else 0
        val activeFile = files.getOrNull(activeIdx)?.let { File(context.filesDir, it) }

        if (activeFile != null && activeFile.exists()) {
            val decodeOpts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val src = BitmapFactory.decodeFile(activeFile.absolutePath, decodeOpts)
            if (src != null) {
                drawZoomedPannedBitmap(canvas, src, safeW, safeH, config.zoom, config.panX, config.panY)
                src.recycle()
            } else {
                drawFallbackGradient(canvas, safeW, safeH, config.palette)
            }
        } else {
            drawFallbackGradient(canvas, safeW, safeH, config.palette)
        }

        // User-controlled dim scrim (defaults to very light 4% so photo stays crisp & vivid!)
        if (config.dimPercent > 0) {
            val flatAlpha = ((config.dimPercent / 100f) * 0.55f * 255f).roundToInt().coerceIn(0, 180)
            canvas.drawRect(
                0f, 0f, safeW.toFloat(), safeH.toFloat(),
                Paint().apply { color = Color.argb(flatAlpha, 0, 0, 0) }
            )
        }

        // Subtle Leica / Museum inner frame border accent on 02, 12, 05, 15
        when (config.palette) {
            EditorialPalette.LEICA, EditorialPalette.LEICA_SILVER -> {
                val inset = safeW * 0.018f
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (safeW * 0.0022f).coerceAtLeast(1.8f)
                    color = if (config.palette == EditorialPalette.LEICA) {
                        Color.argb(72, 200, 169, 110)
                    } else {
                        Color.argb(95, 255, 255, 255)
                    }
                }
                val r = safeW * 0.01f
                canvas.drawRoundRect(
                    RectF(inset, inset, safeW - inset, safeH - inset),
                    r, r, strokePaint
                )
            }
            else -> Unit
        }

        if (totalPhotos >= 2 && config.palette.archetype != ThemeArchetype.SMOKE_GLASS) {
            val gradH = safeH * 0.20f
            val bottomShader = LinearGradient(
                0f, safeH - gradH, 0f, safeH.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(105, 0, 0, 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                0f, safeH - gradH, safeW.toFloat(), safeH.toFloat(),
                Paint().apply { shader = bottomShader }
            )
        }

        return output
    }

    /**
     * Renders the 1.5K HD Square Photo Sleeve + Peeking Grooved Vinyl Disc composite
     * for 03 · Vinyl Sleeve Split and 13 · Ivory Vinyl Sleeve.
     */
    fun renderVinylCompositeBitmap(
        context: Context,
        config: WidgetConfig,
        width: Int = HD_VINYL_W,
        height: Int = HD_VINYL_H
    ): Bitmap {
        val w = width.coerceIn(320, 900)
        val h = height.coerceIn(280, 800)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // 1. Peeking Vinyl Record Disc on the right
        val discRadius = h * 0.39f
        val discCx = w - discRadius - (w * 0.02f)
        val discCy = h * 0.5f

        val discBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#121215")
        }
        canvas.drawCircle(discCx, discCy, discRadius, discBasePaint)

        // Concentric vinyl micro-grooves
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.003f).coerceAtLeast(1.5f)
            color = Color.argb(46, 255, 255, 255)
        }
        var gr = discRadius * 0.42f
        while (gr < discRadius * 0.95f) {
            canvas.drawCircle(discCx, discCy, gr, groovePaint)
            gr += discRadius * 0.075f
        }

        // Vinyl center label + spindle hole
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.palette.isLight) Color.parseColor("#F5EFE4") else Color.parseColor("#C4B5FD")
        }
        canvas.drawCircle(discCx, discCy, discRadius * 0.30f, labelPaint)
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111114")
        }
        canvas.drawCircle(discCx, discCy, discRadius * 0.065f, holePaint)

        // 2. Front Rounded Photo Sleeve on the left (covering left half of vinyl disc)
        val sleeveMarginY = h * 0.04f
        val sleeveW = w * 0.78f
        val sleeveRect = RectF(0f, sleeveMarginY, sleeveW, h - sleeveMarginY)
        val cornerR = w * 0.065f

        // Subtle shadow cast by sleeve onto vinyl disc
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 0, 0, 0)
        }
        canvas.drawRoundRect(
            RectF(sleeveRect.left + w * 0.02f, sleeveRect.top + h * 0.01f, sleeveRect.right + w * 0.025f, sleeveRect.bottom + h * 0.01f),
            cornerR, cornerR, shadowPaint
        )

        val photoBmp = renderEditorialPhoto(
            context,
            config,
            width = sleeveRect.width().roundToInt().coerceAtLeast(200),
            height = sleeveRect.height().roundToInt().coerceAtLeast(200)
        )
        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(sleeveRect, cornerR, cornerR, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(
            photoBmp,
            null,
            sleeveRect,
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
        canvas.restore()
        photoBmp.recycle()

        // Crisp sleeve border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.004f).coerceAtLeast(2f)
            color = if (config.palette.isLight) Color.argb(40, 0, 0, 0) else Color.argb(55, 255, 255, 255)
        }
        canvas.drawRoundRect(sleeveRect, cornerR, cornerR, borderPaint)

        return out
    }

    fun renderDotsStrip(count: Int, activeIdx: Int, activeColor: Int, square: Boolean = false): Bitmap {
        val safeCount = count.coerceIn(2, MAX_PHOTOS)
        val safeActive = activeIdx.coerceIn(0, safeCount - 1)
        val dotH = 16f
        val activeW = 38f
        val idleW = 16f
        val gap = 11f
        val totalW = (activeW + (safeCount - 1) * idleW + (safeCount - 1) * gap).roundToInt().coerceAtLeast(44)
        val bmp = Bitmap.createBitmap(totalW, dotH.roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = if (square) 3.5f else dotH / 2f
        var x = 0f
        for (i in 0 until safeCount) {
            val w = if (i == safeActive) activeW else idleW
            paint.color = if (i == safeActive) activeColor else Color.argb(120, 255, 255, 255)
            canvas.drawRoundRect(RectF(x, 0f, x + w, dotH), radius, radius, paint)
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
            min(src.width, (left + cropW).roundToInt().coerceAtLeast(left + 1)),
            min(src.height, (top + cropH).roundToInt().coerceAtLeast(top + 1))
        )
        val dstRect = RectF(0f, 0f, dstW.toFloat(), dstH.toFloat())
        canvas.drawBitmap(
            src,
            srcRect,
            dstRect,
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
    }

    private fun drawFallbackGradient(
        canvas: Canvas,
        width: Int,
        height: Int,
        palette: EditorialPalette
    ) {
        val topColor = if (palette.isLight) Color.parseColor("#334155") else Color.parseColor("#1E3A5F")
        val midColor = if (palette.isLight) Color.parseColor("#1E293B") else palette.cardHex
        val shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(topColor, midColor, Color.parseColor("#09090B")),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { this.shader = shader })
    }
}
