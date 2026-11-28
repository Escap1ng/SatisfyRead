package com.satisfyread.app.ui.tts

import android.content.ComponentName
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.satisfyread.app.playback.tts.TtsPlaybackService
import com.satisfyread.app.playback.tts.TtsSessionCallback

val LocalTtsController = staticCompositionLocalOf<MediaController?> { null }

@Composable
fun rememberTtsController(): MediaController? {
    val context = LocalContext.current.applicationContext
    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, TtsPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { controller = runCatching { future.get() }.getOrNull() },
            MoreExecutors.directExecutor(),
        )
        onDispose {
            controller = null
            MediaController.releaseFuture(future)
        }
    }
    return controller
}

fun MediaController.openBook(bookId: Long, chapterIndex: Int, sentenceIndex: Int, autoPlay: Boolean = true) {
    val args = Bundle().apply {
        putLong(TtsSessionCallback.EXTRA_BOOK_ID, bookId)
        putInt(TtsSessionCallback.EXTRA_CHAPTER_INDEX, chapterIndex)
        putInt(TtsSessionCallback.EXTRA_SENTENCE_INDEX, sentenceIndex)
        putBoolean(TtsSessionCallback.EXTRA_AUTO_PLAY, autoPlay)
    }
    sendCustomCommand(SessionCommand(TtsSessionCallback.ACTION_OPEN_BOOK, Bundle.EMPTY), args)
}

fun MediaController.skipSentences(delta: Int) {
    val action = if (delta >= 0) {
        TtsSessionCallback.ACTION_SKIP_NEXT_SENTENCE
    } else {
        TtsSessionCallback.ACTION_SKIP_PREVIOUS_SENTENCE
    }
    sendCustomCommand(SessionCommand(action, Bundle.EMPTY), Bundle.EMPTY)
}

fun MediaController.setTtsEngine(packageName: String?) {
    val args = Bundle().apply { putString(TtsSessionCallback.EXTRA_TTS_ENGINE_PACKAGE, packageName) }
    sendCustomCommand(SessionCommand(TtsSessionCallback.ACTION_SET_TTS_ENGINE, Bundle.EMPTY), args)
}
