package com.momentbox.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import com.momentbox.app.MainActivity
import com.momentbox.app.MomentBoxApp
import com.momentbox.app.R
import com.momentbox.app.data.DrawerTab
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.NoteEntity
import com.momentbox.app.data.QuoteAlign
import com.momentbox.app.data.ReminderEntity
import com.momentbox.app.data.ThemeArchetype
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.media.LyricsRepository
import com.momentbox.app.media.MediaNotificationListener
import com.momentbox.app.media.PhotoProcessor
import com.momentbox.app.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

class MomentBoxWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                performSerializedUpdate(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                performSerializedUpdate(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                val prefs = WidgetPreferences(appCtx)
                for (id in appWidgetIds) {
                    prefs.removeWidgetConfig(id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appCtx = context.applicationContext
        val targetWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ).takeIf { it > 0 }
        when (intent.action) {
            ACTION_PREV_TRACK -> {
                val handled = MediaNotificationListener.dispatchTransport(
                    appCtx,
                    MediaNotificationListener.TransportAction.PREV
                )
                if (!handled) launchSpotifyOrApp(appCtx) else requestDirectUpdate(appCtx)
            }
            ACTION_TOGGLE_PLAY -> {
                val handled = MediaNotificationListener.dispatchTransport(
                    appCtx,
                    MediaNotificationListener.TransportAction.PLAY_PAUSE
                )
                if (!handled) launchSpotifyOrApp(appCtx) else requestDirectUpdate(appCtx)
            }
            ACTION_NEXT_TRACK -> {
                val handled = MediaNotificationListener.dispatchTransport(
                    appCtx,
                    MediaNotificationListener.TransportAction.NEXT
                )
                if (!handled) launchSpotifyOrApp(appCtx) else requestDirectUpdate(appCtx)
            }
            ACTION_OPEN_SPOTIFY -> {
                launchSpotifyOrApp(appCtx)
            }
            ACTION_PREV_PHOTO -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val prefs = WidgetPreferences(appCtx)
                        ensureMigratedIfNeeded(appCtx, prefs, targetWidgetId)
                        prefs.stepPhotoForWidget(targetWidgetId, -1)
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_NEXT_PHOTO -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val prefs = WidgetPreferences(appCtx)
                        ensureMigratedIfNeeded(appCtx, prefs, targetWidgetId)
                        prefs.stepPhotoForWidget(targetWidgetId, 1)
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TOGGLE_DRAWER -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        WidgetPreferences(appCtx).toggleDrawerForWidget(targetWidgetId)
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_SWITCH_DRAWER_TASKS -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        WidgetPreferences(appCtx).setDrawerTabForWidget(targetWidgetId, DrawerTab.TASKS)
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_SWITCH_DRAWER_NOTES -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        WidgetPreferences(appCtx).setDrawerTabForWidget(targetWidgetId, DrawerTab.NOTES)
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TOGGLE_TASK, ACTION_COMPLETE_REMINDER -> {
                val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val app = appCtx as MomentBoxApp
                        if (reminderId > 0L) {
                            val item = app.database.reminderDao().getById(reminderId)
                            if (item != null) {
                                val updated = item.copy(isDone = !item.isDone)
                                app.database.reminderDao().update(updated)
                                if (updated.isDone) {
                                    ReminderScheduler.cancel(appCtx, updated.id)
                                } else {
                                    val nextAt = ReminderScheduler.computeNextTriggerMillis(
                                        updated.hour,
                                        updated.minute
                                    )
                                    ReminderScheduler.schedule(
                                        appCtx,
                                        updated.copy(triggerAtMillis = nextAt)
                                    )
                                }
                            }
                        }
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_REFRESH_WIDGET -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TOGGLE_POMODORO -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        com.momentbox.app.hub.PomodoroController.toggleStartPause(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_TOGGLE_DISCREET -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        val hubPrefs = com.momentbox.app.data.HaysHubPreferences(appCtx)
                        val cur = hubPrefs.getState().discreetMode
                        hubPrefs.setDiscreetMode(!cur)
                        performSerializedUpdate(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun launchSpotifyOrApp(context: Context) {
        try {
            val launch = context.packageManager.getLaunchIntentForPackage(
                MediaNotificationListener.SPOTIFY_PACKAGE
            ) ?: Intent(context, MainActivity::class.java)
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val ACTION_PREV_TRACK = "com.momentbox.app.ACTION_PREV_TRACK"
        const val ACTION_TOGGLE_PLAY = "com.momentbox.app.ACTION_TOGGLE_PLAY"
        const val ACTION_NEXT_TRACK = "com.momentbox.app.ACTION_NEXT_TRACK"
        const val ACTION_PREV_PHOTO = "com.momentbox.app.ACTION_PREV_PHOTO"
        const val ACTION_NEXT_PHOTO = "com.momentbox.app.ACTION_NEXT_PHOTO"
        const val ACTION_TOGGLE_DRAWER = "com.momentbox.app.ACTION_TOGGLE_DRAWER"
        const val ACTION_SWITCH_DRAWER_TASKS = "com.momentbox.app.ACTION_SWITCH_DRAWER_TASKS"
        const val ACTION_SWITCH_DRAWER_NOTES = "com.momentbox.app.ACTION_SWITCH_DRAWER_NOTES"
        const val ACTION_TOGGLE_TASK = "com.momentbox.app.ACTION_TOGGLE_TASK"
        const val ACTION_COMPLETE_REMINDER = "com.momentbox.app.ACTION_COMPLETE_REMINDER"
        const val ACTION_OPEN_SPOTIFY = "com.momentbox.app.ACTION_OPEN_SPOTIFY"
        const val ACTION_REFRESH_WIDGET = "com.momentbox.app.ACTION_REFRESH_WIDGET"
        const val ACTION_TOGGLE_POMODORO = "com.momentbox.app.ACTION_TOGGLE_POMODORO"
        const val ACTION_TOGGLE_DISCREET = "com.momentbox.app.ACTION_TOGGLE_DISCREET"
        private const val EXTRA_REMINDER_ID = "extra_reminder_id"

        private val ROMANS = arrayOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII")

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val updateMutex = Mutex()

        fun requestDirectUpdate(context: Context) {
            val appCtx = context.applicationContext
            widgetScope.launch {
                performSerializedUpdate(appCtx)
            }
        }

        fun triggerUpdate(context: Context) {
            requestDirectUpdate(context)
        }

        fun getActiveWidgetIds(context: Context): List<Int> {
            return try {
                val manager = AppWidgetManager.getInstance(context)
                manager.getAppWidgetIds(
                    ComponentName(context, MomentBoxWidgetProvider::class.java)
                ).toList().sorted()
            } catch (_: Exception) {
                emptyList()
            }
        }

        private suspend fun ensureMigratedIfNeeded(
            context: Context,
            prefs: WidgetPreferences,
            widgetId: Int? = null
        ) {
            val cfg = prefs.getConfigForWidget(widgetId)
            val resolved = PhotoProcessor.resolvePhotoFiles(context, cfg)
            if (resolved.isNotEmpty() && resolved != cfg.photoFiles) {
                prefs.saveConfigForWidget(widgetId, cfg.copy(photoFiles = resolved, hasCustomPhoto = true))
            }
        }

        private fun layoutForPalette(palette: EditorialPalette): Int = when (palette) {
            EditorialPalette.POLAROID, EditorialPalette.ALABASTER -> R.layout.widget_theme_polaroid
            EditorialPalette.LEICA, EditorialPalette.LEICA_SILVER -> R.layout.widget_theme_masthead
            EditorialPalette.VINYL, EditorialPalette.IVORY_VINYL -> R.layout.widget_theme_vinyl
            EditorialPalette.GLASS, EditorialPalette.DAYLIGHT_FROST -> R.layout.widget_theme_glass
            EditorialPalette.GALLERY, EditorialPalette.LOUVRE_MAT -> R.layout.widget_theme_gallery
            EditorialPalette.NOTHING, EditorialPalette.TE_PAPER -> R.layout.widget_theme_nothing
            EditorialPalette.BENTO, EditorialPalette.NORDIC_BENTO -> R.layout.widget_theme_bento
            EditorialPalette.KINFOLK, EditorialPalette.KINFOLK_CREAM -> R.layout.widget_theme_kinfolk
            EditorialPalette.BRAUN, EditorialPalette.RAMS_SNOW -> R.layout.widget_theme_braun
            EditorialPalette.ZEN, EditorialPalette.KYOTO_WASHI -> R.layout.widget_moment_box
        }

        private suspend fun performSerializedUpdate(context: Context) {
            updateMutex.withLock {
                try {
                    val manager = AppWidgetManager.getInstance(context)
                    val appWidgetIds = manager.getAppWidgetIds(
                        ComponentName(context, MomentBoxWidgetProvider::class.java)
                    )
                    if (appWidgetIds.isEmpty()) return

                    val prefs = WidgetPreferences(context)
                    val liveMedia = MediaNotificationListener.readLiveMediaState(context)
                    val media = if (liveMedia != null) {
                        val stored = prefs.getMediaState()
                        if (liveMedia.hasMeaningfulChangeFrom(stored)) {
                            prefs.saveMediaState(liveMedia)
                        }
                        liveMedia
                    } else {
                        prefs.getMediaState()
                    }
                    MediaNotificationListener.ensureConnectedAndTicking(context, media)

                    val app = context.applicationContext as MomentBoxApp
                    val reminderDao = app.database.reminderDao()
                    val noteDao = app.database.noteDao()
                    val pendingTasksCount = reminderDao.countPending()
                    val notesCount = noteDao.countAll()
                    val drawerTasks = reminderDao.getDrawerTasks(limit = 3)
                    val drawerNotes = noteDao.getDrawerNotes(limit = 2)
                    val spotifyOpenPending = buildSpotifyActivityPendingIntent(context)

                    // v2.0 Modular Hub data (Weather, Prayer, Countdown, Calendar, Budget, ScreenTime, WA/Gmail)
                    val hubPrefs = com.momentbox.app.data.HaysHubPreferences(context)
                    val hubState = hubPrefs.getState()
                    val nextPrayer = com.momentbox.app.hub.PrayerTimeCalculator.computeNextPrayer(
                        hubState.cityLat,
                        hubState.cityLon
                    )
                    val allCountdowns = app.database.countdownDao().getAllSync()
                    val nearestCountdown = allCountdowns.firstOrNull { it.daysRemaining() >= 0 } ?: allCountdowns.firstOrNull()
                    val startOfDayCal = java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                        set(java.util.Calendar.MINUTE, 0)
                        set(java.util.Calendar.SECOND, 0)
                        set(java.util.Calendar.MILLISECOND, 0)
                    }
                    val todaySpentRp = app.database.expenseDao().sumSince(startOfDayCal.timeInMillis)
                    val upcomingEvents = com.momentbox.app.hub.CalendarReader.getUpcomingEvents(
                        context,
                        hubState.hiddenCalendarIds,
                        limit = 2
                    )
                    val screenTimeMin = com.momentbox.app.hub.ScreenTimeReader.getTodayScreenTimeMinutes(context)

                    // Read cached lyrics once (<1ms, non-blocking) and kick off background LRCLIB fetch if needed
                    val cachedLyrics = if (media.isActive) {
                        val local = LyricsRepository.getCachedOnly(context, media.title, media.artist, media.durationMs)
                        if (local == null && LyricsRepository.shouldAttemptFetch(context, media.title, media.artist, media.durationMs)) {
                            val fetchTitle = media.title
                            val fetchArtist = media.artist
                            val fetchDur = media.durationMs
                            val fetchAlbum = media.album
                            widgetScope.launch {
                                val fetched = LyricsRepository.getOrFetch(context, fetchTitle, fetchArtist, fetchDur, fetchAlbum)
                                if (fetched != null && (fetched.hasSynced || fetched.hasPlain)) {
                                    requestDirectUpdate(context)
                                }
                            }
                        }
                        local
                    } else null

                    for (widgetId in appWidgetIds) {
                        ensureMigratedIfNeeded(context, prefs, widgetId)
                        val rawConfig = prefs.getConfigForWidget(widgetId)
                        val rawPhotoFiles = PhotoProcessor.resolvePhotoFiles(context, rawConfig)
                        val config = rawConfig.resolvedForNow(rawPhotoFiles.size)
                        val palette = config.palette
                        val modules = hubPrefs.getModulesForWidget(widgetId)

                        val photoFiles = rawPhotoFiles
                        val totalPhotos = photoFiles.size
                        val activePhotoIdx = if (totalPhotos > 0) {
                            config.activePhotoIndex.coerceIn(0, totalPhotos - 1)
                        } else 0

                        // Dynamic Color (Palette API) from active photo or Spotify cover art
                        val dynAccent = com.momentbox.app.media.DynamicColorEngine.resolveAccent(
                            context = context,
                            config = config,
                            palette = palette
                        )
                        val effectiveDotColor = dynAccent?.accentHex ?: palette.dotActiveHex
                        val effectiveDividerColor = dynAccent?.borderHex ?: palette.dividerHex
                        val effectiveSpotifyDotColor = dynAccent?.accentHex ?: palette.spotifyHex

                        // Full 1280px 32-bit ARGB_8888 HD photo delivered via FileProvider content:// URI!
                        val hdPhotoUri = PhotoProcessor.renderWidgetPhotoUri(context, config)
                        val fallbackBitmap = if (hdPhotoUri == null) {
                            PhotoProcessor.renderEditorialPhoto(context, config, width = 480, height = 254)
                        } else null

                        val squareDots = palette == EditorialPalette.NOTHING || palette == EditorialPalette.TE_PAPER
                        val dotsBitmap = if (totalPhotos >= 2) {
                            PhotoProcessor.renderDotsStrip(totalPhotos, activePhotoIdx, effectiveDotColor, square = squareDots)
                        } else null

                        val lyricSpannable = if (media.isActive) {
                            LyricsRepository.buildWidgetLyricSpannable(
                                media = media,
                                lyrics = if (config.lyricsEnabled) cachedLyrics else null,
                                palette = palette,
                                lyricsEnabled = config.lyricsEnabled,
                                accentColorOverride = dynAccent?.lyricActiveHex
                            )
                        } else {
                            buildSmartFallbackHubText(
                                hubState = hubState,
                                modules = modules,
                                nextPrayer = nextPrayer,
                                nearestCountdown = nearestCountdown,
                                upcomingEvents = upcomingEvents,
                                todaySpentRp = todaySpentRp,
                                screenTimeMin = screenTimeMin,
                                palette = palette
                            )
                        }

                        val layoutResId = layoutForPalette(palette)
                        val counterStr = String.format(Locale.US, "%02d/%02d", activePhotoIdx + 1, totalPhotos.coerceAtLeast(1))

                        val options = manager.getAppWidgetOptions(widgetId)
                        val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220)
                        val isTallWidget = minHeightDp >= 285
                        val maxVisibleTasks = if (!isTallWidget && minHeightDp in 1..185) 2 else 3

                        val views = RemoteViews(context.packageName, layoutResId)

                        // 1. Card & Bespoke Layout Structural Styling
                        views.setInt(R.id.widget_card_container, "setBackgroundResource", palette.cardRes)
                        views.setInt(R.id.widget_bottom_drawer_card, "setBackgroundResource", palette.cardRes)
                        views.setInt(R.id.widget_caption_divider, "setBackgroundColor", effectiveDividerColor)

                        if (palette.archetype == ThemeArchetype.BENTO_MODULAR) {
                            views.setInt(R.id.widget_bento_left_pod, "setBackgroundResource", palette.cardRes)
                            views.setInt(R.id.widget_secondary_pod, "setBackgroundResource", palette.card2Res)
                        } else if (palette.archetype == ThemeArchetype.SMOKE_GLASS ||
                            palette == EditorialPalette.POLAROID ||
                            palette == EditorialPalette.ALABASTER
                        ) {
                            views.setInt(R.id.widget_secondary_pod, "setBackgroundResource", palette.card2Res)
                        } else if (palette == EditorialPalette.GALLERY || palette == EditorialPalette.LOUVRE_MAT) {
                            views.setInt(R.id.widget_photo_container, "setBackgroundResource", palette.card2Res)
                            views.setInt(R.id.widget_secondary_pod, "setBackgroundResource", 0)
                        } else if (palette == EditorialPalette.BRAUN || palette == EditorialPalette.RAMS_SNOW) {
                            views.setInt(R.id.widget_photo_container, "setBackgroundResource", palette.card2Res)
                            views.setInt(R.id.widget_secondary_pod, "setBackgroundResource", palette.card2Res)
                        } else if (palette.archetype != ThemeArchetype.VINYL_SPLIT) {
                            views.setInt(R.id.widget_secondary_pod, "setBackgroundResource", 0)
                            views.setViewPadding(R.id.widget_secondary_pod, 0, 0, 0, 0)
                        }

                        // Bespoke Nothing / Field Paper Big Telemetry Readout (06 & 16)
                        if (palette == EditorialPalette.NOTHING || palette == EditorialPalette.TE_PAPER) {
                            views.setTextViewText(
                                R.id.widget_hub_temp_label,
                                if (modules.weather) "${hubState.cityName.uppercase(Locale.US)} · ${hubState.weather.label.uppercase(Locale.US)}"
                                else "WEATHER OFF"
                            )
                            views.setTextColor(R.id.widget_hub_temp_label, palette.mutedHex)
                            views.setTextViewText(
                                R.id.widget_hub_temp_big,
                                if (modules.weather) "${hubState.weather.tempC}°" else "--"
                            )
                            views.setTextColor(R.id.widget_hub_temp_big, palette.textHex)

                            views.setTextViewText(
                                R.id.widget_hub_cd_label,
                                if (modules.countdown && nearestCountdown != null) nearestCountdown.title.uppercase(Locale.US)
                                else if (modules.prayer) nextPrayer.name.uppercase(Locale.US)
                                else "T-MINUS"
                            )
                            views.setTextColor(R.id.widget_hub_cd_label, palette.mutedHex)
                            views.setTextViewText(
                                R.id.widget_hub_cd_big,
                                if (modules.countdown && nearestCountdown != null) nearestCountdown.badgeLabel()
                                else if (modules.prayer) nextPrayer.timeText
                                else "OK"
                            )
                            views.setTextColor(R.id.widget_hub_cd_big, effectiveDotColor)
                        }

                        // Masthead Tag + Live Weather & Countdown badge
                        val weatherTag = if (modules.weather) "${hubState.weather.icon} ${hubState.weather.tempC}°" else null
                        val countdownTag = if (modules.countdown && nearestCountdown != null) nearestCountdown.badgeLabel() else null
                        bindMasthead(views, palette, activePhotoIdx, totalPhotos, weatherTag, countdownTag)

                        // Braun Hi-Fi VU-Meter Bar (09 & 19): Spotify track progress OR Countdown progress when idle
                        val showHiFiBar = palette == EditorialPalette.BRAUN || palette == EditorialPalette.RAMS_SNOW
                        if (showHiFiBar) {
                            val pct = when {
                                media.isActive -> media.progressPercent().coerceAtLeast(8)
                                modules.countdown && nearestCountdown != null -> nearestCountdown.progressPercent()
                                else -> 35
                            }
                            if (palette.isLight) {
                                views.setViewVisibility(R.id.widget_hifi_progress_light, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_hifi_progress_dark, View.GONE)
                                views.setProgressBar(R.id.widget_hifi_progress_light, 100, pct, false)
                            } else {
                                views.setViewVisibility(R.id.widget_hifi_progress_dark, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_hifi_progress_light, View.GONE)
                                views.setProgressBar(R.id.widget_hifi_progress_dark, 100, pct, false)
                            }
                        } else {
                            views.setViewVisibility(R.id.widget_hifi_progress_dark, View.GONE)
                            views.setViewVisibility(R.id.widget_hifi_progress_light, View.GONE)
                        }

                        // 2. Quote Strip (Zero Overlap on Photo)
                        val cleanQuote = config.quote.trim()
                        if (cleanQuote.isEmpty()) {
                            views.setViewVisibility(R.id.widget_quote_text, View.GONE)
                        } else {
                            views.setViewVisibility(R.id.widget_quote_text, View.VISIBLE)
                            val rawNoQuotes = cleanQuote.removePrefix("“").removeSuffix("”").removeSurrounding("\"")
                            val formattedQuote = if (palette == EditorialPalette.NOTHING || palette == EditorialPalette.TE_PAPER) {
                                rawNoQuotes
                            } else {
                                "“$rawNoQuotes”"
                            }
                            views.setTextViewText(R.id.widget_quote_text, formattedQuote)
                            views.setTextColor(R.id.widget_quote_text, palette.textHex)
                            val gravity = when (config.quoteAlign) {
                                QuoteAlign.LEFT -> Gravity.START
                                QuoteAlign.CENTER -> Gravity.CENTER_HORIZONTAL
                                QuoteAlign.RIGHT -> Gravity.END
                            }
                            views.setInt(R.id.widget_quote_text, "setGravity", gravity)
                        }
                        views.setOnClickPendingIntent(
                            R.id.widget_quote_text,
                            openAppPendingIntent(context, tab = 0, subTab = null, reqOffset = 10 + widgetId, widgetId = widgetId)
                        )

                        // 3. 1.5K HD Photo Attachment + Rounded Clip Outline
                        if (palette.archetype != ThemeArchetype.VINYL_SPLIT) {
                            views.setInt(R.id.widget_bg_image, "setBackgroundResource", palette.photoClipRes)
                        }
                        if (hdPhotoUri != null) {
                            views.setImageViewUri(R.id.widget_bg_image, hdPhotoUri)
                        } else if (fallbackBitmap != null) {
                            views.setImageViewBitmap(R.id.widget_bg_image, fallbackBitmap)
                        }
                        views.setOnClickPendingIntent(
                            R.id.widget_bg_image,
                            openAppPendingIntent(context, tab = 0, subTab = null, reqOffset = 20 + widgetId, widgetId = widgetId)
                        )

                        if (totalPhotos >= 2) {
                            val showCornerCounter = palette.archetype != ThemeArchetype.VINYL_SPLIT &&
                                palette != EditorialPalette.NOTHING &&
                                palette != EditorialPalette.TE_PAPER
                            views.setViewVisibility(
                                R.id.widget_photo_counter,
                                if (showCornerCounter) View.VISIBLE else View.GONE
                            )
                            val counterDisplay = if (palette == EditorialPalette.GALLERY || palette == EditorialPalette.LOUVRE_MAT) {
                                "PLATE ${ROMANS.getOrElse(activePhotoIdx) { "${activePhotoIdx + 1}" }}"
                            } else {
                                counterStr
                            }
                            views.setTextViewText(R.id.widget_photo_counter, counterDisplay)
                            if (palette.archetype == ThemeArchetype.SMOKE_GLASS) {
                                views.setTextColor(R.id.widget_photo_counter, palette.mutedHex)
                            }
                            views.setViewVisibility(R.id.widget_btn_prev_photo, View.VISIBLE)
                            views.setViewVisibility(R.id.widget_btn_next_photo, View.VISIBLE)
                            views.setOnClickPendingIntent(
                                R.id.widget_btn_prev_photo,
                                actionBroadcast(context, ACTION_PREV_PHOTO, 1100 + widgetId, widgetId)
                            )
                            views.setOnClickPendingIntent(
                                R.id.widget_btn_next_photo,
                                actionBroadcast(context, ACTION_NEXT_PHOTO, 1200 + widgetId, widgetId)
                            )
                            if (dotsBitmap != null) {
                                views.setViewVisibility(R.id.widget_photo_dots, View.VISIBLE)
                                views.setImageViewBitmap(R.id.widget_photo_dots, dotsBitmap)
                            }
                        } else {
                            views.setViewVisibility(R.id.widget_photo_counter, View.GONE)
                            views.setViewVisibility(R.id.widget_btn_prev_photo, View.GONE)
                            views.setViewVisibility(R.id.widget_btn_next_photo, View.GONE)
                            views.setViewVisibility(R.id.widget_photo_dots, View.GONE)
                        }

                        // 4. Adaptive Dual-Tab (Tugas | Catatan) Drawer Visibility
                        when {
                            !config.drawerOpen -> {
                                views.setViewVisibility(R.id.widget_photo_container, View.VISIBLE)
                                if (palette.archetype != ThemeArchetype.VINYL_SPLIT &&
                                    palette.archetype != ThemeArchetype.BENTO_MODULAR &&
                                    palette.archetype != ThemeArchetype.SMOKE_GLASS
                                ) {
                                    views.setViewVisibility(R.id.widget_secondary_pod, View.VISIBLE)
                                }
                                views.setViewVisibility(R.id.widget_inline_drawer, View.GONE)
                                views.setViewVisibility(R.id.widget_bottom_drawer_card, View.GONE)
                                if (palette.archetype == ThemeArchetype.VINYL_SPLIT) {
                                    views.setViewVisibility(R.id.widget_lyric_text, View.VISIBLE)
                                }
                            }
                            isTallWidget -> {
                                views.setViewVisibility(R.id.widget_photo_container, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_inline_drawer, View.GONE)
                                views.setViewVisibility(R.id.widget_bottom_drawer_card, View.VISIBLE)
                                bindDrawerSection(
                                    context = context,
                                    views = views,
                                    widgetId = widgetId,
                                    activeTab = config.drawerTab,
                                    pendingTasksCount = pendingTasksCount,
                                    notesCount = notesCount,
                                    tasks = drawerTasks.take(3),
                                    notes = drawerNotes.take(2),
                                    palette = palette,
                                    isInline = false
                                )
                            }
                            else -> {
                                if (palette.archetype == ThemeArchetype.VINYL_SPLIT) {
                                    views.setViewVisibility(R.id.widget_photo_container, View.VISIBLE)
                                    views.setViewVisibility(R.id.widget_lyric_text, View.GONE)
                                } else {
                                    views.setViewVisibility(R.id.widget_photo_container, View.GONE)
                                    if (palette.archetype != ThemeArchetype.BENTO_MODULAR &&
                                        palette.archetype != ThemeArchetype.SMOKE_GLASS
                                    ) {
                                        views.setViewVisibility(R.id.widget_secondary_pod, View.GONE)
                                    }
                                }
                                views.setViewVisibility(R.id.widget_inline_drawer, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_bottom_drawer_card, View.GONE)
                                if (palette.archetype == ThemeArchetype.SMOKE_GLASS) {
                                    views.setInt(R.id.widget_inline_drawer, "setBackgroundResource", palette.cardRes)
                                    views.setViewPadding(R.id.widget_inline_drawer, 18, 14, 18, 14)
                                }
                                bindDrawerSection(
                                    context = context,
                                    views = views,
                                    widgetId = widgetId,
                                    activeTab = config.drawerTab,
                                    pendingTasksCount = pendingTasksCount,
                                    notesCount = notesCount,
                                    tasks = drawerTasks.take(maxVisibleTasks),
                                    notes = drawerNotes.take(if (maxVisibleTasks == 2) 1 else 2),
                                    palette = palette,
                                    isInline = true
                                )
                            }
                        }

                        // 5. Word-by-Word Lyrics / Smart Hub Summary + Tasks/Notes Toggle Pill
                        views.setTextViewText(R.id.widget_lyric_text, lyricSpannable)
                        views.setOnClickPendingIntent(
                            R.id.widget_lyric_text,
                            openAppPendingIntent(
                                context,
                                tab = if (media.isActive) 3 else 0,
                                subTab = null,
                                reqOffset = 30 + widgetId,
                                widgetId = widgetId
                            )
                        )
                        views.setOnClickPendingIntent(
                            R.id.widget_masthead_tag,
                            openAppPendingIntent(context, tab = 4, subTab = null, reqOffset = 50 + widgetId, widgetId = widgetId)
                        )
                        if (palette == EditorialPalette.NOTHING || palette == EditorialPalette.TE_PAPER) {
                            views.setOnClickPendingIntent(
                                R.id.widget_hub_temp_big,
                                openAppPendingIntent(context, tab = 4, subTab = null, reqOffset = 60 + widgetId, widgetId = widgetId)
                            )
                            views.setOnClickPendingIntent(
                                R.id.widget_hub_cd_big,
                                openAppPendingIntent(context, tab = 3, subTab = DrawerTab.TASKS.id, reqOffset = 70 + widgetId, widgetId = widgetId)
                            )
                        }

                        val arrow = if (config.drawerOpen) "▴" else "▾"
                        val pillLabel = if (palette.archetype == ThemeArchetype.EDITORIAL) {
                            "$pendingTasksCount Tugas · $notesCount Note $arrow"
                        } else {
                            "${pendingTasksCount}✓ · ${notesCount}✎ $arrow"
                        }
                        views.setTextViewText(R.id.widget_btn_drawer_pill, pillLabel)
                        views.setTextColor(R.id.widget_btn_drawer_pill, palette.pillTextHex)
                        views.setInt(R.id.widget_btn_drawer_pill, "setBackgroundResource", palette.pillRes)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_drawer_pill,
                            actionBroadcast(context, ACTION_TOGGLE_DRAWER, 1300 + widgetId, widgetId)
                        )

                        // 6. Spotify Row (or Pomodoro Direct Control when Spotify is idle & Focus module enabled)
                        val usePomodoroBar = !media.isActive && modules.focus
                        if (media.isActive) {
                            views.setTextColor(R.id.widget_spotify_dot, effectiveSpotifyDotColor)
                            val sep = when (palette) {
                                EditorialPalette.NOTHING, EditorialPalette.TE_PAPER -> " // "
                                EditorialPalette.LEICA, EditorialPalette.LEICA_SILVER -> " — "
                                else -> " · "
                            }
                            val trackLine = if (media.artist.isNotBlank()) {
                                "${media.title}$sep${media.artist}"
                            } else {
                                media.title
                            }
                            views.setTextViewText(R.id.widget_track_label, trackLine)
                            views.setOnClickPendingIntent(R.id.widget_spotify_open_area, spotifyOpenPending)
                        } else if (usePomodoroBar) {
                            val pomo = hubState.pomodoro
                            views.setTextColor(
                                R.id.widget_spotify_dot,
                                if (pomo.isRunning) effectiveSpotifyDotColor else palette.dotActiveHex
                            )
                            val modeLabel = if (pomo.isBreak) "Istirahat" else "Fokus"
                            val statusPrefix = if (pomo.isRunning) "⏱ $modeLabel · " else "⏱ $modeLabel "
                            views.setTextViewText(
                                R.id.widget_track_label,
                                "$statusPrefix${pomo.formattedClock()}"
                            )
                            views.setOnClickPendingIntent(
                                R.id.widget_spotify_open_area,
                                openAppPendingIntent(context, tab = 3, subTab = null, reqOffset = 40 + widgetId, widgetId = widgetId)
                            )
                        } else {
                            views.setTextColor(R.id.widget_spotify_dot, palette.mutedHex)
                            views.setTextViewText(R.id.widget_track_label, "Ketuk untuk buka Spotify")
                            views.setOnClickPendingIntent(R.id.widget_spotify_open_area, spotifyOpenPending)
                        }
                        if (dynAccent != null) {
                            views.setTextColor(R.id.widget_masthead_tag, effectiveDotColor)
                        }
                        views.setTextColor(R.id.widget_track_label, palette.mutedHex)

                        views.setInt(R.id.widget_btn_prev, "setBackgroundResource", palette.secBtnRes)
                        views.setInt(R.id.widget_btn_prev, "setColorFilter", palette.btnSecTextHex)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_prev,
                            actionBroadcast(context, ACTION_PREV_TRACK, 1500 + widgetId)
                        )

                        views.setInt(R.id.widget_btn_play, "setBackgroundResource", palette.priBtnRes)
                        val isPlayingPrimary = if (usePomodoroBar) {
                            hubState.pomodoro.isRunning
                        } else {
                            media.isActive && media.isPlaying
                        }
                        views.setImageViewResource(
                            R.id.widget_btn_play,
                            if (isPlayingPrimary) R.drawable.ic_pause else R.drawable.ic_play
                        )
                        views.setInt(R.id.widget_btn_play, "setColorFilter", palette.btnPrimaryTextHex)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_play,
                            actionBroadcast(
                                context,
                                if (usePomodoroBar) ACTION_TOGGLE_POMODORO else ACTION_TOGGLE_PLAY,
                                1600 + widgetId
                            )
                        )

                        views.setInt(R.id.widget_btn_next, "setBackgroundResource", palette.secBtnRes)
                        views.setInt(R.id.widget_btn_next, "setColorFilter", palette.btnSecTextHex)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_next,
                            actionBroadcast(context, ACTION_NEXT_TRACK, 1700 + widgetId)
                        )

                        manager.updateAppWidget(widgetId, views)
                    }
                } catch (_: Exception) {
                }
            }
        }

        private fun bindMasthead(
            views: RemoteViews,
            palette: EditorialPalette,
            activePhotoIdx: Int,
            totalPhotos: Int,
            weatherTag: String? = null,
            countdownTag: String? = null
        ) {
            val idx1 = activePhotoIdx + 1
            val counter = String.format(Locale.US, "%02d/%02d", idx1, totalPhotos.coerceAtLeast(1))
            val baseTag: String? = when (palette) {
                EditorialPalette.LEICA -> "400TX · 0${idx1}A"
                EditorialPalette.LEICA_SILVER -> "● M6 · 0${idx1}A"
                EditorialPalette.VINYL -> "SIDE A"
                EditorialPalette.IVORY_VINYL -> "LP · SIDE A"
                EditorialPalette.GALLERY, EditorialPalette.LOUVRE_MAT ->
                    "PLATE ${ROMANS.getOrElse(activePhotoIdx) { "$idx1" }}"
                EditorialPalette.NOTHING, EditorialPalette.TE_PAPER -> "[$counter]"
                EditorialPalette.KINFOLK, EditorialPalette.KINFOLK_CREAM -> "ISSUE 0$idx1"
                EditorialPalette.BRAUN -> "● MB-09"
                EditorialPalette.RAMS_SNOW -> "● SK-19"
                else -> null
            }
            val parts = listOfNotNull(baseTag, weatherTag, countdownTag)
            val tagText = parts.joinToString("  ·  ").ifBlank { null }

            if (tagText != null) {
                views.setViewVisibility(R.id.widget_masthead_tag, View.VISIBLE)
                views.setTextViewText(R.id.widget_masthead_tag, tagText)
                views.setTextColor(R.id.widget_masthead_tag, palette.dotActiveHex)
            } else {
                views.setViewVisibility(R.id.widget_masthead_tag, View.GONE)
            }

            if (palette.archetype == ThemeArchetype.MASTHEAD) {
                views.setViewVisibility(R.id.widget_masthead_divider, View.VISIBLE)
                views.setInt(R.id.widget_masthead_divider, "setBackgroundColor", palette.dividerHex)
            } else {
                views.setViewVisibility(R.id.widget_masthead_divider, View.GONE)
            }
        }

        private fun buildSmartFallbackHubText(
            hubState: com.momentbox.app.data.HaysHubState,
            modules: com.momentbox.app.data.ModuleToggles,
            nextPrayer: com.momentbox.app.hub.NextPrayerInfo,
            nearestCountdown: com.momentbox.app.data.CountdownEntity?,
            upcomingEvents: List<com.momentbox.app.hub.UpcomingCalendarEvent>,
            todaySpentRp: Long,
            screenTimeMin: Int?,
            palette: EditorialPalette
        ): CharSequence {
            val line1Parts = ArrayList<String>()
            if (modules.prayer) {
                line1Parts.add("🕌 ${nextPrayer.name} ${nextPrayer.timeText} (${nextPrayer.remainingText})")
            }
            if (modules.weather) {
                line1Parts.add("${hubState.weather.icon} ${hubState.weather.tempC}° ${hubState.weather.label}")
            }
            if (modules.countdown && nearestCountdown != null && line1Parts.size < 2) {
                line1Parts.add("⏳ ${nearestCountdown.badgeLabel()} ${nearestCountdown.title}")
            }

            val line2Parts = ArrayList<String>()
            if (modules.calendar && upcomingEvents.isNotEmpty()) {
                val ev = upcomingEvents.first()
                line2Parts.add("📅 ${ev.timeLabel()} ${ev.title}")
            } else if (modules.messages && hubState.priorityMessages.isNotEmpty()) {
                val msg = hubState.priorityMessages.first()
                val text = if (hubState.discreetMode) {
                    "💬 ${hubState.priorityMessages.size} pesan prioritas (Privasi)"
                } else {
                    "💬 ${msg.source} · ${msg.sender}: ${msg.snippet.take(28)}"
                }
                line2Parts.add(text)
            }
            if (modules.budget) {
                val remain = hubState.dailyBudgetRp - todaySpentRp
                val rpStr = if (hubState.discreetMode) {
                    "Rp ••••••"
                } else {
                    "Rp" + java.text.NumberFormat.getInstance(Locale("in", "ID")).format(remain)
                }
                line2Parts.add("💸 $rpStr")
            } else if (modules.screenTime && screenTimeMin != null) {
                line2Parts.add("📱 ${com.momentbox.app.hub.ScreenTimeReader.formatMinutes(screenTimeMin)}")
            }

            val line1 = line1Parts.joinToString(" · ")
            val line2 = line2Parts.joinToString(" · ")
            val combined = listOf(line1, line2).filter { it.isNotBlank() }.joinToString("\n")
                .ifBlank { "Putar musik di Spotify — lirik sinkron muncul di sini" }

            return SpannableString(combined).apply {
                setSpan(
                    android.text.style.ForegroundColorSpan(palette.textHex),
                    0,
                    combined.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }

        private fun bindDrawerSection(
            context: Context,
            views: RemoteViews,
            widgetId: Int,
            activeTab: DrawerTab,
            pendingTasksCount: Int,
            notesCount: Int,
            tasks: List<ReminderEntity>,
            notes: List<NoteEntity>,
            palette: EditorialPalette,
            isInline: Boolean
        ) {
            val tabTasksId = if (isInline) R.id.widget_inline_tab_tasks else R.id.widget_bottom_tab_tasks
            val tabNotesId = if (isInline) R.id.widget_inline_tab_notes else R.id.widget_bottom_tab_notes
            val addBtnId = if (isInline) R.id.widget_inline_add_btn else R.id.widget_bottom_add_btn
            val emptyId = if (isInline) R.id.widget_inline_empty else R.id.widget_bottom_empty

            val taskRowIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1, R.id.widget_inline_task_2, R.id.widget_inline_task_3)
            } else {
                intArrayOf(R.id.widget_bottom_task_1, R.id.widget_bottom_task_2, R.id.widget_bottom_task_3)
            }
            val checkIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1_check, R.id.widget_inline_task_2_check, R.id.widget_inline_task_3_check)
            } else {
                intArrayOf(R.id.widget_bottom_task_1_check, R.id.widget_bottom_task_2_check, R.id.widget_bottom_task_3_check)
            }
            val taskTitleIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1_title, R.id.widget_inline_task_2_title, R.id.widget_inline_task_3_title)
            } else {
                intArrayOf(R.id.widget_bottom_task_1_title, R.id.widget_bottom_task_2_title, R.id.widget_bottom_task_3_title)
            }
            val taskTimeIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1_time, R.id.widget_inline_task_2_time, R.id.widget_inline_task_3_time)
            } else {
                intArrayOf(R.id.widget_bottom_task_1_time, R.id.widget_bottom_task_2_time, R.id.widget_bottom_task_3_time)
            }

            val noteRowIds = if (isInline) {
                intArrayOf(R.id.widget_inline_note_1, R.id.widget_inline_note_2)
            } else {
                intArrayOf(R.id.widget_bottom_note_1, R.id.widget_bottom_note_2)
            }
            val noteTitleIds = if (isInline) {
                intArrayOf(R.id.widget_inline_note_1_title, R.id.widget_inline_note_2_title)
            } else {
                intArrayOf(R.id.widget_bottom_note_1_title, R.id.widget_bottom_note_2_title)
            }
            val noteMetaIds = if (isInline) {
                intArrayOf(R.id.widget_inline_note_1_meta, R.id.widget_inline_note_2_meta)
            } else {
                intArrayOf(R.id.widget_bottom_note_1_meta, R.id.widget_bottom_note_2_meta)
            }
            val noteBodyIds = if (isInline) {
                intArrayOf(R.id.widget_inline_note_1_body, R.id.widget_inline_note_2_body)
            } else {
                intArrayOf(R.id.widget_bottom_note_1_body, R.id.widget_bottom_note_2_body)
            }

            val isTasksTab = activeTab == DrawerTab.TASKS

            // Tab buttons: [ ✓ Tugas (N) | ✎ Catatan (M) ] + Baru
            views.setTextViewText(tabTasksId, "✓ Tugas ($pendingTasksCount)")
            views.setInt(tabTasksId, "setBackgroundResource", if (isTasksTab) palette.tabActRes else palette.rowRes)
            views.setTextColor(tabTasksId, if (isTasksTab) palette.tabActiveTextHex else palette.mutedHex)
            views.setOnClickPendingIntent(
                tabTasksId,
                actionBroadcast(context, ACTION_SWITCH_DRAWER_TASKS, 1810 + widgetId + if (isInline) 0 else 50, widgetId)
            )

            views.setTextViewText(tabNotesId, "✎ Catatan ($notesCount)")
            views.setInt(tabNotesId, "setBackgroundResource", if (!isTasksTab) palette.tabActRes else palette.rowRes)
            views.setTextColor(tabNotesId, if (!isTasksTab) palette.tabActiveTextHex else palette.mutedHex)
            views.setOnClickPendingIntent(
                tabNotesId,
                actionBroadcast(context, ACTION_SWITCH_DRAWER_NOTES, 1820 + widgetId + if (isInline) 0 else 50, widgetId)
            )

            views.setInt(addBtnId, "setBackgroundResource", palette.rowRes)
            views.setTextColor(addBtnId, palette.checkHex)
            views.setOnClickPendingIntent(
                addBtnId,
                openAppPendingIntent(
                    context,
                    tab = 3,
                    subTab = activeTab.id,
                    reqOffset = 1830 + widgetId + (if (isTasksTab) 0 else 25)
                )
            )

            if (isTasksTab) {
                for (nId in noteRowIds) views.setViewVisibility(nId, View.GONE)

                if (tasks.isEmpty()) {
                    views.setViewVisibility(emptyId, View.VISIBLE)
                    views.setTextViewText(emptyId, "Belum ada tugas · Ketuk + Baru")
                    views.setTextColor(emptyId, palette.mutedHex)
                    views.setOnClickPendingIntent(
                        emptyId,
                        openAppPendingIntent(context, tab = 3, subTab = DrawerTab.TASKS.id, reqOffset = 1860 + widgetId)
                    )
                    for (rId in taskRowIds) views.setViewVisibility(rId, View.GONE)
                    return
                }

                views.setViewVisibility(emptyId, View.GONE)
                for (slot in 0 until 3) {
                    val item = tasks.getOrNull(slot)
                    if (item == null) {
                        views.setViewVisibility(taskRowIds[slot], View.GONE)
                        continue
                    }
                    views.setViewVisibility(taskRowIds[slot], View.VISIBLE)
                    views.setInt(taskRowIds[slot], "setBackgroundResource", palette.rowRes)

                    views.setTextViewText(checkIds[slot], if (item.isDone) "✓" else "○")
                    views.setTextColor(checkIds[slot], if (item.isDone) palette.checkHex else palette.mutedHex)

                    val titleCharSeq: CharSequence = if (item.isDone) {
                        SpannableString(item.title).apply {
                            setSpan(StrikethroughSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    } else {
                        item.title
                    }
                    views.setTextViewText(taskTitleIds[slot], titleCharSeq)
                    views.setTextColor(taskTitleIds[slot], if (item.isDone) palette.mutedHex else palette.textHex)

                    views.setTextViewText(
                        taskTimeIds[slot],
                        String.format(Locale.US, "%02d:%02d", item.hour, item.minute)
                    )
                    views.setTextColor(taskTimeIds[slot], palette.mutedHex)

                    val toggleIntent = Intent(context, MomentBoxWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_TASK
                        putExtra(EXTRA_REMINDER_ID, item.id)
                    }
                    val reqCode = 2000 + (widgetId * 10) + slot + if (isInline) 0 else 5
                    views.setOnClickPendingIntent(
                        taskRowIds[slot],
                        PendingIntent.getBroadcast(
                            context,
                            reqCode,
                            toggleIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            } else {
                for (rId in taskRowIds) views.setViewVisibility(rId, View.GONE)

                if (notes.isEmpty()) {
                    views.setViewVisibility(emptyId, View.VISIBLE)
                    views.setTextViewText(emptyId, "Belum ada catatan · Ketuk + Baru")
                    views.setTextColor(emptyId, palette.mutedHex)
                    views.setOnClickPendingIntent(
                        emptyId,
                        openAppPendingIntent(context, tab = 3, subTab = DrawerTab.NOTES.id, reqOffset = 1880 + widgetId)
                    )
                    for (nId in noteRowIds) views.setViewVisibility(nId, View.GONE)
                    return
                }

                views.setViewVisibility(emptyId, View.GONE)
                for (slot in 0 until 2) {
                    val note = notes.getOrNull(slot)
                    if (note == null) {
                        views.setViewVisibility(noteRowIds[slot], View.GONE)
                        continue
                    }
                    views.setViewVisibility(noteRowIds[slot], View.VISIBLE)
                    views.setInt(noteRowIds[slot], "setBackgroundResource", palette.rowRes)

                    views.setTextViewText(noteTitleIds[slot], "✎ ${note.title}")
                    views.setTextColor(noteTitleIds[slot], palette.textHex)

                    views.setTextViewText(noteMetaIds[slot], if (note.isPinned) "Dipin" else "")
                    views.setTextColor(noteMetaIds[slot], palette.checkHex)

                    views.setTextViewText(noteBodyIds[slot], note.body.ifBlank { note.title })
                    views.setTextColor(noteBodyIds[slot], palette.mutedHex)

                    views.setOnClickPendingIntent(
                        noteRowIds[slot],
                        openAppPendingIntent(
                            context,
                            tab = 3,
                            subTab = DrawerTab.NOTES.id,
                            reqOffset = 2200 + (widgetId * 10) + slot + if (isInline) 0 else 5
                        )
                    )
                }
            }
        }

        private fun buildSpotifyActivityPendingIntent(context: Context): PendingIntent {
            val launch = context.packageManager.getLaunchIntentForPackage(
                MediaNotificationListener.SPOTIFY_PACKAGE
            ) ?: Intent(context, MainActivity::class.java)
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return PendingIntent.getActivity(
                context,
                1401,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun actionBroadcast(
            context: Context,
            action: String,
            reqCode: Int,
            widgetId: Int? = null
        ): PendingIntent {
            val intent = Intent(context, MomentBoxWidgetProvider::class.java).apply {
                this.action = action
                if (widgetId != null && widgetId > 0) {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openAppPendingIntent(
            context: Context,
            tab: Int,
            subTab: String?,
            reqOffset: Int,
            widgetId: Int? = null
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, tab)
                if (!subTab.isNullOrBlank()) {
                    putExtra(MainActivity.EXTRA_OPEN_SUBTAB, subTab)
                }
                if (widgetId != null && widgetId > 0) {
                    putExtra(MainActivity.EXTRA_WIDGET_ID, widgetId)
                }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                reqOffset,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
