package com.satisfyread.app.data.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class TtsEngineInfo(
    val packageName: String,
    val label: String,
)

/**
 * 枚举系统已安装的 TTS 引擎（MultiTTS、TTS Server 等），供设置页切换。
 */
class TtsEngineCatalog(private val context: Context) {

    suspend fun installedEngines(): List<TtsEngineInfo> {
        val engines = withContext(Dispatchers.Main.immediate) {
            withTimeoutOrNull(TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    var speech: TextToSpeech? = null
                    speech = TextToSpeech(context.applicationContext) { status ->
                        val result = if (status == TextToSpeech.SUCCESS) {
                            speech?.engines.orEmpty().mapNotNull { info ->
                                val packageName = info.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                                TtsEngineInfo(packageName, info.label?.takeIf { it.isNotBlank() } ?: packageName)
                            }
                        } else {
                            emptyList()
                        }
                        speech?.shutdown()
                        if (continuation.isActive) continuation.resume(result)
                    }
                    continuation.invokeOnCancellation { speech?.shutdown() }
                }
            }
        }
        return engines.orEmpty().distinctBy { it.packageName }
    }

    private companion object {
        const val TIMEOUT_MS = 4000L
    }
}
