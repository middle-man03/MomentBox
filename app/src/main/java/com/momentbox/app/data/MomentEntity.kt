package com.momentbox.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "moments")
data class MomentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val photoFileName: String = "",
    val songTitle: String = "",
    val songArtist: String = "",
    val lyricSnippet: String = "",
    val quoteText: String = "",
    val noteText: String = "",
    val paletteId: String = EditorialPalette.LEICA.id
)
