package com.satisfyread.app.ui.shelf

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.satisfyread.app.data.importer.LocalVideoImporter
import com.satisfyread.app.data.importer.TxtImporter
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.repository.BookRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShelfViewModel(
    bookRepository: BookRepository,
    private val txtImporter: TxtImporter,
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
            runCatching { txtImporter.import(uri) }
                .onSuccess { outcome ->
                    _messages.emit("已导入《${outcome.title}》：${outcome.chapterCount} 章（${outcome.encoding}）")
                    onImported(outcome.bookId)
                }
                .onFailure { error ->
                    _messages.emit("导入 TXT 失败：${error.message ?: "未知错误"}")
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

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ShelfViewModel(
                    bookRepository = container.bookRepository,
                    txtImporter = container.txtImporter,
                    localVideoImporter = container.localVideoImporter,
                )
            }
        }
    }
}
