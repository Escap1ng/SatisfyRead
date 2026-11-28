package com.satisfyread.app.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import com.satisfyread.app.SatisfyReadApp
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/**
 * WorkManager 调度：周期维护 + 低水位一次性补充；网络约束跟随「仅 Wi-Fi」设置。
 */
object VideoPoolScheduler {

    private const val PERIODIC_NAME = "satisfyread_video_pool_periodic"
    private const val REFILL_NAME = "satisfyread_video_pool_refill"
    private const val TAG = "VideoPoolScheduler"

    suspend fun ensurePeriodic(context: Context) {
        val app = context.applicationContext as? SatisfyReadApp ?: return
        val wifiOnly = runCatching {
            app.container.settingsRepository.settings.first().wifiOnlyFetch
        }.getOrDefault(true)
        val request = PeriodicWorkRequestBuilder<VideoPoolWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints(wifiOnly))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    suspend fun requestRefill(context: Context) {
        val app = context.applicationContext as? SatisfyReadApp ?: return
        val wifiOnly = runCatching {
            app.container.settingsRepository.settings.first().wifiOnlyFetch
        }.getOrDefault(true)
        val request = OneTimeWorkRequestBuilder<VideoPoolWorker>()
            .setConstraints(constraints(wifiOnly))
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(REFILL_NAME, ExistingWorkPolicy.KEEP, request)
    }

    private fun constraints(wifiOnly: Boolean): Constraints = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()
}
