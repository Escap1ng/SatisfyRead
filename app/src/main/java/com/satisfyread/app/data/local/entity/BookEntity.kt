package com.satisfyread.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceFileName: String,
    val textPath: String,
    val encoding: String,
    val charCount: Int,
    val createdAt: Long,
    val lastReadAt: Long? = null,
)
