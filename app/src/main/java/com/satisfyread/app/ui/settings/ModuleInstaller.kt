package com.satisfyread.app.ui.settings

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.satisfyread.app.BuildConfig
import java.io.File

/**
 * 在线视频组件的应用内安装入口（精简包）：下载同签名完整版 APK，
 * 交系统安装器覆盖安装，应用数据保留。
 */
object ModuleInstaller {

    private const val FILE_NAME = "satisfyread-full.apk"
    const val STATUS_MISSING = -1

    fun releaseUrl(versionName: String): String =
        "https://github.com/Escap1ng/SatisfyRead/releases/download/v$versionName/SatisfyRead-v$versionName-arm64-full.apk"

    fun localFile(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE_NAME)

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun startDownload(context: Context): Long {
        localFile(context).delete()
        val request = DownloadManager.Request(Uri.parse(releaseUrl(BuildConfig.VERSION_NAME)))
            .setTitle("在线视频组件")
            .setDescription("下载完整版安装包")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, FILE_NAME)
        return downloadManager(context).enqueue(request)
    }

    data class DownloadStatus(val status: Int, val progressPercent: Int)

    fun queryStatus(context: Context, downloadId: Long): DownloadStatus {
        val cursor = downloadManager(context).query(DownloadManager.Query().setFilterById(downloadId))
        return cursor.use {
            if (!it.moveToFirst()) return DownloadStatus(STATUS_MISSING, 0)
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val percent = if (total > 0) ((done * 100) / total).toInt() else 0
            DownloadStatus(status, percent)
        }
    }

    fun launchInstall(context: Context) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile(context))
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun downloadManager(context: Context): DownloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
}
