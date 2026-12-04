package com.satisfyread.app.ui.videos

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.VideoItem
import com.satisfyread.app.domain.model.VideoState
import com.satisfyread.app.ui.feed.FeedViewModel
import com.satisfyread.app.ui.navigation.GlassTopBar
import com.satisfyread.app.ui.navigation.SatisfyReadDestinations
import com.satisfyread.app.ui.theme.SecondaryButton
import java.util.Locale

@Composable
fun VideoLibraryScreen(container: AppContainer, navController: NavController) {
    val viewModel: FeedViewModel = viewModel(factory = FeedViewModel.factory(container))
    val videos by container.videoRepository.observeAll()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importLocalVideos(uri)
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val ordered = videos.sortedByDescending { it.createdAt }

    Scaffold(
        topBar = { GlassTopBar("视频") },
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            SecondaryButton(
                onClick = { videoPicker.launch(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text("导入视频文件夹")
            }
            if (ordered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 104.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "还没有视频。导入本地视频文件夹，或在设置里补充在线视频池。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(ordered, key = { it.id }) { video ->
                        VideoLibraryCard(video = video, onOpen = {
                            navController.navigate(SatisfyReadDestinations.player(video.id)) {
                                launchSingleTop = true
                            }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoLibraryCard(video: VideoItem, onOpen: () -> Unit) {
    val ready = video.state == VideoState.READY && video.localPath != null
    Card(
        onClick = { if (ready) onOpen() },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = video.title ?: "未命名视频",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildList {
                    video.durationSeconds?.let { add(formatDuration(it)) }
                    if (video.fileSizeBytes > 0) add(formatSize(video.fileSizeBytes))
                    add(if (video.sourceUrl == null) "本地" else (video.keyword ?: "在线"))
                    if (video.watchedAt != null) add("已看")
                }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!ready) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (video.state) {
                        VideoState.DOWNLOADING -> "下载中…"
                        VideoState.QUEUED -> "排队中…"
                        VideoState.FAILED -> "抓取失败：${video.failureReason ?: "未知原因"}"
                        VideoState.READY -> "文件缺失"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun formatDuration(seconds: Int): String =
    String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)

private fun formatSize(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
