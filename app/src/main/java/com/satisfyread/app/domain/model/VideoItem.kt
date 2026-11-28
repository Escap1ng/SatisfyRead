package com.satisfyread.app.domain.model

enum class VideoState {
    QUEUED,
    DOWNLOADING,
    READY,
    FAILED,
}

data class VideoItem(
    val id: Long = 0L,
    val sourceUrl: String? = null,
    val title: String? = null,
    val localPath: String? = null,
    val keyword: String? = null,
    val durationSeconds: Int? = null,
    val fileSizeBytes: Long = 0L,
    val state: VideoState = VideoState.QUEUED,
    val watchedAt: Long? = null,
    val failureReason: String? = null,
    val createdAt: Long = 0L,
)
