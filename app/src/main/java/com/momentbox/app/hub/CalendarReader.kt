package com.momentbox.app.hub

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceCalendarInfo(
    val id: Long,
    val displayName: String,
    val accountName: String
)

data class UpcomingCalendarEvent(
    val id: Long,
    val title: String,
    val location: String,
    val startMillis: Long,
    val allDay: Boolean
) {
    fun timeLabel(): String {
        if (allDay) return "Seharian"
        return SimpleDateFormat("HH:mm", Locale.US).format(Date(startMillis))
    }

    fun relativeTag(nowMillis: Long = System.currentTimeMillis()): String {
        if (allDay) return "Hari ini"
        val diffMin = ((startMillis - nowMillis) / 60_000L).toInt()
        return when {
            diffMin <= 0 -> "Berlangsung"
            diffMin < 60 -> "${diffMin}m lagi"
            diffMin < 24 * 60 -> "${diffMin / 60}j lagi"
            else -> SimpleDateFormat("dd MMM", Locale.US).format(Date(startMillis))
        }
    }
}

/**
 * Reads Google Calendar & device calendars directly from Android CalendarContract
 * with zero login required (uses standard READ_CALENDAR permission).
 */
object CalendarReader {

    fun hasPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun listCalendars(context: Context): List<DeviceCalendarInfo> {
        if (!hasPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME
        )
        val result = ArrayList<DeviceCalendarInfo>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    result.add(
                        DeviceCalendarInfo(
                            id = c.getLong(0),
                            displayName = c.getString(1) ?: "Kalender",
                            accountName = c.getString(2) ?: ""
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun getUpcomingEvents(
        context: Context,
        hiddenCalendarIds: Set<Long>,
        limit: Int = 2
    ): List<UpcomingCalendarEvent> {
        if (!hasPermission(context)) return emptyList()
        val now = System.currentTimeMillis()
        val endWindow = now + 36L * 3_600_000L // next 36 hours
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now - 15 * 60_000L)
        ContentUris.appendId(builder, endWindow)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_ID
        )
        val result = ArrayList<UpcomingCalendarEvent>()
        try {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                val seen = HashSet<String>()
                while (c.moveToNext() && result.size < limit) {
                    val calId = c.getLong(5)
                    if (calId in hiddenCalendarIds) continue
                    val title = c.getString(1)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val begin = c.getLong(3)
                    val key = "$title|$begin"
                    if (!seen.add(key)) continue
                    result.add(
                        UpcomingCalendarEvent(
                            id = c.getLong(0),
                            title = title,
                            location = c.getString(2)?.trim().orEmpty(),
                            startMillis = begin,
                            allDay = c.getInt(4) == 1
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return result
    }
}
