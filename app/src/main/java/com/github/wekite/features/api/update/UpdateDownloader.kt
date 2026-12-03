package com.github.wekite.features.api.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.github.wekite.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile

class UpdateDownloader(private val context: Context) {
    private companion object {
        const val MAX_APK_BYTES = 256L * 1024 * 1024
    }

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
        if (cancelled) throw CancellationException("更新下载已取消")
        val manifest = info.manifest
        require(manifest.versionCode > BuildConfig.VERSION_CODE) { "不能下载相同或更旧的版本" }
        require(Build.SUPPORTED_ABIS.contains("arm64-v8a")) { "当前设备不支持 ARM64 更新包" }
        val baseDir = if (context.packageName == BuildConfig.APPLICATION_ID) context.filesDir else context.cacheDir
        val dir = File(baseDir, "escareal_updates").apply { mkdirs() }
        val part = File(dir, "escareal-${manifest.versionCode}-${manifest.apkSha256}.partial.apk")
        val target = File(dir, "escareal-${manifest.versionCode}.apk")

        if (target.isFile && sha256(target) == manifest.apkSha256) {
            verifyApk(target, manifest)
            ensureActive()
            if (cancelled) throw CancellationException("更新下载已取消")
            return@withContext target
        }
        if (part.isFile && part.length() in 1L..MAX_APK_BYTES && sha256(part) == manifest.apkSha256) {
            verifyApk(part, manifest)
            ensureActive()
            if (cancelled) throw CancellationException("更新下载已取消")
            check(part.renameTo(target)) { "无法保存已验证的 APK" }
            return@withContext target
        }

        var existing = if (part.isFile) part.length() else 0L
        require(existing < MAX_APK_BYTES) { "未完成的下载超过大小限制" }
        val candidatePrefixes = buildList {
            if (info.mirrorPrefix in UpdateConfig.MIRROR_PREFIXES) add(info.mirrorPrefix)
            UpdateConfig.orderedMirrorPrefixes(context).forEach { if (it !in this) add(it) }
        }
        var lastError: Exception? = null
        for (prefix in candidatePrefixes) {
            ensureActive()
            if (cancelled) throw CancellationException("更新下载已取消")
            val downloadUrl = UpdateConfig.applyMirror(info.apkUrl, prefix)
            var connection = try {
                openConnection(downloadUrl, existing)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                continue
            }
            if (existing > 0 && connection.responseCode == 416) {
                connection.disconnect()
                existing = 0
                connection = try {
                    openConnection(downloadUrl, existing)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    continue
                }
            }
            try {
                val response = connection.responseCode
                val append = response == HttpURLConnection.HTTP_PARTIAL && existing > 0
                if (response != HttpURLConnection.HTTP_OK && !append) {
                    lastError = IllegalStateException("下载失败 HTTP $response")
                    continue
                }

                val contentLength = connection.contentLengthLong.coerceAtLeast(0L)
                val total = if (append) {
                    UpdateTransferRange.completeSize(connection.getHeaderField("Content-Range"), existing, contentLength)
                } else contentLength
                require(total <= MAX_APK_BYTES) { "APK 超过大小限制" }
                var downloaded = if (append) existing else 0L
                onProgress(downloaded, total)

                connection.inputStream.use { input ->
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            ensureActive()
                            if (cancelled) throw CancellationException("更新下载已取消")
                            if (paused) {
                                delay(250)
                                continue
                            }
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            require(downloaded <= MAX_APK_BYTES && (total == 0L || downloaded <= total)) {
                                "APK 超过预期大小"
                            }
                            output.write(buffer, 0, read)
                            onProgress(downloaded, total)
                        }
                        output.fd.sync()
                    }
                }

                if (downloaded != total && total > 0) {
                    existing = part.length()
                    lastError = IllegalStateException("下载不完整: $downloaded/$total")
                    continue
                }
                if (sha256(part) != manifest.apkSha256) {
                    part.delete()
                    existing = 0L
                    lastError = IllegalStateException("APK SHA-256 校验失败")
                    continue
                }
                verifyApk(part, manifest)
                ensureActive()
                if (cancelled) throw CancellationException("更新下载已取消")
                check(part.renameTo(target)) { "无法保存已验证的 APK" }
                return@withContext target
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                existing = if (part.isFile) part.length() else 0L
                lastError = e
            } finally {
                connection.disconnect()
            }
        }
        throw (lastError ?: IllegalStateException("所有更新线路均下载失败，请检查网络后重试"))
    }

    private fun openConnection(rawUrl: String, offset: Long): HttpURLConnection {
        var url = URL(rawUrl)
        repeat(5) {
            require(url.protocol.equals("https", ignoreCase = true) && url.port in listOf(-1, 443) && url.userInfo == null) {
                "只允许标准 HTTPS 下载地址"
            }
            require(UpdateConfig.isTrustedHost(url.host)) { "不受信任的下载域名: ${url.host}" }

            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 25_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Escareal-WeChat-Updater")
                setRequestProperty("Accept-Encoding", "identity")
                if (offset > 0L) setRequestProperty("Range", "bytes=$offset-")
            }
            val code = try {
                connection.responseCode
            } catch (e: java.io.IOException) {
                connection.disconnect()
                throw e
            }
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                require(location != null) { "下载重定向缺少 Location" }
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

        require(archive.packageName == BuildConfig.APPLICATION_ID) {
            "APK 包名不匹配: ${archive.packageName}"
        }
        require(archive.longVersionCode == manifest.versionCode.toLong()) {
            "APK versionCode 不匹配: ${archive.longVersionCode}"
        }

        require(archive.versionName == manifest.versionName) { "APK versionName 与更新清单不一致" }
        require(ZipFile(file).use { it.getEntry("lib/arm64-v8a/libwekit_native.so") != null }) {
            "APK 缺少 ARM64 原生组件"
        }
        val archiveSigners = archive.signingInfo?.apkContentsSigners.orEmpty()
        require(archiveSigners.singleOrNull()?.let { sha256(it.toByteArray()) } == manifest.signerCertificateSha256) {
            "APK 签名证书与更新清单不一致"
        }

        @Suppress("DEPRECATION")
        val current = pm.getPackageInfo(
            BuildConfig.APPLICATION_ID,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
        val currentSigners = current.signingInfo?.apkContentsSigners.orEmpty()
        require(currentSigners.singleOrNull()?.let { sha256(it.toByteArray()) } == manifest.signerCertificateSha256) {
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

internal object UpdateTransferRange {
    private val contentRange = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")

    fun completeSize(value: String?, offset: Long, contentLength: Long): Long {
        val range = value?.let(contentRange::matchEntire) ?: error("续传响应缺少有效的 Content-Range")
        val (startValue, endValue, totalValue) = range.destructured
        val start = startValue.toLong()
        val end = endValue.toLong()
        val total = totalValue.toLong()
        require(start == offset && end >= start && end < total && end == total - 1) { "续传响应范围不正确" }
        require(contentLength == 0L || contentLength == end - start + 1) { "续传响应大小不正确" }
        return total
    }
}
