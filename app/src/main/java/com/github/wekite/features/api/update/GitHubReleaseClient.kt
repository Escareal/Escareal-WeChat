package com.github.wekite.features.api.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Read-only GitHub Releases client.
 *
 * It intentionally only accepts public HTTPS GitHub hosts. There is no token,
 * no author server and no fallback download source.
 */
object GitHubReleaseClient {

    private const val MAX_JSON_BYTES = 2 * 1024 * 1024
    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    suspend fun findLatest(channel: UpdateChannel, currentVersionCode: Int): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val repository = UpdateConfig.publicRepository
            check(repository.isNotEmpty()) { "此版本尚未绑定公开发行仓库。" }
            val api = "https://api.github.com/repos/$repository/releases?per_page=30"
            val releases = JSONArray(readText(api, "application/vnd.github+json"))

            var best: UpdateInfo? = null
            for (i in 0 until releases.length()) {
                ensureActive()
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft", false)) continue
                if (channel == UpdateChannel.STABLE && release.optBoolean("prerelease", false)) continue

                val assets = release.optJSONArray("assets") ?: continue
                val manifestAsset = findManifestAsset(assets) ?: continue
                val manifestUrl = manifestAsset.optString("browser_download_url")
                val tag = release.optString("tag_name")
                if (!PublicReleaseAddress.matchesAsset(repository, tag, UpdateConfig.MANIFEST_ASSET_NAME, manifestUrl)) continue

                val manifest = try {
                    UpdateManifest.parse(readText(manifestUrl, "application/json"))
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
                    )
                }
            }
            best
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

    private fun readText(rawUrl: String, accept: String): String {
        val connection = openTrustedConnection(rawUrl, accept)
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

    private fun openTrustedConnection(rawUrl: String, accept: String): HttpURLConnection {
        var url = URL(rawUrl)
        repeat(5) {
            requireTrusted(url)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "Escareal-WeChat-Updater")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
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
        require(url.host.lowercase() in ALLOWED_HOSTS) {
            "不受信任的更新域名: ${url.host}"
        }
    }
}
