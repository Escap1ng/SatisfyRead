package com.satisfyread.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.satisfyread.app.domain.model.HomeTab
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.ReadingProgress
import com.satisfyread.app.domain.model.SubtitleSize
import com.satisfyread.app.domain.model.ThemeMode
import com.satisfyread.app.domain.model.VideoTabMode
import com.satisfyread.app.domain.repository.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<ReaderSettings> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { prefs -> prefs.toReaderSettings() }

    override suspend fun setTtsSpeed(speed: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.TTS_SPEED] = speed.coerceIn(ReaderSettings.MIN_TTS_SPEED, ReaderSettings.MAX_TTS_SPEED)
        }
    }

    override suspend fun setWhiteNoiseVolume(volume: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.WHITE_NOISE_VOLUME] =
                volume.coerceIn(ReaderSettings.MIN_WHITE_NOISE_VOLUME, ReaderSettings.MAX_WHITE_NOISE_VOLUME)
        }
    }

    override suspend fun setTtsEnginePackage(packageName: String?) {
        dataStore.edit { prefs ->
            if (packageName == null) {
                prefs.remove(Keys.TTS_ENGINE)
            } else {
                prefs[Keys.TTS_ENGINE] = packageName
            }
        }
    }

    override suspend fun setFetchKeywords(keywords: List<String>) {
        val normalized = keywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        dataStore.edit { prefs ->
            prefs[Keys.FETCH_KEYWORDS] = normalized.joinToString(KEYWORD_SEPARATOR)
        }
    }

    override suspend fun setWifiOnlyFetch(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.WIFI_ONLY] = enabled }
    }

    override suspend fun setPoolTarget(target: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.POOL_TARGET] = target.coerceIn(ReaderSettings.MIN_POOL_TARGET, ReaderSettings.MAX_POOL_TARGET)
        }
    }

    override suspend fun setVideoHeightCap(height: Int) {
        dataStore.edit { prefs ->
            val validated = if (height in ReaderSettings.VIDEO_HEIGHT_CAPS) height else ReaderSettings.DEFAULT_VIDEO_HEIGHT_CAP
            prefs[Keys.VIDEO_HEIGHT_CAP] = validated
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setSubtitleSize(size: SubtitleSize) {
        dataStore.edit { prefs -> prefs[Keys.SUBTITLE_SIZE] = size.name }
    }

    override suspend fun setVideoTabMode(mode: VideoTabMode) {
        dataStore.edit { prefs -> prefs[Keys.VIDEO_TAB_MODE] = mode.name }
    }

    override suspend fun setHomeTab(tab: HomeTab) {
        dataStore.edit { prefs -> prefs[Keys.HOME_TAB] = tab.name }
    }

    override suspend fun setScanFolderUri(uri: String?) {
        dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.SCAN_FOLDER_URI) else prefs[Keys.SCAN_FOLDER_URI] = uri
        }
    }

    override suspend fun recordFetch(at: Long, status: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_FETCH_AT] = at
            prefs[Keys.LAST_FETCH_STATUS] = status
        }
    }

    override suspend fun saveProgress(bookId: Long, chapterIndex: Int, sentenceIndex: Int, charOffset: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.PROGRESS_BOOK_ID] = bookId
            prefs[Keys.PROGRESS_CHAPTER] = chapterIndex
            prefs[Keys.PROGRESS_SENTENCE] = sentenceIndex
            prefs[Keys.PROGRESS_CHAR_OFFSET] = charOffset
        }
    }

    override suspend fun clearProgressIf(bookId: Long) {
        dataStore.edit { prefs ->
            if (prefs[Keys.PROGRESS_BOOK_ID] == bookId) {
                prefs.remove(Keys.PROGRESS_BOOK_ID)
                prefs.remove(Keys.PROGRESS_CHAPTER)
                prefs.remove(Keys.PROGRESS_SENTENCE)
                prefs.remove(Keys.PROGRESS_CHAR_OFFSET)
            }
        }
    }

    private fun Preferences.toReaderSettings(): ReaderSettings {
        val storedKeywords = this[Keys.FETCH_KEYWORDS]
            ?.split(KEYWORD_SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
        return ReaderSettings(
            ttsSpeed = (this[Keys.TTS_SPEED] ?: ReaderSettings.DEFAULT_TTS_SPEED)
                .coerceIn(ReaderSettings.MIN_TTS_SPEED, ReaderSettings.MAX_TTS_SPEED),
            whiteNoiseVolume = (this[Keys.WHITE_NOISE_VOLUME] ?: ReaderSettings.DEFAULT_WHITE_NOISE_VOLUME)
                .coerceIn(ReaderSettings.MIN_WHITE_NOISE_VOLUME, ReaderSettings.MAX_WHITE_NOISE_VOLUME),
            ttsEnginePackage = this[Keys.TTS_ENGINE],
            fetchKeywords = storedKeywords ?: ReaderSettings.DEFAULT_KEYWORDS,
            wifiOnlyFetch = this[Keys.WIFI_ONLY] ?: true,
            poolTarget = (this[Keys.POOL_TARGET] ?: ReaderSettings.DEFAULT_POOL_TARGET)
                .coerceIn(ReaderSettings.MIN_POOL_TARGET, ReaderSettings.MAX_POOL_TARGET),
            videoHeightCap = this[Keys.VIDEO_HEIGHT_CAP] ?: ReaderSettings.DEFAULT_VIDEO_HEIGHT_CAP,
            themeMode = this[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ReaderSettings().themeMode,
            dynamicColor = this[Keys.DYNAMIC_COLOR] ?: false,
            subtitleSize = this[Keys.SUBTITLE_SIZE]?.let { name ->
                SubtitleSize.entries.firstOrNull { it.name == name }
            } ?: SubtitleSize.MEDIUM,
            videoTabMode = this[Keys.VIDEO_TAB_MODE]?.let { name ->
                VideoTabMode.entries.firstOrNull { it.name == name }
            } ?: VideoTabMode.LIBRARY,
            homeTab = this[Keys.HOME_TAB]?.let { name ->
                HomeTab.entries.firstOrNull { it.name == name }
            } ?: HomeTab.SHELF,
            scanFolderUri = this[Keys.SCAN_FOLDER_URI],
            lastFetchAt = this[Keys.LAST_FETCH_AT],
            lastFetchStatus = this[Keys.LAST_FETCH_STATUS],
            progress = readProgress(),
        )
    }

    private fun Preferences.readProgress(): ReadingProgress? {
        val bookId = this[Keys.PROGRESS_BOOK_ID] ?: return null
        return ReadingProgress(
            bookId = bookId,
            chapterIndex = this[Keys.PROGRESS_CHAPTER] ?: 0,
            sentenceIndex = this[Keys.PROGRESS_SENTENCE] ?: 0,
            charOffset = this[Keys.PROGRESS_CHAR_OFFSET] ?: 0,
        )
    }

    private object Keys {
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val WHITE_NOISE_VOLUME = floatPreferencesKey("white_noise_volume")
        val TTS_ENGINE = stringPreferencesKey("tts_engine_package")
        val FETCH_KEYWORDS = stringPreferencesKey("fetch_keywords")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_fetch")
        val POOL_TARGET = intPreferencesKey("pool_target")
        val VIDEO_HEIGHT_CAP = intPreferencesKey("video_height_cap")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SUBTITLE_SIZE = stringPreferencesKey("subtitle_size")
        val VIDEO_TAB_MODE = stringPreferencesKey("video_tab_mode")
        val HOME_TAB = stringPreferencesKey("home_tab")
        val SCAN_FOLDER_URI = stringPreferencesKey("scan_folder_uri")
        val LAST_FETCH_AT = longPreferencesKey("last_fetch_at")
        val LAST_FETCH_STATUS = stringPreferencesKey("last_fetch_status")
        val PROGRESS_BOOK_ID = longPreferencesKey("progress_book_id")
        val PROGRESS_CHAPTER = intPreferencesKey("progress_chapter_index")
        val PROGRESS_SENTENCE = intPreferencesKey("progress_sentence_index")
        val PROGRESS_CHAR_OFFSET = intPreferencesKey("progress_char_offset")
    }

    private companion object {
        const val KEYWORD_SEPARATOR = "\n"
    }
}
