package com.satisfyread.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.satisfyread.app.domain.model.SubtitleSize
import com.satisfyread.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {

    private class FakeDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow<Preferences>(emptyPreferences())
        override val data: Flow<Preferences> get() = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val next = transform(state.value)
            state.value = next
            return next
        }
    }

    @Test
    fun themeDefaultsWhenNothingStored() = runBlocking {
        val repo = SettingsRepositoryImpl(FakeDataStore())
        val settings = repo.settings.first()
        assertEquals(ThemeMode.LIGHT, settings.themeMode)
        assertFalse(settings.dynamicColor)
    }

    @Test
    fun themeSettingsRoundTrip() = runBlocking {
        val repo = SettingsRepositoryImpl(FakeDataStore())
        repo.setThemeMode(ThemeMode.DARK)
        repo.setDynamicColor(true)
        val settings = repo.settings.first()
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertTrue(settings.dynamicColor)
    }

    @Test
    fun unknownThemeModeFallsBackToDefault() = runBlocking {
        val store = FakeDataStore()
        store.updateData {
            val edit = it.toMutablePreferences()
            edit[stringPreferencesKey("theme_mode")] = "NOT_A_MODE"
            edit.toPreferences()
        }
        val repo = SettingsRepositoryImpl(store)
        assertEquals(ThemeMode.LIGHT, repo.settings.first().themeMode)
    }

    @Test
    fun subtitleSizeRoundTrip() = runBlocking {
        val repo = SettingsRepositoryImpl(FakeDataStore())
        assertEquals(SubtitleSize.MEDIUM, repo.settings.first().subtitleSize)
        repo.setSubtitleSize(SubtitleSize.LARGE)
        assertEquals(SubtitleSize.LARGE, repo.settings.first().subtitleSize)
    }

    @Test
    fun fetchRecordRoundTrip() = runBlocking {
        val repo = SettingsRepositoryImpl(FakeDataStore())
        assertNull(repo.settings.first().lastFetchAt)
        repo.recordFetch(1_234L, "补充 3 个")
        val settings = repo.settings.first()
        assertEquals(1_234L, settings.lastFetchAt)
        assertEquals("补充 3 个", settings.lastFetchStatus)
    }
}
