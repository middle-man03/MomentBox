package com.momentbox.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isDone ASC, triggerAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isDone = 0 ORDER BY triggerAtMillis ASC LIMIT 1")
    suspend fun getNextUpcoming(): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE isDone = 0 ORDER BY triggerAtMillis ASC")
    suspend fun getAllPending(): List<ReminderEntity>

    @Query("SELECT * FROM reminders ORDER BY isDone ASC, triggerAtMillis ASC LIMIT :limit")
    suspend fun getDrawerTasks(limit: Int = 3): List<ReminderEntity>

    @Query("SELECT COUNT(*) FROM reminders WHERE isDone = 0")
    suspend fun countPending(): Int

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Delete
    suspend fun delete(reminder: ReminderEntity)
}
