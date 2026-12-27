package com.momentbox.app.media

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.momentbox.app.data.DynamicColorMode
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.WidgetConfig
import java.io.File
import java.util.Collections

data class DynamicAccent(
    val accentHex: Int,
    val lyricActiveHex: Int,
    val borderHex: Int
)

/**
 * Extracts high-contrast dynamic accent & lyric highlight colors from either the active widget photo
 * or the currently playing Spotify album cover using AndroidX Palette API, with in-memory caching.
 */
object DynamicColorEngine {

    private const val SPOTIFY_ART_FILE = "widget_album_art.jpg"
    private val cache: MutableMap<String, DynamicAccent> = Collections.synchronizedMap(HashMap())

    fun resolveAccent(
        context: Context,
        config: WidgetConfig,
        palette: EditorialPalette
    ): DynamicAccent? {
        if (config.dynamicColorMode == DynamicColorMode.OFF) return null

        val sourceFile = when (config.dynamicColorMode) {
            DynamicColorMode.SPOTIFY -> {
                val art = File(context.filesDir, SPOTIFY_ART_FILE)
                if (art.exists() && art.length() > 0L) art else resolveActivePhotoFile(context, config)
            }
            DynamicColorMode.PHOTO -> resolveActivePhotoFile(context, config)
            DynamicColorMode.OFF -> null
        } ?: return null

        val cacheKey = "${sourceFile.name}|${sourceFile.lastModified()}|${palette.isLight}|${palette.cardHex}"
        cache[cacheKey]?.let { return it }

        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val bmp = BitmapFactory.decodeFile(sourceFile.absolutePath, opts) ?: return null
            val extracted = try {
                Palette.from(bmp).maximumColorCount(12).generate()
            } finally {
                bmp.recycle()
            }

            val rawSeed = if (palette.isLight) {
                extracted.getDarkVibrantColor(
                    extracted.getVibrantColor(
                        extracted.getDarkMutedColor(
                            extracted.getDominantColor(palette.dotActiveHex)
                        )
                    )
                )
            } else {
                extracted.getLightVibrantColor(
                    extracted.getVibrantColor(
                        extracted.getLightMutedColor(
                            extracted.getDominantColor(palette.dotActiveHex)
                        )
                    )
                )
            }

            val safeAccent = ensureLegible(rawSeed, palette.cardHex, palette.isLight)
            val safeLyric = if (palette.isLight) {
                ColorUtils.blendARGB(safeAccent, Color.BLACK, 0.15f)
            } else {
                ColorUtils.blendARGB(safeAccent, Color.WHITE, 0.25f)
            }
            val safeBorder = ColorUtils.blendARGB(palette.borderHex, safeAccent, 0.45f)

            val result = DynamicAccent(
                accentHex = safeAccent,
                lyricActiveHex = safeLyric,
                borderHex = safeBorder
            )
            if (cache.size > 24) cache.clear()
            cache[cacheKey] = result
            result
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveActivePhotoFile(context: Context, config: WidgetConfig): File? {
        val files = PhotoProcessor.resolvePhotoFiles(context, config)
        if (files.isEmpty()) return null
        val idx = config.activePhotoIndex.coerceIn(0, files.lastIndex)
        val f = File(context.filesDir, files[idx])
        return if (f.exists() && f.length() > 0L) f else null
    }

    private fun ensureLegible(color: Int, cardBg: Int, isLightCard: Boolean): Int {
        val opaqueBg = Color.rgb(Color.red(cardBg), Color.green(cardBg), Color.blue(cardBg))
        var candidate = Color.rgb(Color.red(color), Color.green(color), Color.blue(color))
        val target = if (isLightCard) Color.BLACK else Color.WHITE
        var step = 0
        while (ColorUtils.calculateContrast(candidate, opaqueBg) < 3.6 && step < 8) {
            candidate = ColorUtils.blendARGB(candidate, target, 0.18f)
            step++
        }
        return candidate
    }
}
