package com.github.wekite.features.api.update

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Read-only GitHub Releases client with automatic domestic HTTPS mirror fallback.
 *
 * Downloaded APKs are always verified against SHA-256 and the current app's
 * signing certificate, so acceleration mirrors cannot tamper with packages.
 */
object GitHubReleaseClient {

    private const val MAX_JSON_BYTES = 2 * 1024 * 1024

    suspend fun findLatest(
        channel: UpdateChannel,
        currentVersionCode: Int,
        context: Context? = null,
    ): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val repository = UpdateConfig.publicRepository
            check(repository.isNotEmpty()) { "此版本尚未绑定公开发行仓库。" }

            if (channel == UpdateChannel.STABLE) {
                val directResult = tryFindLatestViaReleaseDownload(repository, channel, currentVersionCode, context)
                if (directResult.resolved) {
                    return@withContext directResult.info
                }
            }

            findLatestViaApi(repository, channel, currentVersionCode)
        }

    private data class LatestLookupResult(
        val resolved: Boolean,
        val info: UpdateInfo? = null,
    )

    private suspend fun tryFindLatestViaReleaseDownload(
        repository: String,
        channel: UpdateChannel,
        currentVersionCode: Int,
        context: Context?,
    ): LatestLookupResult {
        val canonicalManifestUrl =
            "https://github.com/$repository/releases/latest/download/${UpdateConfig.MANIFEST_ASSET_NAME}"
        var lastError: Exception? = null
        for (prefix in UpdateConfig.orderedMirrorPrefixes(context)) {
            currentCoroutineContext().ensureActive()
            val candidateUrl = UpdateConfig.applyMirror(canonicalManifestUrl, prefix)
            val connectTimeoutMs = if (prefix.isEmpty()) 4_000 else 5_000
            val raw = try {
                readText(
                    rawUrl = candidateUrl,
                    accept = "application/json",
                    connectTimeoutMs = connectTimeoutMs,
                    readTimeoutMs = 12_000,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
                continue
            }

            val manifest = try {
                UpdateManifest.parse(raw)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
                continue
            }

            if (manifest.channel != channel.wireName) continue
            val apkUrl = UpdateConfig.canonicalApkUrl(repository, manifest.tagName, manifest.apkAssetName)
            if (!PublicReleaseAddress.matchesAsset(repository, manifest.tagName, manifest.apkAssetName, apkUrl)) {
                continue
            }
            if (manifest.versionCode <= currentVersionCode) {
                return LatestLookupResult(resolved = true, info = null)
            }
            if (manifest.minSupportedVersionCode > currentVersionCode) {
                return LatestLookupResult(resolved = true, info = null)
            }
            return LatestLookupResult(
                resolved = true,
                info = UpdateInfo(
                    manifest = manifest,
                    apkUrl = apkUrl,
                    releaseUrl = UpdateConfig.canonicalReleaseUrl(repository, manifest.tagName),
                    releaseTitle = "Escareal WeChat ${manifest.versionName}",
                    mirrorPrefix = prefix,
                ),
            )
        }
        // Let caller fall back to GitHub API if every direct/mirror manifest fetch failed.
        if (lastError != null) {
            return LatestLookupResult(resolved = false)
        }
        return LatestLookupResult(resolved = false)
    }

    private suspend fun findLatestViaApi(
        repository: String,
        channel: UpdateChannel,
        currentVersionCode: Int,
    ): UpdateInfo? {
        val api = "https://api.github.com/repos/$repository/releases?per_page=30"
        val releases = JSONArray(readText(api, "application/vnd.github+json", connectTimeoutMs = 8_000, readTimeoutMs = 15_000))

        var best: UpdateInfo? = null
        for (i in 0 until releases.length()) {
            currentCoroutineContext().ensureActive()
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", false)) continue
            if (channel == UpdateChannel.STABLE && release.optBoolean("prerelease", false)) continue

            val assets = release.optJSONArray("assets") ?: continue
            val manifestAsset = findManifestAsset(assets) ?: continue
            val manifestUrl = manifestAsset.optString("browser_download_url")
            val tag = release.optString("tag_name")
            if (!PublicReleaseAddress.matchesAsset(repository, tag, UpdateConfig.MANIFEST_ASSET_NAME, manifestUrl)) continue

            val manifest = try {
                UpdateManifest.parse(readText(manifestUrl, "application/json", connectTimeoutMs = 8_000, readTimeoutMs = 15_000))
            } catch (error: CancellationException) {
                throw error
            } catch (_: IllegalArgumentException) {
                continue
            } catch (_: org.json.JSONException) {
                continue
            }

            if (manifest.tagName != release.optString("tag_name")) continue
            val apkUrl = findApkAsset(assets, manifest.apkAssetName) ?: continue
            if (!PublicReleaseAddress.matchesAsset(repository, tag, manifest.apkAssetName, apkUrl)) continue

            if (manifest.channel != channel.wireName) continue
            if (manifest.versionCode <= currentVersionCode) continue
            if (manifest.minSupportedVersionCode > currentVersionCode) continue
            val currentBest = best
            if (currentBest == null || manifest.versionCode > currentBest.manifest.versionCode) {
                best = UpdateInfo(
                    manifest = manifest,
                    apkUrl = apkUrl,
                    releaseUrl = release.optString("html_url"),
                    releaseTitle = release.optString("name").ifBlank {
                        release.optString("tag_name")
                    },
                    mirrorPrefix = "",
                )
            }
        }
        return best
    }

    private fun findManifestAsset(assets: JSONArray): JSONObject? {
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") == UpdateConfig.MANIFEST_ASSET_NAME) return asset
        }
        return null
    }

    private fun findApkAsset(assets: JSONArray, expectedName: String): String? =
        (0 until assets.length())
            .mapNotNull { assets.optJSONObject(it) }
            .filter { it.optString("name") == expectedName }
            .singleOrNull()?.optString("browser_download_url")?.takeIf { it.isNotBlank() }

    private fun readText(
        rawUrl: String,
        accept: String,
        connectTimeoutMs: Int = 8_000,
        readTimeoutMs: Int = 15_000,
    ): String {
        val connection = openTrustedConnection(rawUrl, accept, connectTimeoutMs, readTimeoutMs)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val message = if (code == 404) {
                    "无法访问 GitHub Release（HTTP 404）。请检查仓库地址及可见性。"
                } else "GitHub 请求失败 HTTP $code"
                error(message)
            }
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= MAX_JSON_BYTES) { "GitHub 响应过大" }
                    output.write(buffer, 0, read)
                }
                return output.toString(Charsets.UTF_8.name())
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun openTrustedConnection(
        rawUrl: String,
        accept: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): HttpURLConnection {
        var url = URL(rawUrl)
        repeat(5) {
            requireTrusted(url)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "Escareal-WeChat-Updater")
                if (url.host.equals("api.github.com", ignoreCase = true)) {
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
            }
            val code = try {
                connection.responseCode
            } catch (error: java.io.IOException) {
                connection.disconnect()
                throw error
            }
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                require(location != null) { "GitHub 重定向缺少 Location" }
                url = URL(url, location)
                return@repeat
            }
            return connection
        }
        error("GitHub 重定向次数过多")
    }

    private fun requireTrusted(url: URL) {
        require(url.protocol.equals("https", ignoreCase = true) && url.port in listOf(-1, 443) && url.userInfo == null) {
            "只允许 HTTPS 更新地址"
        }
        require(UpdateConfig.isTrustedHost(url.host)) {
            "不受信任的更新域名: ${url.host}"
        }
    }
}
