package com.satisfyread.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.satisfyread.app.data.local.dao.BookDao
import com.satisfyread.app.data.local.dao.ChapterDao
import com.satisfyread.app.data.local.dao.VideoDao
import com.satisfyread.app.data.local.entity.BookEntity
import com.satisfyread.app.data.local.entity.ChapterEntity
import com.satisfyread.app.data.local.entity.VideoEntity

@Database(
    entities = [BookEntity::class, ChapterEntity::class, VideoEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SatisfyReadDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun chapterDao(): ChapterDao
    abstract fun videoDao(): VideoDao

    companion object {
        const val NAME = "satisfyread.db"
    }
}
