package com.momentbox.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val body: String,
    val isPinned: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
