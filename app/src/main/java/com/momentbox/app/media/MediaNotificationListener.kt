package com.momentbox.app.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.momentbox.app.data.MediaPlaybackState
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Reads active Spotify (and any other media app) session 100% offline via MediaSessionManager.
 * No internet, no Spotify OAuth, no API key required.
 */
class MediaNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: WidgetPreferences
    private var activeController: MediaController? = null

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
        activeController?.unregisterCallback(sessionCallback)
        activeController = null
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshActiveSession() {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(this, MediaNotificationListener::class.java)
            val controllers = manager.getActiveSessions(component)

            // Prefer Spotify if active, otherwise fall back to any playing media controller
            val preferred = controllers.firstOrNull { it.packageName == SPOTIFY_PACKAGE }
                ?: controllers.firstOrNull {
                    it.playbackState?.state == PlaybackState.STATE_PLAYING
                }
                ?: controllers.firstOrNull()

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
                prefs.saveMediaState(MediaPlaybackState(isActive = false))
                PhotoProcessor.saveAlbumArt(this@MediaNotificationListener, null)
                MomentBoxWidgetProvider.triggerUpdate(this@MediaNotificationListener)
                return@launch
            }

            val meta = controller.metadata
            val playback = controller.playbackState
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            val isPlaying = playback?.state == PlaybackState.STATE_PLAYING
            val isActive = title.isNotBlank()

            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            PhotoProcessor.saveAlbumArt(this@MediaNotificationListener, art)

            prefs.saveMediaState(
                MediaPlaybackState(
                    isActive = isActive,
                    isPlaying = isPlaying,
                    title = title,
                    artist = artist.ifBlank {
                        if (controller.packageName == SPOTIFY_PACKAGE) "Spotify" else "Media"
                    },
                    packageName = controller.packageName
                )
            )
            MomentBoxWidgetProvider.triggerUpdate(this@MediaNotificationListener)
        }
    }

    fun togglePlayPause(): Boolean {
        val ctrl = activeController ?: return false
        val state = ctrl.playbackState?.state
        return if (state == PlaybackState.STATE_PLAYING) {
            ctrl.transportControls.pause()
            true
        } else {
            ctrl.transportControls.play()
            true
        }
    }

    fun skipToNext(): Boolean {
        val ctrl = activeController ?: return false
        ctrl.transportControls.skipToNext()
        return true
    }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"

        @Volatile
        private var instance: MediaNotificationListener? = null

        fun getInstance(): MediaNotificationListener? = instance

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
