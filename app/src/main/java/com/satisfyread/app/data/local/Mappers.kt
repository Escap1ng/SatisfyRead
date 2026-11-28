package com.satisfyread.app.data.local

import com.satisfyread.app.data.local.entity.BookEntity
import com.satisfyread.app.data.local.entity.ChapterEntity
import com.satisfyread.app.data.local.entity.VideoEntity
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.domain.model.Chapter
import com.satisfyread.app.domain.model.VideoItem

fun BookEntity.toDomain(): Book = Book(
    id = id,
    title = title,
    sourceFileName = sourceFileName,
    textPath = textPath,
    encoding = encoding,
    charCount = charCount,
    createdAt = createdAt,
    lastReadAt = lastReadAt,
)

fun Book.toEntity(): BookEntity = BookEntity(
    id = id,
    title = title,
    sourceFileName = sourceFileName,
    textPath = textPath,
    encoding = encoding,
    charCount = charCount,
    createdAt = createdAt,
    lastReadAt = lastReadAt,
)

fun ChapterEntity.toDomain(): Chapter = Chapter(
    id = id,
    bookId = bookId,
    chapterIndex = chapterIndex,
    title = title,
    startOffset = startOffset,
    endOffset = endOffset,
)

fun Chapter.toEntity(): ChapterEntity = ChapterEntity(
    id = id,
    bookId = bookId,
    chapterIndex = chapterIndex,
    title = title,
    startOffset = startOffset,
    endOffset = endOffset,
)

fun VideoEntity.toDomain(): VideoItem = VideoItem(
    id = id,
    sourceUrl = sourceUrl,
    title = title,
    localPath = localPath,
    keyword = keyword,
    durationSeconds = durationSeconds,
    fileSizeBytes = fileSizeBytes,
    state = state,
    watchedAt = watchedAt,
    failureReason = failureReason,
    createdAt = createdAt,
)
