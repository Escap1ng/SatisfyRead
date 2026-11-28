package com.satisfyread.app.domain.model

data class Book(
    val id: Long = 0L,
    val title: String,
    val sourceFileName: String,
    val textPath: String,
    val encoding: String,
    val charCount: Int,
    val createdAt: Long,
    val lastReadAt: Long? = null,
)
