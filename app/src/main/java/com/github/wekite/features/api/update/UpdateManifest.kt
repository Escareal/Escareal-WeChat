package com.github.wekite.features.api.update

import org.json.JSONObject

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
    companion object {
        private val SHA256 = Regex("^[0-9a-f]{64}$")

        fun parse(raw: String): UpdateManifest {
            val json = JSONObject(raw)
            val schema = json.optInt("schemaVersion", 1)
            require(schema == 1) { "不支持的更新清单 schemaVersion=$schema" }

            val channel = json.optString("channel").lowercase()
            require(channel == UpdateChannel.STABLE.wireName || channel == UpdateChannel.BETA.wireName) {
                "无效的更新渠道: $channel"
            }

            val apkSha = json.optString("apkSha256").lowercase()
            val signerSha = json.optString("signerCertificateSha256").lowercase()
            require(SHA256.matches(apkSha)) { "apkSha256 不是 SHA-256" }
            require(SHA256.matches(signerSha)) { "signerCertificateSha256 不是 SHA-256" }

            return UpdateManifest(
                schemaVersion = schema,
                channel = channel,
                versionName = json.getString("versionName"),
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
)

object UpdateConfig {
    // Public repository; releases are read from the same repository.
    const val REPO_OWNER = "Escareal"
    const val REPO_NAME = "-Escareal-WeChat"
    const val MANIFEST_ASSET_NAME = "update-manifest.json"
    const val API_ROOT = "https://api.github.com"
}
