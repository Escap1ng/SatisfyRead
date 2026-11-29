package com.satisfyread.app.playback.tts

import android.app.PendingIntent
import android.content.Intent
import android.os.Looper
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.satisfyread.app.MainActivity
import com.satisfyread.app.R
import com.satisfyread.app.SatisfyReadApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * TTS 朗读的前台服务：锁屏/后台持续朗读，通知栏与蓝牙走 MediaSession。
 */
@UnstableApi
class TtsPlaybackService : MediaSessionService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engine: TtsReaderEngine? = null
    private var player: TtsSessionPlayer? = null
    private var mediaSession: MediaSession? = null
    private val sleepTimerHook: () -> Unit = { engine?.pause() }

    override fun onCreate() {
        super.onCreate()
        val container = (application as SatisfyReadApp).container

        val readerEngine = TtsReaderEngine(
            context = applicationContext,
            bookRepository = container.bookRepository,
            settingsRepository = container.settingsRepository,
            textStore = container.bookTextStore,
        )
        engine = readerEngine
        SleepTimer.onExpire = sleepTimerHook

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.notification_channel_name)
                .build(),
        )

        val sessionPlayer = TtsSessionPlayer(readerEngine, Looper.getMainLooper(), scope)
        player = sessionPlayer

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setCallback(TtsSessionCallback(readerEngine))
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        if (SleepTimer.onExpire === sleepTimerHook) {
            SleepTimer.onExpire = null
        }
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        engine?.release()
        engine = null
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL_ID = "satisfyread_playback"
    }
}
