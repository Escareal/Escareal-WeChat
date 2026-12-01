package com.github.wekite.features.api.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class UpdateDownloader(private val context: Context) {

    @Volatile
    private var paused = false

    @Volatile
    private var cancelled = false

    fun pause() {
        paused = true
    }

    fun resume() {
        paused = false
    }

    fun cancel() {
        cancelled = true
        paused = false
    }

    suspend fun download(
        info: UpdateInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val manifest = info.manifest
        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "updates",
        ).apply { mkdirs() }
        val part = File(dir, "escareal-${manifest.versionCode}.apk.part")
        val target = File(dir, "escareal-${manifest.versionCode}.apk")

        if (target.isFile && sha256(target) == manifest.apkSha256) {
            verifyApk(target, manifest)
            return@withContext target
        }
        target.delete()

        val existing = if (part.isFile) part.length() else 0L
        val connection = openConnection(info.apkUrl, existing)
        try {
            val response = connection.responseCode
            val append = response == HttpURLConnection.HTTP_PARTIAL && existing > 0
            if (response != HttpURLConnection.HTTP_OK && !append) {
                error("下载失败 HTTP $response")
            }
            if (!append) part.delete()

            val contentLength = connection.contentLengthLong.coerceAtLeast(0L)
            val total = if (append) existing + contentLength else contentLength
            var downloaded = if (append) existing else 0L
            onProgress(downloaded, total)

            connection.inputStream.use { input ->
                FileOutputStream(part, append).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        if (cancelled) throw CancellationException("更新下载已取消")
                        if (paused) {
                            delay(250)
                            continue
                        }
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.fd.sync()
                }
            }

            if (downloaded != total && total > 0) {
                error("下载不完整: $downloaded/$total")
            }
            if (sha256(part) != manifest.apkSha256) {
                part.delete()
                error("APK SHA-256 校验失败")
            }
            verifyApk(part, manifest)
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            target
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(rawUrl: String, offset: Long): HttpURLConnection {
        var url = URL(rawUrl)
        repeat(5) {
            require(url.protocol.equals("https", ignoreCase = true)) { "只允许 HTTPS 下载地址" }
            require(
                url.host.lowercase() in setOf(
                    "github.com",
                    "objects.githubusercontent.com",
                    "release-assets.githubusercontent.com",
                ),
            ) { "不受信任的下载域名: ${url.host}" }

            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Escareal-WeChat-Updater")
                if (offset > 0L) setRequestProperty("Range", "bytes=$offset-")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                    ?: error("下载重定向缺少 Location")
                connection.disconnect()
                url = URL(url, location)
                return@repeat
            }
            return connection
        }
        error("下载重定向次数过多")
    }

    private fun verifyApk(file: File, manifest: UpdateManifest) {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val archive = pm.getPackageArchiveInfo(
            file.absolutePath,
            PackageManager.GET_SIGNING_CERTIFICATES,
        ) ?: error("无法解析下载的 APK")

        require(archive.packageName == context.packageName) {
            "APK 包名不匹配: ${archive.packageName}"
        }
        require(archive.longVersionCode == manifest.versionCode.toLong()) {
            "APK versionCode 不匹配: ${archive.longVersionCode}"
        }

        val archiveSigners = archive.signingInfo?.apkContentsSigners.orEmpty()
        require(archiveSigners.isNotEmpty()) { "下载的 APK 没有签名证书" }
        require(archiveSigners.any { sha256(it.toByteArray()) == manifest.signerCertificateSha256 }) {
            "APK 签名证书与更新清单不一致"
        }

        @Suppress("DEPRECATION")
        val current = pm.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
        val currentSigners = current.signingInfo?.apkContentsSigners.orEmpty()
        require(currentSigners.isNotEmpty()) { "当前 APK 没有签名证书" }
        require(currentSigners.any { sha256(it.toByteArray()) == manifest.signerCertificateSha256 }) {
            "更新证书与当前安装证书不一致，拒绝升级"
        }
    }

    private fun sha256(file: File): String = file.inputStream().use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(128 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        digest.digest().toHex()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }
}
