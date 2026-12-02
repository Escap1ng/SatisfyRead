package com.satisfyread.app.ui.player

import android.os.SystemClock
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.PlaybackParameters
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.satisfyread.app.R
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.domain.model.VideoItem
import com.satisfyread.app.domain.model.VideoState
import com.satisfyread.app.playback.tts.TtsPlaybackBus
import com.satisfyread.app.playback.video.VideoPlayerPool
import com.satisfyread.app.ui.feed.EmptyFeedContent
import com.satisfyread.app.ui.feed.FeedViewModel
import com.satisfyread.app.ui.feed.PlayerStrip
import com.satisfyread.app.ui.feed.SubtitleOverlay
import com.satisfyread.app.ui.feed.TtsStatusStrip
import com.satisfyread.app.ui.navigation.SatisfyReadDestinations
import com.satisfyread.app.ui.navigation.navigateToTab
import com.satisfyread.app.ui.theme.ButtonHeight
import com.satisfyread.app.ui.tts.LocalTtsController
import com.satisfyread.app.ui.tts.openBook
import com.satisfyread.app.ui.tts.skipSentences
import com.satisfyread.app.work.VideoPoolScheduler

private val SPEED_STEPS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f)

// 快速连划不应把没看的视频标成已看（随后会被清理），停留达到阈值才计数
private const val WATCHED_DWELL_MS = 3_000L

/**
 * 视频播放面：竖屏流页签（startVideoId = null）与视频库点选进入（带返回键）共用。
 * 朗读控制常驻播放条，书通过选书抽屉挑选。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    container: AppContainer,
    navController: NavController,
    startVideoId: Long? = null,
) {
    val viewModel: FeedViewModel = viewModel(factory = FeedViewModel.factory(container))
    val feed by viewModel.feedItems.collectAsStateWithLifecycle()
    val lastRead by viewModel.lastRead.collectAsStateWithLifecycle()
    val availableCount by viewModel.availableCount.collectAsStateWithLifecycle()
    val settings by container.settingsRepository.settings
        .collectAsStateWithLifecycle(initialValue = ReaderSettings())
    val allVideos by container.videoRepository.observeAll()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val books by container.bookRepository.observeBooks()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val ttsState by TtsPlaybackBus.state.collectAsStateWithLifecycle()
    val controller = LocalTtsController.current
    val context = LocalContext.current

    val items = if (startVideoId != null) {
        allVideos.filter { it.state == VideoState.READY && it.localPath != null }.sortedBy { it.createdAt }
    } else {
        feed
    }

    val pool = remember(context) { VideoPlayerPool(context) }
    DisposableEffect(pool) {
        onDispose { pool.release() }
    }
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(settings.whiteNoiseVolume) {
        pool.setVolume(settings.whiteNoiseVolume)
    }
    LaunchedEffect(availableCount, settings.poolTarget) {
        if (availableCount < settings.poolTarget) {
            VideoPoolScheduler.requestRefill(context.applicationContext)
        }
    }

    val pagerState = rememberPagerState { items.size }
    val itemsState by rememberUpdatedState(items)

    var positioned by remember { mutableStateOf(startVideoId == null) }
    LaunchedEffect(items, startVideoId) {
        if (positioned || startVideoId == null) return@LaunchedEffect
        val index = items.indexOfFirst { it.id == startVideoId }
        if (index >= 0) {
            pagerState.scrollToPage(index)
            positioned = true
        }
    }

    var restoreId by remember { mutableStateOf<Long?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        restoreId = itemsState.getOrNull(pagerState.settledPage)?.id
        viewModel.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { pool.pauseAll() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { pool.setPlaying(pagerState.settledPage, true) }

    LaunchedEffect(items) {
        val target = restoreId ?: return@LaunchedEffect
        val index = items.indexOfFirst { it.id == target }
        pagerState.scrollToPage(if (index >= 0) index else 0)
        restoreId = null
    }
    LaunchedEffect(items.size) {
        if (items.isNotEmpty() && pagerState.currentPage > items.lastIndex) {
            pagerState.scrollToPage(items.lastIndex)
        }
    }

    var lastSettledPage by remember { mutableIntStateOf(-1) }
    var settledAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val now = SystemClock.elapsedRealtime()
            val currentItems = itemsState
            if (lastSettledPage in currentItems.indices && lastSettledPage != page &&
                now - settledAt >= WATCHED_DWELL_MS
            ) {
                viewModel.markWatched(currentItems[lastSettledPage].id)
            }
            lastSettledPage = page
            settledAt = now
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.importLocalVideos(uri)
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    var showBookPicker by remember { mutableStateOf(false) }

    val capsuleSpeed = if (ttsState.bookId != 0L) ttsState.speed else settings.ttsSpeed
    val onTogglePlay: () -> Unit = {
        val activeController = controller
        val progress = lastRead.progress
        when {
            activeController == null ->
                Toast.makeText(context, "朗读服务连接中…", Toast.LENGTH_SHORT).show()
            ttsState.bookId == 0L && progress != null ->
                activeController.openBook(progress.bookId, progress.chapterIndex, progress.sentenceIndex)
            ttsState.bookId == 0L -> showBookPicker = true
            ttsState.isPlaying -> activeController.pause()
            else -> activeController.play()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (items.isEmpty()) {
            if (startVideoId != null) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "视频不可用（文件可能已被清理）",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.height(ButtonHeight),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    ) {
                        Text("返回视频库")
                    }
                }
            } else {
                EmptyFeedContent(
                    modifier = Modifier.align(Alignment.Center),
                    onOpenShelf = { navController.navigateToTab(SatisfyReadDestinations.SHELF) },
                    onImportVideos = { videoPicker.launch(null) },
                )
            }
        } else {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 0,
            ) { page ->
                val item = items.getOrNull(page)
                if (item != null) {
                    VideoPage(
                        item = item,
                        page = page,
                        isActive = page == pagerState.settledPage,
                        pool = pool,
                        onSkip = {
                            viewModel.markWatched(item.id)
                            viewModel.refresh()
                        },
                    )
                }
            }
        }

        // 状态栏对比度：亮色视频上保证浅色图标可读
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent)),
                ),
        )
        if (startVideoId != null) {
            IconButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = Color.White,
                )
            }
        }

        Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            TtsStatusStrip(
                error = ttsState.error,
                isLoading = ttsState.isLoading,
                onOpenSettings = { navController.navigateToTab(SatisfyReadDestinations.SETTINGS) },
            )
            SubtitleOverlay(text = ttsState.sentenceText, size = settings.subtitleSize)
            PlayerStrip(
                title = ttsState.bookTitle.takeIf { ttsState.bookId != 0L }
                    ?: lastRead.book?.title
                    ?: "未选择书籍",
                chapterTitle = ttsState.chapterTitle.takeIf { ttsState.bookId != 0L && it.isNotEmpty() }
                    ?: lastRead.chapterTitle,
                isPlaying = ttsState.isPlaying,
                speed = capsuleSpeed,
                onTogglePlay = onTogglePlay,
                onSkipPrevious = { controller?.skipSentences(-1) },
                onSkipNext = { controller?.skipSentences(1) },
                onCycleSpeed = {
                    val next = SPEED_STEPS.firstOrNull { it > capsuleSpeed + 0.001f } ?: SPEED_STEPS.first()
                    if (controller != null) {
                        controller.setPlaybackParameters(PlaybackParameters(next))
                    } else {
                        viewModel.persistSpeedSetting(next)
                    }
                },
                onOpenToc = { showBookPicker = true },
            )
        }
    }

    if (showBookPicker) {
        ModalBottomSheet(onDismissRequest = { showBookPicker = false }) {
            if (books.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "书架还没有书，先导入一本就能边看边听",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = {
                            showBookPicker = false
                            navController.navigateToTab(SatisfyReadDestinations.SHELF)
                        },
                        modifier = Modifier.height(ButtonHeight),
                    ) {
                        Text("去书架导入图书")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    items(books, key = { it.id }) { book ->
                        ListItem(
                            headlineContent = { Text(book.title) },
                            modifier = Modifier.clickable {
                                val saved = settings.progress?.takeIf { it.bookId == book.id }
                                controller?.openBook(
                                    book.id,
                                    saved?.chapterIndex ?: 0,
                                    saved?.sentenceIndex ?: 0,
                                    autoPlay = true,
                                )
                                showBookPicker = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPage(
    item: VideoItem,
    page: Int,
    isActive: Boolean,
    pool: VideoPlayerPool,
    onSkip: () -> Unit,
) {
    val holder = remember { PlayerViewHolder() }
    val slotState by pool.stateOf(page).collectAsStateWithLifecycle()
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                (LayoutInflater.from(context).inflate(R.layout.feed_player_view, null) as PlayerView)
                    .also { holder.view = it }
            },
            update = { view ->
                holder.view = view
                pool.attach(page = page, view = view, item = item, play = isActive)
            },
        )
        if (isActive && slotState.error == null && slotState.isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(36.dp),
                color = Color.White.copy(alpha = 0.8f),
                strokeWidth = 3.dp,
            )
        }
        if (isActive && slotState.error != null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "视频播放失败（${slotState.error}）",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { pool.retry(page) },
                        modifier = Modifier.height(ButtonHeight),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                    ) {
                        Text("重试")
                    }
                    Button(
                        onClick = onSkip,
                        modifier = Modifier.height(ButtonHeight),
                    ) {
                        Text("跳过")
                    }
                }
            }
        }
    }
    DisposableEffect(page, item.id) {
        onDispose {
            pool.detach(page, holder.view)
            holder.view = null
        }
    }
}

private class PlayerViewHolder {
    var view: PlayerView? = null
}
