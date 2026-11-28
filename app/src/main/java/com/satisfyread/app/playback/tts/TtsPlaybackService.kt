package com.satisfyread.app.playback.tts

import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class TtsPlaybackService : MediaSessionService() {
    // TTS 驱动的播放会话在 Phase 2 接入；Phase 1 仅声明前台服务与媒体会话入口。
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = null
}
