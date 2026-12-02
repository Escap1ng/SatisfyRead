package com.satisfyread.app.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.satisfyread.app.SatisfyReadApp
import com.satisfyread.app.data.fetch.YouTubePoolFetcher
import com.satisfyread.app.domain.model.ReaderSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex

/**
 * 视频池维护：先清理已看文件与下载残留，再从 yt-dlp 搜索补足到目标容量。
 * 单次运行有 8 分钟预算；补到一批但未满时交给 WorkManager 退避重试。
 */
class VideoPoolWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!runGate.tryLock()) return Result.success()
        try {
            return fillPool()
        } finally {
            runGate.unlock()
        }
    }

    private suspend fun fillPool(): Result {
        val app = applicationContext as? SatisfyReadApp ?: return Result.success()
        val container = app.container
        val settings = container.settingsRepository.settings.first()

        runCatching { container.videoRepository.purgeWatchedFiles() }
            .onFailure { Log.w(TAG, "purge watched files failed", it) }
        runCatching { container.videoRepository.pruneOrphanedFiles(container.videoFilesDir, ORPHAN_MIN_AGE_MS) }
            .onFailure { Log.w(TAG, "prune orphans failed", it) }

        if (container.videoRepository.countAvailable() >= settings.poolTarget) {
            return Result.success()
        }

        val fetcher = YouTubePoolFetcher(applicationContext, container.videoFilesDir)
        val deadline = System.currentTimeMillis() + RUN_BUDGET_MS
        var downloaded = 0
        var inspected = 0
        var hadError = false

        val keywords = settings.fetchKeywords.ifEmpty { ReaderSettings.DEFAULT_KEYWORDS }
        loop@ for (keyword in keywords) {
            if (isStopped || System.currentTimeMillis() >= deadline) break
            if (container.videoRepository.countAvailable() + downloaded >= settings.poolTarget) break

            val candidates = try {
                fetcher.search(keyword, SEARCH_LIMIT)
            } catch (error: Exception) {
                Log.w(TAG, "search failed: $keyword", error)
                hadError = true
                continue
            }

            for (candidate in candidates) {
                if (isStopped || System.currentTimeMillis() >= deadline) break@loop
                if (container.videoRepository.countAvailable() + downloaded >= settings.poolTarget) break@loop
                if (inspected >= MAX_INSPECTIONS_PER_RUN) break@loop
                if (container.videoRepository.isKnownUrl(candidate.webpageUrl)) continue

                inspected += 1
                val verified = try {
                    fetcher.inspect(candidate, MAX_DURATION_SECONDS) ?: continue
                } catch (error: Exception) {
                    Log.w(TAG, "inspect failed: ${candidate.webpageUrl}", error)
                    hadError = true
                    continue
                }

                val rowId = container.videoRepository.enqueue(
                    sourceUrl = verified.webpageUrl,
                    title = verified.title,
                    keyword = keyword,
                ) ?: continue
                container.videoRepository.markDownloading(rowId)
                try {
                    val file = fetcher.download(verified, settings.videoHeightCap)
                    container.videoRepository.markReady(
                        id = rowId,
                        localPath = file.absolutePath,
                        fileSizeBytes = file.length(),
                        durationSeconds = verified.durationSeconds,
                    )
                    downloaded += 1
                } catch (error: Exception) {
                    Log.w(TAG, "download failed: ${verified.webpageUrl}", error)
                    container.videoRepository.markFailed(rowId, error.message)
                    hadError = true
                }
            }
        }

        val stillShort = container.videoRepository.countAvailable() < settings.poolTarget
        val status = when {
            downloaded > 0 && stillShort -> "补充 $downloaded 个（未达目标）"
            downloaded > 0 -> "补充 $downloaded 个"
            hadError -> "失败，稍后自动重试"
            else -> "无需补充"
        }
        runCatching { container.settingsRepository.recordFetch(System.currentTimeMillis(), status) }
            .onFailure { Log.w(TAG, "record fetch status failed", it) }
        return when {
            downloaded > 0 && stillShort -> Result.retry()
            downloaded == 0 && hadError && runAttemptCount < 1 -> Result.retry()
            else -> Result.success()
        }
    }

    private companion object {
        const val TAG = "VideoPoolWorker"
        const val SEARCH_LIMIT = 8
        const val MAX_INSPECTIONS_PER_RUN = 12
        const val MAX_DURATION_SECONDS = 180
        const val RUN_BUDGET_MS = 8 * 60 * 1000L
        const val ORPHAN_MIN_AGE_MS = 2 * 60 * 60 * 1000L
        val runGate = Mutex()
    }
}
