package com.momentbox.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.momentbox.app.MainActivity
import com.momentbox.app.MomentBoxApp
import com.momentbox.app.R
import com.momentbox.app.data.WidgetPreferences
import com.momentbox.app.media.MediaNotificationListener
import com.momentbox.app.media.PhotoProcessor
import com.momentbox.app.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class MomentBoxWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_PLAY -> {
                MediaNotificationListener.getInstance()?.togglePlayPause()
                triggerUpdate(context)
            }
            ACTION_NEXT_TRACK -> {
                MediaNotificationListener.getInstance()?.skipToNext()
                triggerUpdate(context)
            }
            ACTION_OPEN_SPOTIFY -> {
                val launch = context.packageManager.getLaunchIntentForPackage(
                    MediaNotificationListener.SPOTIFY_PACKAGE
                ) ?: Intent(context, MainActivity::class.java)
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
            }
            ACTION_COMPLETE_REMINDER -> {
                val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as MomentBoxApp
                        if (reminderId > 0L) {
                            val item = app.database.reminderDao().getById(reminderId)
                            if (item != null) {
                                app.database.reminderDao().update(item.copy(isDone = true))
                                ReminderScheduler.cancel(context, item.id)
                            }
                        } else {
                            // Open app to Reminders tab if no active reminder
                            val open = Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                putExtra(MainActivity.EXTRA_OPEN_TAB, 1)
                            }
                            context.startActivity(open)
                        }
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = manager.getAppWidgetIds(ComponentName(context, MomentBoxWidgetProvider::class.java))
                        updateAllWidgets(context, manager, ids)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            ACTION_REFRESH_WIDGET -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val manager = AppWidgetManager.getInstance(context)
                        val ids = manager.getAppWidgetIds(ComponentName(context, MomentBoxWidgetProvider::class.java))
                        updateAllWidgets(context, manager, ids)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private suspend fun updateAllWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return

        val prefs = WidgetPreferences(context)
        val config = prefs.getConfig()
        val media = prefs.getMediaState()
        val app = context.applicationContext as MomentBoxApp
        val nextReminder = app.database.reminderDao().getNextUpcoming()

        val bgBitmap = PhotoProcessor.renderWidgetBackground(context, config)
        val artBitmap = PhotoProcessor.loadAlbumArt(context)

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_moment_box)

            // Photo background (already cropped/zoomed/panned/scrimmed)
            views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

            // Custom quote + optional frosted backing
            views.setTextViewText(R.id.widget_quote_text, config.quote.ifBlank { " " })
            views.setInt(
                R.id.widget_quote_text,
                "setBackgroundResource",
                if (config.frostedBacking) R.drawable.bg_glass_card else 0
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                openAppPendingIntent(context, tab = 0)
            )

            // Reminder pill (tap to complete if active, or open Reminders tab if empty)
            if (nextReminder != null) {
                val timeStr = String.format(Locale.US, "%02d:%02d", nextReminder.hour, nextReminder.minute)
                views.setTextColor(R.id.widget_reminder_dot, Color.parseColor("#FBBF24"))
                views.setTextViewText(R.id.widget_reminder_text, "$timeStr • ${nextReminder.title}")
            } else {
                views.setTextColor(R.id.widget_reminder_dot, Color.parseColor("#9CA3AF"))
                views.setTextViewText(R.id.widget_reminder_text, "+ Reminder")
            }
            val completeIntent = Intent(context, MomentBoxWidgetProvider::class.java).apply {
                action = ACTION_COMPLETE_REMINDER
                putExtra(EXTRA_REMINDER_ID, nextReminder?.id ?: -1L)
            }
            views.setOnClickPendingIntent(
                R.id.widget_reminder_pill,
                PendingIntent.getBroadcast(
                    context,
                    101 + widgetId,
                    completeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            // Spotify active bar vs compact fallback pill
            if (media.isActive) {
                views.setViewVisibility(R.id.widget_spotify_bar, View.VISIBLE)
                views.setViewVisibility(R.id.widget_spotify_fallback, View.GONE)
                views.setTextViewText(R.id.widget_track_title, media.title)
                views.setTextViewText(R.id.widget_track_artist, media.artist)
                views.setImageViewResource(
                    R.id.widget_btn_play,
                    if (media.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                )
                if (artBitmap != null) {
                    views.setImageViewBitmap(R.id.widget_album_art, artBitmap)
                }

                views.setOnClickPendingIntent(
                    R.id.widget_spotify_open_area,
                    actionBroadcast(context, ACTION_OPEN_SPOTIFY, 201 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_play,
                    actionBroadcast(context, ACTION_TOGGLE_PLAY, 301 + widgetId)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_next,
                    actionBroadcast(context, ACTION_NEXT_TRACK, 401 + widgetId)
                )
            } else {
                views.setViewVisibility(R.id.widget_spotify_bar, View.GONE)
                views.setViewVisibility(R.id.widget_spotify_fallback, View.VISIBLE)
                views.setOnClickPendingIntent(
                    R.id.widget_spotify_fallback,
                    actionBroadcast(context, ACTION_OPEN_SPOTIFY, 501 + widgetId)
                )
            }

            manager.updateAppWidget(widgetId, views)
        }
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

    private fun openAppPendingIntent(context: Context, tab: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_TAB, tab)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            tab,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_TOGGLE_PLAY = "com.momentbox.app.ACTION_TOGGLE_PLAY"
        const val ACTION_NEXT_TRACK = "com.momentbox.app.ACTION_NEXT_TRACK"
        const val ACTION_COMPLETE_REMINDER = "com.momentbox.app.ACTION_COMPLETE_REMINDER"
        const val ACTION_OPEN_SPOTIFY = "com.momentbox.app.ACTION_OPEN_SPOTIFY"
        const val ACTION_REFRESH_WIDGET = "com.momentbox.app.ACTION_REFRESH_WIDGET"
        private const val EXTRA_REMINDER_ID = "extra_reminder_id"

        fun triggerUpdate(context: Context) {
            val intent = Intent(context, MomentBoxWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            context.sendBroadcast(intent)
        }
    }
}
