package com.satisfyread.app.data.importer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.satisfyread.app.domain.repository.VideoRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 通过 SAF 目录树导入本地视频：只登记 content URI（持有持久读权限），不复制文件。
 */
class LocalVideoImporter(
    private val context: Context,
    private val videoRepository: VideoRepository,
) {

    data class Outcome(val added: Int, val skipped: Int)

    suspend fun importTree(treeUri: Uri): Outcome = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: throw IOException("无法读取所选目录")

        var added = 0
        var skipped = 0
        var visited = 0
        val queue = ArrayDeque<DocumentFile>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val directory = queue.removeLast()
            for (child in directory.listFiles()) {
                visited += 1
                if (visited > MAX_FILES) throw IOException("目录内文件过多（上限 $MAX_FILES）")
                if (child.isDirectory) {
                    queue.add(child)
                    continue
                }
                if (!isVideo(child)) {
                    skipped += 1
                    continue
                }
                val rowId = videoRepository.addLocalVideo(
                    localPath = child.uri.toString(),
                    title = child.name,
                    fileSizeBytes = child.length(),
                )
                if (rowId > 0L) added += 1 else skipped += 1
            }
        }
        Outcome(added = added, skipped = skipped)
    }

    private fun isVideo(document: DocumentFile): Boolean {
        if (document.type?.startsWith("video/") == true) return true
        val extension = document.name?.substringAfterLast('.', "")?.lowercase() ?: return false
        return extension in VIDEO_EXTENSIONS
    }

    private companion object {
        const val MAX_FILES = 2000
        val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mkv", "webm", "mov", "3gp", "ts")
    }
}
