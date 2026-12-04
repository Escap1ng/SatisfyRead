package com.satisfyread.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.BuildConfig
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.ui.navigation.GlassTopBar
import com.satisfyread.app.ui.navigation.SatisfyReadDestinations

@Composable
fun SettingsScreen(container: AppContainer, navController: NavController) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    Scaffold(
        topBar = { GlassTopBar("设置") },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 104.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            SettingCategoryRow(
                icon = Icons.Filled.Palette,
                title = "外观",
                summary = appearanceSummary(settings),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    navController.navigate(SatisfyReadDestinations.SETTINGS_APPEARANCE)
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            SettingCategoryRow(
                icon = Icons.Filled.RecordVoiceOver,
                title = "朗读",
                summary = readingSummary(settings),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    navController.navigate(SatisfyReadDestinations.SETTINGS_READING)
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            SettingCategoryRow(
                icon = Icons.Filled.VideoLibrary,
                title = "视频",
                summary = videoSummary(settings),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    navController.navigate(SatisfyReadDestinations.SETTINGS_VIDEO)
                },
            )

            Spacer(modifier = Modifier.height(12.dp))
            SettingCategoryRow(
                icon = Icons.Filled.Info,
                title = "关于",
                summary = "版本 ${BuildConfig.VERSION_NAME} · ${if (BuildConfig.ONLINE_VIDEO) "完整版" else "精简版"}",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    navController.navigate(SatisfyReadDestinations.SETTINGS_ABOUT)
                },
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingCategoryRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun optionLabel(options: List<Pair<*, String>>, value: Any?): String =
    options.firstOrNull { it.first == value }?.second ?: ""

private fun appearanceSummary(settings: ReaderSettings): String {
    val theme = optionLabel(THEME_MODE_OPTIONS, settings.themeMode)
    val color = if (settings.dynamicColor) "动态取色" else "默认配色"
    val home = optionLabel(HOME_TAB_OPTIONS, settings.homeTab)
    return "$theme · $color · 启动页 $home"
}

private fun readingSummary(settings: ReaderSettings): String =
    "语速 ${formatSpeedLabel(settings.ttsSpeed)} · 字幕字号 · TTS 引擎 · 睡眠定时"

private fun videoSummary(settings: ReaderSettings): String {
    val mode = optionLabel(VIDEO_TAB_MODE_OPTIONS, settings.videoTabMode)
    val pool = if (BuildConfig.ONLINE_VIDEO) "离线视频池" else "在线视频组件"
    return "视频页签 $mode · $pool"
}