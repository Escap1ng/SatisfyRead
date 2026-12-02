package com.satisfyread.app.ui.shelf

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.satisfyread.app.domain.model.Book
import com.satisfyread.app.ui.navigation.SatisfyReadDestinations
import com.satisfyread.app.ui.navigation.navigateToTab
import com.satisfyread.app.ui.theme.PrimaryButton
import com.satisfyread.app.ui.theme.SecondaryButton
import com.satisfyread.app.ui.tts.LocalTtsController
import com.satisfyread.app.ui.tts.openBook
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun formatCharCount(count: Int): String =
    if (count >= 10_000) String.format(Locale.US, "%.1f 万字", count / 10_000.0) else "$count 字"

private fun bookFormatLabel(fileName: String): String? =
    when (fileName.substringAfterLast('.', "").lowercase(Locale.US)) {
        "txt" -> "TXT"
        "epub" -> "EPUB"
        "docx" -> "DOCX"
        else -> null
    }

private fun relativeReadLabel(timestamp: Long): String {
    val days = ((System.currentTimeMillis() - timestamp) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "今天读过"
        days == 1 -> "昨天读过"
        days < 30 -> "$days 天前读过"
        else -> "${days / 30} 个月前读过"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfScreen(container: AppContainer, navController: NavController) {
    val viewModel: ShelfViewModel = viewModel(factory = ShelfViewModel.factory(container))
    val books by viewModel.books.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    var bookToDelete by remember { mutableStateOf<Book?>(null) }
    val context = LocalContext.current
    val controller = LocalTtsController.current
    val scope = rememberCoroutineScope()

    val txtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importTxt(uri) { bookId ->
                controller?.openBook(bookId, 0, 0, autoPlay = false)
                navController.navigateToTab(SatisfyReadDestinations.READING)
            }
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

    bookToDelete?.let { book ->
        AlertDialog(
            onDismissRequest = { bookToDelete = null },
            title = { Text("删除《${book.title}》？") },
            text = { Text("正文文件与阅读进度将一并移除，无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBook(book)
                        bookToDelete = null
                    },
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDelete = null }) {
                    Text("取消")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("书架") },
            )
        },
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(
                    onClick = {
                        txtPicker.launch(
                            arrayOf(
                                "text/plain",
                                "application/epub+zip",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/octet-stream",
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("导入图书")
                }
                SecondaryButton(
                    onClick = { videoPicker.launch(null) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("导入视频文件夹")
                }
            }
            if (importing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (books.isEmpty() && !importing) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "还没有书籍，先导入一本吧（支持 TXT / EPUB / DOCX）",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // 底部留白：内容可滚到悬浮导航栏下方
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(books, key = { it.id }) { book ->
                        Card(
                            onClick = {
                                scope.launch {
                                    val saved = container.settingsRepository.settings.first().progress
                                        ?.takeIf { it.bookId == book.id }
                                    controller?.openBook(
                                        book.id,
                                        saved?.chapterIndex ?: 0,
                                        saved?.sentenceIndex ?: 0,
                                        autoPlay = false,
                                    )
                                    navController.navigateToTab(SatisfyReadDestinations.READING)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        text = book.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = buildList {
                                            add(formatCharCount(book.charCount))
                                            bookFormatLabel(book.sourceFileName)?.let { add(it) }
                                            book.lastReadAt?.let { add(relativeReadLabel(it)) }
                                        }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { bookToDelete = book },
                                    modifier = Modifier.padding(end = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "删除《${book.title}》",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
