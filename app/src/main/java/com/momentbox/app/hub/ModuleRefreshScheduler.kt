package com.momentbox.app.hub

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Schedules battery-friendly 20-minute periodic refreshes for Weather (Open-Meteo),
 * Prayer countdown, Google Calendar, and Screen Time on Xiaomi HyperOS.
 */
object ModuleRefreshScheduler {

    private const val REQUEST_CODE = 96020
    private const val INTERVAL_MS = 20L * 60L * 1000L // 20 minutes
    const val ACTION_MODULE_REFRESH = "com.momentbox.app.ACTION_MODULE_REFRESH"

    fun scheduleNext(context: Context) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + INTERVAL_MS
        val pi = buildPendingIntent(appCtx)
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: Exception) {
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ModuleRefreshReceiver::class.java).apply {
            action = ACTION_MODULE_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ModuleRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WeatherRepository.refreshIfNeeded(appCtx, force = false)
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                ModuleRefreshScheduler.scheduleNext(appCtx)
            } finally {
                pending.finish()
            }
        }
    }
}
