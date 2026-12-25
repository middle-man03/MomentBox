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
import com.momentbox.app.data.EditorialPalette
import com.momentbox.app.data.QuoteAlign
import com.momentbox.app.data.ReminderEntity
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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appCtx = context.applicationContext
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
                        ensureMigratedIfNeeded(appCtx, prefs)
                        prefs.stepPhoto(-1)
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
                        ensureMigratedIfNeeded(appCtx, prefs)
                        prefs.stepPhoto(1)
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
                        WidgetPreferences(appCtx).toggleDrawer()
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
        const val ACTION_TOGGLE_TASK = "com.momentbox.app.ACTION_TOGGLE_TASK"
        const val ACTION_COMPLETE_REMINDER = "com.momentbox.app.ACTION_COMPLETE_REMINDER"
        const val ACTION_OPEN_SPOTIFY = "com.momentbox.app.ACTION_OPEN_SPOTIFY"
        const val ACTION_REFRESH_WIDGET = "com.momentbox.app.ACTION_REFRESH_WIDGET"
        private const val EXTRA_REMINDER_ID = "extra_reminder_id"

        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val updateMutex = Mutex()

        /**
         * Updates all placed widgets directly in-process (bypassing HyperOS background broadcast
         * queue delays) and serializes every AppWidgetManager transaction via updateMutex.
         */
        fun requestDirectUpdate(context: Context) {
            val appCtx = context.applicationContext
            widgetScope.launch {
                performSerializedUpdate(appCtx)
            }
        }

        fun triggerUpdate(context: Context) {
            requestDirectUpdate(context)
        }

        private suspend fun ensureMigratedIfNeeded(context: Context, prefs: WidgetPreferences) {
            val cfg = prefs.getConfig()
            val resolved = PhotoProcessor.resolvePhotoFiles(context, cfg)
            if (resolved.isNotEmpty() && resolved != cfg.photoFiles) {
                prefs.saveConfig(cfg.copy(photoFiles = resolved, hasCustomPhoto = true))
            }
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
                    ensureMigratedIfNeeded(context, prefs)
                    val config = prefs.getConfig()
                    val palette = config.palette

                    // Always prefer live MediaSessionManager state so track changes are never stale!
                    val liveMedia = MediaNotificationListener.readLiveMediaState(context)
                    val media = if (liveMedia != null) {
                        val stored = prefs.getMediaState()
                        if (liveMedia.title != stored.title ||
                            liveMedia.artist != stored.artist ||
                            liveMedia.isPlaying != stored.isPlaying ||
                            liveMedia.isActive != stored.isActive
                        ) {
                            prefs.saveMediaState(liveMedia)
                        }
                        liveMedia
                    } else {
                        prefs.getMediaState()
                    }

                    val app = context.applicationContext as MomentBoxApp
                    val dao = app.database.reminderDao()
                    val pendingCount = dao.countPending()
                    val drawerTasks = dao.getDrawerTasks(limit = 3)

                    val photoFiles = PhotoProcessor.resolvePhotoFiles(context, config)
                    val totalPhotos = photoFiles.size
                    val activePhotoIdx = if (totalPhotos > 0) {
                        config.activePhotoIndex.coerceIn(0, totalPhotos - 1)
                    } else 0

                    // Fast in-memory cached 284KB RGB_565 bitmap — ALWAYS attached so HyperOS never blanks the photo!
                    val photoBitmap = PhotoProcessor.renderEditorialPhoto(context, config)
                    val dotsBitmap = if (totalPhotos >= 2) {
                        PhotoProcessor.renderDotsStrip(totalPhotos, activePhotoIdx, palette.dotActiveHex)
                    } else null

                    // CRITICAL: Never block widget updates on network! Read local cache only (<1ms),
                    // and kick off background LRCLIB fetch if missing.
                    val cachedLyrics = if (media.isActive && config.lyricsEnabled) {
                        val local = LyricsRepository.getCachedOnly(context, media.title, media.artist)
                        if (local == null) {
                            val fetchTitle = media.title
                            val fetchArtist = media.artist
                            widgetScope.launch {
                                val fetched = LyricsRepository.getOrFetch(context, fetchTitle, fetchArtist)
                                if (fetched != null && (fetched.hasSynced || fetched.hasPlain)) {
                                    requestDirectUpdate(context)
                                }
                            }
                        }
                        local
                    } else null

                    val lyricSpannable = LyricsRepository.buildWidgetLyricSpannable(
                        media = media,
                        lyrics = cachedLyrics,
                        palette = palette,
                        lyricsEnabled = config.lyricsEnabled
                    )

                    val cardBgRes = cardDrawableFor(palette)
                    val pillBgRes = pillDrawableFor(palette)
                    val rowBgRes = rowDrawableFor(palette)
                    val priBtnBgRes = primaryBtnDrawableFor(palette)
                    val secBtnBgRes = secondaryBtnDrawableFor(palette)
                    val spotifyOpenPending = buildSpotifyActivityPendingIntent(context)

                    for (widgetId in appWidgetIds) {
                        val options = manager.getAppWidgetOptions(widgetId)
                        val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220)
                        val isTallWidget = minHeightDp >= 285
                        val maxVisibleTasks = if (!isTallWidget && minHeightDp in 1..185) 2 else 3

                        val views = RemoteViews(context.packageName, R.layout.widget_moment_box)

                        // 1. Card & Theme Styling
                        views.setInt(R.id.widget_card_container, "setBackgroundResource", cardBgRes)
                        views.setInt(R.id.widget_bottom_drawer_card, "setBackgroundResource", cardBgRes)
                        views.setInt(R.id.widget_caption_divider, "setBackgroundColor", palette.dividerHex)

                        // 2. Slim Top Header Quote Strip (Zero Overlap on Photo)
                        val cleanQuote = config.quote.trim()
                        if (cleanQuote.isEmpty()) {
                            views.setViewVisibility(R.id.widget_quote_text, View.GONE)
                        } else {
                            views.setViewVisibility(R.id.widget_quote_text, View.VISIBLE)
                            val formattedQuote = if (
                                (cleanQuote.startsWith("“") && cleanQuote.endsWith("”")) ||
                                (cleanQuote.startsWith("\"") && cleanQuote.endsWith("\""))
                            ) cleanQuote else "“$cleanQuote”"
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
                            openAppPendingIntent(context, tab = 0, reqOffset = 10 + widgetId)
                        )

                        // 3. Photo & Multi-Photo Slide Controls
                        views.setImageViewBitmap(R.id.widget_bg_image, photoBitmap)
                        views.setOnClickPendingIntent(
                            R.id.widget_bg_image,
                            openAppPendingIntent(context, tab = 0, reqOffset = 20 + widgetId)
                        )

                        if (totalPhotos >= 2) {
                            views.setViewVisibility(R.id.widget_photo_counter, View.VISIBLE)
                            views.setTextViewText(
                                R.id.widget_photo_counter,
                                String.format(Locale.US, "%02d/%02d", activePhotoIdx + 1, totalPhotos)
                            )
                            views.setViewVisibility(R.id.widget_btn_prev_photo, View.VISIBLE)
                            views.setViewVisibility(R.id.widget_btn_next_photo, View.VISIBLE)
                            views.setOnClickPendingIntent(
                                R.id.widget_btn_prev_photo,
                                actionBroadcast(context, ACTION_PREV_PHOTO, 1100 + widgetId)
                            )
                            views.setOnClickPendingIntent(
                                R.id.widget_btn_next_photo,
                                actionBroadcast(context, ACTION_NEXT_PHOTO, 1200 + widgetId)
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

                        // Adaptive Task Drawer (collision-free across 4x2, 4x3, 4x4)
                        when {
                            !config.drawerOpen -> {
                                views.setViewVisibility(R.id.widget_photo_container, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_inline_drawer, View.GONE)
                                views.setViewVisibility(R.id.widget_bottom_drawer_card, View.GONE)
                            }
                            isTallWidget -> {
                                views.setViewVisibility(R.id.widget_photo_container, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_inline_drawer, View.GONE)
                                views.setViewVisibility(R.id.widget_bottom_drawer_card, View.VISIBLE)
                                bindDrawerSection(
                                    context = context,
                                    views = views,
                                    widgetId = widgetId,
                                    tasks = drawerTasks.take(3),
                                    palette = palette,
                                    rowBgRes = rowBgRes,
                                    isInline = false
                                )
                            }
                            else -> {
                                views.setViewVisibility(R.id.widget_photo_container, View.GONE)
                                views.setViewVisibility(R.id.widget_inline_drawer, View.VISIBLE)
                                views.setViewVisibility(R.id.widget_bottom_drawer_card, View.GONE)
                                bindDrawerSection(
                                    context = context,
                                    views = views,
                                    widgetId = widgetId,
                                    tasks = drawerTasks.take(maxVisibleTasks),
                                    palette = palette,
                                    rowBgRes = rowBgRes,
                                    isInline = true
                                )
                            }
                        }

                        // 4. Word-by-Word Lyrics + Task Pill Toggle
                        views.setTextViewText(R.id.widget_lyric_text, lyricSpannable)
                        views.setOnClickPendingIntent(
                            R.id.widget_lyric_text,
                            openAppPendingIntent(context, tab = 2, reqOffset = 30 + widgetId)
                        )

                        val arrow = if (config.drawerOpen) "▴" else "▾"
                        views.setTextViewText(R.id.widget_btn_drawer_pill, "$pendingCount Tugas $arrow")
                        views.setTextColor(R.id.widget_btn_drawer_pill, palette.pillTextHex)
                        views.setInt(R.id.widget_btn_drawer_pill, "setBackgroundResource", pillBgRes)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_drawer_pill,
                            actionBroadcast(context, ACTION_TOGGLE_DRAWER, 1300 + widgetId)
                        )

                        // 5. Spotify Row: Status Dot + Track Label + Prev / Play-Pause / Next
                        if (media.isActive) {
                            views.setTextColor(R.id.widget_spotify_dot, palette.spotifyHex)
                            val trackLine = if (media.artist.isNotBlank()) {
                                "${media.title} · ${media.artist}"
                            } else {
                                media.title
                            }
                            views.setTextViewText(R.id.widget_track_label, trackLine)
                        } else {
                            views.setTextColor(R.id.widget_spotify_dot, palette.mutedHex)
                            views.setTextViewText(R.id.widget_track_label, "Ketuk untuk buka Spotify")
                        }
                        views.setTextColor(R.id.widget_track_label, palette.mutedHex)
                        views.setOnClickPendingIntent(R.id.widget_spotify_open_area, spotifyOpenPending)

                        views.setInt(R.id.widget_btn_prev, "setBackgroundResource", secBtnBgRes)
                        views.setInt(R.id.widget_btn_prev, "setColorFilter", palette.btnSecTextHex)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_prev,
                            actionBroadcast(context, ACTION_PREV_TRACK, 1500 + widgetId)
                        )

                        views.setInt(R.id.widget_btn_play, "setBackgroundResource", priBtnBgRes)
                        views.setImageViewResource(
                            R.id.widget_btn_play,
                            if (media.isActive && media.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                        )
                        views.setInt(R.id.widget_btn_play, "setColorFilter", palette.btnPrimaryTextHex)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_play,
                            actionBroadcast(context, ACTION_TOGGLE_PLAY, 1600 + widgetId)
                        )

                        views.setInt(R.id.widget_btn_next, "setBackgroundResource", secBtnBgRes)
                        views.setInt(R.id.widget_btn_next, "setColorFilter", palette.btnSecTextHex)
                        views.setOnClickPendingIntent(
                            R.id.widget_btn_next,
                            actionBroadcast(context, ACTION_NEXT_TRACK, 1700 + widgetId)
                        )

                        manager.updateAppWidget(widgetId, views)
                    }
                } catch (_: Exception) {
                    // Never allow an unexpected IPC hiccup to crash the process
                }
            }
        }

        private fun bindDrawerSection(
            context: Context,
            views: RemoteViews,
            widgetId: Int,
            tasks: List<ReminderEntity>,
            palette: EditorialPalette,
            rowBgRes: Int,
            isInline: Boolean
        ) {
            val titleId = if (isInline) R.id.widget_inline_drawer_title else R.id.widget_bottom_drawer_title
            val addBtnId = if (isInline) R.id.widget_inline_add_btn else R.id.widget_bottom_add_btn
            val emptyId = if (isInline) R.id.widget_inline_empty else R.id.widget_bottom_empty

            val rowIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1, R.id.widget_inline_task_2, R.id.widget_inline_task_3)
            } else {
                intArrayOf(R.id.widget_bottom_task_1, R.id.widget_bottom_task_2, R.id.widget_bottom_task_3)
            }
            val checkIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1_check, R.id.widget_inline_task_2_check, R.id.widget_inline_task_3_check)
            } else {
                intArrayOf(R.id.widget_bottom_task_1_check, R.id.widget_bottom_task_2_check, R.id.widget_bottom_task_3_check)
            }
            val textIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1_title, R.id.widget_inline_task_2_title, R.id.widget_inline_task_3_title)
            } else {
                intArrayOf(R.id.widget_bottom_task_1_title, R.id.widget_bottom_task_2_title, R.id.widget_bottom_task_3_title)
            }
            val timeIds = if (isInline) {
                intArrayOf(R.id.widget_inline_task_1_time, R.id.widget_inline_task_2_time, R.id.widget_inline_task_3_time)
            } else {
                intArrayOf(R.id.widget_bottom_task_1_time, R.id.widget_bottom_task_2_time, R.id.widget_bottom_task_3_time)
            }

            views.setTextColor(titleId, palette.mutedHex)
            views.setTextColor(addBtnId, palette.dotActiveHex)
            views.setOnClickPendingIntent(
                addBtnId,
                openAppPendingIntent(context, tab = 1, reqOffset = 1800 + widgetId)
            )

            if (tasks.isEmpty()) {
                views.setViewVisibility(emptyId, View.VISIBLE)
                views.setTextColor(emptyId, palette.mutedHex)
                views.setOnClickPendingIntent(
                    emptyId,
                    openAppPendingIntent(context, tab = 1, reqOffset = 1850 + widgetId)
                )
                for (rId in rowIds) views.setViewVisibility(rId, View.GONE)
                return
            }

            views.setViewVisibility(emptyId, View.GONE)
            for (slot in 0 until 3) {
                val item = tasks.getOrNull(slot)
                if (item == null) {
                    views.setViewVisibility(rowIds[slot], View.GONE)
                    continue
                }
                views.setViewVisibility(rowIds[slot], View.VISIBLE)
                views.setInt(rowIds[slot], "setBackgroundResource", rowBgRes)

                views.setTextViewText(checkIds[slot], if (item.isDone) "✓" else "○")
                views.setTextColor(checkIds[slot], if (item.isDone) palette.checkHex else palette.mutedHex)

                val titleCharSeq: CharSequence = if (item.isDone) {
                    SpannableString(item.title).apply {
                        setSpan(StrikethroughSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                } else {
                    item.title
                }
                views.setTextViewText(textIds[slot], titleCharSeq)
                views.setTextColor(textIds[slot], if (item.isDone) palette.mutedHex else palette.textHex)

                views.setTextViewText(
                    timeIds[slot],
                    String.format(Locale.US, "%02d:%02d", item.hour, item.minute)
                )
                views.setTextColor(timeIds[slot], palette.mutedHex)

                val toggleIntent = Intent(context, MomentBoxWidgetProvider::class.java).apply {
                    action = ACTION_TOGGLE_TASK
                    putExtra(EXTRA_REMINDER_ID, item.id)
                }
                val reqCode = 2000 + (widgetId * 10) + slot + if (isInline) 0 else 5
                views.setOnClickPendingIntent(
                    rowIds[slot],
                    PendingIntent.getBroadcast(
                        context,
                        reqCode,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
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

        private fun cardDrawableFor(palette: EditorialPalette): Int = when (palette) {
            EditorialPalette.NAVY -> R.drawable.bg_card_navy
            EditorialPalette.FOREST -> R.drawable.bg_card_forest
            EditorialPalette.SLATE -> R.drawable.bg_card_slate
            EditorialPalette.ESPRESSO -> R.drawable.bg_card_espresso
        }

        private fun pillDrawableFor(palette: EditorialPalette): Int = when (palette) {
            EditorialPalette.NAVY -> R.drawable.bg_pill_navy
            EditorialPalette.FOREST -> R.drawable.bg_pill_forest
            EditorialPalette.SLATE -> R.drawable.bg_pill_slate
            EditorialPalette.ESPRESSO -> R.drawable.bg_pill_espresso
        }

        private fun rowDrawableFor(palette: EditorialPalette): Int = when (palette) {
            EditorialPalette.NAVY -> R.drawable.bg_row_navy
            EditorialPalette.FOREST -> R.drawable.bg_row_forest
            EditorialPalette.SLATE -> R.drawable.bg_row_slate
            EditorialPalette.ESPRESSO -> R.drawable.bg_row_espresso
        }

        private fun primaryBtnDrawableFor(palette: EditorialPalette): Int = when (palette) {
            EditorialPalette.NAVY -> R.drawable.bg_btn_pri_navy
            EditorialPalette.FOREST -> R.drawable.bg_btn_pri_forest
            EditorialPalette.SLATE -> R.drawable.bg_btn_pri_slate
            EditorialPalette.ESPRESSO -> R.drawable.bg_btn_pri_espresso
        }

        private fun secondaryBtnDrawableFor(palette: EditorialPalette): Int = when (palette) {
            EditorialPalette.NAVY -> R.drawable.bg_btn_sec_navy
            EditorialPalette.FOREST -> R.drawable.bg_btn_sec_forest
            EditorialPalette.SLATE -> R.drawable.bg_btn_sec_slate
            EditorialPalette.ESPRESSO -> R.drawable.bg_btn_sec_espresso
        }

        private fun actionBroadcast(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MomentBoxWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openAppPendingIntent(context: Context, tab: Int, reqOffset: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, tab)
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
