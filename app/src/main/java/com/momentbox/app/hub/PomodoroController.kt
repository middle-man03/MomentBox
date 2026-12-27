package com.momentbox.app.hub

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.momentbox.app.MainActivity
import com.momentbox.app.MomentBoxApp
import com.momentbox.app.R
import com.momentbox.app.data.HaysHubPreferences
import com.momentbox.app.data.PomodoroState
import com.momentbox.app.widget.MomentBoxWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Controls 25/5 Pomodoro focus timer from both the app UI and directly from the home screen widget.
 */
object PomodoroController {

    private const val REQUEST_CODE = 96025
    private const val NOTIF_ID = 96026
    const val ACTION_POMODORO_DONE = "com.momentbox.app.ACTION_POMODORO_DONE"

    suspend fun toggleStartPause(context: Context): PomodoroState {
        val appCtx = context.applicationContext
        val prefs = HaysHubPreferences(appCtx)
        val cur = prefs.getState().pomodoro
        val now = System.currentTimeMillis()

        val next = if (cur.isRunning) {
            val left = cur.currentRemainingSec(now).coerceAtLeast(1)
            cancelAlarm(appCtx)
            cur.copy(isRunning = false, remainingSec = left, endAtMillis = 0L)
        } else {
            val baseSec = if (cur.remainingSec > 0) cur.remainingSec
            else (if (cur.isBreak) cur.breakMinutes else cur.focusMinutes) * 60
            val endAt = now + baseSec * 1000L
            scheduleAlarm(appCtx, endAt)
            cur.copy(isRunning = true, remainingSec = baseSec, endAtMillis = endAt)
        }
        prefs.savePomodoro(next)
        MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
        return next
    }

    suspend fun reset(context: Context, switchToBreak: Boolean? = null): PomodoroState {
        val appCtx = context.applicationContext
        val prefs = HaysHubPreferences(appCtx)
        val cur = prefs.getState().pomodoro
        cancelAlarm(appCtx)
        val isBreak = switchToBreak ?: cur.isBreak
        val mins = if (isBreak) cur.breakMinutes else cur.focusMinutes
        val next = cur.copy(
            isRunning = false,
            isBreak = isBreak,
            remainingSec = mins * 60,
            endAtMillis = 0L
        )
        prefs.savePomodoro(next)
        MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
        return next
    }

    suspend fun updateDurations(context: Context, focusMin: Int, breakMin: Int, silentInClass: Boolean): PomodoroState {
        val appCtx = context.applicationContext
        val prefs = HaysHubPreferences(appCtx)
        val cur = prefs.getState().pomodoro
        val safeFocus = focusMin.coerceIn(5, 90)
        val safeBreak = breakMin.coerceIn(1, 30)
        val next = if (cur.isRunning) {
            cur.copy(focusMinutes = safeFocus, breakMinutes = safeBreak, silentInClass = silentInClass)
        } else {
            val mins = if (cur.isBreak) safeBreak else safeFocus
            cur.copy(
                focusMinutes = safeFocus,
                breakMinutes = safeBreak,
                remainingSec = mins * 60,
                silentInClass = silentInClass
            )
        }
        prefs.savePomodoro(next)
        MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
        return next
    }

    private fun scheduleAlarm(context: Context, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        try {
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancelAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(buildPendingIntent(context))
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PomodoroAlarmReceiver::class.java).apply { action = ACTION_POMODORO_DONE }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showCompletionNotification(context: Context, wasBreak: Boolean, silentInClass: Boolean) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (wasBreak) "Istirahat selesai" else "Sesi fokus selesai!"
        val text = if (wasBreak) "Siap lanjut sesi fokus berikutnya di hays!" else "Mantap! Waktunya istirahat 5 menit."
        val builder = NotificationCompat.Builder(context, MomentBoxApp.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setSilent(silentInClass)
            .setPriority(if (silentInClass) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_DEFAULT)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            nm.notify(NOTIF_ID, builder.build())
        } catch (_: SecurityException) {
        }
    }
}

class PomodoroAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = HaysHubPreferences(appCtx)
                val cur = prefs.getState().pomodoro
                val wasBreak = cur.isBreak
                val nextBreak = !wasBreak
                val nextMins = if (nextBreak) cur.breakMinutes else cur.focusMinutes
                prefs.savePomodoro(
                    cur.copy(
                        isRunning = false,
                        isBreak = nextBreak,
                        remainingSec = nextMins * 60,
                        endAtMillis = 0L
                    )
                )
                PomodoroController.showCompletionNotification(appCtx, wasBreak, cur.silentInClass)
                MomentBoxWidgetProvider.requestDirectUpdate(appCtx)
            } finally {
                pending.finish()
            }
        }
    }
}
