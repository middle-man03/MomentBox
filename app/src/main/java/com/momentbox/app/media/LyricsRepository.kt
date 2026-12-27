package com.momentbox.app.media

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.MediaPlaybackState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Collections

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class TrackLyrics(
    val trackKey: String,
    val syncedLines: List<LyricLine>,
    val plainLines: List<String>,
    val notFoundOnline: Boolean = false
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasPlain: Boolean get() = plainLines.isNotEmpty()
}

/**
 * Fetches synced LRC lyrics from LRCLIB (zero auth), caches them permanently on local storage
 * for offline playback, and formats word-by-word ("Kata per Kata") lead-in Spannables.
 */
object LyricsRepository {

    private const val CACHE_DIR = "lyrics_cache"
    private const val LEAD_IN_ADVANCE_MS = 750L
    private const val RETRY_COOLDOWN_MS = 8_000L
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    private val memoryCache: MutableMap<String, TrackLyrics> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, TrackLyrics>(24, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TrackLyrics>?): Boolean {
                    return size > 32
                }
            }
        )

    private val inFlightKeys: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val lastFailedAttemptMs: MutableMap<String, Long> = Collections.synchronizedMap(HashMap())

    fun buildTrackKey(title: String, artist: String): String {
        return "${title.trim().lowercase()}|${artist.trim().lowercase()}"
    }

    fun getCachedOnly(context: Context, title: String, artist: String): TrackLyrics? {
        if (title.isBlank()) return null
        val key = buildTrackKey(title, artist)
        memoryCache[key]?.let { return it }

        val disk = readFromDisk(context, key)
        if (disk != null) {
            memoryCache[key] = disk
            return disk
        }
        return null
    }

    fun shouldAttemptFetch(context: Context, title: String, artist: String): Boolean {
        if (title.isBlank()) return false
        val key = buildTrackKey(title, artist)
        if (getCachedOnly(context, title, artist) != null) return false
        if (inFlightKeys.contains(key)) return false
        val lastFail = lastFailedAttemptMs[key] ?: 0L
        return (System.currentTimeMillis() - lastFail) >= RETRY_COOLDOWN_MS
    }

    /**
     * Loads from memory/disk cache first; if missing, queries LRCLIB and saves offline cache.
     * Must be called on Dispatchers.IO.
     */
    fun getOrFetch(context: Context, title: String, artist: String): TrackLyrics? {
        if (title.isBlank()) return null
        val key = buildTrackKey(title, artist)
        getCachedOnly(context, title, artist)?.let { return it }

        if (!inFlightKeys.add(key)) {
            return getCachedOnly(context, title, artist)
        }
        return try {
            val fetched = fetchFromLrclib(key, title.trim(), artist.trim())
            if (fetched == null) {
                lastFailedAttemptMs[key] = System.currentTimeMillis()
                return null
            }
            lastFailedAttemptMs.remove(key)
            memoryCache[key] = fetched
            if (fetched.hasSynced || fetched.hasPlain) {
                writeToDisk(context, key, fetched)
            }
            fetched
        } finally {
            inFlightKeys.remove(key)
        }
    }

    private data class SyncedCursor(
        val lineIndex: Int,
        val activeWordIndex: Int,
        val words: List<String>
    )

    private fun resolveSyncedCursor(lines: List<LyricLine>, posMs: Long): SyncedCursor {
        // Find active line with 750ms early lead-in preview for the next line
        var activeIndex = 0
        for (i in lines.indices) {
            val previewStart = (lines[i].timeMs - LEAD_IN_ADVANCE_MS).coerceAtLeast(0L)
            if (posMs >= previewStart) {
                activeIndex = i
            } else {
                break
            }
        }

        val line = lines[activeIndex]
        val nextLineStart = lines.getOrNull(activeIndex + 1)?.timeMs ?: (line.timeMs + 4200L)
        val vocalWindowMs = ((nextLineStart - LEAD_IN_ADVANCE_MS) - line.timeMs).coerceIn(1100L, 6500L)
        val words = line.text.split(Regex("\\s+")).filter { it.isNotEmpty() }

        val activeWordIdx: Int = when {
            words.isEmpty() -> -2
            posMs < line.timeMs -> -1
            else -> {
                val elapsedInLine = (posMs - line.timeMs).coerceAtLeast(0L)
                val ratio = (elapsedInLine.toFloat() / vocalWindowMs.toFloat()).coerceIn(0f, 0.999f)
                (ratio * words.size).toInt().coerceIn(0, words.lastIndex)
            }
        }
        return SyncedCursor(activeIndex, activeWordIdx, words)
    }

    /**
     * Compact render key representing the exact visible lyric state at the current playback position.
     * Changes ONLY when the displayed line, highlighted word, or track status actually changes.
     */
    fun computeRenderSignature(
        media: MediaPlaybackState,
        lyrics: TrackLyrics?,
        lyricsEnabled: Boolean,
        includeProgressBar: Boolean = false
    ): String {
        val trackKey = buildTrackKey(media.title, media.artist)
        val barSuffix = if (includeProgressBar && media.isActive) "|p${media.progressPercent() / 2}" else ""
        if (!lyricsEnabled) return "off|$trackKey|${media.isActive}|${media.isPlaying}$barSuffix"
        if (!media.isActive || media.title.isBlank()) return "idle$barSuffix"
        if (lyrics == null) return "loading|$trackKey|${media.isPlaying}$barSuffix"
        if (lyrics.hasSynced) {
            val cursor = resolveSyncedCursor(lyrics.syncedLines, media.currentPositionMs())
            return "s|$trackKey|${cursor.lineIndex}|${cursor.activeWordIndex}|${media.isPlaying}$barSuffix"
        }
        if (lyrics.hasPlain) {
            val plain = lyrics.plainLines
            val idx = if (media.durationMs > 0L) {
                val ratio = (media.currentPositionMs().toFloat() / media.durationMs.toFloat()).coerceIn(0f, 0.999f)
                (ratio * plain.size).toInt().coerceIn(0, plain.lastIndex)
            } else 0
            return "p|$trackKey|$idx|${media.isPlaying}$barSuffix"
        }
        return "none|$trackKey|${media.isPlaying}$barSuffix"
    }

    /**
     * Renders the current lyric line with Word-by-Word ("Kata per Kata") + 750ms early dim lead-in
     * so upcoming words appear slightly before the singer starts and light up on tempo.
     */
    fun buildWidgetLyricSpannable(
        media: MediaPlaybackState,
        lyrics: TrackLyrics?,
        palette: EditorialPalette,
        lyricsEnabled: Boolean
    ): CharSequence {
        val brightColor = palette.lyricActiveHex
        val pastColor = palette.textHex
        val dimColor = withAlpha(palette.textHex, if (palette.isLight) 0.40f else 0.46f)
        val mutedColor = palette.mutedHex

        if (!lyricsEnabled) {
            val fallback = if (media.isActive) "${media.title} · ${media.artist}" else "Lirik dinonaktifkan"
            return colorizeSingle(fallback, mutedColor, italic = false)
        }

        if (!media.isActive || media.title.isBlank()) {
            return colorizeSingle("Putar lagu di Spotify untuk lirik otomatis", mutedColor, italic = false)
        }

        if (lyrics == null) {
            return colorizeSingle("Mencari lirik · ${media.title}", mutedColor, italic = false)
        }

        if (lyrics.hasSynced) {
            val cursor = resolveSyncedCursor(lyrics.syncedLines, media.currentPositionMs())
            val words = cursor.words
            if (words.isEmpty()) {
                return colorizeSingle("♪  ·  ·", mutedColor, italic = false)
            }
            val activeWordIdx = cursor.activeWordIndex

            val sb = SpannableStringBuilder()
            for ((idx, word) in words.withIndex()) {
                if (idx > 0) sb.append(' ')
                val start = sb.length
                sb.append(word)
                val end = sb.length

                val wordColor = when {
                    idx == activeWordIdx -> brightColor
                    idx < activeWordIdx -> pastColor
                    else -> dimColor
                }
                sb.setSpan(ForegroundColorSpan(wordColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (idx == activeWordIdx) {
                    sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            return sb
        }

        if (lyrics.hasPlain) {
            val plain = lyrics.plainLines
            val idx = if (media.durationMs > 0L) {
                val ratio = (media.currentPositionMs().toFloat() / media.durationMs.toFloat()).coerceIn(0f, 0.999f)
                (ratio * plain.size).toInt().coerceIn(0, plain.lastIndex)
            } else 0
            return colorizeSingle(plain[idx], pastColor, italic = false)
        }

        return colorizeSingle("♪ ${media.title} · ${media.artist}", mutedColor, italic = false)
    }

    private fun colorizeSingle(text: String, color: Int, italic: Boolean): CharSequence {
        val sb = SpannableStringBuilder(text)
        sb.setSpan(ForegroundColorSpan(color), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (italic) {
            sb.setSpan(StyleSpan(Typeface.ITALIC), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private fun withAlpha(color: Int, factor: Float): Int {
        val a = (255f * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun fetchFromLrclib(trackKey: String, rawTitle: String, rawArtist: String): TrackLyrics? {
        val cleanTitle = stripTrackNoise(rawTitle)
        val cleanArtist = rawArtist
            .takeIf { !it.equals("Spotify", ignoreCase = true) && !it.equals("Media", ignoreCase = true) }
            .orEmpty()
            .split(",", ";")
            .firstOrNull()
            ?.trim()
            .orEmpty()

        return try {
            // 1. Exact endpoint
            if (cleanArtist.isNotEmpty()) {
                val getUrl = "https://lrclib.net/api/get?track_name=${enc(cleanTitle)}&artist_name=${enc(cleanArtist)}"
                val (code, body) = httpGet(getUrl)
                if (code == 200 && !body.isNullOrBlank()) {
                    parseTrackJson(trackKey, JSONObject(body))?.let {
                        if (it.hasSynced || it.hasPlain) return it
                    }
                }
            }

            // 2. Search fallback (handles remasters, feat. artists, or missing artist tag)
            val searchQuery = if (cleanArtist.isNotEmpty()) {
                "https://lrclib.net/api/search?track_name=${enc(cleanTitle)}&artist_name=${enc(cleanArtist)}"
            } else {
                "https://lrclib.net/api/search?q=${enc(cleanTitle)}"
            }
            val (sCode, sBody) = httpGet(searchQuery)
            if (sCode == 200 && !sBody.isNullOrBlank()) {
                val arr = JSONArray(sBody)
                var plainFallback: TrackLyrics? = null
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = parseTrackJson(trackKey, obj) ?: continue
                    if (parsed.hasSynced) return parsed
                    if (plainFallback == null && parsed.hasPlain) plainFallback = parsed
                }
                if (plainFallback != null) return plainFallback
                return TrackLyrics(trackKey, emptyList(), emptyList(), notFoundOnline = true)
            }
            null
        } catch (_: Exception) {
            // Offline or timeout — return null so it will retry next time network is available
            null
        }
    }

    private fun stripTrackNoise(title: String): String {
        return title
            .replace(Regex("""\s*\((?:feat\.?|ft\.?|with|remaster[^)]*).*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*(?:\d{4}\s*)?remaster.*$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { title.trim() }
    }

    private fun parseTrackJson(trackKey: String, json: JSONObject): TrackLyrics? {
        val syncedRaw = json.optString("syncedLyrics", "").takeIf { it != "null" }.orEmpty()
        val plainRaw = json.optString("plainLyrics", "").takeIf { it != "null" }.orEmpty()
        val synced = parseLrc(syncedRaw)
        val plain = plainRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (synced.isEmpty() && plain.isEmpty()) return null
        return TrackLyrics(
            trackKey = trackKey,
            syncedLines = synced,
            plainLines = plain
        )
    }

    fun parseLrc(lrc: String): List<LyricLine> {
        if (lrc.isBlank()) return emptyList()
        val result = ArrayList<LyricLine>()
        for (rawLine in lrc.lines()) {
            val matches = TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val textPart = rawLine.substring(matches.last().range.last + 1).trim()
            val cleanText = textPart.ifEmpty { "♪  ·  ·" }
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val millis = when (fracStr.length) {
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val totalMs = min * 60_000L + sec * 1_000L + millis
                result.add(LyricLine(totalMs, cleanText))
            }
        }
        result.sortBy { it.timeMs }
        return result
    }

    private fun httpGet(urlStr: String): Pair<Int, String?> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4500
            readTimeout = 4500
            setRequestProperty("User-Agent", "MomentBox/1.0.2 (Android; Xiaomi HyperOS Widget)")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            code to body
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun cacheFile(context: Context, key: String): File {
        val dir = File(context.filesDir, CACHE_DIR)
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
        return File(dir, "$hex.json")
    }

    private fun writeToDisk(context: Context, key: String, lyrics: TrackLyrics) {
        try {
            val syncedArr = JSONArray()
            for (line in lyrics.syncedLines) {
                syncedArr.put(JSONObject().apply {
                    put("t", line.timeMs)
                    put("s", line.text)
                })
            }
            val plainArr = JSONArray()
            for (p in lyrics.plainLines) plainArr.put(p)

            val root = JSONObject().apply {
                put("key", key)
                put("synced", syncedArr)
                put("plain", plainArr)
            }
            cacheFile(context, key).writeText(root.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
            // Best-effort offline cache
        }
    }

    private fun readFromDisk(context: Context, key: String): TrackLyrics? {
        return try {
            val file = cacheFile(context, key)
            if (!file.exists()) return null
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val syncedArr = root.optJSONArray("synced") ?: JSONArray()
            val synced = ArrayList<LyricLine>(syncedArr.length())
            for (i in 0 until syncedArr.length()) {
                val item = syncedArr.optJSONObject(i) ?: continue
                synced.add(LyricLine(item.optLong("t", 0L), item.optString("s", "")))
            }
            val plainArr = root.optJSONArray("plain") ?: JSONArray()
            val plain = ArrayList<String>(plainArr.length())
            for (i in 0 until plainArr.length()) {
                val line = plainArr.optString(i, "")
                if (line.isNotBlank()) plain.add(line)
            }
            if (synced.isEmpty() && plain.isEmpty()) null else TrackLyrics(key, synced, plain)
        } catch (_: Exception) {
            null
        }
    }
}
