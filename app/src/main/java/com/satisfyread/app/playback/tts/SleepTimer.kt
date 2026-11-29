package com.satisfyread.app.playback.tts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 进程级睡眠定时：到点通过 [onExpire] 暂停朗读（由播放服务挂接引擎）。
 */
object SleepTimer {

    data class State(val totalMinutes: Int = 0, val remainingSeconds: Int = 0) {
        val isActive: Boolean get() = totalMinutes > 0 && remainingSeconds > 0
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    @Volatile
    var onExpire: (() -> Unit)? = null

    private var job: Job? = null

    fun start(minutes: Int) {
        job?.cancel()
        if (minutes <= 0) {
            mutableState.value = State()
            return
        }
        mutableState.value = State(totalMinutes = minutes, remainingSeconds = minutes * 60)
        job = scope.launch {
            while (true) {
                delay(1_000)
                val next = mutableState.value.remainingSeconds - 1
                if (next <= 0) {
                    mutableState.value = State()
                    onExpire?.invoke()
                    break
                }
                mutableState.value = mutableState.value.copy(remainingSeconds = next)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        mutableState.value = State()
    }
}