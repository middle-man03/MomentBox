package com.momentbox.app.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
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
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.WidgetConfig
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/**
 * Renders aesthetic 9:16 HD (1080x1920) story cards for Instagram Stories & WhatsApp Status,
 * with quote positioned above the photo, active lyric lines, Spotify track pill, and hays! mark.
 */
object StoryExporter {

    private const val STORY_W = 1080
    private const val STORY_H = 1920
    private const val MOMENTS_DIR = "moments"
    private const val RENDER_DIR = "widget_renders"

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
        dynamicAccent: DynamicAccent? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(STORY_W, STORY_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgColor = opaqueColor(palette.cardHex, palette.isLight)
        val card2Color = opaqueColor(palette.card2Hex, palette.isLight)
        val borderColor = dynamicAccent?.borderHex ?: palette.borderHex
        val accentColor = dynamicAccent?.accentHex ?: palette.dotActiveHex
        val lyricColor = dynamicAccent?.lyricActiveHex ?: palette.lyricActiveHex
        val textColor = palette.textHex
        val mutedColor = palette.mutedHex

        // 1. Background
        canvas.drawColor(bgColor)

        // Subtle outer editorial frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = borderColor
        }
        canvas.drawRoundRect(RectF(44f, 52f, STORY_W - 44f, STORY_H - 52f), 42f, 42f, framePaint)

        // 2. Top Masthead Tag + hays! watermark
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 32f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(palette.displayName.uppercase(Locale.US), 96f, 146f, tagPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("hays!", STORY_W - 96f, 146f, brandPaint)

        // 3. Quote ABOVE photo (wrapped up to 2 lines)
        val cleanQuote = quote.trim().removePrefix("“").removeSuffix("”").removeSurrounding("\"")
        val displayQuote = if (cleanQuote.isNotEmpty()) "“$cleanQuote”" else "“hays!”"
        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 48f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val quoteLines = wrapText(displayQuote, quotePaint, STORY_W - 200f, maxLines = 2)
        var qY = if (quoteLines.size == 1) 275f else 248f
        for (line in quoteLines) {
            canvas.drawText(line, STORY_W / 2f, qY, quotePaint)
            qY += 62f
        }

        // 4. Rounded HD Photo Card
        val photoRect = RectF(96f, 355f, STORY_W - 96f, 1275f)
        val clipPath = Path().apply {
            addRoundRect(photoRect, 30f, 30f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        val photoBmp = photoFile?.takeIf { it.exists() }?.let { decodeSampled(it, 1280) }
        if (photoBmp != null) {
            drawCenterCrop(canvas, photoBmp, photoRect)
            photoBmp.recycle()
        } else {
            val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    photoRect.left, photoRect.top, photoRect.right, photoRect.bottom,
                    intArrayOf(card2Color, borderColor, bgColor),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(photoRect, gradPaint)
        }
        canvas.restore()

        val photoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = borderColor
        }
        canvas.drawRoundRect(photoRect, 30f, 30f, photoBorderPaint)

        // 5. Divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2.5f
        }
        canvas.drawLine(96f, 1345f, STORY_W - 96f, 1345f, divPaint)

        // 6. Active Lyric Snippet (up to 3 lines)
        val cleanLyric = lyricLine.trim().ifBlank {
            if (songTitle.isNotBlank()) "♪ $songTitle" else "♪ Captured with hays!"
        }
        val lyricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lyricColor
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val lyricLines = wrapText(cleanLyric, lyricPaint, STORY_W - 200f, maxLines = 3)
        var lY = 1448f
        for (line in lyricLines) {
            canvas.drawText(line, STORY_W / 2f, lY, lyricPaint)
            lY += 58f
        }

        // 7. Spotify Track Footer Pill
        val trackText = when {
            songTitle.isNotBlank() && songArtist.isNotBlank() -> "●  $songTitle — $songArtist"
            songTitle.isNotBlank() -> "●  $songTitle"
            else -> "●  hays! · ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())}"
        }
        val pillRect = RectF(136f, 1680f, STORY_W - 136f, 1776f)
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = card2Color }
        canvas.drawRoundRect(pillRect, 48f, 48f, pillBgPaint)
        canvas.drawRoundRect(pillRect, 48f, 48f, photoBorderPaint)

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 31f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val ellipsizedTrack = ellipsize(trackText, pillTextPaint, pillRect.width() - 64f)
        canvas.drawText(ellipsizedTrack, STORY_W / 2f, pillRect.centerY() + 11f, pillTextPaint)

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

    private fun decodeSampled(file: File, maxDim: Int): Bitmap? {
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
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawCenterCrop(canvas: Canvas, src: Bitmap, dst: RectF) {
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val dstRatio = dst.width() / dst.height()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (src.height * dstRatio).toInt()
            val left = (src.width - cropW) / 2
            Rect(left, 0, left + cropW, src.height)
        } else {
            val cropH = (src.width / dstRatio).toInt()
            val top = (src.height - cropH) / 2
            Rect(0, top, src.width, top + cropH)
        }
        canvas.drawBitmap(src, srcRect, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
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
