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
 * 统一图书导入：TXT（编码自动识别）/ EPUB（spine + 目录标题）/ DOCX（document.xml 段落）。
 * 全部转为 UTF-8 纯文本写入应用私有目录，并生成统一的章节偏移。
 */
class BookImporter(
    private val context: Context,
    private val bookRepository: BookRepository,
) {

    data class ImportOutcome(
        val bookId: Long,
        val title: String,
        val format: String,
        val chapterCount: Int,
        val charCount: Int,
    )

    suspend fun import(uri: Uri): ImportOutcome = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val displayName = resolveDisplayName(resolver, uri)
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        val bytes = readAllBytes(resolver, uri)
        if (bytes.isEmpty()) throw IOException("文件为空")

        val fileName = displayName ?: uri.lastPathSegment ?: "imported"
        val baseTitle = displayName?.substringBeforeLast('.')?.trim().orEmpty().ifEmpty { "未命名书籍" }

        when (detectFormat(displayName, mime, bytes)) {
            SourceFormat.EPUB -> {
                val parsed = EpubParser.parse(bytes)
                store(
                    title = parsed.title?.takeIf { it.isNotBlank() } ?: baseTitle,
                    sourceFileName = fileName,
                    text = parsed.text,
                    format = "EPUB",
                    chapters = parsed.chapters.mapIndexed { index, chapter ->
                        Chapter(
                            chapterIndex = index,
                            title = chapter.title,
                            startOffset = chapter.startOffset,
                            endOffset = chapter.endOffset,
                        )
                    },
                )
            }
            SourceFormat.DOCX -> {
                val text = normalizeNewlines(DocxParser.extractText(bytes))
                if (text.isBlank()) throw IOException("DOCX 中没有可读文本")
                store(baseTitle, fileName, text, "DOCX", chapters = null)
            }
            SourceFormat.TXT -> {
                val decoded = TextEncoding.decode(bytes)
                val text = normalizeNewlines(decoded.text)
                if (text.isBlank()) throw IOException("文件内容为空")
                store(baseTitle, fileName, text, decoded.charsetName, chapters = null)
            }
        }
    }

    private suspend fun store(
        title: String,
        sourceFileName: String,
        text: String,
        format: String,
        chapters: List<Chapter>?,
    ): ImportOutcome {
        val chapterRows = chapters?.takeIf { it.isNotEmpty() }
            ?: ChapterParser.parse(text).mapIndexed { index, parsed ->
                Chapter(
                    chapterIndex = index,
                    title = parsed.title,
                    startOffset = parsed.startOffset,
                    endOffset = parsed.endOffset,
                )
            }
        if (chapterRows.isEmpty()) throw IOException("没有可用章节")

        val directory = File(context.filesDir, "books").apply { mkdirs() }
        val target = File(directory, "${UUID.randomUUID()}.txt")
        var success = false
        try {
            target.writeText(text, Charsets.UTF_8)
            val book = Book(
                title = title,
                sourceFileName = sourceFileName,
                textPath = target.absolutePath,
                encoding = format,
                charCount = text.length,
                createdAt = System.currentTimeMillis(),
            )
            val bookId = bookRepository.insertParsedBook(book, chapterRows)
            success = true
            return ImportOutcome(
                bookId = bookId,
                title = title,
                format = format,
                chapterCount = chapterRows.size,
                charCount = text.length,
            )
        } finally {
            if (!success) target.delete()
        }
    }

    private fun detectFormat(displayName: String?, mime: String?, bytes: ByteArray): SourceFormat {
        val lowerName = displayName?.lowercase().orEmpty()
        val lowerMime = mime?.lowercase()
        if (lowerName.endsWith(".epub") || lowerMime == "application/epub+zip") return SourceFormat.EPUB
        if (lowerName.endsWith(".docx") || lowerMime == DOCX_MIME) return SourceFormat.DOCX
        if (lowerName.endsWith(".txt") || lowerMime == "text/plain") return SourceFormat.TXT

        if (ZipSupport.looksLikeZip(bytes)) {
            val names = ZipSupport.entryNames(bytes)
            return when {
                "META-INF/container.xml" in names -> SourceFormat.EPUB
                "word/document.xml" in names -> SourceFormat.DOCX
                else -> throw IOException("压缩包内未找到 EPUB 或 DOCX 内容")
            }
        }

        val extension = lowerName.substringAfterLast('.', "")
        if (extension in UNSUPPORTED_EXTENSIONS) {
            throw IOException("暂不支持 .$extension，请先转换为 TXT / EPUB / DOCX")
        }
        return SourceFormat.TXT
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

    private fun normalizeNewlines(text: String): String =
        text.replace("\r\n", "\n").replace('\r', '\n')

    private enum class SourceFormat { TXT, EPUB, DOCX }

    private companion object {
        const val MAX_FILE_BYTES = 64L * 1024 * 1024
        const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        val UNSUPPORTED_EXTENSIONS = setOf("pdf", "mobi", "azw", "azw3", "fb2", "html", "htm", "rtf", "doc")
    }
}
