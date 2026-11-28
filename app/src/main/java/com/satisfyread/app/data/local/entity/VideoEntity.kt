package com.satisfyread.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.satisfyread.app.domain.model.VideoState

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["sourceUrl"], unique = true),
        Index(value = ["state"]),
        Index(value = ["watchedAt"]),
    ],
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceUrl: String? = null,
    val title: String? = null,
    val localPath: String? = null,
    val keyword: String? = null,
    val durationSeconds: Int? = null,
    val fileSizeBytes: Long = 0L,
    val state: VideoState = VideoState.QUEUED,
    val watchedAt: Long? = null,
    val failureReason: String? = null,
    val createdAt: Long,
)
