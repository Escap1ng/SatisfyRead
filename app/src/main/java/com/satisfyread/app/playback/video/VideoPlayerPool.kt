package com.satisfyread.app.playback.video

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.VideoItem
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 全局限定 2 个 ExoPlayer（页面按奇偶复用）：
 * - 显式 handleAudioFocus=false，绝不打断 TTS 朗读；
 * - 只承载 0~0.3 的白噪音音量。
 */
@UnstableApi
class VideoPlayerPool(context: Context) {

    data class SlotState(val isBuffering: Boolean = false, val error: String? = null)

    private val appContext = context.applicationContext
    private val slotStates = List(SLOT_COUNT) { MutableStateFlow(SlotState()) }
    private val players: List<ExoPlayer> = List(SLOT_COUNT) { slot -> buildPlayer(slot) }
    private val boundItemIds = arrayOfNulls<Long>(SLOT_COUNT)
    private val boundPages = IntArray(SLOT_COUNT) { -1 }
    private var volume = ReaderSettings.DEFAULT_WHITE_NOISE_VOLUME

    fun stateOf(page: Int): StateFlow<SlotState> = slotStates[slotOf(page)].asStateFlow()

    fun attach(page: Int, view: PlayerView, item: VideoItem, play: Boolean) {
        val slot = slotOf(page)
        val player = players[slot]
        if (boundItemIds[slot] != item.id) {
            boundItemIds[slot] = item.id
            slotStates[slot].value = SlotState()
            player.setMediaItem(mediaItem(item))
            player.prepare()
        }
        boundPages[slot] = page
        if (view.player !== player) {
            view.player = player
        }
        player.volume = volume
        player.playWhenReady = play
    }

    fun detach(page: Int, view: PlayerView?) {
        val slot = slotOf(page)
        if (boundPages[slot] != page) return
        val player = players[slot]
        if (view != null && view.player === player) {
            view.player = null
        }
        player.pause()
    }

    fun setPlaying(page: Int, play: Boolean) {
        val slot = slotOf(page)
        if (boundPages[slot] != page) return
        players[slot].playWhenReady = play
    }

    fun retry(page: Int) {
        val slot = slotOf(page)
        if (boundPages[slot] != page) return
        slotStates[slot].value = SlotState()
        players[slot].prepare()
    }

    fun pauseAll() {
        players.forEach { it.pause() }
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(ReaderSettings.MIN_WHITE_NOISE_VOLUME, ReaderSettings.MAX_WHITE_NOISE_VOLUME)
        players.forEach { it.volume = volume }
    }

    fun release() {
        players.forEach { it.release() }
    }

    private fun buildPlayer(slot: Int): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = this@VideoPlayerPool.volume
                playWhenReady = false
                addListener(
                    object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            val current = slotStates[slot].value
                            slotStates[slot].value = when (playbackState) {
                                Player.STATE_BUFFERING -> current.copy(isBuffering = true)
                                Player.STATE_READY -> SlotState()
                                else -> current.copy(isBuffering = false)
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            slotStates[slot].value = SlotState(error = error.errorCodeName)
                        }
                    },
                )
            }
    }

    private fun mediaItem(item: VideoItem): MediaItem {
        val path = item.localPath ?: return MediaItem.EMPTY
        val uri = when {
            path.startsWith("content://") || path.startsWith("file://") -> Uri.parse(path)
            else -> Uri.fromFile(File(path))
        }
        return MediaItem.fromUri(uri)
    }

    private fun slotOf(page: Int): Int = ((page % SLOT_COUNT) + SLOT_COUNT) % SLOT_COUNT

    private companion object {
        const val SLOT_COUNT = 2
    }
}
