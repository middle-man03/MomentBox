package com.momentbox.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.momentbox.app.data.AppDatabase
import com.momentbox.app.hub.ModuleRefreshScheduler
import com.momentbox.app.media.MediaNotificationListener
import com.momentbox.app.media.StoryExporter
import com.momentbox.app.widget.ThemeAutoSwitchScheduler

class MomentBoxApp : Application() {

    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        createReminderChannel()
        StoryExporter.ensureFontsLoaded(this)
        MediaNotificationListener.ensureServiceConnected(this)
        ThemeAutoSwitchScheduler.scheduleNextAsync(this)
        ModuleRefreshScheduler.scheduleNext(this)
    }

    private fun createReminderChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "Reminder Offline",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi alarm reminder lokal dari MomentBox"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val REMINDER_CHANNEL_ID = "momentbox_reminders"
    }
}
