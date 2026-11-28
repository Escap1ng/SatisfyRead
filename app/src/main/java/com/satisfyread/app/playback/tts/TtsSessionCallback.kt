package com.satisfyread.app.playback.tts

import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@UnstableApi
class TtsSessionCallback(
    private val engine: TtsReaderEngine,
) : MediaSession.Callback {

    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult {
        val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
            .buildUpon()
            .add(SessionCommand(ACTION_SKIP_NEXT_SENTENCE, Bundle.EMPTY))
            .add(SessionCommand(ACTION_SKIP_PREVIOUS_SENTENCE, Bundle.EMPTY))
            .add(SessionCommand(ACTION_OPEN_BOOK, Bundle.EMPTY))
            .add(SessionCommand(ACTION_SET_TTS_ENGINE, Bundle.EMPTY))
            .build()
        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(sessionCommands)
            .setAvailablePlayerCommands(session.player.availableCommands)
            .build()
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        when (customCommand.customAction) {
            ACTION_SKIP_NEXT_SENTENCE -> engine.skip(1)
            ACTION_SKIP_PREVIOUS_SENTENCE -> engine.skip(-1)
            ACTION_OPEN_BOOK -> {
                val bookId = args.getLong(EXTRA_BOOK_ID, 0L)
                if (bookId > 0L) {
                    engine.open(
                        bookId = bookId,
                        chapterIndex = args.getInt(EXTRA_CHAPTER_INDEX, 0),
                        sentenceIndex = args.getInt(EXTRA_SENTENCE_INDEX, 0),
                        autoPlay = args.getBoolean(EXTRA_AUTO_PLAY, true),
                    )
                }
            }
            ACTION_SET_TTS_ENGINE ->
                engine.switchEngine(args.getString(EXTRA_TTS_ENGINE_PACKAGE))
            else -> return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    companion object {
        const val ACTION_SKIP_NEXT_SENTENCE = "com.satisfyread.app.action.SKIP_NEXT_SENTENCE"
        const val ACTION_SKIP_PREVIOUS_SENTENCE = "com.satisfyread.app.action.SKIP_PREVIOUS_SENTENCE"
        const val ACTION_OPEN_BOOK = "com.satisfyread.app.action.OPEN_BOOK"
        const val ACTION_SET_TTS_ENGINE = "com.satisfyread.app.action.SET_TTS_ENGINE"
        const val EXTRA_BOOK_ID = "bookId"
        const val EXTRA_CHAPTER_INDEX = "chapterIndex"
        const val EXTRA_SENTENCE_INDEX = "sentenceIndex"
        const val EXTRA_AUTO_PLAY = "autoPlay"
        const val EXTRA_TTS_ENGINE_PACKAGE = "ttsEnginePackage"
    }
}
