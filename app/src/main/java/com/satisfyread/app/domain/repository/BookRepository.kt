package com.satisfyread.app.domain.repository

import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.Chapter
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun observeBooks(): Flow<List<Book>>
    fun observeChapters(bookId: Long): Flow<List<Chapter>>
    suspend fun getBook(bookId: Long): Book?
    suspend fun getChapters(bookId: Long): List<Chapter>
    suspend fun getChapter(bookId: Long, chapterIndex: Int): Chapter?
    suspend fun insertParsedBook(book: Book, chapters: List<Chapter>): Long
    suspend fun touchLastRead(bookId: Long)
    suspend fun deleteBook(bookId: Long)
}
