package com.satisfyread.app.work

import android.content.Context
import androidx.work.WorkManager

/**
 * 精简包不含在线视频组件：调度入口保留空实现，并清理完整版遗留的抓取任务记录。
 */
object VideoPoolScheduler {
    private const val PERIODIC_NAME = "satisfyread_video_pool_periodic"
    private const val REFILL_NAME = "satisfyread_video_pool_refill"

    suspend fun ensurePeriodic(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(PERIODIC_NAME)
        workManager.cancelUniqueWork(REFILL_NAME)
    }

    suspend fun requestRefill(context: Context) = Unit
}
