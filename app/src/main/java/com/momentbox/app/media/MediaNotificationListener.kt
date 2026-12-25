package com.momentbox.app.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.momentbox.app.data.MediaPlaybackState
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Reads active Spotify (and any other media app) session via MediaSessionManager,
 * dispatches Prev / Play-Pause / Next controls, fetches & caches LRCLIB lyrics,
 * and drives a zero-flicker partial RemoteViews ticker for word-by-word lyrics while playing.
 */
class MediaNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: WidgetPreferences
    private var activeController: MediaController? = null
    private var lyricTickerJob: Job? = null
    private var lastTrackKey: String = ""

    private val sessionCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushMediaSnapshot(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushMediaSnapshot(activeController)
        }

        override fun onSessionDestroyed() {
            activeController = null
            refreshActiveSession()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = WidgetPreferences(this)
        instance = this
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshActiveSession()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActiveSession()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActiveSession()
    }

    override fun onDestroy() {
        lyricTickerJob?.cancel()
        activeController?.unregisterCallback(sessionCallback)
        activeController = null
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshActiveSession() {
        try {
            val preferred = findBestController(this)
            if (activeController?.sessionToken != preferred?.sessionToken) {
                activeController?.unregisterCallback(sessionCallback)
                activeController = preferred
                activeController?.registerCallback(sessionCallback)
            }
            pushMediaSnapshot(preferred)
        } catch (_: SecurityException) {
            // Notification Access has not been granted yet
        }
    }

    private fun pushMediaSnapshot(controller: MediaController?) {
        scope.launch {
            if (controller == null) {
                lyricTickerJob?.cancel()
                prefs.saveMediaState(MediaPlaybackState(isActive = false))
                PhotoProcessor.saveAlbumArt(this@MediaNotificationListener, null)
                MomentBoxWidgetProvider.triggerUpdate(this@MediaNotificationListener)
                return@launch
            }

            val meta = controller.metadata
            val playback = controller.playbackState
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artistRaw = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            val artist = artistRaw.ifBlank {
                if (controller.packageName == SPOTIFY_PACKAGE) "Spotify" else "Media"
            }
            val durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
            val isPlaying = playback?.state == PlaybackState.STATE_PLAYING
            val isActive = title.isNotBlank()

            val rawPos = (playback?.position ?: 0L).coerceAtLeast(0L)
            val posUpdateElapsed = playback?.lastPositionUpdateTime?.takeIf { it > 0L }
                ?: SystemClock.elapsedRealtime()

            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            PhotoProcessor.saveAlbumArt(this@MediaNotificationListener, art)

            val trackKey = LyricsRepository.buildTrackKey(title, artist)
            val trackChanged = isActive && trackKey != lastTrackKey
            if (trackChanged) {
                val hadPrevious = lastTrackKey.isNotEmpty()
                lastTrackKey = trackKey
                val cfg = prefs.getConfig()
                if (hadPrevious && cfg.autoSlideOnTrack) {
                    prefs.stepPhoto(1)
                }
            }

            val state = MediaPlaybackState(
                isActive = isActive,
                isPlaying = isPlaying,
                title = title,
                artist = artist,
                packageName = controller.packageName,
                durationMs = durationMs,
                positionMs = rawPos,
                positionElapsedRealtimeMs = posUpdateElapsed
            )
            prefs.saveMediaState(state)
            MomentBoxWidgetProvider.triggerUpdate(this@MediaNotificationListener)

            // Fetch & cache synced lyrics asynchronously if not cached yet
            if (isActive && LyricsRepository.getCachedOnly(this@MediaNotificationListener, title, artist) == null) {
                scope.launch {
                    val fetched = LyricsRepository.getOrFetch(this@MediaNotificationListener, title, artist)
                    if (fetched != null) {
                        MomentBoxWidgetProvider.triggerUpdate(this@MediaNotificationListener)
                    }
                }
            }

            updateLyricTicker(isPlaying && isActive)
        }
    }

    private fun updateLyricTicker(shouldRun: Boolean) {
        if (!shouldRun) {
            lyricTickerJob?.cancel()
            lyricTickerJob = null
            return
        }
        if (lyricTickerJob?.isActive == true) return

        lyricTickerJob = scope.launch {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            while (isActive) {
                delay(850L)
                val media = prefs.getMediaState()
                if (!media.isActive || !media.isPlaying) break
                // Skip binder updates while phone screen is off to save battery
                if (!powerManager.isInteractive) continue

                val config = prefs.getConfig()
                if (!config.lyricsEnabled) continue

                val lyrics = LyricsRepository.getCachedOnly(
                    this@MediaNotificationListener,
                    media.title,
                    media.artist
                )
                if (lyrics != null && (lyrics.hasSynced || lyrics.hasPlain)) {
                    MomentBoxWidgetProvider.pushPartialLyricsUpdate(
                        this@MediaNotificationListener,
                        media,
                        config,
                        lyrics
                    )
                }
            }
        }
    }

    enum class TransportAction { PREV, PLAY_PAUSE, NEXT }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"

        @Volatile
        private var instance: MediaNotificationListener? = null

        fun getInstance(): MediaNotificationListener? = instance

        private fun findBestController(context: Context): MediaController? {
            return try {
                val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val component = ComponentName(context, MediaNotificationListener::class.java)
                val controllers = manager.getActiveSessions(component)
                controllers.firstOrNull { it.packageName == SPOTIFY_PACKAGE }
                    ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                    ?: controllers.firstOrNull()
            } catch (_: SecurityException) {
                null
            }
        }

        /**
         * Dispatches Prev / Play-Pause / Next even if the listener singleton was recycled by HyperOS.
         */
        fun dispatchTransport(context: Context, action: TransportAction): Boolean {
            val ctrl = instance?.activeController ?: findBestController(context) ?: return false
            when (action) {
                TransportAction.PREV -> ctrl.transportControls.skipToPrevious()
                TransportAction.NEXT -> ctrl.transportControls.skipToNext()
                TransportAction.PLAY_PAUSE -> {
                    if (ctrl.playbackState?.state == PlaybackState.STATE_PLAYING) {
                        ctrl.transportControls.pause()
                    } else {
                        ctrl.transportControls.play()
                    }
                }
            }
            return true
        }

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(context, MediaNotificationListener::class.java).flattenToString()
            return enabled.contains(component)
        }
    }
}
