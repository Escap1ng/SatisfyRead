package com.satisfyread.app.ui.feed

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.satisfyread.app.data.importer.LocalVideoImporter
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.ReadingProgress
import com.satisfyread.app.domain.model.VideoItem
import com.satisfyread.app.domain.repository.BookRepository
import com.satisfyread.app.domain.repository.SettingsRepository
import com.satisfyread.app.domain.repository.VideoRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FeedViewModel(
    private val bookRepository: BookRepository,
    private val videoRepository: VideoRepository,
    private val settingsRepository: SettingsRepository,
    private val localVideoImporter: LocalVideoImporter,
) : ViewModel() {

    data class LastRead(
        val book: Book? = null,
        val chapterTitle: String? = null,
        val progress: ReadingProgress? = null,
    )

    private val _feedItems = MutableStateFlow<List<VideoItem>>(emptyList())
    val feedItems: StateFlow<List<VideoItem>> = _feedItems.asStateFlow()

    private val _lastRead = MutableStateFlow(LastRead())
    val lastRead: StateFlow<LastRead> = _lastRead.asStateFlow()

    val availableCount: StateFlow<Int> = videoRepository.observeAvailableCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        refresh()
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.progress }
                .distinctUntilChanged()
                .collect { loadLastRead(it) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _feedItems.value = videoRepository.getFeedVideos(FEED_LIMIT)
        }
    }

    fun markWatched(videoId: Long) {
        viewModelScope.launch { videoRepository.markWatched(videoId) }
    }

    fun persistSpeedSetting(speed: Float) {
        viewModelScope.launch { settingsRepository.setTtsSpeed(speed) }
    }

    fun importLocalVideos(uri: Uri) {
        viewModelScope.launch {
            runCatching { localVideoImporter.importTree(uri) }
                .onSuccess { outcome ->
                    _messages.emit("已导入 ${outcome.added} 个本地视频")
                    refresh()
                }
                .onFailure { error ->
                    _messages.emit("导入视频失败：${error.message ?: "未知错误"}")
                }
        }
    }

    private suspend fun loadLastRead(progress: ReadingProgress?) {
        if (progress == null) {
            _lastRead.value = LastRead()
            return
        }
        val book = bookRepository.getBook(progress.bookId)
        val chapter = bookRepository.getChapter(progress.bookId, progress.chapterIndex)
        _lastRead.value = LastRead(book = book, chapterTitle = chapter?.title, progress = progress)
    }

    companion object {
        private const val FEED_LIMIT = 50

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FeedViewModel(
                    bookRepository = container.bookRepository,
                    videoRepository = container.videoRepository,
                    settingsRepository = container.settingsRepository,
                    localVideoImporter = container.localVideoImporter,
                )
            }
        }
    }
}
