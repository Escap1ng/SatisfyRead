package com.satisfyread.app.ui.shelf

import android.content.Intent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.satisfyread.app.ui.navigation.GlassTopBar
import com.satisfyread.app.ui.navigation.SatisfyReadDestinations
import com.satisfyread.app.ui.theme.SecondaryButton
import java.util.Locale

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

@Composable
fun ShelfScreen(container: AppContainer, navController: NavController) {
    val viewModel: ShelfViewModel = viewModel(factory = ShelfViewModel.factory(container))
    val books by viewModel.books.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    var bookToDelete by remember { mutableStateOf<Book?>(null) }
    val context = LocalContext.current

    val txtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importTxt(uri) { bookId ->
                navController.navigate(SatisfyReadDestinations.reader(bookId)) { launchSingleTop = true }
            }
        }
    }
    val scanFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.scanTxt(uri)
        }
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
        topBar = { GlassTopBar("书架") },
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            SecondaryButton(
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 4.dp),
            ) {
                Text("导入图书")
            }
            TextButton(
                onClick = { viewModel.requestScanTxt { scanFolderPicker.launch(null) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("一键扫描 TXT")
            }
            if (importing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (books.isEmpty() && !importing) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(bottom = 104.dp),
                    contentAlignment = Alignment.Center,
                ) {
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
                                navController.navigate(SatisfyReadDestinations.reader(book.id)) {
                                    launchSingleTop = true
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
