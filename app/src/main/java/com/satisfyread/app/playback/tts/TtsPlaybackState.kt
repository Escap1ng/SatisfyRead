package com.satisfyread.app.playback.tts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TtsPlaybackState(
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val bookId: Long = 0L,
    val bookTitle: String = "",
    val chapterIndex: Int = 0,
    val chapterTitle: String = "",
    val sentIndex: Int = 0,
    val sentenceCount: Int = 0,
    val sentenceText: String = "",
    val speed: Float = 1.0f,
    val error: String? = null,
)

/**
 * 进程内朗读状态总线：Service 侧引擎写入，UI 侧直接订阅（字幕零延迟）。
 */
object TtsPlaybackBus {
    private val mutableState = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = mutableState.asStateFlow()

    internal fun update(transform: (TtsPlaybackState) -> TtsPlaybackState) {
        mutableState.update(transform)
    }
}
