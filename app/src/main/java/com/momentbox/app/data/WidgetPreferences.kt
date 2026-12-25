package com.momentbox.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "momentbox_prefs")

data class WidgetConfig(
    val quote: String = "Lari sebentar, pulang lebih waras.",
    val zoom: Float = 1.0f,
    val panX: Float = 0.5f,
    val panY: Float = 0.48f,
    val dimPercent: Int = 28,
    val frostedBacking: Boolean = true,
    val hasCustomPhoto: Boolean = false
)

data class MediaPlaybackState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val packageName: String = ""
)

class WidgetPreferences(private val context: Context) {

    private object Keys {
        val QUOTE = stringPreferencesKey("quote")
        val ZOOM = floatPreferencesKey("zoom")
        val PAN_X = floatPreferencesKey("pan_x")
        val PAN_Y = floatPreferencesKey("pan_y")
        val DIM_PERCENT = intPreferencesKey("dim_percent")
        val FROSTED_BACKING = booleanPreferencesKey("frosted_backing")
        val HAS_CUSTOM_PHOTO = booleanPreferencesKey("has_custom_photo")

        val MEDIA_ACTIVE = booleanPreferencesKey("media_active")
        val MEDIA_PLAYING = booleanPreferencesKey("media_playing")
        val MEDIA_TITLE = stringPreferencesKey("media_title")
        val MEDIA_ARTIST = stringPreferencesKey("media_artist")
        val MEDIA_PACKAGE = stringPreferencesKey("media_package")
    }

    val configFlow: Flow<WidgetConfig> = context.dataStore.data.map { prefs ->
        WidgetConfig(
            quote = prefs[Keys.QUOTE] ?: "Lari sebentar, pulang lebih waras.",
            zoom = prefs[Keys.ZOOM] ?: 1.0f,
            panX = prefs[Keys.PAN_X] ?: 0.5f,
            panY = prefs[Keys.PAN_Y] ?: 0.48f,
            dimPercent = prefs[Keys.DIM_PERCENT] ?: 28,
            frostedBacking = prefs[Keys.FROSTED_BACKING] ?: true,
            hasCustomPhoto = prefs[Keys.HAS_CUSTOM_PHOTO] ?: false
        )
    }

    val mediaFlow: Flow<MediaPlaybackState> = context.dataStore.data.map { prefs ->
        MediaPlaybackState(
            isActive = prefs[Keys.MEDIA_ACTIVE] ?: false,
            isPlaying = prefs[Keys.MEDIA_PLAYING] ?: false,
            title = prefs[Keys.MEDIA_TITLE] ?: "",
            artist = prefs[Keys.MEDIA_ARTIST] ?: "",
            packageName = prefs[Keys.MEDIA_PACKAGE] ?: ""
        )
    }

    suspend fun getConfig(): WidgetConfig = configFlow.first()

    suspend fun getMediaState(): MediaPlaybackState = mediaFlow.first()

    suspend fun saveConfig(config: WidgetConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUOTE] = config.quote.take(64)
            prefs[Keys.ZOOM] = config.zoom.coerceIn(1.0f, 2.0f)
            prefs[Keys.PAN_X] = config.panX.coerceIn(0f, 1f)
            prefs[Keys.PAN_Y] = config.panY.coerceIn(0f, 1f)
            prefs[Keys.DIM_PERCENT] = config.dimPercent.coerceIn(0, 75)
            prefs[Keys.FROSTED_BACKING] = config.frostedBacking
            prefs[Keys.HAS_CUSTOM_PHOTO] = config.hasCustomPhoto
        }
    }

    suspend fun saveMediaState(state: MediaPlaybackState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_ACTIVE] = state.isActive
            prefs[Keys.MEDIA_PLAYING] = state.isPlaying
            prefs[Keys.MEDIA_TITLE] = state.title
            prefs[Keys.MEDIA_ARTIST] = state.artist
            prefs[Keys.MEDIA_PACKAGE] = state.packageName
        }
    }
}
