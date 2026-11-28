package com.satisfyread.app.data.repository

import com.satisfyread.app.data.local.dao.VideoDao
import com.satisfyread.app.data.local.entity.VideoEntity
import com.satisfyread.app.data.local.toDomain
import com.satisfyread.app.domain.model.VideoItem
import com.satisfyread.app.domain.model.VideoState
import com.satisfyread.app.domain.repository.VideoRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class VideoRepositoryImpl(
    private val videoDao: VideoDao,
) : VideoRepository {

    override fun observeAvailableCount(): Flow<Int> = videoDao.observeAvailableCount()

    override fun observeAll(): Flow<List<VideoItem>> =
        videoDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getFeedVideos(limit: Int): List<VideoItem> = withContext(Dispatchers.IO) {
        videoDao.getAvailable(limit).map { it.toDomain() }
    }

    override suspend fun getById(id: Long): VideoItem? = withContext(Dispatchers.IO) {
        videoDao.getById(id)?.toDomain()
    }

    override suspend fun countAvailable(): Int = withContext(Dispatchers.IO) {
        videoDao.countAvailable()
    }

    override suspend fun isKnownUrl(sourceUrl: String): Boolean = withContext(Dispatchers.IO) {
        videoDao.existsByUrl(sourceUrl)
    }

    override suspend fun enqueue(sourceUrl: String, title: String?, keyword: String?): Long? =
        withContext(Dispatchers.IO) {
            if (videoDao.existsByUrl(sourceUrl)) {
                null
            } else {
                val rowId = videoDao.insert(
                    VideoEntity(
                        sourceUrl = sourceUrl,
                        title = title,
                        keyword = keyword,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                rowId.takeIf { it > 0L }
            }
        }

    override suspend fun addLocalVideo(localPath: String, title: String?, fileSizeBytes: Long): Long =
        withContext(Dispatchers.IO) {
            val existing = videoDao.getByLocalPath(localPath)
            if (existing != null) {
                videoDao.reactivate(existing.id)
                existing.id
            } else {
                val rowId = videoDao.insert(
                    VideoEntity(
                        localPath = localPath,
                        title = title,
                        keyword = LOCAL_KEYWORD,
                        fileSizeBytes = fileSizeBytes,
                        state = VideoState.READY,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                if (rowId > 0L) rowId else videoDao.getByLocalPath(localPath)?.id ?: -1L
            }
        }

    override suspend fun markDownloading(id: Long) {
        withContext(Dispatchers.IO) { videoDao.markDownloading(id) }
    }

    override suspend fun markReady(id: Long, localPath: String, fileSizeBytes: Long, durationSeconds: Int?) {
        withContext(Dispatchers.IO) { videoDao.markReady(id, localPath, fileSizeBytes, durationSeconds) }
    }

    override suspend fun markFailed(id: Long, reason: String?) {
        withContext(Dispatchers.IO) { videoDao.markFailed(id, reason) }
    }

    override suspend fun markWatched(id: Long) {
        withContext(Dispatchers.IO) { videoDao.markWatched(id, System.currentTimeMillis()) }
    }

    override suspend fun purgeWatchedFiles(): Int = withContext(Dispatchers.IO) {
        var purged = 0
        for (row in videoDao.getPendingFilePurge()) {
            val path = row.localPath ?: continue
            val file = File(path)
            if (!file.exists() || file.delete()) {
                videoDao.clearLocalFile(row.id)
                purged += 1
            }
        }
        purged
    }

    override suspend fun pruneOrphanedFiles(directory: File, minAgeMs: Long): Int = withContext(Dispatchers.IO) {
        if (!directory.isDirectory) return@withContext 0
        val referenced = videoDao.getAllLocalPaths().toHashSet()
        val cutoff = System.currentTimeMillis() - minAgeMs
        var deleted = 0
        directory.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (file.absolutePath in referenced) return@forEach
            if (file.lastModified() > cutoff) return@forEach
            if (file.delete()) deleted += 1
        }
        deleted
    }

    private companion object {
        const val LOCAL_KEYWORD = "local"
    }
}
