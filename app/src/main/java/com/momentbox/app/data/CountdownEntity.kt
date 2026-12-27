package com.momentbox.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Calendar
import java.util.concurrent.TimeUnit

@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val targetDateMillis: Long,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun daysRemaining(nowMillis: Long = System.currentTimeMillis()): Int {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = targetDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(endCal.timeInMillis - startCal.timeInMillis).toInt()
    }

    fun badgeLabel(nowMillis: Long = System.currentTimeMillis()): String {
        val d = daysRemaining(nowMillis)
        return when {
            d > 0 -> "H-$d"
            d == 0 -> "HARI H"
            else -> "H+${-d}"
        }
    }

    fun progressPercent(nowMillis: Long = System.currentTimeMillis()): Int {
        val total = (targetDateMillis - createdAtMillis).coerceAtLeast(86_400_000L)
        val elapsed = (nowMillis - createdAtMillis).coerceIn(0L, total)
        return ((elapsed * 100L) / total).toInt().coerceIn(8, 100)
    }
}
