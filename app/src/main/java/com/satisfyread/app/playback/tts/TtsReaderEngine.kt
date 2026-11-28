package com.satisfyread.app.playback.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.satisfyread.app.core.text.SentenceSplitter
import com.satisfyread.app.data.text.BookTextStore
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.Chapter
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.Sentence
import com.satisfyread.app.domain.repository.BookRepository
import com.satisfyread.app.domain.repository.SettingsRepository
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * TTS 朗读状态机：onStart 驱动进度，始终向 TTS 队列预缓冲 2 句。
 * 所有公开方法需在主线程调用（Service / Player 均运行在主线程）。
 */
class TtsReaderEngine(
    private val context: Context,
    private val bookRepository: BookRepository,
    private val settingsRepository: SettingsRepository,
    private val textStore: BookTextStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val state: StateFlow<TtsPlaybackState> = TtsPlaybackBus.state

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitializing = false
    private var pendingPlay = false
    private var fallbackAttempted = false

    private var book: Book? = null
    private var chapters: List<Chapter> = emptyList()
    private var fullText: String = ""
    private val sentenceCache = mutableMapOf<Int, List<Sentence>>()

    private var currentChapter = 0
    private var currentSentence = 0
    private var generation = 0L
    private var aheadCount = 0
    private var queueTail: Ref? = null
    private var speed = ReaderSettings.DEFAULT_TTS_SPEED

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            val id = utteranceId ?: return
            scope.launch { handleUtteranceStart(id) }
        }

        override fun onDone(utteranceId: String?) {
            val id = utteranceId ?: return
            scope.launch { handleUtteranceDone(id) }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            val id = utteranceId ?: return
            scope.launch { handleUtteranceError(id, null) }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            val id = utteranceId ?: return
            scope.launch { handleUtteranceError(id, "code=$errorCode") }
        }
    }

    fun open(bookId: Long, chapterIndex: Int, sentenceIndex: Int, autoPlay: Boolean = true) {
        scope.launch {
            stopQueue()
            TtsPlaybackBus.update { it.copy(isLoading = true, isPlaying = false, error = null) }
            if (!loadBook(bookId)) return@launch
            moveCurrentTo(chapterIndex, sentenceIndex)
            emitState()
            persistProgress()
            if (autoPlay) startPlaybackWhenReady()
        }
    }

    fun play() {
        scope.launch {
            if (book == null && !resumeFromSavedProgress()) return@launch
            TtsPlaybackBus.update { it.copy(error = null) }
            startPlaybackWhenReady()
        }
    }

    fun pause() {
        pendingPlay = false
        stopQueue()
        TtsPlaybackBus.update { it.copy(isPlaying = false) }
        persistProgress()
    }

    fun skip(delta: Int) {
        if (delta == 0) return
        val from = currentRef() ?: return
        applyCurrentRef(moveBy(from, delta))
        emitState()
        persistProgress()
        if (state.value.isPlaying) startPlayback() else stopQueue()
    }

    fun seekToSentence(sentenceIndex: Int) {
        val from = currentRef() ?: return
        val sentences = sentenceList(from.chapter)
        if (sentences.isEmpty()) return
        val target = Ref(from.chapter, sentenceIndex.coerceIn(0, sentences.lastIndex))
        if (target == from) return
        applyCurrentRef(target)
        emitState()
        persistProgress()
        if (state.value.isPlaying) startPlayback() else stopQueue()
    }

    fun setSpeed(newSpeed: Float) {
        val clamped = newSpeed.coerceIn(ReaderSettings.MIN_TTS_SPEED, ReaderSettings.MAX_TTS_SPEED)
        speed = clamped
        tts?.setSpeechRate(clamped)
        TtsPlaybackBus.update { it.copy(speed = clamped) }
        scope.launch { settingsRepository.setTtsSpeed(clamped) }
        if (state.value.isPlaying) startPlayback()
    }

    fun switchEngine(packageName: String?) {
        scope.launch {
            settingsRepository.setTtsEnginePackage(packageName?.takeIf { it.isNotBlank() })
            val wasPlaying = state.value.isPlaying
            stopQueue()
            tts?.shutdown()
            tts = null
            ttsReady = false
            ttsInitializing = false
            fallbackAttempted = false
            pendingPlay = wasPlaying
            TtsPlaybackBus.update { it.copy(isPlaying = false) }
            ensureTts()
        }
    }

    fun release() {
        stopQueue()
        pendingPlay = false
        tts?.shutdown()
        tts = null
        ttsReady = false
        scope.cancel()
    }

    // --- 装载与定位 ---

    private suspend fun loadBook(bookId: Long): Boolean {
        val loadedBook = bookRepository.getBook(bookId)
        val loadedChapters = if (loadedBook == null) emptyList() else bookRepository.getChapters(bookId)
        if (loadedBook == null || loadedChapters.isEmpty()) {
            TtsPlaybackBus.update { it.copy(isLoading = false, isPlaying = false, error = "书籍读取失败") }
            return false
        }
        val loadedText = try {
            textStore.load(loadedBook)
        } catch (error: Exception) {
            Log.e(TAG, "读取全书文本失败", error)
            TtsPlaybackBus.update { it.copy(isLoading = false, isPlaying = false, error = "书籍读取失败") }
            return false
        }
        book = loadedBook
        chapters = loadedChapters
        fullText = loadedText
        sentenceCache.clear()
        runCatching { bookRepository.touchLastRead(bookId) }
        return true
    }

    private suspend fun resumeFromSavedProgress(): Boolean {
        val progress = settingsRepository.settings.first().progress ?: return false
        if (!loadBook(progress.bookId)) return false
        moveCurrentTo(progress.chapterIndex, progress.sentenceIndex)
        emitState()
        return true
    }

    private fun moveCurrentTo(chapterIndex: Int, sentenceIndex: Int) {
        if (chapters.isEmpty()) return
        var chapter = chapterIndex.coerceIn(0, chapters.lastIndex)
        var sentences = sentenceList(chapter)
        if (sentences.isEmpty()) {
            val next = nextNonEmptyChapter(chapter)
            if (next != null) {
                chapter = next
                sentences = sentenceList(chapter)
            }
        }
        currentChapter = chapter
        currentSentence = if (sentences.isEmpty()) 0 else sentenceIndex.coerceIn(0, sentences.lastIndex)
    }

    private fun nextNonEmptyChapter(from: Int): Int? {
        for (index in from + 1 until chapters.size) {
            if (sentenceList(index).isNotEmpty()) return index
        }
        return null
    }

    private fun sentenceList(chapterIndex: Int): List<Sentence> {
        if (chapterIndex !in chapters.indices) return emptyList()
        return sentenceCache.getOrPut(chapterIndex) {
            val chapter = chapters[chapterIndex]
            val start = chapter.startOffset.coerceIn(0, fullText.length)
            val end = chapter.endOffset.coerceIn(start, fullText.length)
            SentenceSplitter.split(fullText.substring(start, end), start)
        }
    }

    private fun applyCurrentRef(ref: Ref) {
        currentChapter = ref.chapter
        currentSentence = ref.sentence
    }

    private fun currentRef(): Ref? {
        val sentences = sentenceList(currentChapter)
        if (sentences.isEmpty()) return null
        return Ref(currentChapter, currentSentence.coerceIn(0, sentences.lastIndex))
    }

    private fun nextRef(ref: Ref): Ref? {
        if (ref.sentence + 1 < sentenceList(ref.chapter).size) return Ref(ref.chapter, ref.sentence + 1)
        for (chapter in ref.chapter + 1 until chapters.size) {
            if (sentenceList(chapter).isNotEmpty()) return Ref(chapter, 0)
        }
        return null
    }

    private fun prevRef(ref: Ref): Ref? {
        if (ref.sentence > 0 && sentenceList(ref.chapter).isNotEmpty()) {
            return Ref(ref.chapter, ref.sentence - 1)
        }
        for (chapter in ref.chapter - 1 downTo 0) {
            val sentences = sentenceList(chapter)
            if (sentences.isNotEmpty()) return Ref(chapter, sentences.lastIndex)
        }
        return null
    }

    private fun moveBy(from: Ref, delta: Int): Ref {
        var ref = from
        if (delta > 0) {
            repeat(delta) { ref = nextRef(ref) ?: return ref }
        } else if (delta < 0) {
            repeat(-delta) { ref = prevRef(ref) ?: return ref }
        }
        return ref
    }

    // --- TTS 生命周期 ---

    private suspend fun startPlaybackWhenReady() {
        if (book == null) return
        ensureTts()
        if (!ttsReady || tts == null) {
            pendingPlay = true
            return
        }
        pendingPlay = false
        startPlayback()
    }

    private suspend fun ensureTts() {
        if (tts != null || ttsInitializing) return
        ttsInitializing = true
        val settings = settingsRepository.settings.first()
        speed = settings.ttsSpeed.coerceIn(ReaderSettings.MIN_TTS_SPEED, ReaderSettings.MAX_TTS_SPEED)
        TtsPlaybackBus.update { it.copy(speed = speed) }
        createTts(settings.ttsEnginePackage)
    }

    private fun createTts(packageName: String?) {
        val engineName = packageName?.takeIf { it.isNotBlank() }
        val listener = TextToSpeech.OnInitListener { status -> onTtsInit(status, engineName) }
        tts = if (engineName == null) {
            TextToSpeech(context.applicationContext, listener)
        } else {
            TextToSpeech(context.applicationContext, listener, engineName)
        }
        tts?.setOnUtteranceProgressListener(utteranceListener)
    }

    private fun onTtsInit(status: Int, requestedPackage: String?) {
        ttsInitializing = false
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            fallbackAttempted = false
            tts?.let { engine ->
                configureLanguage(engine)
                engine.setSpeechRate(speed)
            }
            if (pendingPlay) {
                pendingPlay = false
                startPlayback()
            }
            return
        }
        ttsReady = false
        val failed = tts
        tts = null
        failed?.shutdown()
        if (requestedPackage != null && !fallbackAttempted) {
            fallbackAttempted = true
            createTts(null)
        } else {
            pendingPlay = false
            TtsPlaybackBus.update { it.copy(isPlaying = false, error = "TTS 引擎初始化失败") }
        }
    }

    private fun configureLanguage(engine: TextToSpeech) {
        val result = engine.setLanguage(Locale.SIMPLIFIED_CHINESE)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }
    }

    private fun startPlayback() {
        val engine = tts
        if (engine == null || !ttsReady) {
            pendingPlay = true
            return
        }
        val startRef = currentRef() ?: return
        generation += 1
        engine.stop()
        aheadCount = 0
        queueTail = null
        TtsPlaybackBus.update { it.copy(isPlaying = true, error = null) }

        var cursor: Ref? = startRef
        var queueMode = TextToSpeech.QUEUE_FLUSH
        var spokenCount = 0
        while (cursor != null && spokenCount < PRE_BUFFER_COUNT) {
            speak(cursor, queueMode)
            queueMode = TextToSpeech.QUEUE_ADD
            queueTail = cursor
            if (spokenCount > 0) aheadCount += 1
            cursor = nextRef(cursor)
            spokenCount += 1
        }
    }

    private fun stopQueue() {
        generation += 1
        tts?.stop()
        aheadCount = 0
        queueTail = null
    }

    private fun speak(ref: Ref, queueMode: Int) {
        val engine = tts ?: return
        val sentence = sentenceList(ref.chapter).getOrNull(ref.sentence) ?: return
        val utteranceId = "$generation|${ref.chapter}|${ref.sentence}"
        engine.speak(sentence.text, queueMode, null, utteranceId)
    }

    private fun topUp() {
        val engine = tts ?: return
        if (!ttsReady) return
        while (aheadCount < AHEAD_TARGET) {
            val tail = queueTail ?: return
            val next = nextRef(tail) ?: return
            speak(next, TextToSpeech.QUEUE_ADD)
            queueTail = next
            aheadCount += 1
        }
    }

    private fun handleUtteranceStart(utteranceId: String) {
        val parsed = parseUtteranceId(utteranceId) ?: return
        if (parsed.first != generation) return
        if (!state.value.isPlaying) return
        val ref = parsed.second
        if (ref != currentRef()) {
            applyCurrentRef(ref)
            aheadCount = (aheadCount - 1).coerceAtLeast(0)
            emitState()
            persistProgress()
        }
        topUp()
    }

    private fun handleUtteranceDone(utteranceId: String) {
        val parsed = parseUtteranceId(utteranceId) ?: return
        if (parsed.first != generation) return
        if (!state.value.isPlaying) return
        val ref = parsed.second
        if (ref == currentRef() && nextRef(ref) == null) {
            TtsPlaybackBus.update { it.copy(isPlaying = false) }
            persistProgress()
        }
    }

    private fun handleUtteranceError(utteranceId: String, detail: String?) {
        val parsed = parseUtteranceId(utteranceId) ?: return
        if (parsed.first != generation) return
        Log.w(TAG, "TTS utterance error: $utteranceId $detail")
        stopQueue()
        TtsPlaybackBus.update { it.copy(isPlaying = false, error = "TTS 朗读出错") }
    }

    private fun parseUtteranceId(utteranceId: String): Pair<Long, Ref>? {
        val parts = utteranceId.split('|')
        if (parts.size != 3) return null
        val parsedGeneration = parts[0].toLongOrNull() ?: return null
        val chapter = parts[1].toIntOrNull() ?: return null
        val sentence = parts[2].toIntOrNull() ?: return null
        return parsedGeneration to Ref(chapter, sentence)
    }

    private fun emitState() {
        val currentBook = book ?: return
        val chapter = chapters.getOrNull(currentChapter)
        val sentences = sentenceList(currentChapter)
        val sentence = sentences.getOrNull(currentSentence)
        TtsPlaybackBus.update {
            it.copy(
                isLoading = false,
                bookId = currentBook.id,
                bookTitle = currentBook.title,
                chapterIndex = currentChapter,
                chapterTitle = chapter?.title.orEmpty(),
                sentIndex = currentSentence,
                sentenceCount = sentences.size,
                sentenceText = sentence?.text.orEmpty(),
            )
        }
    }

    private fun persistProgress() {
        val currentBook = book ?: return
        val sentence = sentenceList(currentChapter).getOrNull(currentSentence) ?: return
        scope.launch {
            settingsRepository.saveProgress(currentBook.id, currentChapter, currentSentence, sentence.startOffset)
        }
    }

    private data class Ref(val chapter: Int, val sentence: Int)

    private companion object {
        const val TAG = "TtsReaderEngine"
        const val PRE_BUFFER_COUNT = 3
        const val AHEAD_TARGET = 2
    }
}
