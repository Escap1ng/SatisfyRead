package com.satisfyread.app.di

import android.content.Context
import androidx.room.Room
import com.satisfyread.app.data.importer.BookImporter
import com.satisfyread.app.data.importer.LocalVideoImporter
import com.satisfyread.app.data.local.SatisfyReadDatabase
import com.satisfyread.app.data.preferences.SettingsRepositoryImpl
import com.satisfyread.app.data.preferences.settingsDataStore
import com.satisfyread.app.data.repository.BookRepositoryImpl
import com.satisfyread.app.data.repository.VideoRepositoryImpl
import com.satisfyread.app.data.text.BookTextStore
import com.satisfyread.app.data.tts.TtsEngineCatalog
import com.satisfyread.app.domain.repository.BookRepository
import com.satisfyread.app.domain.repository.SettingsRepository
import com.satisfyread.app.domain.repository.VideoRepository
import java.io.File

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: SatisfyReadDatabase by lazy {
        Room.databaseBuilder(appContext, SatisfyReadDatabase::class.java, SatisfyReadDatabase.NAME)
            .build()
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(appContext.settingsDataStore)
    }

    val bookRepository: BookRepository by lazy {
        BookRepositoryImpl(database, database.bookDao(), database.chapterDao())
    }

    val videoRepository: VideoRepository by lazy {
        VideoRepositoryImpl(database.videoDao())
    }

    val bookTextStore: BookTextStore by lazy { BookTextStore() }

    val bookImporter: BookImporter by lazy { BookImporter(appContext, bookRepository) }

    val localVideoImporter: LocalVideoImporter by lazy { LocalVideoImporter(appContext, videoRepository) }

    val ttsEngineCatalog: TtsEngineCatalog by lazy { TtsEngineCatalog(appContext) }

    val videoFilesDir: File by lazy {
        File(appContext.filesDir, "videos/fetched").apply { mkdirs() }
    }
}
