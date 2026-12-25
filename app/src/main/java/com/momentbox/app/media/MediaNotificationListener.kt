package com.momentbox.app.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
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
 * Reads active Spotify (and other media) sessions reliably on Xiaomi HyperOS:
 * - Registers MediaController.Callback & OnActiveSessionsChangedListener explicitly on Main Looper
 *   (fixes Binder-thread Handler crash when Spotify posts track-change notifications).
 * - Exposes live MediaSession snapshot lookup so widget refreshes never show stale track titles.
 * - Drives a lightweight serialized full-widget lyric update (never uses partiallyUpdateAppWidget,
 *   which clears ImageView bitmaps on MIUI/HyperOS launcher).
 */
class MediaNotificationListener : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: WidgetPreferences
    private var activeController: MediaController? = null
    private var sessionsListenerRegistered = false
    private var lyricTickerJob: Job? = null
    private var lastTrackKey: String = ""
    private var lastLyricRenderKey: String = ""

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindPreferredController(controllers)
        }

    private val sessionCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushMediaSnapshot(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushMediaSnapshot(activeController)
        }

        override fun onSessionDestroyed() {
            activeController = null
            scheduleRefreshActiveSession()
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
        mainHandler.post {
            registerSessionsChangedListener()
            refreshActiveSessionOnMain()
        }
    }

    override fun onListenerDisconnected() {
        mainHandler.post {
            unregisterSessionsChangedListener()
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        mainHandler.post {
            refreshActiveSessionOnMain()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        mainHandler.post {
            refreshActiveSessionOnMain()
        }
    }

    override fun onDestroy() {
        lyricTickerJob?.cancel()
        mainHandler.post {
            unregisterSessionsChangedListener()
            try {
                activeController?.unregisterCallback(sessionCallback)
            } catch (_: Exception) {
            }
            activeController = null
        }
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    private fun scheduleRefreshActiveSession() {
        mainHandler.post { refreshActiveSessionOnMain() }
    }

    private fun registerSessionsChangedListener() {
        if (sessionsListenerRegistered) return
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(this, MediaNotificationListener::class.java)
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component, mainHandler)
            sessionsListenerRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterSessionsChangedListener() {
        if (!sessionsListenerRegistered) return
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            manager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: Exception) {
        } finally {
            sessionsListenerRegistered = false
        }
    }

    private fun refreshActiveSessionOnMain() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(this, MediaNotificationListener::class.java)
            val controllers = manager.getActiveSessions(component)
            bindPreferredController(controllers)
        } catch (_: Exception) {
            // Notification Access not granted yet
        }
    }

    private fun bindPreferredController(controllers: List<MediaController>?) {
        val preferred = pickBestController(controllers)
        if (activeController?.sessionToken != preferred?.sessionToken) {
            try {
                activeController?.unregisterCallback(sessionCallback)
            } catch (_: Exception) {
            }
            activeController = preferred
            try {
                // MUST pass mainHandler so callback registration never fails on Binder threads
                activeController?.registerCallback(sessionCallback, mainHandler)
            } catch (_: Exception) {
            }
        }
        pushMediaSnapshot(preferred)
    }

    private fun pushMediaSnapshot(controller: MediaController?) {
        val state = extractPlaybackState(controller)
        scope.launch {
            if (!state.isActive) {
                lyricTickerJob?.cancel()
                prefs.saveMediaState(MediaPlaybackState(isActive = false))
                MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                return@launch
            }

            val trackKey = LyricsRepository.buildTrackKey(state.title, state.artist)
            val trackChanged = trackKey != lastTrackKey
            if (trackChanged) {
                val hadPrevious = lastTrackKey.isNotEmpty()
                lastTrackKey = trackKey
                lastLyricRenderKey = ""
                val cfg = prefs.getConfig()
                if (hadPrevious && cfg.autoSlideOnTrack) {
                    prefs.stepPhoto(1)
                }
            }

            prefs.saveMediaState(state)
            // Update widget IMMEDIATELY (<30ms, zero network blocking, bypasses HyperOS broadcast delay!)
            MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)

            // Fetch & cache LRCLIB lyrics asynchronously on a separate coroutine
            if (LyricsRepository.getCachedOnly(this@MediaNotificationListener, state.title, state.artist) == null) {
                scope.launch {
                    val fetched = LyricsRepository.getOrFetch(
                        this@MediaNotificationListener,
                        state.title,
                        state.artist
                    )
                    if (fetched != null && (fetched.hasSynced || fetched.hasPlain)) {
                        MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                    }
                }
            }

            updateLyricTicker(state.isPlaying)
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
                delay(1100L)
                if (!powerManager.isInteractive) continue

                // Read live controller directly so track changes are caught even if OEM throttled callbacks
                val liveState = readLiveMediaState(this@MediaNotificationListener)
                val media = if (liveState != null) {
                    val prev = prefs.getMediaState()
                    if (liveState.title != prev.title ||
                        liveState.artist != prev.artist ||
                        liveState.isPlaying != prev.isPlaying
                    ) {
                        val newKey = LyricsRepository.buildTrackKey(liveState.title, liveState.artist)
                        if (liveState.isActive && newKey != lastTrackKey) {
                            val hadPrev = lastTrackKey.isNotEmpty()
                            lastTrackKey = newKey
                            lastLyricRenderKey = ""
                            if (hadPrev && prefs.getConfig().autoSlideOnTrack) {
                                prefs.stepPhoto(1)
                            }
                            if (LyricsRepository.getCachedOnly(this@MediaNotificationListener, liveState.title, liveState.artist) == null) {
                                launch {
                                    val f = LyricsRepository.getOrFetch(this@MediaNotificationListener, liveState.title, liveState.artist)
                                    if (f != null) MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                                }
                            }
                        }
                        prefs.saveMediaState(liveState)
                        MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                    }
                    liveState
                } else {
                    prefs.getMediaState()
                }

                if (!media.isActive || !media.isPlaying) break

                val config = prefs.getConfig()
                if (!config.lyricsEnabled) continue

                val lyrics = LyricsRepository.getCachedOnly(
                    this@MediaNotificationListener,
                    media.title,
                    media.artist
                ) ?: continue

                if (lyrics.hasSynced || lyrics.hasPlain) {
                    val rendered = LyricsRepository.buildWidgetLyricSpannable(
                        media = media,
                        lyrics = lyrics,
                        palette = config.palette,
                        lyricsEnabled = true
                    ).toString() + "@" + (media.currentPositionMs() / 900L)

                    if (rendered != lastLyricRenderKey) {
                        lastLyricRenderKey = rendered
                        // Full serialized update using cached 284KB RGB_565 bitmap — never clears photo!
                        MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                    }
                }
            }
        }
    }

    enum class TransportAction { PREV, PLAY_PAUSE, NEXT }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"

        @Volatile
        private var instance: MediaNotificationListener? = null

        private fun pickBestController(controllers: List<MediaController>?): MediaController? {
            if (controllers.isNullOrEmpty()) return null
            // Prefer actively playing Spotify, then playing anything, then paused Spotify, then first
            return controllers.firstOrNull {
                it.packageName == SPOTIFY_PACKAGE && it.playbackState?.state == PlaybackState.STATE_PLAYING
            }
                ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: controllers.firstOrNull { it.packageName == SPOTIFY_PACKAGE }
                ?: controllers.firstOrNull()
        }

        private fun findBestController(context: Context): MediaController? {
            return try {
                val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val component = ComponentName(context, MediaNotificationListener::class.java)
                pickBestController(manager.getActiveSessions(component))
            } catch (_: Exception) {
                null
            }
        }

        private fun extractPlaybackState(controller: MediaController?): MediaPlaybackState {
            if (controller == null) return MediaPlaybackState(isActive = false)
            val meta = controller.metadata
            val playback = controller.playbackState
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                .orEmpty()
            val artistRaw = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                .orEmpty()
            val artist = artistRaw.ifBlank {
                if (controller.packageName == SPOTIFY_PACKAGE) "Spotify" else "Media"
            }
            val durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
            val stateCode = playback?.state ?: PlaybackState.STATE_NONE
            val isPlaying = stateCode == PlaybackState.STATE_PLAYING ||
                stateCode == PlaybackState.STATE_BUFFERING
            val isActive = title.isNotBlank()
            val rawPos = (playback?.position ?: 0L).coerceAtLeast(0L)
            val posUpdateElapsed = playback?.lastPositionUpdateTime?.takeIf { it > 0L }
                ?: SystemClock.elapsedRealtime()

            return MediaPlaybackState(
                isActive = isActive,
                isPlaying = isPlaying,
                title = title,
                artist = artist,
                packageName = controller.packageName,
                durationMs = durationMs,
                positionMs = rawPos,
                positionElapsedRealtimeMs = posUpdateElapsed
            )
        }

        /**
         * Queries MediaSessionManager live so widget updates always get the real current Spotify song
         * even if the background service wasn't woken up yet.
         */
        fun readLiveMediaState(context: Context): MediaPlaybackState? {
            if (!isNotificationAccessEnabled(context)) return null
            return try {
                val ctrl = findBestController(context)
                if (ctrl != null) extractPlaybackState(ctrl) else MediaPlaybackState(isActive = false)
            } catch (_: Exception) {
                null
            }
        }

        fun dispatchTransport(context: Context, action: TransportAction): Boolean {
            val ctrl = findBestController(context) ?: instance?.activeController ?: return false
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
            // Schedule quick follow-up refreshes at 250ms and 750ms after transport command so new metadata reflects immediately
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                delay(250L)
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                delay(500L)
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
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
