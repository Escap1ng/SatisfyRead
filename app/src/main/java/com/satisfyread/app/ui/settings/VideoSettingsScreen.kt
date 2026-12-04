package com.satisfyread.app.ui.settings

import android.app.DownloadManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.BuildConfig
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.ui.theme.PrimaryButton
import com.satisfyread.app.ui.theme.SecondaryButton
import com.satisfyread.app.work.VideoPoolScheduler
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoSettingsScreen(container: AppContainer, navController: NavController) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val availableVideos by container.videoRepository.observeAvailableCount()
        .collectAsStateWithLifecycle(initialValue = 0)

    LaunchedEffect(settings.wifiOnlyFetch) {
        VideoPoolScheduler.ensurePeriodic(context.applicationContext)
    }

    SettingsSubPage("视频", navController) {
        SettingsSection("视频页签") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VIDEO_TAB_MODE_OPTIONS.forEach { (mode, label) ->
                    FilterChip(
                        selected = settings.videoTabMode == mode,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setVideoTabMode(mode)
                        },
                        label = { Text(label) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            Text(
                text = "视频库：浏览全部视频，点选进入播放；竖屏流：打开即上下滑刷未看视频",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (BuildConfig.ONLINE_VIDEO) {
            SettingsSection("离线视频池") {
                Text(
                    text = "待看 $availableVideos / ${settings.poolTarget}",
                    style = MaterialTheme.typography.titleSmall,
                )
                settings.lastFetchAt?.let { at ->
                    Text(
                        text = "上次补充：${formatLastFetch(at)} · ${settings.lastFetchStatus ?: "完成"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text(
                    text = "后台按关键词抓取竖屏短视频（720p/1080p MP4），仅在满足网络条件时运行；失败可改用书架里的本地视频导入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )

                Spacer(modifier = Modifier.height(12.dp))
                SecondaryButton(
                    onClick = {
                        scope.launch { VideoPoolScheduler.requestRefill(context.applicationContext) }
                        Toast.makeText(context, "已加入后台抓取队列（满足网络条件时执行）", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("立即补充")
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "关键词", style = MaterialTheme.typography.titleSmall)
                var keywordDraft by remember { mutableStateOf("") }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = keywordDraft,
                        onValueChange = { keywordDraft = it },
                        singleLine = true,
                        label = { Text("新关键词") },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        onClick = {
                            viewModel.addKeyword(keywordDraft)
                            keywordDraft = ""
                        },
                        enabled = keywordDraft.isNotBlank(),
                    ) {
                        Text("添加")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    settings.fetchKeywords.forEach { keyword ->
                        InputChip(
                            selected = false,
                            onClick = {},
                            label = { Text(keyword) },
                            shape = MaterialTheme.shapes.small,
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "删除关键词",
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.removeKeyword(keyword)
                                        },
                                )
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setWifiOnly(!settings.wifiOnlyFetch)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "仅 Wi-Fi 抓取", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "关闭后允许在蜂窝网络下补充视频池",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.wifiOnlyFetch,
                        onCheckedChange = null,
                    )
                }

                var poolTarget by remember { mutableFloatStateOf(settings.poolTarget.toFloat()) }
                LaunchedEffect(settings.poolTarget) { poolTarget = settings.poolTarget.toFloat() }
                Text(
                    text = "池容量 ${poolTarget.roundToInt()} 个未看视频",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Slider(
                    value = poolTarget,
                    onValueChange = { poolTarget = it },
                    valueRange = ReaderSettings.MIN_POOL_TARGET.toFloat()..ReaderSettings.MAX_POOL_TARGET.toFloat(),
                    steps = ReaderSettings.MAX_POOL_TARGET - ReaderSettings.MIN_POOL_TARGET - 1,
                    onValueChangeFinished = { viewModel.setPoolTarget(poolTarget.roundToInt()) },
                )

                Text(text = "清晰度上限", style = MaterialTheme.typography.titleSmall)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    ReaderSettings.VIDEO_HEIGHT_CAPS.forEach { cap ->
                        FilterChip(
                            selected = settings.videoHeightCap == cap,
                            onClick = { viewModel.setVideoHeightCap(cap) },
                            label = { Text("${cap}p") },
                            shape = MaterialTheme.shapes.small,
                        )
                    }
                }
            }
        } else {
            SettingsSection("在线视频组件") { OnlineModuleContent(context) }
        }
    }
}

@Composable
private fun OnlineModuleContent(context: Context) {
    var downloadId by rememberSaveable { mutableLongStateOf(-1L) }
    var percent by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var installRequested by remember { mutableStateOf(false) }

    LaunchedEffect(downloadId) {
        if (downloadId <= 0L) return@LaunchedEffect
        while (true) {
            val info = ModuleInstaller.queryStatus(context, downloadId)
            when {
                info.status == DownloadManager.STATUS_SUCCESSFUL -> {
                    downloadId = -1L
                    installRequested = true
                    ModuleInstaller.launchInstall(context)
                }
                info.status == DownloadManager.STATUS_FAILED ||
                    info.status == ModuleInstaller.STATUS_MISSING -> {
                    downloadId = -1L
                    failed = true
                }
                else -> percent = info.progressPercent
            }
            if (downloadId <= 0L) break
            delay(500)
        }
    }

    Text(
        text = "未安装。安装后可按关键词后台抓取 YouTube 短视频；本地导入图书与本地视频不受影响。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(12.dp))
    if (downloadId > 0L) {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = "下载中 $percent%", style = MaterialTheme.typography.labelMedium)
    } else {
        PrimaryButton(
            onClick = {
                if (!ModuleInstaller.canInstallPackages(context)) {
                    ModuleInstaller.openInstallPermissionSettings(context)
                } else {
                    failed = false
                    installRequested = false
                    downloadId = ModuleInstaller.startDownload(context)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (failed) "重试安装在线视频组件" else "安装在线视频组件（约 67MB）")
        }
        if (failed) {
            Text(
                text = "下载失败，请检查网络后重试（境内直连 GitHub 不稳定）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (installRequested) {
            Text(
                text = "下载完成，请在系统安装器中确认；覆盖安装后数据保留",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}