package com.satisfyread.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.MediaController
import com.satisfyread.app.data.tts.TtsEngineCatalog
import com.satisfyread.app.data.tts.TtsEngineInfo
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.HomeTab
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.SubtitleSize
import com.satisfyread.app.domain.model.ThemeMode
import com.satisfyread.app.domain.model.VideoTabMode
import com.satisfyread.app.domain.repository.SettingsRepository
import com.satisfyread.app.ui.tts.setTtsEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val engineCatalog: TtsEngineCatalog,
) : ViewModel() {

    val settings: StateFlow<ReaderSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderSettings())

    private val _engines = MutableStateFlow<List<TtsEngineInfo>>(emptyList())
    val engines: StateFlow<List<TtsEngineInfo>> = _engines.asStateFlow()

    private val _scanning = MutableStateFlow(true)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    init {
        viewModelScope.launch {
            _engines.value = engineCatalog.installedEngines()
            _scanning.value = false
        }
    }

    fun setSpeed(speed: Float, controller: MediaController?) {
        if (controller != null) {
            controller.setPlaybackParameters(PlaybackParameters(speed))
        } else {
            viewModelScope.launch { settingsRepository.setTtsSpeed(speed) }
        }
    }

    fun setVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.setWhiteNoiseVolume(volume) }
    }

    fun selectEngine(packageName: String?, controller: MediaController?) {
        if (controller != null) {
            controller.setTtsEngine(packageName)
        } else {
            viewModelScope.launch { settingsRepository.setTtsEnginePackage(packageName) }
        }
    }

    fun addKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val current = settingsRepository.settings.first().fetchKeywords
            if (trimmed !in current) {
                settingsRepository.setFetchKeywords(current + trimmed)
            }
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            val current = settingsRepository.settings.first().fetchKeywords
            val updated = current - keyword
            if (updated.isNotEmpty()) {
                settingsRepository.setFetchKeywords(updated)
            }
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWifiOnlyFetch(enabled) }
    }

    fun setPoolTarget(target: Int) {
        viewModelScope.launch { settingsRepository.setPoolTarget(target) }
    }

    fun setVideoHeightCap(height: Int) {
        viewModelScope.launch { settingsRepository.setVideoHeightCap(height) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setSubtitleSize(size: SubtitleSize) {
        viewModelScope.launch { settingsRepository.setSubtitleSize(size) }
    }

    fun setVideoTabMode(mode: VideoTabMode) {
        viewModelScope.launch { settingsRepository.setVideoTabMode(mode) }
    }

    fun setHomeTab(tab: HomeTab) {
        viewModelScope.launch { settingsRepository.setHomeTab(tab) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository = container.settingsRepository,
                    engineCatalog = container.ttsEngineCatalog,
                )
            }
        }
    }
}
