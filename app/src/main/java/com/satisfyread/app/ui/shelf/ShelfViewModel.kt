package com.satisfyread.app.ui.shelf

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.satisfyread.app.data.importer.BookImporter
import com.satisfyread.app.data.importer.LocalVideoImporter
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.repository.BookRepository
import com.satisfyread.app.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ShelfViewModel(
    private val context: Context,
    private val bookRepository: BookRepository,
    private val settingsRepository: SettingsRepository,
    private val bookImporter: BookImporter,
    private val localVideoImporter: LocalVideoImporter,
) : ViewModel() {

    val books: StateFlow<List<Book>> = bookRepository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun importTxt(uri: Uri, onImported: (Long) -> Unit) {
        viewModelScope.launch {
            _importing.value = true
            runCatching { bookImporter.import(uri) }
                .onSuccess { outcome ->
                    _messages.emit("已导入《${outcome.title}》：${outcome.chapterCount} 章（${outcome.format}）")
                    onImported(outcome.bookId)
                }
                .onFailure { error ->
                    _messages.emit("导入失败：${error.message ?: "未知错误"}")
                }
            _importing.value = false
        }
    }

    fun importLocalVideos(uri: Uri) {
        viewModelScope.launch {
            runCatching { localVideoImporter.importTree(uri) }
                .onSuccess { outcome -> _messages.emit("已导入 ${outcome.added} 个本地视频") }
                .onFailure { error -> _messages.emit("导入视频失败：${error.message ?: "未知错误"}") }
        }
    }

    // 有上次的扫描目录就直接重扫，否则请界面弹目录选择
    fun requestScanTxt(onPickFolder: () -> Unit) {
        viewModelScope.launch {
            val folder = runCatching { settingsRepository.settings.first().scanFolderUri }.getOrNull()
            if (folder == null) onPickFolder() else scanTxt(Uri.parse(folder))
        }
    }

    fun scanTxt(folderUri: Uri) {
        viewModelScope.launch {
            if (_importing.value) return@launch
            _importing.value = true
            try {
                settingsRepository.setScanFolderUri(folderUri.toString())
                _messages.emit(withContext(Dispatchers.IO) { scanTxtFolder(folderUri) })
            } catch (error: Exception) {
                _messages.emit("扫描失败：${error.message ?: "未知错误"}")
            } finally {
                _importing.value = false
            }
        }
    }

    private suspend fun scanTxtFolder(folderUri: Uri): String {
        val root = DocumentFile.fromTreeUri(context, folderUri) ?: return "无法访问该文件夹，请重新选择"
        if (!root.canRead()) {
            settingsRepository.setScanFolderUri(null)
            return "文件夹权限已失效，请重新选择"
        }
        val existing = bookRepository.observeBooks().first()
            .map { it.sourceFileName.lowercase() }
            .toMutableSet()
        val files = mutableListOf<DocumentFile>()
        collectTxt(root, files, depth = 0)
        if (files.isEmpty()) {
            settingsRepository.setScanFolderUri(null)
            return "该文件夹（含子文件夹）没有找到 TXT"
        }
        var added = 0
        var skipped = 0
        var failed = 0
        for (file in files) {
            val name = (file.name ?: "").lowercase()
            if (name in existing) {
                skipped++
                continue
            }
            runCatching { bookImporter.import(file.uri) }
                .onSuccess {
                    added++
                    existing.add(name)
                }
                .onFailure { failed++ }
        }
        return buildString {
            append("扫描完成：新增 $added 本")
            if (skipped > 0) append("，跳过 $skipped 本已存在")
            if (failed > 0) append("，失败 $failed 本")
        }
    }

    private fun collectTxt(dir: DocumentFile, out: MutableList<DocumentFile>, depth: Int) {
        if (depth > MAX_SCAN_DEPTH || out.size >= MAX_SCAN_FILES) return
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            if (out.size >= MAX_SCAN_FILES) return
            if (child.isDirectory) {
                collectTxt(child, out, depth + 1)
            } else if (child.isFile && (child.name ?: "").lowercase().endsWith(".txt")) {
                out += child
            }
        }
    }

    fun deleteBook(book: Book) {
        viewModelScope.launch {
            runCatching {
                bookRepository.deleteBook(book.id)
                settingsRepository.clearProgressIf(book.id)
            }.onSuccess {
                _messages.emit("已删除《${book.title}》")
            }.onFailure { error ->
                _messages.emit("删除失败：${error.message ?: "未知错误"}")
            }
        }
    }

    companion object {
        private const val MAX_SCAN_FILES = 300
        private const val MAX_SCAN_DEPTH = 6

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ShelfViewModel(
                    context = container.appContext,
                    bookRepository = container.bookRepository,
                    settingsRepository = container.settingsRepository,
                    bookImporter = container.bookImporter,
                    localVideoImporter = container.localVideoImporter,
                )
            }
        }
    }
}
