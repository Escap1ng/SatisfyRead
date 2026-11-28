package com.satisfyread.app.data.repository

import androidx.room.withTransaction
import com.satisfyread.app.data.local.SatisfyReadDatabase
import com.satisfyread.app.data.local.dao.BookDao
import com.satisfyread.app.data.local.dao.ChapterDao
import com.satisfyread.app.data.local.toDomain
import com.satisfyread.app.data.local.toEntity
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.Chapter
import com.satisfyread.app.domain.repository.BookRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BookRepositoryImpl(
    private val database: SatisfyReadDatabase,
    private val bookDao: BookDao,
    private val chapterDao: ChapterDao,
) : BookRepository {

    override fun observeBooks(): Flow<List<Book>> =
        bookDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeChapters(bookId: Long): Flow<List<Chapter>> =
        chapterDao.observeByBook(bookId).map { entities -> entities.map { it.toDomain() } }

    override suspend fun getBook(bookId: Long): Book? = withContext(Dispatchers.IO) {
        bookDao.getById(bookId)?.toDomain()
    }

    override suspend fun getChapters(bookId: Long): List<Chapter> = withContext(Dispatchers.IO) {
        chapterDao.getByBook(bookId).map { it.toDomain() }
    }

    override suspend fun getChapter(bookId: Long, chapterIndex: Int): Chapter? = withContext(Dispatchers.IO) {
        chapterDao.getByIndex(bookId, chapterIndex)?.toDomain()
    }

    override suspend fun insertParsedBook(book: Book, chapters: List<Chapter>): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val bookId = bookDao.insert(book.toEntity())
            val rows = chapters.mapIndexed { index, chapter ->
                chapter.copy(bookId = bookId, chapterIndex = index).toEntity()
            }
            chapterDao.insertAll(rows)
            bookId
        }
    }

    override suspend fun touchLastRead(bookId: Long) {
        withContext(Dispatchers.IO) {
            bookDao.touchLastRead(bookId, System.currentTimeMillis())
        }
    }

    override suspend fun deleteBook(bookId: Long) {
        withContext(Dispatchers.IO) {
            val textPath = bookDao.getById(bookId)?.textPath
            database.withTransaction { bookDao.deleteById(bookId) }
            if (textPath != null) {
                File(textPath).delete()
            }
        }
    }
}
