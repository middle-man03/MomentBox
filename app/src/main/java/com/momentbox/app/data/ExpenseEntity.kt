package com.momentbox.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String = "Makan",
    val amount: Long,
    val createdAtMillis: Long = System.currentTimeMillis()
)
