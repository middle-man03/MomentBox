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
    val notFoundOnline: Boolean = false,
    val offsetMs: Long = 0L,
    val versionIndex: Int = 0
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
    private const val LEAD_IN_ADVANCE_MS = 0L
    private const val RETRY_COOLDOWN_MS = 8_000L
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val VARIANT_TAGS = listOf("sped up", "slowed", "nightcore", "8d", "remix", "live", "acoustic", "karaoke", "instrumental")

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

    fun buildTrackKey(title: String, artist: String, durationMs: Long = 0L): String {
        val durSec = ((durationMs + 500L) / 1000L).coerceAtLeast(0L)
        val base = "${title.trim().lowercase()}|${artist.trim().lowercase()}"
        return if (durSec > 0L) "v2|$base|$durSec" else "v2|$base"
    }

    fun getCachedOnly(context: Context, title: String, artist: String, durationMs: Long = 0L): TrackLyrics? {
        if (title.isBlank()) return null
        val key = buildTrackKey(title, artist, durationMs)
        memoryCache[key]?.let { return it }

        val disk = readFromDisk(context, key)
        if (disk != null) {
            memoryCache[key] = disk
            return disk
        }
        return null
    }

    fun shouldAttemptFetch(context: Context, title: String, artist: String, durationMs: Long = 0L): Boolean {
        if (title.isBlank()) return false
        val key = buildTrackKey(title, artist, durationMs)
        if (getCachedOnly(context, title, artist, durationMs) != null) return false
        if (inFlightKeys.contains(key)) return false
        val lastFail = lastFailedAttemptMs[key] ?: 0L
        return (System.currentTimeMillis() - lastFail) >= RETRY_COOLDOWN_MS
    }

    /**
     * Loads from memory/disk cache first; if missing, queries LRCLIB with duration & album matching and saves offline cache.
     * Must be called on Dispatchers.IO.
     */
    fun getOrFetch(
        context: Context,
        title: String,
        artist: String,
        durationMs: Long = 0L,
        album: String = ""
    ): TrackLyrics? {
        if (title.isBlank()) return null
        val key = buildTrackKey(title, artist, durationMs)
        getCachedOnly(context, title, artist, durationMs)?.let { return it }

        if (!inFlightKeys.add(key)) {
            return getCachedOnly(context, title, artist, durationMs)
        }
        return try {
            val fetched = fetchFromLrclib(key, title.trim(), artist.trim(), durationMs, album.trim())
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

    /**
     * Adjusts per-song lyric timing offset (negative = slow down lyrics, positive = speed up lyrics)
     * and persists it permanently in the offline cache for this track.
     */
    fun adjustTrackOffset(
        context: Context,
        title: String,
        artist: String,
        durationMs: Long,
        deltaMs: Long
    ): TrackLyrics? {
        val current = getCachedOnly(context, title, artist, durationMs) ?: return null
        val nextOffset = (current.offsetMs + deltaMs).coerceIn(-30_000L, 30_000L)
        val updated = current.copy(offsetMs = nextOffset)
        memoryCache[updated.trackKey] = updated
        if (updated.hasSynced || updated.hasPlain) {
            writeToDisk(context, updated.trackKey, updated)
        }
        return updated
    }

    fun resetTrackOffset(
        context: Context,
        title: String,
        artist: String,
        durationMs: Long
    ): TrackLyrics? {
        val current = getCachedOnly(context, title, artist, durationMs) ?: return null
        val updated = current.copy(offsetMs = 0L)
        memoryCache[updated.trackKey] = updated
        if (updated.hasSynced || updated.hasPlain) {
            writeToDisk(context, updated.trackKey, updated)
        }
        return updated
    }

    /**
     * Fetches alternative synced LRC timing versions from LRCLIB (deduplicated by first-line timestamp)
     * and cycles to the next distinct version, saving it permanently for this track.
     * Returns Pair(selectedLyrics, totalDistinctVersions).
     */
    fun fetchAlternativeVersion(
        context: Context,
        title: String,
        artist: String,
        durationMs: Long = 0L,
        album: String = ""
    ): Pair<TrackLyrics?, Int> {
        if (title.isBlank()) return null to 0
        val key = buildTrackKey(title, artist, durationMs)
        val current = getCachedOnly(context, title, artist, durationMs)
        val candidates = searchDistinctSyncedVersions(key, title.trim(), artist.trim(), durationMs, album.trim())
        if (candidates.isEmpty()) return current to 0

        val currentFirstBucket = current?.syncedLines?.firstOrNull()?.timeMs?.div(500L)
        val currentIdx = if (currentFirstBucket != null) {
            candidates.indexOfFirst { it.syncedLines.firstOrNull()?.timeMs?.div(500L) == currentFirstBucket }
        } else {
            -1
        }
        val nextIdx = if (currentIdx >= 0) {
            (currentIdx + 1) % candidates.size
        } else {
            ((current?.versionIndex ?: -1) + 1) % candidates.size
        }
        val chosen = candidates[nextIdx].copy(offsetMs = 0L, versionIndex = nextIdx)
        memoryCache[key] = chosen
        writeToDisk(context, key, chosen)
        return chosen to candidates.size
    }

    private data class SyncedCursor(
        val lineIndex: Int,
        val activeWordIndex: Int,
        val words: List<String>
    )

    private fun resolveSyncedCursor(lines: List<LyricLine>, posMs: Long): SyncedCursor {
        // Match exact LRC timestamps (no premature lead-in jump)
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
        val vocalWindowMs = (nextLineStart - line.timeMs).coerceIn(1100L, 6500L)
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
     * Changes ONLY when the displayed line, highlighted word, offset, or track status actually changes.
     */
    fun computeRenderSignature(
        media: MediaPlaybackState,
        lyrics: TrackLyrics?,
        lyricsEnabled: Boolean,
        includeProgressBar: Boolean = false
    ): String {
        val trackKey = buildTrackKey(media.title, media.artist, media.durationMs)
        val barSuffix = if (includeProgressBar && media.isActive) "|p${media.progressPercent() / 2}" else ""
        if (!lyricsEnabled) return "off|$trackKey|${media.isActive}|${media.isPlaying}$barSuffix"
        if (!media.isActive || media.title.isBlank()) return "idle$barSuffix"
        if (lyrics == null) return "loading|$trackKey|${media.isPlaying}$barSuffix"
        if (lyrics.hasSynced) {
            val adjustedPosMs = (media.currentPositionMs() + lyrics.offsetMs).coerceAtLeast(0L)
            val cursor = resolveSyncedCursor(lyrics.syncedLines, adjustedPosMs)
            return "s|$trackKey|v${lyrics.versionIndex}|o${lyrics.offsetMs}|${cursor.lineIndex}|${cursor.activeWordIndex}|${media.isPlaying}$barSuffix"
        }
        if (lyrics.hasPlain) {
            val plain = lyrics.plainLines
            val idx = if (media.durationMs > 0L) {
                val adjustedPosMs = (media.currentPositionMs() + lyrics.offsetMs).coerceAtLeast(0L)
                val ratio = (adjustedPosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 0.999f)
                (ratio * plain.size).toInt().coerceIn(0, plain.lastIndex)
            } else 0
            return "p|$trackKey|o${lyrics.offsetMs}|$idx|${media.isPlaying}$barSuffix"
        }
        return "none|$trackKey|${media.isPlaying}$barSuffix"
    }

    /**
     * Renders the current lyric line with Word-by-Word ("Kata per Kata") synced to exact LRC timestamps + per-track offset.
     */
    fun buildWidgetLyricSpannable(
        media: MediaPlaybackState,
        lyrics: TrackLyrics?,
        palette: EditorialPalette,
        lyricsEnabled: Boolean,
        accentColorOverride: Int? = null
    ): CharSequence {
        val brightColor = accentColorOverride ?: palette.lyricActiveHex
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
            val adjustedPosMs = (media.currentPositionMs() + lyrics.offsetMs).coerceAtLeast(0L)
            val cursor = resolveSyncedCursor(lyrics.syncedLines, adjustedPosMs)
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
                val adjustedPosMs = (media.currentPositionMs() + lyrics.offsetMs).coerceAtLeast(0L)
                val ratio = (adjustedPosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 0.999f)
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

    private fun scoreCandidate(
        obj: JSONObject,
        rawTitleLower: String,
        cleanArtistLower: String,
        cleanAlbumLower: String,
        durationSec: Long
    ): Double {
        var score = 0.0
        val candDur = obj.optDouble("duration", -1.0)
        if (durationSec > 0L && candDur > 0.0) {
            val diff = kotlin.math.abs(candDur - durationSec)
            score -= diff * 12.0
            if (diff <= 2.0) score += 45.0
            else if (diff <= 4.0) score += 20.0
            else if (diff > 12.0) score -= 120.0
        }

        val candTitle = obj.optString("trackName", "").lowercase()
        val candArtist = obj.optString("artistName", "").lowercase()
        val candAlbum = obj.optString("albumName", "").lowercase()
        if (cleanArtistLower.isNotEmpty() && candArtist.contains(cleanArtistLower)) {
            score += 30.0
        }
        if (cleanAlbumLower.isNotEmpty() && candAlbum.contains(cleanAlbumLower)) {
            score += 25.0
        }
        for (tag in VARIANT_TAGS) {
            if (candTitle.contains(tag) && !rawTitleLower.contains(tag)) {
                score -= 100.0
            }
        }
        return score
    }

    private fun searchDistinctSyncedVersions(
        trackKey: String,
        rawTitle: String,
        rawArtist: String,
        durationMs: Long,
        rawAlbum: String
    ): List<TrackLyrics> {
        val cleanTitle = stripTrackNoise(rawTitle)
        val cleanArtist = rawArtist
            .takeIf { !it.equals("Spotify", ignoreCase = true) && !it.equals("Media", ignoreCase = true) }
            .orEmpty()
            .split(",", ";")
            .firstOrNull()
            ?.trim()
            .orEmpty()
        val durationSec = ((durationMs + 500L) / 1000L).coerceAtLeast(0L)

        return try {
            val searchQuery = if (cleanArtist.isNotEmpty()) {
                "https://lrclib.net/api/search?track_name=${enc(cleanTitle)}&artist_name=${enc(cleanArtist)}"
            } else {
                "https://lrclib.net/api/search?q=${enc(cleanTitle)}"
            }
            val (sCode, sBody) = httpGet(searchQuery)
            if (sCode != 200 || sBody.isNullOrBlank()) return emptyList()

            val arr = JSONArray(sBody)
            val rawTitleLower = rawTitle.lowercase()
            val cleanArtistLower = cleanArtist.lowercase()
            val cleanAlbumLower = rawAlbum.trim().lowercase()

            val scored = ArrayList<Pair<Double, TrackLyrics>>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseTrackJson(trackKey, obj) ?: continue
                if (!parsed.hasSynced) continue
                val s = scoreCandidate(obj, rawTitleLower, cleanArtistLower, cleanAlbumLower, durationSec)
                scored.add(s to parsed)
            }
            scored.sortByDescending { it.first }

            // Deduplicate by first-line timestamp (rounded to 500ms) so cycling jumps to genuinely different timings
            val seenBuckets = HashSet<Long>()
            val distinct = ArrayList<TrackLyrics>()
            for ((_, item) in scored) {
                val bucket = item.syncedLines.firstOrNull()?.timeMs?.div(500L) ?: continue
                if (seenBuckets.add(bucket)) {
                    distinct.add(item)
                }
            }
            distinct
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchFromLrclib(
        trackKey: String,
        rawTitle: String,
        rawArtist: String,
        durationMs: Long = 0L,
        rawAlbum: String = ""
    ): TrackLyrics? {
        val cleanTitle = stripTrackNoise(rawTitle)
        val cleanArtist = rawArtist
            .takeIf { !it.equals("Spotify", ignoreCase = true) && !it.equals("Media", ignoreCase = true) }
            .orEmpty()
            .split(",", ";")
            .firstOrNull()
            ?.trim()
            .orEmpty()
        val cleanAlbum = rawAlbum.trim()
        val durationSec = ((durationMs + 500L) / 1000L).coerceAtLeast(0L)

        return try {
            // 1. Exact endpoint WITH duration & album so LRCLIB returns the exact Spotify edition
            if (cleanArtist.isNotEmpty()) {
                val durParam = if (durationSec > 0L) "&duration=$durationSec" else ""
                val albumParam = if (cleanAlbum.isNotEmpty()) "&album_name=${enc(cleanAlbum)}" else ""
                val getUrl = "https://lrclib.net/api/get?track_name=${enc(cleanTitle)}&artist_name=${enc(cleanArtist)}$albumParam$durParam"
                val (code, body) = httpGet(getUrl)
                if (code == 200 && !body.isNullOrBlank()) {
                    val obj = JSONObject(body)
                    val candDur = obj.optDouble("duration", -1.0)
                    val durOk = durationSec <= 0L || candDur <= 0.0 || kotlin.math.abs(candDur - durationSec) <= 4.0
                    parseTrackJson(trackKey, obj)?.let {
                        if (it.hasSynced && durOk) return it
                    }
                }
            }

            // 2. Search fallback: score ALL candidates by duration closeness + album/version/artist match
            val searchQuery = if (cleanArtist.isNotEmpty()) {
                "https://lrclib.net/api/search?track_name=${enc(cleanTitle)}&artist_name=${enc(cleanArtist)}"
            } else {
                "https://lrclib.net/api/search?q=${enc(cleanTitle)}"
            }
            val (sCode, sBody) = httpGet(searchQuery)
            if (sCode == 200 && !sBody.isNullOrBlank()) {
                val arr = JSONArray(sBody)
                val rawTitleLower = rawTitle.lowercase()
                val cleanArtistLower = cleanArtist.lowercase()
                val cleanAlbumLower = cleanAlbum.lowercase()

                var bestSynced: TrackLyrics? = null
                var bestSyncedScore = Double.NEGATIVE_INFINITY
                var bestPlain: TrackLyrics? = null
                var bestPlainScore = Double.NEGATIVE_INFINITY

                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = parseTrackJson(trackKey, obj) ?: continue
                    val score = scoreCandidate(obj, rawTitleLower, cleanArtistLower, cleanAlbumLower, durationSec)

                    if (parsed.hasSynced && score > bestSyncedScore) {
                        bestSynced = parsed
                        bestSyncedScore = score
                    } else if (!parsed.hasSynced && parsed.hasPlain && score > bestPlainScore) {
                        bestPlain = parsed
                        bestPlainScore = score
                    }
                }

                if (bestSynced != null) return bestSynced
                if (bestPlain != null) return bestPlain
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
                put("offsetMs", lyrics.offsetMs)
                put("versionIndex", lyrics.versionIndex)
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
            val offsetMs = root.optLong("offsetMs", 0L)
            val versionIndex = root.optInt("versionIndex", 0)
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
            if (synced.isEmpty() && plain.isEmpty()) {
                null
            } else {
                TrackLyrics(
                    trackKey = key,
                    syncedLines = synced,
                    plainLines = plain,
                    offsetMs = offsetMs,
                    versionIndex = versionIndex
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
