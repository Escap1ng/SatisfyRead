package com.satisfyread.app.work

import android.content.Context

/**
 * 精简包不含在线视频组件：调度入口保留空实现，调用点无需感知包型。
 */
object VideoPoolScheduler {
    suspend fun ensurePeriodic(context: Context) = Unit
    suspend fun requestRefill(context: Context) = Unit
}
