package com.satisfyread.app.playback.tts

import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 把 TTS 引擎伪装成 Media3 Player：
 * - 通知栏/蓝牙的上一曲/下一曲经 seek 命令映射为 ±5 句；
 * - 播放列表以当前章节的句子为单元，便于通知与进度同步。
 */
@UnstableApi
class TtsSessionPlayer(
    private val engine: TtsReaderEngine,
    applicationLooper: Looper,
    scope: CoroutineScope,
) : SimpleBasePlayer(applicationLooper) {

    private var playlistKey: PlaylistKey? = null
    private var playlist: List<SimpleBasePlayer.MediaItemData> = emptyList()

    init {
        scope.launch {
            engine.state.drop(1).collect { invalidateState() }
        }
    }

    override fun getState(): SimpleBasePlayer.State {
        val playback = engine.state.value
        val items = buildPlaylist(playback)
        val builder = SimpleBasePlayer.State.Builder()
            .setAvailableCommands(AVAILABLE_COMMANDS)
            .setPlayWhenReady(playback.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(if (playback.bookId == 0L) Player.STATE_IDLE else Player.STATE_READY)
            .setPlaybackParameters(PlaybackParameters(playback.speed))
            .setAudioAttributes(AUDIO_ATTRIBUTES)
        if (items.isEmpty()) {
            builder.setPlaylist(items).setCurrentMediaItemIndex(C.INDEX_UNSET)
        } else {
            builder
                .setPlaylist(items)
                .setCurrentMediaItemIndex(playback.sentIndex.coerceIn(0, items.lastIndex))
                .setContentPositionMs(0L)
        }
        return builder.build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) engine.play() else engine.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ->
                engine.skip(NOTIFICATION_SKIP_SIZE)
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ->
                engine.skip(-NOTIFICATION_SKIP_SIZE)
            else -> if (mediaItemIndex != C.INDEX_UNSET) engine.seekToSentence(mediaItemIndex)
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSetPlaybackParameters(playbackParameters: PlaybackParameters): ListenableFuture<*> {
        engine.setSpeed(playbackParameters.speed)
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private fun buildPlaylist(playback: TtsPlaybackState): List<SimpleBasePlayer.MediaItemData> {
        if (playback.bookId == 0L || playback.sentenceCount <= 0) {
            playlistKey = null
            playlist = emptyList()
            return playlist
        }
        val key = PlaylistKey(playback.bookId, playback.chapterIndex, playback.sentenceCount)
        if (key != playlistKey) {
            val metadata = MediaMetadata.Builder()
                .setTitle(playback.bookTitle)
                .setArtist(playback.chapterTitle)
                .setAlbumTitle(ALBUM_TITLE)
                .build()
            val mediaItem = MediaItem.Builder()
                .setMediaId("satisfyread://tts/${playback.bookId}/${playback.chapterIndex}")
                .setMediaMetadata(metadata)
                .build()
            playlist = (0 until playback.sentenceCount).map { index ->
                SimpleBasePlayer.MediaItemData.Builder("${playback.chapterIndex}:$index")
                    .setMediaItem(mediaItem)
                    .setMediaMetadata(metadata)
                    .setDurationUs(C.TIME_UNSET)
                    .build()
            }
            playlistKey = key
        }
        return playlist
    }

    private data class PlaylistKey(
        val bookId: Long,
        val chapterIndex: Int,
        val sentenceCount: Int,
    )

    private companion object {
        const val ALBUM_TITLE = "SatisfyRead"
        const val NOTIFICATION_SKIP_SIZE = 5

        val AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        val AVAILABLE_COMMANDS: Player.Commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SET_SPEED_AND_PITCH,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_RELEASE,
            )
            .build()
    }
}
