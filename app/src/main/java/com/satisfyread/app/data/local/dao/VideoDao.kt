package com.satisfyread.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.satisfyread.app.data.local.entity.VideoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: VideoEntity): Long

    @Query("SELECT COUNT(*) FROM videos WHERE state = 'READY' AND watchedAt IS NULL AND localPath IS NOT NULL")
    fun observeAvailableCount(): Flow<Int>

    @Query(
        "SELECT * FROM videos WHERE state = 'READY' AND watchedAt IS NULL AND localPath IS NOT NULL " +
            "ORDER BY createdAt ASC LIMIT :limit",
    )
    suspend fun getAvailable(limit: Int): List<VideoEntity>

    @Query("SELECT * FROM videos ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id")
    suspend fun getById(id: Long): VideoEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM videos WHERE sourceUrl = :sourceUrl)")
    suspend fun existsByUrl(sourceUrl: String): Boolean

    @Query("SELECT * FROM videos WHERE state = 'QUEUED' ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getQueued(limit: Int): List<VideoEntity>

    @Query("UPDATE videos SET state = 'DOWNLOADING', failureReason = NULL WHERE id = :id")
    suspend fun markDownloading(id: Long)

    @Query(
        "UPDATE videos SET state = 'READY', localPath = :localPath, fileSizeBytes = :fileSizeBytes, " +
            "durationSeconds = :durationSeconds, failureReason = NULL WHERE id = :id",
    )
    suspend fun markReady(id: Long, localPath: String, fileSizeBytes: Long, durationSeconds: Int?)

    @Query("UPDATE videos SET state = 'FAILED', failureReason = :reason WHERE id = :id")
    suspend fun markFailed(id: Long, reason: String?)

    @Query("UPDATE videos SET watchedAt = :watchedAt WHERE id = :id")
    suspend fun markWatched(id: Long, watchedAt: Long)

    @Query("SELECT COUNT(*) FROM videos WHERE state = 'READY' AND watchedAt IS NULL AND localPath IS NOT NULL")
    suspend fun countAvailable(): Int

    @Query("SELECT localPath FROM videos WHERE localPath IS NOT NULL")
    suspend fun getAllLocalPaths(): List<String>

    @Query("SELECT * FROM videos WHERE localPath = :localPath LIMIT 1")
    suspend fun getByLocalPath(localPath: String): VideoEntity?

    @Query("UPDATE videos SET watchedAt = NULL, state = 'READY', failureReason = NULL WHERE id = :id")
    suspend fun reactivate(id: Long)

    // 只清理网络抓取项；本地导入指向用户自己的文件，永不删除
    @Query("SELECT * FROM videos WHERE watchedAt IS NOT NULL AND localPath IS NOT NULL AND sourceUrl IS NOT NULL")
    suspend fun getPendingFilePurge(): List<VideoEntity>

    @Query("UPDATE videos SET localPath = NULL, fileSizeBytes = 0 WHERE id = :id")
    suspend fun clearLocalFile(id: Long)
}
