package com.satisfyread.app.data.repository

import com.satisfyread.app.data.local.dao.VideoDao
import com.satisfyread.app.data.local.entity.VideoEntity
import com.satisfyread.app.data.local.toDomain
import com.satisfyread.app.domain.model.VideoItem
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
}
