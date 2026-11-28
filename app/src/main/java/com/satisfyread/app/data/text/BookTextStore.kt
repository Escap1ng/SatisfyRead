package com.satisfyread.app.data.text

import com.satisfyread.app.domain.model.Book
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 全书纯文本内存缓存（单本书）。导入时已统一写成 UTF-8。
 */
class BookTextStore {

    private val mutex = Mutex()
    private var cachedBookId: Long = -1L
    private var cachedText: String = ""

    suspend fun load(book: Book): String = mutex.withLock {
        if (cachedBookId == book.id) return@withLock cachedText
        val text = withContext(Dispatchers.IO) { File(book.textPath).readText(Charsets.UTF_8) }
        cachedBookId = book.id
        cachedText = text
        text
    }
}
