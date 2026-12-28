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
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.momentbox.app.data.WidgetConfig
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class ExportTemplate(val id: Int, val code: String, val label: String) {
    POETIC_SKY(1, "01", "Poetic Sky"),
    CINEMA_SUB(2, "02", "Cinema Sub"),
    LITERATURE_PAGE(3, "03", "Literature Page"),
    DUSK_WHISPER(4, "04", "Dusk Whisper"),
    SOFT_BLUR_AIR(5, "05", "Soft Blur Air"),
    QUIET_JOURNAL(6, "06", "Quiet Journal"),
    LYRIC_CENTER(7, "07", "Lyric Center"),
    EDITORIAL_SPLIT(8, "08", "Editorial Split"),
    AIRY_POLAROID(9, "09", "Airy Polaroid"),
    BOOK_EXCERPT(10, "10", "Book Excerpt")
}

enum class ExportFont(val id: String, val label: String) {
    LITERATURE("lit", "Literature"),
    LITERATURE_ITALIC("lit_it", "Literature Italic"),
    TYPEWRITER("typewriter", "Typewriter"),
    MODERN_SANS("sans", "Modern Sans"),
    EDITORIAL_BOLD("editorial", "Editorial Bold"),
    HANDWRITING("script", "Handwriting")
}

enum class ExportQuotePos(val label: String) {
    TOP("Atas"),
    BOTTOM("Bawah"),
    HIDE("Sembunyi")
}

enum class ExportFrameTone(val label: String, val bg: Int, val card: Int, val text: Int, val muted: Int, val isLight: Boolean) {
    PAPER("Kertas", 0xFFF7F4EE.toInt(), 0xFFFFFFFF.toInt(), 0xFF1C1917.toInt(), 0xFF78716C.toInt(), true),
    DARK("Gelap", 0xFF0E0E10.toInt(), 0xFF17171A.toInt(), 0xFFF4F2EE.toInt(), 0xFF9A9790.toInt(), false),
    DUSK("Senja", 0xFF1B181C.toInt(), 0xFF252026.toInt(), 0xFFF7EFEA.toInt(), 0xFFB8A8B0.toInt(), false)
}

enum class ExportTextColor(val label: String, val hex: Int, val subHex: Int) {
    WHITE("Putih", 0xFFFFFFFF.toInt(), 0xC7FFFFFF.toInt()),
    CREAM("Krem Senja", 0xFFFDF4E3.toInt(), 0xC7FDF4E3.toInt()),
    BLUSH("Pastel Awan", 0xFFFDE2E4.toInt(), 0xC7FDE2E4.toInt()),
    INK("Tinta Gelap", 0xFF18181B.toInt(), 0xAD18181B.toInt())
}

data class ExportStyleConfig(
    val template: ExportTemplate = ExportTemplate.POETIC_SKY,
    val font: ExportFont = ExportFont.LITERATURE,
    val textScale: Float = 1.0f,
    val dimAlpha: Float = 0.25f,
    val quotePos: ExportQuotePos = ExportQuotePos.TOP,
    val frameTone: ExportFrameTone = ExportFrameTone.PAPER,
    val textColor: ExportTextColor = ExportTextColor.CREAM,
    val quote: String = "Lari sebentar, pulang waras.",
    val lyric: String = "",
    val songTitle: String = "",
    val songArtist: String = "",
    val customDate: String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()),
    val showDate: Boolean = true,
    val showLyric: Boolean = true,
    val showSong: Boolean = true
)

/**
 * Renders 100% watermark-free 9:16 aesthetic story cards (1440x2560 2K PNG for export,
 * 540x960 for snappy live preview) across 10 curated minimalist/literary/cinematic templates
 * and 6 font styles including IG Story Literature & Literature Italic.
 */
object StoryExporter {

    private const val EXPORT_W = 1440
    private const val EXPORT_H = 2560
    private const val PREVIEW_W = 540
    private const val PREVIEW_H = 960
    private const val MOMENTS_DIR = "moments"
    private const val RENDER_DIR = "widget_renders"

    @Volatile
    private var fontCache: Map<ExportFont, Typeface> = emptyMap()

    fun ensureFontsLoaded(context: Context) {
        if (fontCache.size == ExportFont.entries.size) return
        val assets = context.applicationContext.assets
        fun loadAsset(fileName: String, variation: String?, fallback: Typeface): Typeface {
            return try {
                val path = "fonts/$fileName"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && variation != null) {
                    Typeface.Builder(assets, path)
                        .setFontVariationSettings(variation)
                        .build() ?: Typeface.createFromAsset(assets, path)
                } else {
                    Typeface.createFromAsset(assets, path)
                }
            } catch (_: Throwable) {
                fallback
            }
        }
        fontCache = mapOf(
            ExportFont.LITERATURE to loadAsset("literature_regular.ttf", "'wght' 400", Typeface.create(Typeface.SERIF, Typeface.NORMAL)),
            ExportFont.LITERATURE_ITALIC to loadAsset("literature_italic.ttf", "'wght' 400", Typeface.create(Typeface.SERIF, Typeface.ITALIC)),
            ExportFont.TYPEWRITER to loadAsset("typewriter_regular.ttf", null, Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)),
            ExportFont.MODERN_SANS to loadAsset("modern_sans.ttf", "'wght' 500", Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)),
            ExportFont.EDITORIAL_BOLD to loadAsset("editorial_bold.ttf", "'wght' 700", Typeface.create(Typeface.SERIF, Typeface.BOLD)),
            ExportFont.HANDWRITING to loadAsset("handwriting.ttf", "'wght' 500", Typeface.create("cursive", Typeface.ITALIC))
        )
    }

    fun defaultDateString(): String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())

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

    fun decodePhotoFromUri(context: Context, uri: Uri, maxDim: Int = 3200): Bitmap? {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (raw.isEmpty()) return null
            val orient = try {
                ExifInterface(ByteArrayInputStream(raw))
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
            var sample = 1
            while (max(bounds.outWidth / (sample * 2), bounds.outHeight / (sample * 2)) >= maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return null
            applyExif(decoded, orient)
        } catch (_: Exception) {
            null
        }
    }

    fun decodePhotoFromFile(file: File?, maxDim: Int = 3200): Bitmap? {
        if (file == null || !file.exists() || file.length() == 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (max(bounds.outWidth / (sample * 2), bounds.outHeight / (sample * 2)) >= maxDim) {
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

    fun renderStoryBitmap(
        style: ExportStyleConfig,
        sourcePhoto: Bitmap?,
        previewMode: Boolean = false
    ): Bitmap {
        val w = if (previewMode) PREVIEW_W else EXPORT_W
        val h = if (previewMode) PREVIEW_H else EXPORT_H
        val s = w / 720f // Base coordinate space is 720x1280 matching the mockup 1:1!

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(s, s)

        val W = 720f
        val H = 1280f
        val fp = style.frameTone
        val tc = style.textColor
        val dateStr = style.customDate.trim()
        val qText = style.quote.trim()
        val lText = style.lyric.trim()
        val sText = buildSongLine(style.songTitle, style.songArtist)
        val scale = style.textScale.coerceIn(0.75f, 1.35f)
        val dim = style.dimAlpha.coerceIn(0f, 0.70f)

        when (style.template) {
            ExportTemplate.POETIC_SKY -> {
                drawPhotoRect(canvas, sourcePhoto, 0f, 0f, W, H, 0f)
                if (dim > 0f) {
                    canvas.drawRect(0f, 0f, W, H, Paint().apply { color = Color.argb((dim * 0.7f * 255).toInt(), 0, 0, 0) })
                }
                drawVerticalGradient(canvas, 0f, 0f, W, 340f, Color.argb(92, 0, 0, 0), Color.TRANSPARENT)
                drawVerticalGradient(canvas, 0f, H - 420f, W, H, Color.TRANSPARENT, Color.argb(175, 0, 0, 0))

                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 18f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), W / 2f, 118f, 24f * scale, p)
                }
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 34f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 130f, 4), W / 2f, 196f, 44f * scale, p)
                }
                var botY = H - 110f
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 19f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, botY, 24f * scale, p)
                    botY -= 58f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 27f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    val lines = wrapMultiline(p, lText, W - 130f, 4)
                    val lh = 36f * scale
                    drawLines(canvas, lines, W / 2f, botY - (lines.size - 1) * lh, lh, p)
                    botY -= lines.size * lh + 32f
                }
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, tc.subHex, Paint.Align.CENTER, shadow = true)
                    val lines = wrapMultiline(p, qText, W - 140f, 3)
                    val lh = 32f * scale
                    drawLines(canvas, lines, W / 2f, botY - (lines.size - 1) * lh, lh, p)
                }
            }

            ExportTemplate.CINEMA_SUB -> {
                drawPhotoRect(canvas, sourcePhoto, 0f, 0f, W, H, 0f)
                if (dim > 0f) {
                    canvas.drawRect(0f, 0f, W, H, Paint().apply { color = Color.argb((dim * 0.75f * 255).toInt(), 0, 0, 0) })
                }
                drawVerticalGradient(canvas, 0f, H - 460f, W, H, Color.TRANSPARENT, Color.argb(198, 0, 0, 0))

                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(ExportFont.TYPEWRITER, 15f * scale, tc.subHex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, listOf(dateStr.uppercase(Locale.US)), W / 2f, 98f, 20f * scale, p)
                }
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 28f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 140f, 3), W / 2f, 165f, 38f * scale, p)
                }
                var y = H - 100f
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 18f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, y, 22f * scale, p)
                    y -= 62f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 29f * scale, 0xFFFFF7D6.toInt(), Paint.Align.CENTER, shadow = true, forceItalic = true)
                    val lines = wrapMultiline(p, lText, W - 120f, 4)
                    val lh = 39f * scale
                    drawLines(canvas, lines, W / 2f, y - (lines.size - 1) * lh, lh, p)
                    y -= lines.size * lh + 28f
                }
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    val lines = wrapMultiline(p, qText, W - 140f, 3)
                    val lh = 32f * scale
                    drawLines(canvas, lines, W / 2f, y - (lines.size - 1) * lh, lh, p)
                }
            }

            ExportTemplate.LITERATURE_PAGE -> {
                canvas.drawColor(fp.bg)
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 17f * scale, fp.muted, Paint.Align.CENTER, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), W / 2f, 118f, 22f * scale, p)
                }
                val photoY = if (style.quotePos == ExportQuotePos.TOP) 286f else 190f
                val photoW = W - 148f
                val photoH = 650f
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 30f * scale, fp.text, Paint.Align.CENTER)
                    drawLines(canvas, wrapMultiline(p, qText, W - 150f, 3), W / 2f, 198f, 39f * scale, p)
                }
                drawPhotoRect(canvas, sourcePhoto, 74f, photoY, photoW, photoH, 8f)
                var y = photoY + photoH + 64f
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 28f * scale, fp.text, Paint.Align.CENTER)
                    y += drawLines(canvas, wrapMultiline(p, qText, W - 150f, 3), W / 2f, y, 36f * scale, p) + 18f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 25f * scale, fp.text, Paint.Align.CENTER)
                    y += drawLines(canvas, wrapMultiline(p, lText, W - 150f, 4), W / 2f, y, 34f * scale, p) + 22f
                }
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 18f * scale, fp.muted, Paint.Align.CENTER, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, min(y + 10f, H - 72f), 22f * scale, p)
                }
            }

            ExportTemplate.DUSK_WHISPER -> {
                drawPhotoRect(canvas, sourcePhoto, 0f, 0f, W, H, 0f)
                if (dim > 0f) {
                    canvas.drawRect(0f, 0f, W, H, Paint().apply { color = Color.argb((dim * 0.7f * 255).toInt(), 0, 0, 0) })
                }
                drawVerticalGradient(canvas, 0f, H - 560f, W, H, Color.TRANSPARENT, Color.argb(200, 0, 0, 0))

                val lx = 64f
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 17f * scale, tc.subHex, Paint.Align.LEFT, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), lx, 110f, 22f * scale, p)
                }
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 34f * scale, tc.hex, Paint.Align.LEFT, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 128f, 4), lx, 185f, 44f * scale, p)
                }
                var y = H - 105f
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 19f * scale, tc.subHex, Paint.Align.LEFT, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(sText), lx, y, 24f * scale, p)
                    y -= 56f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 30f * scale, tc.hex, Paint.Align.LEFT, shadow = true)
                    val lines = wrapMultiline(p, lText, W - 128f, 4)
                    val lh = 40f * scale
                    drawLines(canvas, lines, lx, y - (lines.size - 1) * lh, lh, p)
                    y -= lines.size * lh + 26f
                }
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, tc.subHex, Paint.Align.LEFT, shadow = true)
                    val lines = wrapMultiline(p, qText, W - 128f, 3)
                    val lh = 32f * scale
                    drawLines(canvas, lines, lx, y - (lines.size - 1) * lh, lh, p)
                }
            }

            ExportTemplate.SOFT_BLUR_AIR -> {
                drawBlurredBackdrop(canvas, sourcePhoto, W, H, max(0.28f, dim))
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 17f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), W / 2f, 114f, 22f * scale, p)
                }
                val photoY = if (style.quotePos == ExportQuotePos.TOP) 270f else 180f
                val photoW = W - 156f
                val photoH = 660f
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 30f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 150f, 3), W / 2f, 192f, 38f * scale, p)
                }
                drawSoftShadow(canvas, 78f, photoY, 78f + photoW, photoY + photoH, 22f)
                drawPhotoRect(canvas, sourcePhoto, 78f, photoY, photoW, photoH, 22f)

                var y = photoY + photoH + 64f
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 27f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    y += drawLines(canvas, wrapMultiline(p, qText, W - 150f, 3), W / 2f, y, 36f * scale, p) + 18f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 26f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    y += drawLines(canvas, wrapMultiline(p, lText, W - 140f, 4), W / 2f, y, 35f * scale, p) + 22f
                }
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 19f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, min(y + 8f, H - 72f), 22f * scale, p)
                }
            }

            ExportTemplate.QUIET_JOURNAL -> {
                canvas.drawColor(fp.bg)
                val lx = 72f
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 17f * scale, fp.muted, Paint.Align.LEFT, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), lx, 124f, 22f * scale, p)
                }
                var topY = 190f
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 34f * scale, fp.text, Paint.Align.LEFT)
                    topY += drawLines(canvas, wrapMultiline(p, qText, W - 144f, 3), lx, topY, 44f * scale, p) + 20f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 23f * scale, fp.muted, Paint.Align.LEFT)
                    topY += drawLines(canvas, wrapMultiline(p, lText, W - 144f, 3), lx, topY, 32f * scale, p) + 26f
                }
                val photoY = max(topY + 12f, 410f)
                val photoH = (H - photoY - 120f).coerceAtLeast(360f)
                drawPhotoRect(canvas, sourcePhoto, lx, photoY, W - 144f, photoH, 12f)
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 22f * scale, fp.text, Paint.Align.LEFT)
                    drawLines(canvas, wrapMultiline(p, qText, W - 144f, 2), lx, H - 78f, 28f * scale, p)
                } else if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 18f * scale, fp.muted, Paint.Align.LEFT, forceNormal = true)
                    drawLines(canvas, listOf(sText), lx, H - 64f, 22f * scale, p)
                }
            }

            ExportTemplate.LYRIC_CENTER -> {
                drawPhotoRect(canvas, sourcePhoto, 0f, 0f, W, H, 0f)
                canvas.drawRect(0f, 0f, W, H, Paint().apply {
                    color = Color.argb((max(0.26f, dim + 0.12f).coerceAtMost(0.82f) * 255).toInt(), 0, 0, 0)
                })
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 17f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), W / 2f, 120f, 22f * scale, p)
                }
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, tc.subHex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 150f, 2), W / 2f, 220f, 32f * scale, p)
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 38f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    val lines = wrapMultiline(p, lText, W - 120f, 4)
                    val lh = 52f * scale
                    val startY = H / 2f - ((lines.size - 1) * lh) / 2f
                    drawLines(canvas, lines, W / 2f, startY, lh, p)
                }
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, tc.subHex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 150f, 2), W / 2f, H - 210f, 32f * scale, p)
                }
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 19f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, H - 115f, 24f * scale, p)
                }
            }

            ExportTemplate.EDITORIAL_SPLIT -> {
                val splitY = H * 0.64f
                drawPhotoRect(canvas, sourcePhoto, 0f, 0f, W, splitY, 0f)
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    drawVerticalGradient(canvas, 0f, 0f, W, 260f, Color.argb(115, 0, 0, 0), Color.TRANSPARENT)
                    val p = makeTextPaint(style.font, 31f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 120f, 3), W / 2f, 138f, 40f * scale, p)
                }
                canvas.drawRect(0f, splitY, W, H, Paint().apply { color = fp.bg })
                val lx = 68f
                var y = splitY + 68f
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 16f * scale, fp.muted, Paint.Align.LEFT, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), lx, y, 22f * scale, p)
                    y += 46f
                }
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 28f * scale, fp.text, Paint.Align.LEFT)
                    y += drawLines(canvas, wrapMultiline(p, qText, W - 136f, 2), lx, y, 36f * scale, p) + 16f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 27f * scale, fp.text, Paint.Align.LEFT)
                    y += drawLines(canvas, wrapMultiline(p, lText, W - 136f, 4), lx, y, 36f * scale, p) + 24f
                }
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 19f * scale, fp.muted, Paint.Align.LEFT, forceNormal = true)
                    drawLines(canvas, listOf(sText), lx, H - 72f, 22f * scale, p)
                }
            }

            ExportTemplate.AIRY_POLAROID -> {
                drawBlurredBackdrop(canvas, sourcePhoto, W, H, max(0.24f, dim))
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 30f * scale, tc.hex, Paint.Align.CENTER, shadow = true)
                    drawLines(canvas, wrapMultiline(p, qText, W - 130f, 2), W / 2f, 148f, 38f * scale, p)
                }
                val cardX = 68f
                val cardY = if (style.quotePos == ExportQuotePos.TOP) 215f else 155f
                val cardW = W - 136f
                val cardH = 850f
                drawSoftShadow(canvas, cardX, cardY, cardX + cardW, cardY + cardH, 6f)
                canvas.drawRoundRect(RectF(cardX, cardY, cardX + cardW, cardY + cardH), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fp.card })
                drawPhotoRect(canvas, sourcePhoto, cardX + 26f, cardY + 26f, cardW - 52f, 620f, 2f)

                var py = cardY + 694f
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, fp.text, Paint.Align.CENTER)
                    py += drawLines(canvas, wrapMultiline(p, qText, cardW - 64f, 2), W / 2f, py, 32f * scale, p) + 10f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 22f * scale, fp.text, Paint.Align.CENTER)
                    py += drawLines(canvas, wrapMultiline(p, lText, cardW - 64f, 3), W / 2f, py, 30f * scale, p) + 12f
                }
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 16f * scale, fp.muted, Paint.Align.CENTER, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, cardY + cardH - 34f, 20f * scale, p)
                }
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 16f * scale, tc.subHex, Paint.Align.CENTER, shadow = true, forceNormal = true)
                    drawLines(canvas, listOf(dateStr), W / 2f, H - 72f, 20f * scale, p)
                }
            }

            ExportTemplate.BOOK_EXCERPT -> {
                canvas.drawColor(fp.bg)
                if (style.showDate && dateStr.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 15f * scale, fp.muted, Paint.Align.CENTER, forceNormal = true)
                    drawLines(canvas, listOf("—  $dateStr  —"), W / 2f, 134f, 20f * scale, p)
                }
                val photoY = if (style.quotePos == ExportQuotePos.TOP) 305f else 225f
                val photoW = W - 220f
                val photoH = 520f
                if (style.quotePos == ExportQuotePos.TOP && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 28f * scale, fp.text, Paint.Align.CENTER)
                    drawLines(canvas, wrapMultiline(p, qText, W - 180f, 3), W / 2f, 212f, 36f * scale, p)
                }
                drawPhotoRect(canvas, sourcePhoto, 110f, photoY, photoW, photoH, 4f)
                var y = photoY + photoH + 74f
                if (style.quotePos == ExportQuotePos.BOTTOM && qText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 26f * scale, fp.text, Paint.Align.CENTER)
                    y += drawLines(canvas, wrapMultiline(p, qText, W - 180f, 3), W / 2f, y, 35f * scale, p) + 18f
                }
                if (style.showLyric && lText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 24f * scale, fp.text, Paint.Align.CENTER)
                    y += drawLines(canvas, wrapMultiline(p, lText, W - 170f, 4), W / 2f, y, 34f * scale, p) + 26f
                }
                if (style.showSong && sText.isNotEmpty()) {
                    val p = makeTextPaint(style.font, 17f * scale, fp.muted, Paint.Align.CENTER, forceNormal = true)
                    drawLines(canvas, listOf(sText), W / 2f, min(y + 6f, H - 88f), 22f * scale, p)
                }
            }
        }

        return bmp
    }

    fun shareStoryPng(context: Context, bitmap: Bitmap): Boolean {
        return try {
            val dir = File(context.filesDir, RENDER_DIR)
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, "story_${System.currentTimeMillis()}.png")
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
            val chooser = Intent.createChooser(shareIntent, "Bagikan Kartu 9:16").apply {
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
            val filename = "story_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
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

    private fun buildSongLine(title: String, artist: String): String {
        val t = title.trim()
        val a = artist.trim()
        if (t.isEmpty() && a.isEmpty()) return ""
        return if (a.isNotEmpty()) "♪  $t — $a" else "♪  $t"
    }

    private fun resolveTypeface(font: ExportFont, forceNormal: Boolean, forceItalic: Boolean): Typeface {
        if (forceItalic && (font == ExportFont.LITERATURE || font == ExportFont.LITERATURE_ITALIC)) {
            fontCache[ExportFont.LITERATURE_ITALIC]?.let { return it }
        }
        if (forceNormal && font == ExportFont.LITERATURE_ITALIC) {
            fontCache[ExportFont.LITERATURE]?.let { return it }
        }
        val cached = fontCache[font]
        if (cached != null) {
            return when {
                forceItalic && font != ExportFont.LITERATURE_ITALIC && font != ExportFont.HANDWRITING ->
                    Typeface.create(cached, Typeface.ITALIC)
                else -> cached
            }
        }
        val base = when (font) {
            ExportFont.LITERATURE -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            ExportFont.LITERATURE_ITALIC -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            ExportFont.TYPEWRITER -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            ExportFont.MODERN_SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            ExportFont.EDITORIAL_BOLD -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            ExportFont.HANDWRITING -> Typeface.create("cursive", Typeface.ITALIC)
        }
        return when {
            forceItalic -> Typeface.create(base, Typeface.ITALIC)
            forceNormal -> Typeface.create(base, Typeface.NORMAL)
            else -> base
        }
    }

    private fun makeTextPaint(
        font: ExportFont,
        sizePx: Float,
        color: Int,
        align: Paint.Align,
        shadow: Boolean = false,
        forceNormal: Boolean = false,
        forceItalic: Boolean = false
    ): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.color = color
            textSize = sizePx
            typeface = resolveTypeface(font, forceNormal, forceItalic)
            textAlign = align
            if (shadow) {
                setShadowLayer(12f, 0f, 3f, Color.argb(128, 0, 0, 0))
            }
        }
    }

    private fun wrapMultiline(paint: Paint, text: String, maxWidth: Float, maxLines: Int): List<String> {
        val result = ArrayList<String>()
        for (para in text.split('\n')) {
            val words = para.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) continue
            var cur = StringBuilder()
            for (word in words) {
                val cand = if (cur.isEmpty()) word else "$cur $word"
                if (paint.measureText(cand) <= maxWidth) {
                    cur = StringBuilder(cand)
                } else {
                    if (cur.isNotEmpty()) result.add(cur.toString())
                    cur = StringBuilder(word)
                    if (result.size >= maxLines) return result.take(maxLines)
                }
            }
            if (cur.isNotEmpty() && result.size < maxLines) result.add(cur.toString())
            if (result.size >= maxLines) break
        }
        return result.take(maxLines)
    }

    private fun drawLines(canvas: Canvas, lines: List<String>, x: Float, y: Float, lineH: Float, paint: Paint): Float {
        lines.forEachIndexed { i, ln ->
            canvas.drawText(ln, x, y + i * lineH, paint)
        }
        return lines.size * lineH
    }

    private fun drawPhotoRect(canvas: Canvas, src: Bitmap?, x: Float, y: Float, w: Float, h: Float, r: Float) {
        val dst = RectF(x, y, x + w, y + h)
        canvas.save()
        if (r > 0f) {
            val p = Path().apply { addRoundRect(dst, r, r, Path.Direction.CW) }
            canvas.clipPath(p)
        } else {
            canvas.clipRect(dst)
        }
        if (src != null) {
            val scale = max(w / src.width.toFloat(), h / src.height.toFloat())
            val sw = src.width * scale
            val sh = src.height * scale
            val dx = x + (w - sw) / 2f
            val dy = y + (h - sh) / 2f
            val m = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            canvas.drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
        } else {
            canvas.drawRect(dst, Paint().apply { color = 0xFF27242C.toInt() })
        }
        canvas.restore()
    }

    private fun drawBlurredBackdrop(canvas: Canvas, src: Bitmap?, w: Float, h: Float, dimAlpha: Float) {
        if (src != null) {
            val blurred = createSoftBlurredBackdrop(src)
            drawPhotoRect(canvas, blurred, 0f, 0f, w, h, 0f)
            blurred.recycle()
        } else {
            canvas.drawRect(0f, 0f, w, h, Paint().apply { color = 0xFF141318.toInt() })
        }
        canvas.drawRect(0f, 0f, w, h, Paint().apply {
            color = Color.argb((dimAlpha.coerceIn(0f, 0.85f) * 255).toInt(), 0, 0, 0)
        })
    }

    private fun drawVerticalGradient(canvas: Canvas, x: Float, y: Float, r: Float, b: Float, topCol: Int, botCol: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x, y, x, b, intArrayOf(topCol, botCol), null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(x, y, r, b, paint)
    }

    private fun drawSoftShadow(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float) {
        for (layer in 4 downTo 1) {
            val spread = layer * 8f
            val yOff = layer * 7f
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(42 / layer, 0, 0, 0)
            }
            canvas.drawRoundRect(
                RectF(l - spread, t + yOff - spread * 0.4f, r + spread, b + yOff + spread * 0.6f),
                radius + spread * 0.3f,
                radius + spread * 0.3f,
                sp
            )
        }
    }

    private fun createSoftBlurredBackdrop(src: Bitmap): Bitmap {
        val w = 64
        val h = 114
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val radius = 5
        repeat(3) {
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var rSum = 0; var gSum = 0; var bSum = 0; var cnt = 0
                    val x0 = max(0, x - radius)
                    val x1 = min(w - 1, x + radius)
                    for (kx in x0..x1) {
                        val c = pixels[row + kx]
                        rSum += Color.red(c); gSum += Color.green(c); bSum += Color.blue(c); cnt++
                    }
                    temp[row + x] = Color.rgb(rSum / cnt, gSum / cnt, bSum / cnt)
                }
            }
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var rSum = 0; var gSum = 0; var bSum = 0; var cnt = 0
                    val y0 = max(0, y - radius)
                    val y1 = min(h - 1, y + radius)
                    for (ky in y0..y1) {
                        val c = temp[ky * w + x]
                        rSum += Color.red(c); gSum += Color.green(c); bSum += Color.blue(c); cnt++
                    }
                    pixels[y * w + x] = Color.rgb(rSum / cnt, gSum / cnt, bSum / cnt)
                }
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== src) small.recycle()
        return out
    }

    private fun applyExif(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.preScale(1f, -1f)
            else -> return src
        }
        return try {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true).also {
                if (it !== src) src.recycle()
            }
        } catch (_: Exception) {
            src
        }
    }
}
