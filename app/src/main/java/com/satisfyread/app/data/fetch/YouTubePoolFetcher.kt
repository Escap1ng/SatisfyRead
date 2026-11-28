package com.satisfyread.app.data.fetch

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * yt-dlp 封装：关键词搜索 → 竖屏/时长校验 → 限高 MP4 下载。
 */
class YouTubePoolFetcher(
    private val context: Context,
    private val videoDir: File,
) {

    data class Candidate(
        val videoId: String,
        val webpageUrl: String,
        val title: String?,
        val durationSeconds: Int?,
    )

    @Volatile
    private var initialized = false

    suspend fun search(keyword: String, limit: Int): List<Candidate> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val request = YoutubeDLRequest("ytsearch$limit:$keyword")
            .addOption("--flat-playlist")
            .addOption("--dump-single-json")
            .addOption("--skip-download")
            .addOption("--no-warnings")
        val json = extractJson(runYtDlp(request).out) ?: throw IOException("搜索没有返回数据")
        val entries = json.optJSONArray("entries") ?: return@withContext emptyList()
        buildList {
            for (index in 0 until entries.length()) {
                val entry = entries.optJSONObject(index) ?: continue
                val videoId = entry.optString("id").trim().takeIf { it.isNotEmpty() } ?: continue
                val url = sequenceOf(entry.optString("webpage_url"), entry.optString("url"))
                    .map { it.trim() }
                    .firstOrNull { it.startsWith("http") }
                    ?: "https://www.youtube.com/watch?v=$videoId"
                val title = entry.optString("title").trim().takeIf { it.isNotEmpty() }
                val duration = if (entry.has("duration") && !entry.isNull("duration")) {
                    entry.optDouble("duration").toInt()
                } else {
                    null
                }
                add(Candidate(videoId, url, title, duration))
            }
        }
    }

    /**
     * 拉取完整元数据，校验竖屏与时长；不合格返回 null。
     */
    suspend fun inspect(candidate: Candidate, maxDurationSeconds: Int): Candidate? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val request = YoutubeDLRequest(candidate.webpageUrl)
            .addOption("--dump-single-json")
            .addOption("--skip-download")
            .addOption("--no-playlist")
            .addOption("--no-warnings")
        val json = extractJson(runYtDlp(request).out) ?: return@withContext null
        val duration = if (json.has("duration") && !json.isNull("duration")) {
            json.optDouble("duration").toInt()
        } else {
            candidate.durationSeconds
        }
        if (duration != null && duration !in MIN_DURATION_SECONDS..maxDurationSeconds) {
            return@withContext null
        }
        if (!isVertical(json)) return@withContext null
        candidate.copy(durationSeconds = duration)
    }

    suspend fun download(candidate: Candidate, heightCap: Int): File = withContext(Dispatchers.IO) {
        ensureInitialized()
        videoDir.mkdirs()
        val template = File(videoDir, "%(id)s.%(ext)s").absolutePath
        val request = YoutubeDLRequest(candidate.webpageUrl)
            .addOption("-f", formatSelector(heightCap))
            .addOption("--merge-output-format", "mp4")
            .addOption("--no-playlist")
            .addOption("--no-warnings")
            .addOption("-o", template)
            .addOption("--print", "after_move:filepath")
        val response = runYtDlp(request)
        findDownloadedFile(candidate.videoId, response)
    }

    private fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            YoutubeDL.getInstance().init(context.applicationContext)
            runCatching { FFmpeg.getInstance().init(context.applicationContext) }
            initialized = true
        }
    }

    private suspend fun runYtDlp(request: YoutubeDLRequest): YoutubeDLResponse {
        val processId = UUID.randomUUID().toString()
        return withContext(Dispatchers.IO) {
            val job = coroutineContext[Job]
            val handle = job?.invokeOnCompletion { cause ->
                if (cause != null) {
                    runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
                }
            }
            try {
                YoutubeDL.getInstance().execute(request, processId)
            } finally {
                handle?.dispose()
            }
        }
    }

    private fun isVertical(json: JSONObject): Boolean {
        val width = json.optInt("width", 0)
        val height = json.optInt("height", 0)
        if (width > 0 && height > 0) return height > width
        val formats = json.optJSONArray("formats") ?: return false
        for (index in 0 until formats.length()) {
            val format = formats.optJSONObject(index) ?: continue
            val w = format.optInt("width", 0)
            val h = format.optInt("height", 0)
            if (w > 0 && h > 0 && h > w) return true
        }
        return false
    }

    private fun formatSelector(heightCap: Int): String =
        "bv*[height<=$heightCap][ext=mp4]+ba[ext=m4a]/b[height<=$heightCap][ext=mp4]/b[height<=$heightCap]/b"

    private fun findDownloadedFile(videoId: String, response: YoutubeDLResponse): File {
        response.out?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.map(::File)
            ?.lastOrNull { it.isFile && it.length() > 0L && it.name.startsWith(videoId) }
            ?.let { return it }
        return videoDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(videoId) && !it.name.endsWith(".part") && it.length() > 0L }
            ?.maxByOrNull { it.lastModified() }
            ?: throw IOException("下载完成但未找到视频文件")
    }

    private fun extractJson(raw: String?): JSONObject? {
        val text = raw ?: return null
        val start = text.indexOf('{')
        if (start < 0) return null
        val end = text.lastIndexOf('}')
        if (end <= start) return null
        return runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull()
    }

    private companion object {
        const val MIN_DURATION_SECONDS = 3
    }
}
