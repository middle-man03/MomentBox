package com.momentbox.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import com.momentbox.app.data.WidgetPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Schedules exact (with graceful inexact fallback) AlarmManager wakeups for
 * Day/Night Auto-Switch boundaries (default 06:00 and 18:00) across all active widgets.
 */
object ThemeAutoSwitchScheduler {

    private const val REQUEST_CODE = 96018
    const val ACTION_AUTO_SWITCH_TICK = "com.momentbox.app.ACTION_AUTO_SWITCH_TICK"

    fun scheduleNextAsync(context: Context) {
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            scheduleNextBlocking(appCtx)
        }
    }

    suspend fun scheduleNextBlocking(context: Context) {
        val appCtx = context.applicationContext
        val prefs = WidgetPreferences(appCtx)
        val manager = AppWidgetManager.getInstance(appCtx)
        val ids = manager.getAppWidgetIds(ComponentName(appCtx, MomentBoxWidgetProvider::class.java))

        val hours = LinkedHashSet<Int>()
        val globalCfg = prefs.getConfig()
        if (globalCfg.autoSwitchEnabled) {
            hours.add(globalCfg.dayStartHour.coerceIn(4, 11))
            hours.add(globalCfg.nightStartHour.coerceIn(15, 22))
        }
        for (id in ids) {
            val cfg = prefs.getConfigForWidget(id)
            if (cfg.autoSwitchEnabled) {
                hours.add(cfg.dayStartHour.coerceIn(4, 11))
                hours.add(cfg.nightStartHour.coerceIn(15, 22))
            }
        }

        if (hours.isEmpty()) {
            cancel(appCtx)
            return
        }

        val now = System.currentTimeMillis()
        var nextTrigger = Long.MAX_VALUE
        for (hour in hours) {
            val candidate = nextOccurrenceOfHour(hour, now)
            if (candidate < nextTrigger) {
                nextTrigger = candidate
            }
        }
        if (nextTrigger == Long.MAX_VALUE) return

        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(appCtx)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextTrigger,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextTrigger,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                nextTrigger,
                pendingIntent
            )
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context.applicationContext))
    }

    private fun nextOccurrenceOfHour(hourOfDay: Int, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 3) // +3s guard so HOUR_OF_DAY is strictly inside the new window
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis + 2_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ThemeAutoSwitchReceiver::class.java).apply {
            action = ACTION_AUTO_SWITCH_TICK
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class ThemeAutoSwitchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
                ThemeAutoSwitchScheduler.scheduleNextBlocking(appCtx)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
