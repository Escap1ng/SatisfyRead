package com.satisfyread.app.ui.toc

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.playback.tts.TtsPlaybackBus
import com.satisfyread.app.ui.navigation.SatisfyReadDestinations
import com.satisfyread.app.ui.tts.LocalTtsController
import com.satisfyread.app.ui.tts.openBook
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TocScreen(container: AppContainer, navController: NavController, bookId: Long) {
    val viewModel: TocViewModel = viewModel(
        key = "toc-$bookId",
        factory = TocViewModel.factory(container, bookId),
    )
    val chapters by viewModel.chapters.collectAsStateWithLifecycle()
    val book by viewModel.book.collectAsStateWithLifecycle()
    val ttsState by TtsPlaybackBus.state.collectAsStateWithLifecycle()
    val controller = LocalTtsController.current
    val context = LocalContext.current

    val listState = rememberLazyListState()
    var positioned by remember { mutableStateOf(false) }
    LaunchedEffect(chapters) {
        if (positioned || chapters.isEmpty()) return@LaunchedEffect
        val savedProgress = container.settingsRepository.settings.first().progress
        val targetChapter = if (ttsState.bookId == bookId) {
            ttsState.chapterIndex
        } else {
            savedProgress?.takeIf { it.bookId == bookId }?.chapterIndex
        }
        val index = targetChapter?.let { target ->
            chapters.indexOfFirst { it.chapterIndex == target }
        } ?: -1
        if (index >= 0) {
            listState.scrollToItem(index + 1)
        }
        positioned = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = book?.title ?: "目录",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            state = listState,
        ) {
            item {
                Text(
                    text = buildString {
                        append("共 ${chapters.size} 章")
                        book?.let { append(" · ${it.encoding}") }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(chapters, key = { it.chapterIndex }) { chapter ->
                val isCurrent = ttsState.bookId == bookId && ttsState.chapterIndex == chapter.chapterIndex
                ListItem(
                    headlineContent = {
                        Text(
                            text = chapter.title,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else null,
                        )
                    },
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                        if (controller == null) {
                            Toast.makeText(context, "朗读服务连接中…", Toast.LENGTH_SHORT).show()
                        } else {
                            controller.openBook(bookId, chapter.chapterIndex, 0, autoPlay = true)
                            navController.popBackStack(SatisfyReadDestinations.FEED, inclusive = false)
                        }
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                    ),
                )
            }
        }
    }
}
