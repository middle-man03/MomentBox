package com.momentbox.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.momentbox.app.MomentBoxApp
import com.momentbox.app.hub.ModuleRefreshScheduler
import com.momentbox.app.widget.ThemeAutoSwitchScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as MomentBoxApp
                val now = System.currentTimeMillis()
                app.database.reminderDao().getAllPending().forEach { reminder ->
                    if (reminder.triggerAtMillis > now) {
                        ReminderScheduler.schedule(context, reminder)
                    }
                }
                ThemeAutoSwitchScheduler.scheduleNextBlocking(context)
                ModuleRefreshScheduler.scheduleNext(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
