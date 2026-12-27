package com.momentbox.app.media

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.core.content.ContextCompat
import com.momentbox.app.data.EditorialPalette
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Reads active Spotify (and other media) sessions reliably on Xiaomi HyperOS / Android 15:
 * - Registers MediaController.Callback & OnActiveSessionsChangedListener explicitly on Main Looper.
 * - Uses callback-supplied metadata/playbackState directly and serializes snapshot updates with a
 *   Mutex so rapid track-change transitions never race or kill the lyric ticker.
 * - Auto-rebinds NotificationListenerService when disconnected or after APK updates, plus wakes up
 *   immediately on SCREEN_ON / USER_PRESENT.
 * - Drives a smooth, stuck-proof lyric & track monitor that updates the widget only when the visible
 *   lyric line/word or track state actually changes.
 */
class MediaNotificationListener : NotificationListenerService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val snapshotMutex = Mutex()
    private lateinit var prefs: WidgetPreferences

    @Volatile
    private var activeController: MediaController? = null
    private var sessionsListenerRegistered = false
    private var screenReceiverRegistered = false
    private var lyricTickerJob: Job? = null
    private var lastTrackKey: String = ""
    private var lastLyricRenderKey: String = ""
    private var lastSnapshotState: MediaPlaybackState = MediaPlaybackState()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                lastLyricRenderKey = ""
                mainHandler.post {
                    registerSessionsChangedListener()
                    refreshActiveSessionOnMain(forceWidgetUpdate = true)
                }
            }
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindPreferredController(controllers)
        }

    private val sessionCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushMediaSnapshot(
                controller = activeController,
                overrideMetadata = metadata
            )
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushMediaSnapshot(
                controller = activeController,
                overridePlaybackState = state
            )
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
        fallbackTickerJob?.cancel()
        fallbackTickerJob = null
        registerScreenReceiver()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        fallbackTickerJob?.cancel()
        fallbackTickerJob = null
        mainHandler.post {
            registerSessionsChangedListener()
            refreshActiveSessionOnMain(forceWidgetUpdate = true)
        }
    }

    override fun onListenerDisconnected() {
        mainHandler.post {
            unregisterSessionsChangedListener()
        }
        try {
            NotificationListenerService.requestRebind(ComponentName(this, MediaNotificationListener::class.java))
        } catch (_: Exception) {
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        // Always refresh immediately for Spotify or media-style notifications
        val isMediaNotif = isSpotifyPackage(sbn.packageName) ||
            sbn.notification?.extras?.containsKey("android.mediaSession") == true
        if (isMediaNotif || activeController == null) {
            mainHandler.post {
                refreshActiveSessionOnMain()
            }
        }
        handlePriorityNotificationPosted(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        if (isSpotifyPackage(sbn.packageName) || sbn.packageName == activeController?.packageName) {
            mainHandler.post {
                refreshActiveSessionOnMain()
            }
        }
        handlePriorityNotificationRemoved(sbn)
    }

    private fun handlePriorityNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        val isWa = pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b"
        val isGmail = pkg == "com.google.android.gm"
        if (!isWa && !isGmail) return
        val notif = sbn.notification ?: return
        if ((notif.flags and android.app.Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notif.extras ?: return
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(android.app.Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val key = sbn.key ?: "$pkg:$title"
        val source = if (isWa) "WA" else "Gmail"
        val combinedLower = "$title $text".lowercase(java.util.Locale.getDefault())

        scope.launch {
            try {
                val hubPrefs = com.momentbox.app.data.HaysHubPreferences(this@MediaNotificationListener)
                val hub = hubPrefs.getState()
                val rawKeywords = if (isWa) hub.priorityWaKeywords else hub.priorityGmailKeywords
                val keywords = rawKeywords.split(",").map { it.trim().lowercase(java.util.Locale.getDefault()) }.filter { it.isNotEmpty() }
                val matched = keywords.isEmpty() || keywords.any { kw -> combinedLower.contains(kw) }
                if (!matched) return@launch

                hubPrefs.upsertPriorityMessage(
                    com.momentbox.app.data.PriorityMessage(
                        key = key,
                        source = source,
                        sender = title.take(36),
                        snippet = text.replace("\n", " ").take(90),
                        timestampMillis = System.currentTimeMillis()
                    )
                )
                MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
            } catch (_: Exception) {
            }
        }
    }

    private fun handlePriorityNotificationRemoved(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b" && pkg != "com.google.android.gm") return
        val key = sbn.key ?: return
        scope.launch {
            try {
                val hubPrefs = com.momentbox.app.data.HaysHubPreferences(this@MediaNotificationListener)
                hubPrefs.removePriorityMessage(key)
                MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroy() {
        lyricTickerJob?.cancel()
        unregisterScreenReceiver()
        mainHandler.post {
            unregisterSessionsChangedListener()
            try {
                activeController?.unregisterCallback(sessionCallback)
            } catch (_: Exception) {
            }
            activeController = null
        }
        if (instance === this) {
            instance = null
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        } finally {
            screenReceiverRegistered = false
        }
    }

    private fun scheduleRefreshActiveSession(forceWidgetUpdate: Boolean = false) {
        mainHandler.post { refreshActiveSessionOnMain(forceWidgetUpdate) }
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

    private fun refreshActiveSessionOnMain(forceWidgetUpdate: Boolean = false) {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(this, MediaNotificationListener::class.java)
            val controllers = manager.getActiveSessions(component)
            bindPreferredController(controllers, forceWidgetUpdate)
        } catch (_: Exception) {
            // Notification Access not granted yet
        }
    }

    private fun bindPreferredController(
        controllers: List<MediaController>?,
        forceWidgetUpdate: Boolean = false
    ) {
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
        pushMediaSnapshot(preferred, forceWidgetUpdate = forceWidgetUpdate)
    }

    private fun pushMediaSnapshot(
        controller: MediaController?,
        overrideMetadata: MediaMetadata? = null,
        overridePlaybackState: PlaybackState? = null,
        forceWidgetUpdate: Boolean = false
    ) {
        val state = extractPlaybackState(controller, overrideMetadata, overridePlaybackState)
        scope.launch {
            snapshotMutex.withLock {
                if (!state.isActive) {
                    val wasActive = lastSnapshotState.isActive
                    lastSnapshotState = MediaPlaybackState(isActive = false)
                    prefs.saveMediaState(lastSnapshotState)
                    if (wasActive || forceWidgetUpdate) {
                        lastLyricRenderKey = ""
                        MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                    }
                    // Do NOT cancel lyricTickerJob immediately: Spotify briefly drops metadata during track switches.
                    return@withLock
                }

                val trackKey = LyricsRepository.buildTrackKey(state.title, state.artist, state.durationMs)
                val trackChanged = trackKey != lastTrackKey
                val stateChanged = forceWidgetUpdate || trackChanged || state.hasMeaningfulChangeFrom(lastSnapshotState)

                if (trackChanged) {
                    val hadPrevious = lastTrackKey.isNotEmpty()
                    lastTrackKey = trackKey
                    lastLyricRenderKey = ""
                    val artMeta = overrideMetadata ?: controller?.metadata
                    val artBmp = artMeta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                        ?: artMeta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    if (artBmp != null) {
                        PhotoProcessor.saveAlbumArt(this@MediaNotificationListener, artBmp)
                    }
                    if (hadPrevious) {
                        stepAutoSlideWidgets(this@MediaNotificationListener, prefs)
                    }
                }

                lastSnapshotState = state
                if (stateChanged) {
                    prefs.saveMediaState(state)
                    // Update widget IMMEDIATELY (<30ms, zero network blocking, bypasses HyperOS broadcast delay!)
                    MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                }

                // Fetch & cache LRCLIB lyrics asynchronously on a separate coroutine
                if (LyricsRepository.shouldAttemptFetch(this@MediaNotificationListener, state.title, state.artist, state.durationMs)) {
                    val fetchTitle = state.title
                    val fetchArtist = state.artist
                    val fetchDur = state.durationMs
                    val fetchAlbum = state.album
                    scope.launch {
                        val fetched = LyricsRepository.getOrFetch(
                            this@MediaNotificationListener,
                            fetchTitle,
                            fetchArtist,
                            fetchDur,
                            fetchAlbum
                        )
                        if (fetched != null && (fetched.hasSynced || fetched.hasPlain)) {
                            lastLyricRenderKey = ""
                            MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                        }
                    }
                }

                if (state.isPlaying) {
                    ensureLyricTickerRunning()
                }
            }
        }
    }

    private fun ensureLyricTickerRunning() {
        if (lyricTickerJob?.isActive == true) return

        lyricTickerJob = scope.launch {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            var idleTicks = 0

            while (isActive) {
                delay(TICK_INTERVAL_MS)
                if (!powerManager.isInteractive) continue

                // Re-query MediaSessionManager live every tick so track changes are caught immediately
                // even if HyperOS throttled MediaController.Callback or Spotify recreated its session.
                val liveController = findBestController(this@MediaNotificationListener)
                if (liveController?.sessionToken != activeController?.sessionToken) {
                    mainHandler.post {
                        refreshActiveSessionOnMain()
                    }
                }

                val liveState = if (liveController != null) {
                    extractPlaybackState(liveController)
                } else {
                    readLiveMediaState(this@MediaNotificationListener)
                }

                val media = if (liveState != null) {
                    snapshotMutex.withLock {
                        val prev = prefs.getMediaState()
                        val trackKey = LyricsRepository.buildTrackKey(liveState.title, liveState.artist, liveState.durationMs)
                        val trackChanged = liveState.isActive && trackKey != lastTrackKey

                        if (trackChanged) {
                            val hadPrev = lastTrackKey.isNotEmpty()
                            lastTrackKey = trackKey
                            lastLyricRenderKey = ""
                            if (hadPrev) {
                                stepAutoSlideWidgets(this@MediaNotificationListener, prefs)
                            }
                        }

                        if (trackChanged || liveState.hasMeaningfulChangeFrom(prev)) {
                            lastSnapshotState = liveState
                            prefs.saveMediaState(liveState)
                            lastLyricRenderKey = ""
                            MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                        }
                    }
                    liveState
                } else {
                    prefs.getMediaState()
                }

                if (!media.isActive || !media.isPlaying) {
                    idleTicks++
                    // Keep alive for ~14 seconds through brief pauses/buffering/track transitions
                    if (idleTicks >= MAX_IDLE_TICKS) break
                    continue
                }
                idleTicks = 0

                val (anyLyricsEnabled, includeProgressBar) = inspectActiveWidgetNeeds(this@MediaNotificationListener, prefs)

                if (anyLyricsEnabled) {
                    val lyrics = LyricsRepository.getCachedOnly(
                        this@MediaNotificationListener,
                        media.title,
                        media.artist,
                        media.durationMs
                    )
                    if (lyrics == null && LyricsRepository.shouldAttemptFetch(
                            this@MediaNotificationListener,
                            media.title,
                            media.artist,
                            media.durationMs
                        )
                    ) {
                        val fetchTitle = media.title
                        val fetchArtist = media.artist
                        val fetchDur = media.durationMs
                        val fetchAlbum = media.album
                        launch {
                            val fetched = LyricsRepository.getOrFetch(
                                this@MediaNotificationListener,
                                fetchTitle,
                                fetchArtist,
                                fetchDur,
                                fetchAlbum
                            )
                            if (fetched != null && (fetched.hasSynced || fetched.hasPlain)) {
                                lastLyricRenderKey = ""
                                MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                            }
                        }
                    }

                    val sig = LyricsRepository.computeRenderSignature(
                        media = media,
                        lyrics = lyrics,
                        lyricsEnabled = true,
                        includeProgressBar = includeProgressBar
                    )
                    if (sig != lastLyricRenderKey) {
                        lastLyricRenderKey = sig
                        MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                    }
                } else if (includeProgressBar) {
                    val sig = LyricsRepository.computeRenderSignature(
                        media = media,
                        lyrics = null,
                        lyricsEnabled = false,
                        includeProgressBar = true
                    )
                    if (sig != lastLyricRenderKey) {
                        lastLyricRenderKey = sig
                        MomentBoxWidgetProvider.requestDirectUpdate(this@MediaNotificationListener)
                    }
                }
            }
        }
    }

    enum class TransportAction { PREV, PLAY_PAUSE, NEXT }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"
        private const val TICK_INTERVAL_MS = 550L
        private const val MAX_IDLE_TICKS = 25 // ~14s grace period across pauses / track switches

        @Volatile
        private var instance: MediaNotificationListener? = null

        private val companionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var fallbackTickerJob: Job? = null
        private var lastFallbackTrackKey: String = ""
        private var lastFallbackRenderKey: String = ""

        fun isServiceBound(): Boolean = instance != null

        private suspend fun stepAutoSlideWidgets(context: Context, prefs: WidgetPreferences) {
            val ids = MomentBoxWidgetProvider.getActiveWidgetIds(context)
            if (ids.isEmpty()) {
                if (prefs.getConfig().autoSlideOnTrack) prefs.stepPhoto(1)
                return
            }
            for (id in ids) {
                if (prefs.getConfigForWidget(id).autoSlideOnTrack) {
                    prefs.stepPhotoForWidget(id, 1)
                }
            }
        }

        private suspend fun inspectActiveWidgetNeeds(
            context: Context,
            prefs: WidgetPreferences
        ): Pair<Boolean, Boolean> {
            val ids = MomentBoxWidgetProvider.getActiveWidgetIds(context)
            if (ids.isEmpty()) {
                val cfg = prefs.getConfig()
                val bar = cfg.palette == EditorialPalette.BRAUN || cfg.palette == EditorialPalette.RAMS_SNOW
                return cfg.lyricsEnabled to bar
            }
            var anyLyrics = false
            var anyBar = false
            for (id in ids) {
                val cfg = prefs.getConfigForWidget(id)
                if (cfg.lyricsEnabled) anyLyrics = true
                if (cfg.palette == EditorialPalette.BRAUN || cfg.palette == EditorialPalette.RAMS_SNOW) {
                    anyBar = true
                }
            }
            return anyLyrics to anyBar
        }

        private fun isSpotifyPackage(pkg: String?): Boolean {
            return pkg != null && (pkg == SPOTIFY_PACKAGE || pkg.startsWith("com.spotify."))
        }

        private fun isPlayingOrBuffering(stateCode: Int?): Boolean {
            return stateCode == PlaybackState.STATE_PLAYING || stateCode == PlaybackState.STATE_BUFFERING
        }

        private fun pickBestController(controllers: List<MediaController>?): MediaController? {
            if (controllers.isNullOrEmpty()) return null
            // Prefer actively playing/buffering Spotify, then playing anything, then paused Spotify, then first
            return controllers.firstOrNull {
                isSpotifyPackage(it.packageName) && isPlayingOrBuffering(it.playbackState?.state)
            }
                ?: controllers.firstOrNull { isPlayingOrBuffering(it.playbackState?.state) }
                ?: controllers.firstOrNull { isSpotifyPackage(it.packageName) }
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

        private fun extractPlaybackState(
            controller: MediaController?,
            overrideMetadata: MediaMetadata? = null,
            overridePlaybackState: PlaybackState? = null
        ): MediaPlaybackState {
            if (controller == null) return MediaPlaybackState(isActive = false)
            val meta = overrideMetadata ?: controller.metadata
            val playback = overridePlaybackState ?: controller.playbackState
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
                if (isSpotifyPackage(controller.packageName)) "Spotify" else "Media"
            }
            val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
            val durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
            val stateCode = playback?.state ?: PlaybackState.STATE_NONE
            val isBuffering = stateCode == PlaybackState.STATE_BUFFERING
            val isPlaying = isPlayingOrBuffering(stateCode)
            val isActive = title.isNotBlank()
            val rawPos = (playback?.position ?: 0L).coerceAtLeast(0L)
            val posUpdateElapsed = if (isBuffering) {
                0L
            } else {
                playback?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
            }
            val speed = if (isBuffering) 0f else (playback?.playbackSpeed?.takeIf { it > 0f } ?: 1.0f)

            return MediaPlaybackState(
                isActive = isActive,
                isPlaying = isPlaying,
                title = title,
                artist = artist,
                album = album,
                packageName = controller.packageName,
                durationMs = durationMs,
                positionMs = rawPos,
                positionElapsedRealtimeMs = posUpdateElapsed,
                playbackSpeed = speed
            )
        }

        /**
         * Requests Android/HyperOS to rebind MediaNotificationListener whenever Notification Access
         * is granted but the service isn't currently bound (e.g. after APK update or HyperOS cleanup).
         */
        fun ensureServiceConnected(context: Context) {
            val appCtx = context.applicationContext
            if (!isNotificationAccessEnabled(appCtx)) return
            if (instance == null) {
                try {
                    NotificationListenerService.requestRebind(ComponentName(appCtx, MediaNotificationListener::class.java))
                } catch (_: Exception) {
                }
            }
        }

        /**
         * Ensures the listener is bound AND the lyric/track ticker is running whenever media is playing.
         * If HyperOS hasn't finished rebinding the NotificationListenerService yet, runs a lightweight
         * fallback monitor until the service takes over.
         */
        fun ensureConnectedAndTicking(
            context: Context,
            knownMedia: MediaPlaybackState? = null
        ) {
            val appCtx = context.applicationContext
            if (!isNotificationAccessEnabled(appCtx)) return

            val svc = instance
            if (svc != null) {
                fallbackTickerJob?.cancel()
                fallbackTickerJob = null
                if (knownMedia == null) {
                    svc.scheduleRefreshActiveSession(forceWidgetUpdate = false)
                } else if (knownMedia.isActive && knownMedia.isPlaying) {
                    svc.ensureLyricTickerRunning()
                }
                return
            }

            // Service is not bound yet -> request system rebind immediately
            ensureServiceConnected(appCtx)

            // Start fallback ticker if media is active/playing so widget doesn't freeze while waiting for rebind
            val shouldStartFallback = knownMedia == null || (knownMedia.isActive && knownMedia.isPlaying)
            if (!shouldStartFallback || fallbackTickerJob?.isActive == true) return

            fallbackTickerJob = companionScope.launch {
                val powerManager = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
                val prefs = WidgetPreferences(appCtx)
                var idleTicks = 0

                while (isActive) {
                    delay(TICK_INTERVAL_MS)
                    // Hand off cleanly once NotificationListenerService finishes rebinding
                    if (instance != null) {
                        instance?.ensureLyricTickerRunning()
                        break
                    }
                    if (!powerManager.isInteractive) continue

                    val liveState = readLiveMediaState(appCtx) ?: break
                    val prev = prefs.getMediaState()
                    val trackKey = LyricsRepository.buildTrackKey(liveState.title, liveState.artist, liveState.durationMs)
                    val trackChanged = liveState.isActive && trackKey != lastFallbackTrackKey

                    if (trackChanged) {
                        val hadPrev = lastFallbackTrackKey.isNotEmpty()
                        lastFallbackTrackKey = trackKey
                        lastFallbackRenderKey = ""
                        if (hadPrev && prefs.getConfig().autoSlideOnTrack) {
                            prefs.stepPhoto(1)
                        }
                    }

                    if (trackChanged || liveState.hasMeaningfulChangeFrom(prev)) {
                        prefs.saveMediaState(liveState)
                        lastFallbackRenderKey = ""
                        MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                    }

                    if (!liveState.isActive || !liveState.isPlaying) {
                        idleTicks++
                        if (idleTicks >= MAX_IDLE_TICKS) break
                        continue
                    }
                    idleTicks = 0

                    val config = prefs.getConfig()
                    val includeProgressBar = config.palette == EditorialPalette.BRAUN ||
                        config.palette == EditorialPalette.RAMS_SNOW
                    if (config.lyricsEnabled) {
                        val lyrics = LyricsRepository.getCachedOnly(appCtx, liveState.title, liveState.artist, liveState.durationMs)
                        if (lyrics == null && LyricsRepository.shouldAttemptFetch(appCtx, liveState.title, liveState.artist, liveState.durationMs)) {
                            val t = liveState.title
                            val a = liveState.artist
                            val d = liveState.durationMs
                            launch {
                                val fetched = LyricsRepository.getOrFetch(appCtx, t, a, d)
                                if (fetched != null && (fetched.hasSynced || fetched.hasPlain)) {
                                    lastFallbackRenderKey = ""
                                    MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                                }
                            }
                        }
                        val sig = LyricsRepository.computeRenderSignature(
                            media = liveState,
                            lyrics = lyrics,
                            lyricsEnabled = true,
                            includeProgressBar = includeProgressBar
                        )
                        if (sig != lastFallbackRenderKey) {
                            lastFallbackRenderKey = sig
                            MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                        }
                    } else if (includeProgressBar) {
                        val sig = LyricsRepository.computeRenderSignature(
                            media = liveState,
                            lyrics = null,
                            lyricsEnabled = false,
                            includeProgressBar = true
                        )
                        if (sig != lastFallbackRenderKey) {
                            lastFallbackRenderKey = sig
                            MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                        }
                    }
                }
            }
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
            val appCtx = context.applicationContext
            ensureServiceConnected(appCtx)
            val ctrl = findBestController(appCtx) ?: instance?.activeController ?: return false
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
            // Schedule quick follow-up refreshes after transport command so new metadata reflects immediately
            companionScope.launch {
                delay(250L)
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                delay(550L)
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                ensureConnectedAndTicking(appCtx)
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
