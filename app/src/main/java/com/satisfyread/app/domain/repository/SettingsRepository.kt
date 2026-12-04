package com.satisfyread.app.domain.repository

import com.satisfyread.app.domain.model.HomeTab
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.SubtitleSize
import com.satisfyread.app.domain.model.ThemeMode
import com.satisfyread.app.domain.model.VideoTabMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<ReaderSettings>
    suspend fun setTtsSpeed(speed: Float)
    suspend fun setWhiteNoiseVolume(volume: Float)
    suspend fun setTtsEnginePackage(packageName: String?)
    suspend fun setFetchKeywords(keywords: List<String>)
    suspend fun setWifiOnlyFetch(enabled: Boolean)
    suspend fun setPoolTarget(target: Int)
    suspend fun setVideoHeightCap(height: Int)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setSubtitleSize(size: SubtitleSize)
    suspend fun setVideoTabMode(mode: VideoTabMode)
    suspend fun setHomeTab(tab: HomeTab)
    suspend fun setScanFolderUri(uri: String?)
    suspend fun recordFetch(at: Long, status: String)
    suspend fun saveProgress(bookId: Long, chapterIndex: Int, sentenceIndex: Int, charOffset: Int)
    suspend fun clearProgressIf(bookId: Long)
}
