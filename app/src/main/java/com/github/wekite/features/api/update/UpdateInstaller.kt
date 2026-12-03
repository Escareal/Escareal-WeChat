package com.github.wekite.features.api.update

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.github.wekite.BuildConfig
import java.io.File

object UpdateInstaller {

    private const val APK_MIME = "application/vnd.android.package-archive"

    fun install(context: Context, apk: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return
        }

        val uri = if (context.packageName == BuildConfig.APPLICATION_ID) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.updatefileprovider",
                apk,
            )
        } else {
            exportToDownloadsUri(context, apk)
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * When running inside WeChat's process, we cannot use dev.escareal.wechat's
     * FileProvider directly without jumping apps (which triggers OEM dual-app
     * choosers). Writing the already SHA-256 & signature-verified APK into
     * MediaStore.Downloads returns a standard content:// URI that Android's
     * system PackageInstaller can open directly with zero app switching.
     */
    private fun exportToDownloadsUri(context: Context, apk: File): Uri {
        val displayName = apk.name.ifBlank { "Escareal-WeChat-update.apk" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, APK_MIME)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("无法写入系统下载目录")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    apk.inputStream().use { input -> input.copyTo(out, 128 * 1024) }
                } ?: error("无法打开系统下载目录输出流")
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                return uri
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            .apply { mkdirs() }
        val dst = File(downloads, displayName)
        apk.copyTo(dst, overwrite = true)
        return Uri.fromFile(dst)
    }
}
