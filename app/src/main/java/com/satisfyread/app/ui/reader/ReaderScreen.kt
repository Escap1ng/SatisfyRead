package com.satisfyread.app.ui.reader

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.domain.model.ReaderSettings
import com.satisfyread.app.ui.navigation.GlassTopBar
import com.satisfyread.app.ui.theme.SecondaryButton
import com.satisfyread.app.ui.toc.TocViewModel
import kotlinx.coroutines.launch

/**
 * 经典文字阅读：书架点书直达，无视频流。衬线正文、章节翻页、目录抽屉、进度持久化。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(container: AppContainer, navController: NavController, bookId: Long) {
    val viewModel: TocViewModel = viewModel(
        key = "reader-$bookId",
        factory = TocViewModel.factory(container, bookId),
    )
    val chapters by viewModel.chapters.collectAsStateWithLifecycle()
    val book by viewModel.book.collectAsStateWithLifecycle()
    val settings by container.settingsRepository.settings
        .collectAsStateWithLifecycle(initialValue = ReaderSettings())
    val scope = rememberCoroutineScope()

    var chapterIndex by remember(bookId) { mutableIntStateOf(0) }
    var positioned by remember(bookId) { mutableStateOf(false) }
    var fullText by remember(bookId) { mutableStateOf("") }
    var showToc by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(settings.progress) {
        if (positioned) return@LaunchedEffect
        chapterIndex = settings.progress?.takeIf { it.bookId == bookId }?.chapterIndex ?: 0
        positioned = true
    }
    LaunchedEffect(book) {
        val currentBook = book ?: return@LaunchedEffect
        fullText = container.bookTextStore.load(currentBook)
        runCatching { container.bookRepository.touchLastRead(bookId) }
    }
    LaunchedEffect(chapterIndex) { scrollState.scrollTo(0) }

    val chapter = chapters.firstOrNull { it.chapterIndex == chapterIndex }
    val paragraphs = remember(fullText, chapter) {
        if (chapter == null || fullText.isEmpty()) {
            emptyList()
        } else {
            fullText.substring(
                chapter.startOffset.coerceIn(0, fullText.length),
                chapter.endOffset.coerceIn(0, fullText.length),
            ).split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    fun goTo(index: Int) {
        chapterIndex = index
        scope.launch {
            container.settingsRepository.saveProgress(bookId, index, 0, 0)
            runCatching { container.bookRepository.touchLastRead(bookId) }
        }
    }

    Scaffold(
        topBar = {
            GlassTopBar(
                title = book?.title ?: "阅读",
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showToc = true }) {
                        Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "目录")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SecondaryButton(
                        onClick = { goTo(chapterIndex - 1) },
                        enabled = chapterIndex > 0,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("上一章")
                    }
                    Text(
                        text = chapter?.title ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1.2f),
                    )
                    SecondaryButton(
                        onClick = { goTo(chapterIndex + 1) },
                        enabled = chapterIndex < chapters.lastIndex,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("下一章")
                    }
                }
            }
        },
    ) { paddingValues ->
        if (book != null && fullText.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = chapter?.title ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(16.dp))
                paragraphs.forEach { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 18.sp,
                            lineHeight = 32.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showToc) {
        ModalBottomSheet(onDismissRequest = { showToc = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                items(chapters, key = { it.chapterIndex }) { entry ->
                    val isCurrent = entry.chapterIndex == chapterIndex
                    ListItem(
                        headlineContent = {
                            Text(
                                text = entry.title,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else null,
                            )
                        },
                        modifier = Modifier.clickable {
                            goTo(entry.chapterIndex)
                            showToc = false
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
}
