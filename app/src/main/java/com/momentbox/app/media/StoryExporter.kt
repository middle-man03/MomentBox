package com.momentbox.app.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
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
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.WidgetConfig
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Renders ultra-sharp 2K 9:16 (1440x2560) editorial story cards for IG Story & WhatsApp Status:
 * - Atmospheric soft-blurred full-bleed photo backdrop with theme-matched tonal veil.
 * - Floating editorial card with soft shadow, film/issue tag, date, Quote ABOVE photo,
 *   full-resolution native photo render (zero blur!), active lyric snippet, and Spotify album + track row.
 */
object StoryExporter {

    private const val STORY_W = 1440
    private const val STORY_H = 2560
    private const val MOMENTS_DIR = "moments"
    private const val RENDER_DIR = "widget_renders"
    private const val SPOTIFY_ART_FILE = "widget_album_art.jpg"

    fun copyPhotoForMoment(context: Context, config: WidgetConfig): String {
        return try {
            val files = PhotoProcessor.resolvePhotoFiles(context, config)
            if (files.isEmpty()) return ""
            val idx = config.activePhotoIndex.coerceIn(0, files.lastIndex)
            val src = File(context.filesDir, files[idx])
            if (!src.exists() || src.length() == 0L) return ""
            val dir = File(context.filesDir, MOMENTS_DIR)
            if (!dir.exists()) dir.mkdirs()
            val name = "moment_${System.currentTimeMillis()}.jpg"
            val dst = File(dir, name)
            src.copyTo(dst, overwrite = true)
            name
        } catch (_: Exception) {
            ""
        }
    }

    fun resolveMomentPhotoFile(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val inMoments = File(File(context.filesDir, MOMENTS_DIR), fileName)
        if (inMoments.exists() && inMoments.length() > 0L) return inMoments
        val inRoot = File(context.filesDir, fileName)
        return if (inRoot.exists() && inRoot.length() > 0L) inRoot else null
    }

    fun deleteMomentPhoto(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        try {
            val f = File(File(context.filesDir, MOMENTS_DIR), fileName)
            if (f.exists()) f.delete()
        } catch (_: Exception) {
        }
    }

    fun renderStoryBitmap(
        context: Context,
        palette: EditorialPalette,
        quote: String,
        songTitle: String,
        songArtist: String,
        lyricLine: String,
        photoFile: File?,
        dynamicAccent: DynamicAccent? = null,
        zoom: Float = 1.0f,
        panX: Float = 0.5f,
        panY: Float = 0.48f
    ): Bitmap {
        val bmp = Bitmap.createBitmap(STORY_W, STORY_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cardBg = opaqueColor(palette.cardHex, palette.isLight)
        val card2Bg = opaqueColor(palette.card2Hex, palette.isLight)
        val borderColor = dynamicAccent?.borderHex ?: palette.borderHex
        val accentColor = dynamicAccent?.accentHex ?: palette.dotActiveHex
        val lyricColor = dynamicAccent?.lyricActiveHex ?: palette.lyricActiveHex
        val textColor = palette.textHex
        val mutedColor = palette.mutedHex

        // Decode photo at FULL native sharpness (up to 3200px, zero premature downscaling!)
        val fullPhoto = photoFile?.takeIf { it.exists() }?.let { decodeFullSharp(it) }

        // 1. Atmospheric Full-Bleed Soft-Blur Backdrop
        if (fullPhoto != null) {
            val blurredBg = createSoftBlurredBackdrop(fullPhoto)
            drawCenterCropHighQuality(
                canvas = canvas,
                src = blurredBg,
                dst = RectF(0f, 0f, STORY_W.toFloat(), STORY_H.toFloat()),
                zoom = 1.08f,
                panX = 0.5f,
                panY = 0.5f
            )
            blurredBg.recycle()

            // Smooth tonal veil so the floating card pops effortlessly
            val veilTop = if (palette.isLight) {
                ColorUtils.setAlphaComponent(cardBg, 195)
            } else {
                ColorUtils.setAlphaComponent(Color.BLACK, 165)
            }
            val veilBottom = if (palette.isLight) {
                ColorUtils.setAlphaComponent(card2Bg, 225)
            } else {
                ColorUtils.setAlphaComponent(cardBg, 225)
            }
            val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, STORY_H.toFloat(),
                    intArrayOf(veilTop, veilBottom),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, STORY_W.toFloat(), STORY_H.toFloat(), veilPaint)
        } else {
            val bgGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, STORY_W.toFloat(), STORY_H.toFloat(),
                    intArrayOf(card2Bg, cardBg, ColorUtils.blendARGB(cardBg, Color.BLACK, if (palette.isLight) 0.06f else 0.35f)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, STORY_W.toFloat(), STORY_H.toFloat(), bgGrad)
        }

        // 2. Floating Editorial Card Container (centered with soft multi-layer shadow)
        val cardLeft = 104f
        val cardRight = STORY_W - 104f
        val cardTop = 270f
        val cardBottom = STORY_H - 285f
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        val cardRadius = 56f

        // Soft ambient drop shadow
        val shadowBaseAlpha = if (palette.isLight) 24 else 62
        for (layer in 4 downTo 1) {
            val spread = layer * 14f
            val yOffset = layer * 12f
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(shadowBaseAlpha / layer, 0, 0, 0)
            }
            canvas.drawRoundRect(
                RectF(cardLeft - spread, cardTop + yOffset - spread * 0.4f, cardRight + spread, cardBottom + yOffset + spread * 0.6f),
                cardRadius + spread * 0.4f,
                cardRadius + spread * 0.4f,
                sp
            )
        }

        // Card fill & delicate hairline border
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardFillPaint)

        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = ColorUtils.setAlphaComponent(borderColor, 210)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardStrokePaint)

        val innerLeft = cardLeft + 68f
        val innerRight = cardRight - 68f
        val innerWidth = innerRight - innerLeft

        // 3. Top Editorial Masthead Row (Film/Issue Tag + Date)
        val mastheadY = cardTop + 92f
        val tagText = when (palette) {
            EditorialPalette.LEICA -> "400TX · 35MM"
            EditorialPalette.LEICA_SILVER -> "● M6 · CHROME"
            EditorialPalette.KINFOLK, EditorialPalette.KINFOLK_CREAM -> "KINFOLK EDITION"
            EditorialPalette.GALLERY, EditorialPalette.LOUVRE_MAT -> "PLATE I"
            EditorialPalette.NOTHING, EditorialPalette.TE_PAPER -> "[01/01]"
            EditorialPalette.VINYL, EditorialPalette.IVORY_VINYL -> "LP · SIDE A"
            else -> palette.displayName.uppercase(Locale.US)
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 27f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText(tagText, innerLeft, mastheadY, tagPaint)

        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()).uppercase(Locale.US)
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 25f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            letterSpacing = 0.08f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(dateStr, innerRight, mastheadY, datePaint)

        // Subtle hairline under masthead
        val hairlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(borderColor, 160)
            strokeWidth = 2f
        }
        canvas.drawLine(innerLeft, mastheadY + 34f, innerRight, mastheadY + 34f, hairlinePaint)

        // 4. Quote ABOVE Photo (Refined Editorial Serif)
        val cleanQuote = quote.trim().removePrefix("“").removeSuffix("”").removeSurrounding("\"")
        val displayQuote = if (cleanQuote.isNotEmpty()) "“$cleanQuote”" else "“hays!”"
        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 46f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val quoteLines = wrapText(displayQuote, quotePaint, innerWidth - 24f, maxLines = 2)
        val quoteTopY = mastheadY + 114f
        var qY = if (quoteLines.size == 1) quoteTopY + 24f else quoteTopY
        for (line in quoteLines) {
            canvas.drawText(line, STORY_W / 2f, qY, quotePaint)
            qY += 60f
        }

        // 5. Razor-Sharp HD Photo Window (4:4.3 editorial proportion, respecting zoom & pan!)
        val photoTop = mastheadY + 228f
        val photoBottom = cardBottom - 430f
        val photoRect = RectF(innerLeft, photoTop, innerRight, photoBottom)
        val photoRadius = 34f

        val clipPath = Path().apply {
            addRoundRect(photoRect, photoRadius, photoRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        if (fullPhoto != null) {
            drawCenterCropHighQuality(
                canvas = canvas,
                src = fullPhoto,
                dst = photoRect,
                zoom = zoom.coerceIn(1.0f, 2.0f),
                panX = panX.coerceIn(0f, 1f),
                panY = panY.coerceIn(0f, 1f)
            )
            fullPhoto.recycle()
        } else {
            val fallbackGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    photoRect.left, photoRect.top, photoRect.right, photoRect.bottom,
                    intArrayOf(card2Bg, borderColor, cardBg),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(photoRect, fallbackGrad)
        }
        canvas.restore()

        // Crisp subtle frame around photo
        val photoBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = ColorUtils.setAlphaComponent(borderColor, 175)
        }
        canvas.drawRoundRect(photoRect, photoRadius, photoRadius, photoBorder)

        // 6. Lyric Snippet (Clean 2-line editorial block below photo)
        val lyricStartY = photoBottom + 86f
        val cleanLyric = lyricLine.trim()
            .removePrefix("♪").trim()
            .ifBlank { if (songTitle.isNotBlank()) songTitle else "Captured with hays!" }

        val lyricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lyricColor
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val lyricLines = wrapText("♪  $cleanLyric", lyricPaint, innerWidth, maxLines = 2)
        var lY = lyricStartY
        for (line in lyricLines) {
            canvas.drawText(line, innerLeft, lY, lyricPaint)
            lY += 54f
        }

        // 7. Sleek Now-Playing Footer inside Card (Mini Spotify Album Art + Track & Artist)
        val footerTop = cardBottom - 186f
        canvas.drawLine(innerLeft, footerTop - 28f, innerRight, footerTop - 28f, hairlinePaint)

        val artSize = 96f
        val artRect = RectF(innerLeft, footerTop + 6f, innerLeft + artSize, footerTop + 6f + artSize)
        val artFile = File(context.filesDir, SPOTIFY_ART_FILE)
        val artBmp = if (songTitle.isNotBlank() && artFile.exists() && artFile.length() > 0L) {
            decodeFullSharp(artFile)
        } else null

        if (artBmp != null) {
            val artClip = Path().apply { addRoundRect(artRect, 20f, 20f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(artClip)
            drawCenterCropHighQuality(canvas, artBmp, artRect, 1f, 0.5f, 0.5f)
            artBmp.recycle()
            canvas.restore()
            canvas.drawRoundRect(artRect, 20f, 20f, photoBorder)
        } else {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = card2Bg }
            canvas.drawRoundRect(artRect, 20f, 20f, badgePaint)
            canvas.drawRoundRect(artRect, 20f, 20f, photoBorder)
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 42f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("♪", artRect.centerX(), artRect.centerY() + 14f, notePaint)
        }

        val trackLeft = artRect.right + 28f
        val trackMaxW = innerRight - trackLeft

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val titleStr = songTitle.ifBlank { "hays! Editorial" }
        val artistStr = songArtist.ifBlank { "Offline Moments" }

        canvas.drawText(ellipsize(titleStr, titlePaint, trackMaxW), trackLeft, artRect.top + 42f, titlePaint)
        canvas.drawText(ellipsize(artistStr, artistPaint, trackMaxW), trackLeft, artRect.top + 82f, artistPaint)

        // 8. Minimalist Signature Watermark below the floating card
        val wmColor = if (palette.isLight) {
            ColorUtils.setAlphaComponent(textColor, 150)
        } else {
            ColorUtils.setAlphaComponent(Color.WHITE, 165)
        }
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = wmColor
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("hays!", STORY_W / 2f, STORY_H - 135f, wmPaint)

        return bmp
    }

    fun shareStoryPng(context: Context, bitmap: Bitmap): Boolean {
        return try {
            val dir = File(context.filesDir, RENDER_DIR)
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, "hays_story_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.fd.sync()
            }
            val uri = FileProvider.getUriForFile(context, PhotoProcessor.FILE_PROVIDER_AUTHORITY, outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan Kartu hays! (9:16)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveStoryToGallery(context: Context, bitmap: Bitmap): Boolean {
        return try {
            val filename = "hays_story_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/hays")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun opaqueColor(argb: Int, isLight: Boolean): Int {
        val alpha = Color.alpha(argb)
        if (alpha >= 245) return argb
        val bg = if (isLight) Color.WHITE else Color.rgb(12, 14, 18)
        val a = alpha / 255f
        val r = (Color.red(argb) * a + Color.red(bg) * (1f - a)).toInt().coerceIn(0, 255)
        val g = (Color.green(argb) * a + Color.green(bg) * (1f - a)).toInt().coerceIn(0, 255)
        val b = (Color.blue(argb) * a + Color.blue(bg) * (1f - a)).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * Decodes full native resolution (up to 3200px, ARGB_8888, unscaled) so exported photos are razor-sharp.
     */
    private fun decodeFullSharp(file: File): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (max(bounds.outWidth / (sample * 2), bounds.outHeight / (sample * 2)) >= 3200) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * High-quality Matrix center-crop supporting user zoom & pan with bilinear filtering.
     */
    private fun drawCenterCropHighQuality(
        canvas: Canvas,
        src: Bitmap,
        dst: RectF,
        zoom: Float,
        panX: Float,
        panY: Float
    ) {
        val dstW = dst.width()
        val dstH = dst.height()
        val baseScale = max(dstW / src.width.toFloat(), dstH / src.height.toFloat())
        val finalScale = baseScale * zoom.coerceIn(1.0f, 2.0f)
        val scaledW = src.width * finalScale
        val scaledH = src.height * finalScale
        val extraW = (scaledW - dstW).coerceAtLeast(0f)
        val extraH = (scaledH - dstH).coerceAtLeast(0f)
        val dx = dst.left - extraW * panX.coerceIn(0f, 1f)
        val dy = dst.top - extraH * panY.coerceIn(0f, 1f)

        val matrix = Matrix().apply {
            setScale(finalScale, finalScale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(src, matrix, paint)
    }

    /**
     * Creates a silky smooth blurred backdrop from a tiny downscaled copy of the photo (<4ms).
     */
    private fun createSoftBlurredBackdrop(src: Bitmap): Bitmap {
        val w = 72
        val h = 128
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val radius = 6
        repeat(3) {
            // Horizontal pass
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var rSum = 0; var gSum = 0; var bSum = 0; var count = 0
                    val x0 = max(0, x - radius)
                    val x1 = min(w - 1, x + radius)
                    for (kx in x0..x1) {
                        val c = pixels[row + kx]
                        rSum += Color.red(c)
                        gSum += Color.green(c)
                        bSum += Color.blue(c)
                        count++
                    }
                    temp[row + x] = Color.rgb(rSum / count, gSum / count, bSum / count)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var rSum = 0; var gSum = 0; var bSum = 0; var count = 0
                    val y0 = max(0, y - radius)
                    val y1 = min(h - 1, y + radius)
                    for (ky in y0..y1) {
                        val c = temp[ky * w + x]
                        rSum += Color.red(c)
                        gSum += Color.green(c)
                        bSum += Color.blue(c)
                        count++
                    }
                    pixels[y * w + x] = Color.rgb(rSum / count, gSum / count, bSum / count)
                }
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== src) small.recycle()
        return out
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = ArrayList<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
                if (lines.size >= maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(ellipsize(current.toString(), paint, maxWidth))
        }
        return lines
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "…"
    }
}
