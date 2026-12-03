package com.github.wekite.activity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wekite.BuildConfig
import com.github.wekite.features.api.update.GitHubReleaseClient
import com.github.wekite.features.api.update.PublicReleaseAddress
import com.github.wekite.features.api.update.UpdateChannel
import com.github.wekite.features.api.update.UpdateConfig
import com.github.wekite.features.api.update.UpdateDownloader
import com.github.wekite.features.api.update.UpdateInfo
import com.github.wekite.features.api.update.UpdateInstaller
import com.github.wekite.features.api.update.UpdateManifest
import com.github.wekite.ui.utils.theme.ModuleTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.util.Locale

/**
 * Runs exclusively in the Escareal module process (dev.escareal.wechat) so
 * UpdateDownloader and UpdateInstaller can use our own FileProvider and
 * REQUEST_INSTALL_PACKAGES permission when launched from WeChat's Settings UI.
 */
class UpdateActivity : ComponentActivity() {

    companion object {
        const val EXTRA_MANIFEST_JSON = "escareal.extra.UPDATE_MANIFEST_JSON"
        const val EXTRA_MIRROR_PREFIX = "escareal.extra.UPDATE_MIRROR_PREFIX"
    }

    private sealed interface State {
        data object Preparing : State
        data class Downloading(
            val progress: Int,
            val downloadedBytes: Long,
            val totalBytes: Long,
            val paused: Boolean,
            val viaMirror: Boolean,
        ) : State
        data class Ready(val file: File) : State
        data class Error(val message: String) : State
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (packageName != BuildConfig.APPLICATION_ID) {
            finish()
            return
        }

        val initialInfo = parseSafeInitialInfo()

        setContent {
            val dark = isSystemInDarkTheme()
            ModuleTheme(darkTheme = dark) {
                UpdateHostContent(
                    activity = this,
                    darkTheme = dark,
                    initialInfo = initialInfo,
                    onClose = { finish() },
                )
            }
        }
    }

    private fun parseSafeInitialInfo(): UpdateInfo? {
        val raw = intent?.getStringExtra(EXTRA_MANIFEST_JSON)?.takeIf { it.isNotBlank() } ?: return null
        val repository = UpdateConfig.publicRepository
        if (repository.isEmpty()) return null
        val manifest = runCatching { UpdateManifest.parse(raw) }.getOrNull() ?: return null
        val apkUrl = UpdateConfig.canonicalApkUrl(repository, manifest.tagName, manifest.apkAssetName)
        if (!PublicReleaseAddress.matchesAsset(repository, manifest.tagName, manifest.apkAssetName, apkUrl)) {
            return null
        }
        val rawMirror = intent?.getStringExtra(EXTRA_MIRROR_PREFIX).orEmpty()
        val safeMirror = if (rawMirror in UpdateConfig.MIRROR_PREFIXES) {
            rawMirror
        } else {
            UpdateConfig.orderedMirrorPrefixes(this).first()
        }
        return UpdateInfo(
            manifest = manifest,
            apkUrl = apkUrl,
            releaseUrl = UpdateConfig.canonicalReleaseUrl(repository, manifest.tagName),
            releaseTitle = "Escareal WeChat ${manifest.versionName}",
            mirrorPrefix = safeMirror,
        )
    }

    private fun formatMb(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes.coerceAtLeast(0L) / (1024.0 * 1024.0))

    @Composable
    private fun UpdateHostContent(
        activity: ComponentActivity,
        darkTheme: Boolean,
        initialInfo: UpdateInfo?,
        onClose: () -> Unit,
    ) {
        val scope = rememberCoroutineScope()
        var state by remember { mutableStateOf<State>(State.Preparing) }
        var currentInfo by remember { mutableStateOf(initialInfo) }
        var downloader by remember { mutableStateOf<UpdateDownloader?>(null) }

        fun beginDownload(info: UpdateInfo) {
            val d = UpdateDownloader(activity)
            downloader = d
            val viaMirror = info.mirrorPrefix.isNotEmpty()
            state = State.Downloading(
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                paused = false,
                viaMirror = viaMirror,
            )
            scope.launch {
                try {
                    var lastProgress = -1
                    var lastReportTime = 0L
                    val file = d.download(info) { done, total ->
                        val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                        val now = System.currentTimeMillis()
                        if (percent == lastProgress && now - lastReportTime < 300L) return@download
                        lastProgress = percent
                        lastReportTime = now
                        activity.runOnUiThread {
                            if (downloader === d) {
                                val paused = (state as? State.Downloading)?.paused == true
                                state = State.Downloading(percent, done, total, paused, viaMirror)
                            }
                        }
                    }
                    state = State.Ready(file)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (downloader === d) {
                        state = State.Error(e.message ?: "下载失败，请稍后重试")
                    }
                } finally {
                    if (downloader === d) downloader = null
                }
            }
        }

        fun checkAndDownload() {
            state = State.Preparing
            scope.launch {
                try {
                    val info = currentInfo ?: GitHubReleaseClient.findLatest(
                        UpdateChannel.STABLE,
                        BuildConfig.VERSION_CODE,
                        activity,
                    )
                    if (info == null) {
                        state = State.Error("当前已是最新版本 (${BuildConfig.VERSION_NAME})")
                    } else {
                        currentInfo = info
                        beginDownload(info)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    state = State.Error(e.message ?: "检查更新失败，请检查网络后重试")
                }
            }
        }

        LaunchedEffect(Unit) {
            checkAndDownload()
        }

        val cardBg = if (darkTheme) Color(0xF01C222D) else Color(0xF5F8FAFD)
        val borderColor = if (darkTheme) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.85f)
        val primaryText = if (darkTheme) Color(0xFFF3F6FB) else Color(0xFF141923)
        val secondaryText = if (darkTheme) Color(0xFFA9B4C4) else Color(0xFF566071)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp),
                shape = RoundedCornerShape(28.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 18.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = currentInfo?.let { "更新 Escareal ${it.manifest.versionName}" } ?: "Escareal 更新下载器",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                    )

                    when (val s = state) {
                        State.Preparing -> {
                            Text(
                                text = "正在连接更新线路并准备下载…",
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = secondaryText,
                            )
                            TextButton(
                                text = "取消",
                                onClick = {
                                    downloader?.cancel()
                                    onClose()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        is State.Downloading -> {
                            val routeLabel = if (s.viaMirror) "国内加速镜像" else "GitHub 直连"
                            val sizeLine = if (s.totalBytes > 0L) {
                                "${formatMb(s.downloadedBytes)} / ${formatMb(s.totalBytes)}"
                            } else {
                                "正在获取文件大小…"
                            }
                            Text(
                                text = if (s.paused) {
                                    "下载已暂停 · ${s.progress}%（$sizeLine）"
                                } else {
                                    "正在通过 $routeLabel 下载 · ${s.progress}%"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = primaryText,
                            )
                            Text(
                                text = "$sizeLine · 下载完成后自动校验 SHA-256 与签名",
                                fontSize = 12.sp,
                                color = secondaryText,
                            )
                            val fraction = s.progress.coerceIn(0, 100) / 100f
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(MiuixTheme.colorScheme.primary),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TextButton(
                                    text = if (s.paused) "继续" else "暂停",
                                    onClick = {
                                        val d = downloader
                                        if (s.paused) {
                                            d?.resume()
                                            state = s.copy(paused = false)
                                        } else {
                                            d?.pause()
                                            state = s.copy(paused = true)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    text = "取消",
                                    onClick = {
                                        downloader?.cancel()
                                        onClose()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        is State.Ready -> {
                            Text(
                                text = "安装包已通过 SHA-256 与签名证书校验，点击下方按钮即可覆盖安装。",
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = secondaryText,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TextButton(
                                    text = "稍后",
                                    onClick = onClose,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    text = "立即安装",
                                    onClick = {
                                        runCatching {
                                            UpdateInstaller.install(activity, s.file)
                                        }.onFailure { err ->
                                            state = State.Error(err.message ?: "无法拉起系统安装器")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                            }
                        }

                        is State.Error -> {
                            Text(
                                text = s.message,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = Color(0xFFE53935),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TextButton(
                                    text = "关闭",
                                    onClick = onClose,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    text = "重试",
                                    onClick = { checkAndDownload() },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
