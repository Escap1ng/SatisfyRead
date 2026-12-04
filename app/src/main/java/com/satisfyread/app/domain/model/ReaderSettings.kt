package com.satisfyread.app.domain.model

data class ReadingProgress(
    val bookId: Long,
    val chapterIndex: Int,
    val sentenceIndex: Int,
    val charOffset: Int,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SubtitleSize { SMALL, MEDIUM, LARGE }

enum class VideoTabMode { LIBRARY, FEED }

enum class HomeTab { SHELF, VIDEOS }

data class ReaderSettings(
    val ttsSpeed: Float = DEFAULT_TTS_SPEED,
    val whiteNoiseVolume: Float = DEFAULT_WHITE_NOISE_VOLUME,
    val ttsEnginePackage: String? = null,
    val fetchKeywords: List<String> = DEFAULT_KEYWORDS,
    val wifiOnlyFetch: Boolean = true,
    val poolTarget: Int = DEFAULT_POOL_TARGET,
    val videoHeightCap: Int = DEFAULT_VIDEO_HEIGHT_CAP,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = false,
    val subtitleSize: SubtitleSize = SubtitleSize.MEDIUM,
    val videoTabMode: VideoTabMode = VideoTabMode.LIBRARY,
    val homeTab: HomeTab = HomeTab.SHELF,
    val scanFolderUri: String? = null,
    val lastFetchAt: Long? = null,
    val lastFetchStatus: String? = null,
    val progress: ReadingProgress? = null,
) {
    companion object {
        const val MIN_TTS_SPEED = 0.5f
        const val MAX_TTS_SPEED = 2.5f
        const val DEFAULT_TTS_SPEED = 1.0f

        const val MIN_WHITE_NOISE_VOLUME = 0f
        const val MAX_WHITE_NOISE_VOLUME = 0.3f
        const val DEFAULT_WHITE_NOISE_VOLUME = 0.08f

        val DEFAULT_KEYWORDS = listOf("rug cleaning", "woodworking", "asmr soap cutting")

        const val MIN_POOL_TARGET = 15
        const val MAX_POOL_TARGET = 20
        const val DEFAULT_POOL_TARGET = 18

        val VIDEO_HEIGHT_CAPS = listOf(720, 1080)
        const val DEFAULT_VIDEO_HEIGHT_CAP = 1080
    }
}
