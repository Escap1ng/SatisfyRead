package com.satisfyread.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.playback.tts.SleepTimer
import com.satisfyread.app.ui.tts.LocalTtsController
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingSettingsScreen(container: AppContainer, navController: NavController) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val engines by viewModel.engines.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val controller = LocalTtsController.current
    val haptic = LocalHapticFeedback.current

    SettingsSubPage("朗读", navController) {
        SettingsSection("TTS 引擎") {
            if (scanning) {
                Text(
                    text = "正在扫描已安装引擎…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                EngineRow(
                    label = "系统默认",
                    sub = "跟随系统 TTS 设置",
                    selected = settings.ttsEnginePackage == null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.selectEngine(null, controller)
                    },
                )
                engines.forEach { engine ->
                    EngineRow(
                        label = engine.label,
                        sub = engine.packageName,
                        selected = settings.ttsEnginePackage == engine.packageName,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.selectEngine(engine.packageName, controller)
                        },
                    )
                }
                if (engines.isEmpty()) {
                    Text(
                        text = "未扫描到可切换引擎（可安装 MultiTTS、TTS Server 等）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingsSection("语速") {
            var speed by remember { mutableFloatStateOf(settings.ttsSpeed) }
            LaunchedEffect(settings.ttsSpeed) { speed = settings.ttsSpeed }
            Text(text = formatSpeedLabel(speed), style = MaterialTheme.typography.titleSmall)
            Slider(
                value = speed,
                onValueChange = { speed = it },
                valueRange = ReaderSettings.MIN_TTS_SPEED..ReaderSettings.MAX_TTS_SPEED,
                onValueChangeFinished = { viewModel.setSpeed(speed, controller) },
            )
            Text(
                text = "调节后立即从当前句重新朗读",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingsSection("字幕字号") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SUBTITLE_SIZE_OPTIONS.forEach { (size, label) ->
                    FilterChip(
                        selected = settings.subtitleSize == size,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setSubtitleSize(size)
                        },
                        label = { Text(label) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingsSection("睡眠定时") {
            val timer by SleepTimer.state.collectAsStateWithLifecycle()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = !timer.isActive,
                    onClick = { SleepTimer.cancel() },
                    label = { Text("关闭") },
                    shape = MaterialTheme.shapes.small,
                )
                SLEEP_TIMER_OPTIONS.forEach { minutes ->
                    FilterChip(
                        selected = timer.isActive && timer.totalMinutes == minutes,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            SleepTimer.start(minutes)
                        },
                        label = { Text("${minutes} 分钟") },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            Text(
                text = if (timer.isActive) {
                    "剩余 ${formatRemaining(timer.remainingSeconds)}，到时自动暂停朗读"
                } else {
                    "到时自动暂停朗读，适合睡前听书"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingsSection("视频白噪音") {
            var volume by remember { mutableFloatStateOf(settings.whiteNoiseVolume) }
            LaunchedEffect(settings.whiteNoiseVolume) { volume = settings.whiteNoiseVolume }
            Text(
                text = "音量 ${(volume * 100).roundToInt()}%（0 为静音）",
                style = MaterialTheme.typography.titleSmall,
            )
            Slider(
                value = volume,
                onValueChange = { volume = it },
                valueRange = ReaderSettings.MIN_WHITE_NOISE_VOLUME..ReaderSettings.MAX_WHITE_NOISE_VOLUME,
                onValueChangeFinished = { viewModel.setVolume(volume) },
            )
            Text(
                text = "视频永不抢占音频焦点，朗读不会被视频打断",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}