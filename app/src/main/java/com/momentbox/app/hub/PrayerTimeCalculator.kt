package com.momentbox.app.hub

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class PrayerEntry(
    val name: String,
    val hour: Int,
    val minute: Int
) {
    fun formatted(): String = String.format(Locale.US, "%02d:%02d", hour, minute)
    fun totalMinutes(): Int = hour * 60 + minute
}

data class NextPrayerInfo(
    val name: String,
    val timeText: String,
    val remainingText: String,
    val allToday: List<PrayerEntry>
)

/**
 * 100% offline Kemenag RI astronomical prayer time calculator
 * (Fajr 20 deg, Isha 18 deg, Shafi'i Asr shadow factor 1, +2m Indonesian ihtiyat).
 */
object PrayerTimeCalculator {

    fun computeNextPrayer(lat: Double, lon: Double, nowMillis: Long = System.currentTimeMillis()): NextPrayerInfo {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val today = computeForDate(lat, lon, cal)
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val upcoming = today.firstOrNull { it.totalMinutes() > nowMin }
        if (upcoming != null) {
            val diff = (upcoming.totalMinutes() - nowMin).coerceAtLeast(1)
            return NextPrayerInfo(
                name = upcoming.name,
                timeText = upcoming.formatted(),
                remainingText = formatDuration(diff),
                allToday = today
            )
        }

        val tomorrowCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val subuhTomorrow = computeForDate(lat, lon, tomorrowCal).first()
        val diff = (24 * 60 - nowMin) + subuhTomorrow.totalMinutes()
        return NextPrayerInfo(
            name = subuhTomorrow.name,
            timeText = subuhTomorrow.formatted(),
            remainingText = formatDuration(diff),
            allToday = today
        )
    }

    fun computeForDate(lat: Double, lon: Double, cal: Calendar): List<PrayerEntry> {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzHours = TimeZone.getDefault().getOffset(cal.timeInMillis) / 3_600_000.0

        val jd = julianDate(year, month, day) - lon / (15.0 * 24.0)
        val (decl, eqt) = sunPosition(jd + 0.5)

        val dhuhr = fixHour(12.0 + tzHours - lon / 15.0 - eqt)
        val fajr = dhuhr - hourAngle(20.0, lat, decl) // Kemenag RI Fajr = 20°
        val maghrib = dhuhr + hourAngle(0.833, lat, decl)
        val isha = dhuhr + hourAngle(18.0, lat, decl) // Kemenag RI Isha = 18°

        // Shafi'i Asr (shadow length = 1 + tan(|lat - decl|))
        val asrAngle = -radToDeg(atan(1.0 / (1.0 + tan(degToRad(kotlin.math.abs(lat - decl))))))
        val asr = dhuhr + hourAngle(asrAngle, lat, decl)

        // +2 minute Indonesian ihtiyat safety buffer
        return listOf(
            toEntry("Subuh", fajr + 2.0 / 60.0),
            toEntry("Dzuhur", dhuhr + 2.0 / 60.0),
            toEntry("Ashar", asr + 2.0 / 60.0),
            toEntry("Maghrib", maghrib + 2.0 / 60.0),
            toEntry("Isya", isha + 2.0 / 60.0)
        )
    }

    private fun toEntry(name: String, rawHours: Double): PrayerEntry {
        val hNorm = fixHour(rawHours)
        val totalMin = kotlin.math.round(hNorm * 60.0).toInt() % (24 * 60)
        return PrayerEntry(name, totalMin / 60, totalMin % 60)
    }

    private fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}j ${m}m lagi"
            h > 0 -> "${h}j lagi"
            else -> "${m}m lagi"
        }
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(degToRad(g)) + 0.020 * sin(degToRad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = radToDeg(atan2(cos(degToRad(e)) * sin(degToRad(l)), cos(degToRad(l)))) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = radToDeg(asin(sin(degToRad(e)) * sin(degToRad(l))))
        return decl to eqt
    }

    private fun hourAngle(angleDeg: Double, lat: Double, decl: Double): Double {
        val num = -sin(degToRad(angleDeg)) - sin(degToRad(lat)) * sin(degToRad(decl))
        val den = cos(degToRad(lat)) * cos(degToRad(decl))
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        return radToDeg(acos(ratio)) / 15.0
    }

    private fun degToRad(d: Double) = d * Math.PI / 180.0
    private fun radToDeg(r: Double) = r * 180.0 / Math.PI
    private fun fixAngle(a: Double): Double {
        val r = a - 360.0 * floor(a / 360.0)
        return if (r < 0) r + 360.0 else r
    }
    private fun fixHour(h: Double): Double {
        val r = h - 24.0 * floor(h / 24.0)
        return if (r < 0) r + 24.0 else r
    }
}
