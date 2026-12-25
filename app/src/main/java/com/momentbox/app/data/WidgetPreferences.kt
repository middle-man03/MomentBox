package com.momentbox.app.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "momentbox_prefs")

enum class QuoteAlign(val id: String, val label: String) {
    LEFT("left", "Kiri"),
    CENTER("center", "Tengah"),
    RIGHT("right", "Kanan");

    companion object {
        fun fromId(id: String?): QuoteAlign = entries.firstOrNull { it.id == id } ?: CENTER
    }
}

enum class EditorialPalette(
    val id: String,
    val displayName: String,
    val cardHex: Int,
    val borderHex: Int,
    val dividerHex: Int,
    val textHex: Int,
    val mutedHex: Int,
    val pillBgHex: Int,
    val pillBorderHex: Int,
    val pillTextHex: Int,
    val btnPrimaryBgHex: Int,
    val btnPrimaryTextHex: Int,
    val btnSecBgHex: Int,
    val btnSecTextHex: Int,
    val rowBgHex: Int,
    val dotActiveHex: Int,
    val checkHex: Int,
    val spotifyHex: Int
) {
    NAVY(
        id = "navy",
        displayName = "Midnight Navy",
        cardHex = 0xFF0F172A.toInt(),
        borderHex = 0xFF1E293B.toInt(),
        dividerHex = 0xFF1E293B.toInt(),
        textHex = 0xFFF1F5F9.toInt(),
        mutedHex = 0xFF94A3B8.toInt(),
        pillBgHex = 0xFF1E293B.toInt(),
        pillBorderHex = 0xFF334155.toInt(),
        pillTextHex = 0xFFE2E8F0.toInt(),
        btnPrimaryBgHex = 0xFFE2E8F0.toInt(),
        btnPrimaryTextHex = 0xFF0F172A.toInt(),
        btnSecBgHex = 0xFF1E293B.toInt(),
        btnSecTextHex = 0xFFCBD5E1.toInt(),
        rowBgHex = 0xFF162033.toInt(),
        dotActiveHex = 0xFF93C5FD.toInt(),
        checkHex = 0xFF38BDF8.toInt(),
        spotifyHex = 0xFF4ADE80.toInt()
    ),
    FOREST(
        id = "forest",
        displayName = "Deep Forest",
        cardHex = 0xFF0E1A16.toInt(),
        borderHex = 0xFF1E332B.toInt(),
        dividerHex = 0xFF1C2F28.toInt(),
        textHex = 0xFFECF2EE.toInt(),
        mutedHex = 0xFF8FA89C.toInt(),
        pillBgHex = 0xFF1A2D26.toInt(),
        pillBorderHex = 0xFF2A453B.toInt(),
        pillTextHex = 0xFFDCE8E2.toInt(),
        btnPrimaryBgHex = 0xFFDCE8E2.toInt(),
        btnPrimaryTextHex = 0xFF0E1A16.toInt(),
        btnSecBgHex = 0xFF1A2D26.toInt(),
        btnSecTextHex = 0xFFC3D6CC.toInt(),
        rowBgHex = 0xFF15251F.toInt(),
        dotActiveHex = 0xFFA7F3D0.toInt(),
        checkHex = 0xFF34D399.toInt(),
        spotifyHex = 0xFF4ADE80.toInt()
    ),
    SLATE(
        id = "slate",
        displayName = "Obsidian Slate",
        cardHex = 0xFF141416.toInt(),
        borderHex = 0xFF27272A.toInt(),
        dividerHex = 0xFF27272A.toInt(),
        textHex = 0xFFF4F4F5.toInt(),
        mutedHex = 0xFFA1A1AA.toInt(),
        pillBgHex = 0xFF222226.toInt(),
        pillBorderHex = 0xFF323238.toInt(),
        pillTextHex = 0xFFE4E4E7.toInt(),
        btnPrimaryBgHex = 0xFFF4F4F5.toInt(),
        btnPrimaryTextHex = 0xFF141416.toInt(),
        btnSecBgHex = 0xFF222226.toInt(),
        btnSecTextHex = 0xFFD4D4D8.toInt(),
        rowBgHex = 0xFF1C1C1F.toInt(),
        dotActiveHex = 0xFFE4E4E7.toInt(),
        checkHex = 0xFFA1A1AA.toInt(),
        spotifyHex = 0xFF4ADE80.toInt()
    ),
    ESPRESSO(
        id = "espresso",
        displayName = "Espresso Noir",
        cardHex = 0xFF1A1512.toInt(),
        borderHex = 0xFF322923.toInt(),
        dividerHex = 0xFF2C241E.toInt(),
        textHex = 0xFFF3ECE4.toInt(),
        mutedHex = 0xFFB0A092.toInt(),
        pillBgHex = 0xFF2A221D.toInt(),
        pillBorderHex = 0xFF3E332B.toInt(),
        pillTextHex = 0xFFE8DED3.toInt(),
        btnPrimaryBgHex = 0xFFE8DED3.toInt(),
        btnPrimaryTextHex = 0xFF1A1512.toInt(),
        btnSecBgHex = 0xFF2A221D.toInt(),
        btnSecTextHex = 0xFFD5C7B8.toInt(),
        rowBgHex = 0xFF231C18.toInt(),
        dotActiveHex = 0xFFD6B89A.toInt(),
        checkHex = 0xFFC49A6C.toInt(),
        spotifyHex = 0xFF4ADE80.toInt()
    );

    companion object {
        fun fromId(id: String?): EditorialPalette = entries.firstOrNull { it.id == id } ?: NAVY
    }
}

data class WidgetConfig(
    val quote: String = "Lari sebentar, pulang waras",
    val quoteAlign: QuoteAlign = QuoteAlign.CENTER,
    val palette: EditorialPalette = EditorialPalette.NAVY,
    val zoom: Float = 1.0f,
    val panX: Float = 0.5f,
    val panY: Float = 0.48f,
    val dimPercent: Int = 8,
    val hasCustomPhoto: Boolean = false,
    val photoFiles: List<String> = emptyList(),
    val activePhotoIndex: Int = 0,
    val autoSlideOnTrack: Boolean = false,
    val lyricsEnabled: Boolean = true,
    val drawerOpen: Boolean = false
)

data class MediaPlaybackState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val packageName: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionElapsedRealtimeMs: Long = 0L
) {
    fun currentPositionMs(): Long {
        if (!isActive) return 0L
        if (!isPlaying || positionElapsedRealtimeMs <= 0L) return positionMs.coerceAtLeast(0L)
        val delta = (SystemClock.elapsedRealtime() - positionElapsedRealtimeMs).coerceAtLeast(0L)
        val est = positionMs + delta
        return if (durationMs > 0L) est.coerceIn(0L, durationMs) else est.coerceAtLeast(0L)
    }
}

class WidgetPreferences(private val context: Context) {

    private object Keys {
        val QUOTE = stringPreferencesKey("quote")
        val QUOTE_ALIGN = stringPreferencesKey("quote_align")
        val PALETTE = stringPreferencesKey("editorial_palette")
        val ZOOM = floatPreferencesKey("zoom")
        val PAN_X = floatPreferencesKey("pan_x")
        val PAN_Y = floatPreferencesKey("pan_y")
        val DIM_PERCENT = intPreferencesKey("dim_percent_v2")
        val HAS_CUSTOM_PHOTO = booleanPreferencesKey("has_custom_photo")
        val PHOTO_FILES = stringPreferencesKey("photo_files_csv")
        val ACTIVE_PHOTO_INDEX = intPreferencesKey("active_photo_index")
        val AUTO_SLIDE_ON_TRACK = booleanPreferencesKey("auto_slide_on_track")
        val LYRICS_ENABLED = booleanPreferencesKey("lyrics_enabled")
        val DRAWER_OPEN = booleanPreferencesKey("drawer_open")

        val MEDIA_ACTIVE = booleanPreferencesKey("media_active")
        val MEDIA_PLAYING = booleanPreferencesKey("media_playing")
        val MEDIA_TITLE = stringPreferencesKey("media_title")
        val MEDIA_ARTIST = stringPreferencesKey("media_artist")
        val MEDIA_PACKAGE = stringPreferencesKey("media_package")
        val MEDIA_DURATION_MS = longPreferencesKey("media_duration_ms")
        val MEDIA_POSITION_MS = longPreferencesKey("media_position_ms")
        val MEDIA_POS_ELAPSED_MS = longPreferencesKey("media_pos_elapsed_ms")
    }

    val configFlow: Flow<WidgetConfig> = context.dataStore.data.map { prefs ->
        val files = prefs[Keys.PHOTO_FILES]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val hasPhoto = files.isNotEmpty() || (prefs[Keys.HAS_CUSTOM_PHOTO] ?: false)
        val rawIdx = prefs[Keys.ACTIVE_PHOTO_INDEX] ?: 0
        val safeIdx = if (files.isEmpty()) 0 else rawIdx.coerceIn(0, files.lastIndex)

        WidgetConfig(
            quote = prefs[Keys.QUOTE] ?: "Lari sebentar, pulang waras",
            quoteAlign = QuoteAlign.fromId(prefs[Keys.QUOTE_ALIGN]),
            palette = EditorialPalette.fromId(prefs[Keys.PALETTE]),
            zoom = prefs[Keys.ZOOM] ?: 1.0f,
            panX = prefs[Keys.PAN_X] ?: 0.5f,
            panY = prefs[Keys.PAN_Y] ?: 0.48f,
            dimPercent = prefs[Keys.DIM_PERCENT] ?: 8,
            hasCustomPhoto = hasPhoto,
            photoFiles = files,
            activePhotoIndex = safeIdx,
            autoSlideOnTrack = prefs[Keys.AUTO_SLIDE_ON_TRACK] ?: false,
            lyricsEnabled = prefs[Keys.LYRICS_ENABLED] ?: true,
            drawerOpen = prefs[Keys.DRAWER_OPEN] ?: false
        )
    }

    val mediaFlow: Flow<MediaPlaybackState> = context.dataStore.data.map { prefs ->
        MediaPlaybackState(
            isActive = prefs[Keys.MEDIA_ACTIVE] ?: false,
            isPlaying = prefs[Keys.MEDIA_PLAYING] ?: false,
            title = prefs[Keys.MEDIA_TITLE] ?: "",
            artist = prefs[Keys.MEDIA_ARTIST] ?: "",
            packageName = prefs[Keys.MEDIA_PACKAGE] ?: "",
            durationMs = prefs[Keys.MEDIA_DURATION_MS] ?: 0L,
            positionMs = prefs[Keys.MEDIA_POSITION_MS] ?: 0L,
            positionElapsedRealtimeMs = prefs[Keys.MEDIA_POS_ELAPSED_MS] ?: 0L
        )
    }

    suspend fun getConfig(): WidgetConfig = configFlow.first()

    suspend fun getMediaState(): MediaPlaybackState = mediaFlow.first()

    suspend fun saveConfig(config: WidgetConfig) {
        context.dataStore.edit { prefs ->
            val cleanFiles = config.photoFiles.map { it.trim() }.filter { it.isNotEmpty() }
            val safeIdx = if (cleanFiles.isEmpty()) 0 else config.activePhotoIndex.coerceIn(0, cleanFiles.lastIndex)
            prefs[Keys.QUOTE] = config.quote.take(72)
            prefs[Keys.QUOTE_ALIGN] = config.quoteAlign.id
            prefs[Keys.PALETTE] = config.palette.id
            prefs[Keys.ZOOM] = config.zoom.coerceIn(1.0f, 2.0f)
            prefs[Keys.PAN_X] = config.panX.coerceIn(0f, 1f)
            prefs[Keys.PAN_Y] = config.panY.coerceIn(0f, 1f)
            prefs[Keys.DIM_PERCENT] = config.dimPercent.coerceIn(0, 65)
            prefs[Keys.PHOTO_FILES] = cleanFiles.joinToString("|")
            prefs[Keys.HAS_CUSTOM_PHOTO] = cleanFiles.isNotEmpty() || config.hasCustomPhoto
            prefs[Keys.ACTIVE_PHOTO_INDEX] = safeIdx
            prefs[Keys.AUTO_SLIDE_ON_TRACK] = config.autoSlideOnTrack
            prefs[Keys.LYRICS_ENABLED] = config.lyricsEnabled
            prefs[Keys.DRAWER_OPEN] = config.drawerOpen
        }
    }

    suspend fun stepPhoto(delta: Int) {
        context.dataStore.edit { prefs ->
            val files = prefs[Keys.PHOTO_FILES]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            if (files.size >= 2) {
                val cur = (prefs[Keys.ACTIVE_PHOTO_INDEX] ?: 0).coerceIn(0, files.lastIndex)
                val next = ((cur + delta) % files.size + files.size) % files.size
                prefs[Keys.ACTIVE_PHOTO_INDEX] = next
            }
        }
    }

    suspend fun toggleDrawer(): Boolean {
        var nowOpen = false
        context.dataStore.edit { prefs ->
            nowOpen = !(prefs[Keys.DRAWER_OPEN] ?: false)
            prefs[Keys.DRAWER_OPEN] = nowOpen
        }
        return nowOpen
    }

    suspend fun setDrawerOpen(open: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRAWER_OPEN] = open
        }
    }

    suspend fun saveMediaState(state: MediaPlaybackState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_ACTIVE] = state.isActive
            prefs[Keys.MEDIA_PLAYING] = state.isPlaying
            prefs[Keys.MEDIA_TITLE] = state.title
            prefs[Keys.MEDIA_ARTIST] = state.artist
            prefs[Keys.MEDIA_PACKAGE] = state.packageName
            prefs[Keys.MEDIA_DURATION_MS] = state.durationMs
            prefs[Keys.MEDIA_POSITION_MS] = state.positionMs
            prefs[Keys.MEDIA_POS_ELAPSED_MS] = state.positionElapsedRealtimeMs
        }
    }
}
