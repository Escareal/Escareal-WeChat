package com.github.wekite.features.api.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import com.github.wekite.BuildConfig
import java.net.NetworkInterface
import java.net.URI

enum class UpdateChannel(val wireName: String, val displayName: String) {
    STABLE("stable", "稳定版"),
    BETA("beta", "测试版");

    companion object {
        fun fromWire(value: String?): UpdateChannel =
            entries.firstOrNull { it.wireName == value } ?: STABLE
    }
}

data class UpdateManifest(
    val schemaVersion: Int,
    val channel: String,
    val versionName: String,
    val versionCode: Int,
    val tagName: String,
    val publishedAt: String,
    val releaseNotes: String,
    val apkAssetName: String,
    val apkSha256: String,
    val signerCertificateSha256: String,
    val minSupportedVersionCode: Int,
) {
    fun toJsonString(): String = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("channel", channel)
        put("versionName", versionName)
        put("versionCode", versionCode)
        put("tagName", tagName)
        put("publishedAt", publishedAt)
        put("releaseNotes", releaseNotes)
        put("apkAssetName", apkAssetName)
        put("apkSha256", apkSha256)
        put("signerCertificateSha256", signerCertificateSha256)
        put("minSupportedVersionCode", minSupportedVersionCode)
    }.toString()

    companion object {
        private val SHA256 = Regex("^[0-9a-f]{64}$")
        private val VERSION_NAME = Regex("^[0-9A-Za-z._+-]{1,40}$")

        fun parse(raw: String): UpdateManifest {
            val json = JSONObject(raw.removePrefix("\uFEFF"))
            val schema = json.optInt("schemaVersion", 1)
            require(schema == 1) { "不支持的更新清单 schemaVersion=$schema" }

            val channel = json.optString("channel").lowercase()
            require(channel == UpdateChannel.STABLE.wireName || channel == UpdateChannel.BETA.wireName) {
                "无效的更新渠道: $channel"
            }

            val versionName = json.getString("versionName").trim()
            require(VERSION_NAME.matches(versionName)) { "无效的 versionName 格式" }

            val apkSha = json.optString("apkSha256").lowercase()
            val signerSha = json.optString("signerCertificateSha256").lowercase()
            require(SHA256.matches(apkSha)) { "apkSha256 不是 SHA-256" }
            require(SHA256.matches(signerSha)) { "signerCertificateSha256 不是 SHA-256" }

            return UpdateManifest(
                schemaVersion = schema,
                channel = channel,
                versionName = versionName,
                versionCode = json.getInt("versionCode"),
                tagName = json.getString("tagName"),
                publishedAt = json.optString("publishedAt"),
                releaseNotes = json.optString("releaseNotes"),
                apkAssetName = json.getString("apkAssetName"),
                apkSha256 = apkSha,
                signerCertificateSha256 = signerSha,
                minSupportedVersionCode = json.optInt("minSupportedVersionCode", 0),
            )
        }
    }
}

data class UpdateInfo(
    val manifest: UpdateManifest,
    val apkUrl: String,
    val releaseUrl: String,
    val releaseTitle: String,
    val mirrorPrefix: String = "",
)

object UpdateConfig {
    const val MANIFEST_ASSET_NAME = "update-manifest.json"
    val publicRepository: String get() = BuildConfig.PUBLIC_RELEASE_REPOSITORY

    /**
     * Direct GitHub first, followed by HTTPS domestic acceleration mirrors.
     * Downloaded APKs are always verified against SHA-256 and the current
     * app's signing certificate, so mirrors cannot tamper with packages.
     */
    val MIRROR_PREFIXES: List<String> = listOf(
        "",
        "https://cdn.gh-proxy.com/",
        "https://ghfast.top/",
        "https://gh-proxy.com/",
    )

    private val DOMESTIC_FIRST_PREFIXES: List<String> = listOf(
        "https://cdn.gh-proxy.com/",
        "https://ghfast.top/",
        "https://gh-proxy.com/",
        "",
    )

    /**
     * Detects whether a VPN tunnel is currently active so mainland China users
     * without VPN hit domestic acceleration mirrors immediately instead of
     * waiting for direct GitHub connections to time out.
     */
    fun isVpnActive(context: Context?): Boolean {
        val byConnectivityManager = runCatching {
            val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching false
            val active = cm.activeNetwork
            if (active != null && cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                return@runCatching true
            }
            @Suppress("DEPRECATION")
            cm.allNetworks.any { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
        if (byConnectivityManager) return true

        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching false
            interfaces.toList().any { iface ->
                iface.isUp && !iface.isLoopback && (
                    iface.name.startsWith("tun", ignoreCase = true) ||
                        iface.name.startsWith("ppp", ignoreCase = true) ||
                        iface.name.startsWith("wg", ignoreCase = true) ||
                        iface.name.startsWith("utun", ignoreCase = true)
                    )
            }
        }.getOrDefault(false)
    }

    /**
     * Direct GitHub is always attempted first so third-party acceleration mirrors never
     * observe update metadata unless a direct GitHub connection actually fails.
     */
    fun orderedMirrorPrefixes(context: Context?): List<String> = MIRROR_PREFIXES

    fun isTrustedHost(host: String): Boolean {
        val h = host.lowercase()
        return h == "api.github.com" ||
            h == "github.com" ||
            h == "objects.githubusercontent.com" ||
            h == "release-assets.githubusercontent.com" ||
            h.endsWith(".githubusercontent.com") ||
            h == "ghfast.top" ||
            h.endsWith(".ghfast.top") ||
            h == "gh-proxy.com" ||
            h.endsWith(".gh-proxy.com")
    }

    fun applyMirror(canonicalGithubUrl: String, mirrorPrefix: String): String {
        val prefix = if (mirrorPrefix in MIRROR_PREFIXES) mirrorPrefix else ""
        return if (prefix.isEmpty()) canonicalGithubUrl else "$prefix$canonicalGithubUrl"
    }

    fun canonicalApkUrl(repository: String, tag: String, assetName: String): String =
        "https://github.com/$repository/releases/download/$tag/$assetName"

    fun canonicalReleaseUrl(repository: String, tag: String): String =
        "https://github.com/$repository/releases/tag/$tag"
}

internal object PublicReleaseAddress {
    private val segment = Regex("[A-Za-z0-9._-]{1,150}")

    fun matchesAsset(repository: String, tag: String, asset: String, rawUrl: String): Boolean {
        if (!segment.matches(tag) || !segment.matches(asset) || tag in setOf(".", "..") || asset in setOf(".", "..")) return false
        val url = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        return url.scheme.equals("https", ignoreCase = true) && url.host.equals("github.com", ignoreCase = true) &&
            url.port in listOf(-1, 443) && url.userInfo == null && url.rawQuery == null && url.rawFragment == null &&
            url.rawPath == "/$repository/releases/download/$tag/$asset"
    }
}
