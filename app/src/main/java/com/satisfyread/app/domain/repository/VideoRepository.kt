package com.satisfyread.app.domain.repository

import com.satisfyread.app.domain.model.VideoItem
import java.io.File
import kotlinx.coroutines.flow.Flow

interface VideoRepository {
    fun observeAvailableCount(): Flow<Int>
    fun observeAll(): Flow<List<VideoItem>>
    suspend fun getFeedVideos(limit: Int): List<VideoItem>
    suspend fun getById(id: Long): VideoItem?
    suspend fun countAvailable(): Int
    suspend fun isKnownUrl(sourceUrl: String): Boolean

    /** 入队一条待抓取视频；sourceUrl 已存在时返回 null（不变更已有记录）。 */
    suspend fun enqueue(sourceUrl: String, title: String?, keyword: String?): Long?

    /** 本地导入视频：同一路径重复导入时重新激活（清除已看标记），返回记录 id。 */
    suspend fun addLocalVideo(localPath: String, title: String?, fileSizeBytes: Long): Long

    suspend fun markDownloading(id: Long)
    suspend fun markReady(id: Long, localPath: String, fileSizeBytes: Long, durationSeconds: Int?)
    suspend fun markFailed(id: Long, reason: String?)
    suspend fun markWatched(id: Long)

    /** 删除已看视频的本地文件（保留记录用于去重），返回清理条数。 */
    suspend fun purgeWatchedFiles(): Int

    /** 删除 [directory] 中未被数据库引用且早于 [minAgeMs] 的文件（下载残留等）。 */
    suspend fun pruneOrphanedFiles(directory: File, minAgeMs: Long): Int
}
