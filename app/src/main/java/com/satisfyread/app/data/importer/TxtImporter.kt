package com.satisfyread.app.data.importer

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.satisfyread.app.core.text.ChapterParser
import com.satisfyread.app.core.text.TextEncoding
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.Chapter
import com.satisfyread.app.domain.repository.BookRepository
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * SAF 导入：读取 → 编码识别 → 换行归一 → 复制到私有目录 → 章节解析 → 入库。
 */
class TxtImporter(
    private val context: Context,
    private val bookRepository: BookRepository,
) {

    data class ImportOutcome(
        val bookId: Long,
        val title: String,
        val encoding: String,
        val chapterCount: Int,
        val charCount: Int,
    )

    suspend fun import(uri: Uri): ImportOutcome = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = resolveDisplayName(resolver, uri)
        val bytes = readAllBytes(resolver, uri)
        if (bytes.isEmpty()) throw IOException("文件为空")

        val decoded = TextEncoding.decode(bytes)
        val normalized = decoded.text.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isBlank()) throw IOException("文件内容为空")

        val fileName = displayName ?: uri.lastPathSegment ?: "imported.txt"
        val title = fileName.substringBeforeLast('.').trim().ifEmpty { "未命名书籍" }

        val dir = File(context.filesDir, "books").apply { mkdirs() }
        val target = File(dir, "${UUID.randomUUID()}.txt")
        var success = false
        try {
            target.writeText(normalized, Charsets.UTF_8)
            val chapters = ChapterParser.parse(normalized).mapIndexed { index, parsed ->
                Chapter(
                    chapterIndex = index,
                    title = parsed.title,
                    startOffset = parsed.startOffset,
                    endOffset = parsed.endOffset,
                )
            }
            val book = Book(
                title = title,
                sourceFileName = fileName,
                textPath = target.absolutePath,
                encoding = decoded.charsetName,
                charCount = normalized.length,
                createdAt = System.currentTimeMillis(),
            )
            val bookId = bookRepository.insertParsedBook(book, chapters)
            success = true
            ImportOutcome(
                bookId = bookId,
                title = title,
                encoding = decoded.charsetName,
                chapterCount = chapters.size,
                charCount = normalized.length,
            )
        } finally {
            if (!success) target.delete()
        }
    }

    private fun resolveDisplayName(resolver: ContentResolver, uri: Uri): String? {
        return try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readAllBytes(resolver: ContentResolver, uri: Uri): ByteArray {
        val input = resolver.openInputStream(uri) ?: throw IOException("无法打开文件")
        input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_FILE_BYTES) throw IOException("文件超过 64MB，暂不支持导入")
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }
    }

    private companion object {
        const val MAX_FILE_BYTES = 64L * 1024 * 1024
    }
}
