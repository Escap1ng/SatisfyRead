package com.satisfyread.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * 精简包保留此类仅为兼容旧 WorkManager 任务记录（v0.1.1 曾按类名调度抓取任务），
 * 执行时立即成功返回；真实抓取逻辑在完整版源集。
 */
class VideoPoolWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = Result.success()
}
