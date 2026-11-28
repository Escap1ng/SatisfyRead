package com.satisfyread.app.domain.model

/**
 * 章节在书本全文中的字符偏移范围，[startOffset, endOffset)。
 */
data class Chapter(
    val id: Long = 0L,
    val bookId: Long = 0L,
    val chapterIndex: Int,
    val title: String,
    val startOffset: Int,
    val endOffset: Int,
)
