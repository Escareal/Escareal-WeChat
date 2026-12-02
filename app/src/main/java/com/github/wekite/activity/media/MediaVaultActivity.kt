package com.github.wekite.activity.media

import android.app.KeyguardManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.github.wekite.features.api.media.MediaVaultStore
import com.github.wekite.activity.settings.SettingsHeaderShape
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.LiquidSettingsScene
import com.github.wekite.ui.content.liquid.settingsGlassSurface
import com.github.wekite.ui.utils.theme.ModuleTheme
import com.github.wekite.ui.utils.theme.ThemeSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat

@Keep
class MediaVaultActivity : FragmentActivity() {
    private var unlocked by mutableStateOf(false)
    private var backgroundedAt = 0L
    private var authenticatedAt = 0L
    private var authenticationInProgress by mutableStateOf(false)
    private var authenticationMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val dark = ThemeSettings.themeMode.resolve()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            ModuleTheme(darkTheme = dark) {
                LiquidSettingsScene {
                    if (unlocked) {
                        VaultScreen(onLock = { unlocked = false }, onAuthExpired = {
                            authenticationMessage = "验证已过期，请重新解锁后重试。"
                            unlocked = false
                        })
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("媒体空间已锁定", style = MaterialTheme.typography.headlineSmall)
                            Text(authenticationMessage ?: "验证本机身份后可访问媒体文件。")
                            Button(onClick = ::authenticate, enabled = !authenticationInProgress) {
                                Text("解锁媒体空间")
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (unlocked && backgroundedAt != 0L &&
            (SystemClock.elapsedRealtime() - backgroundedAt >= 120_000L ||
                SystemClock.elapsedRealtime() - authenticatedAt >= MediaVaultStore.AUTH_VALIDITY_SECONDS * 1000L ||
                keyguard?.isDeviceLocked == true)) {
            unlocked = false
        }
        backgroundedAt = 0L
    }

    override fun onStop() {
        if (unlocked) backgroundedAt = SystemClock.elapsedRealtime()
        super.onStop()
    }

    private fun authenticate() {
        val biometric = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        } else BiometricManager.Authenticators.BIOMETRIC_WEAK
        val allowed = biometric or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            authenticationMessage = "当前无法验证身份。请检查系统锁屏或生物识别设置。"
            return
        }
        authenticationMessage = null
        authenticationInProgress = true
        BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authenticationInProgress = false
                    authenticatedAt = SystemClock.elapsedRealtime()
                    unlocked = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authenticationInProgress = false
                    authenticationMessage = "身份验证未完成，媒体空间保持锁定。"
                }
            },
        ).authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("解锁媒体空间")
                .setSubtitle("验证本机身份后访问加密媒体")
                .setAllowedAuthenticators(allowed)
                .build(),
        )
    }

}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun VaultScreen(onLock: () -> Unit, onAuthExpired: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(emptyList<MediaVaultStore.Item>()) }
    var indexReady by remember { mutableStateOf(false) }
    var usedBytes by remember { mutableStateOf(0L) }
    var capacityMiB by remember { mutableStateOf(MediaVaultStore.capacityMiB(context)) }
    var showTrash by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<MediaVaultStore.Item?>(null) }

    suspend fun refresh(trash: Boolean = showTrash) {
        try {
            val (allItems, storedBytes) = withContext(Dispatchers.IO) {
                MediaVaultStore.list(context, includeTrash = true) to MediaVaultStore.usedBytes(context)
            }
            items = allItems.filter { it.trashed == trash }
            usedBytes = storedBytes
            showTrash = trash
            indexReady = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            items = emptyList()
            indexReady = false
            message = "无法读取媒体索引。已保留现有文件。"
        }
    }

    LaunchedEffect(Unit) { refresh() }

    fun operationFailed(label: String, error: Throwable) {
        if (error is CancellationException) throw error
        if (error is android.security.keystore.UserNotAuthenticatedException) onAuthExpired()
        else message = label
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            runCatching {
                withContext(Dispatchers.IO) {
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "媒体文件"
                    MediaVaultStore.import(context, uri, name)
                }
            }.onSuccess {
                message = "已加密导入"
                refresh()
            }.onFailure { operationFailed("导入失败。请检查文件权限及可用空间。", it) }
            busy = false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val item = pendingExport ?: return@rememberLauncherForActivityResult
        pendingExport = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            runCatching {
                withContext(Dispatchers.IO) { MediaVaultStore.export(context, item, uri) }
            }.onSuccess { message = "已导出" }
                .onFailure { operationFailed("导出失败。请检查文件是否完整及目标位置是否可写。", it) }
            busy = false
        }
    }

    val zipExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            runCatching {
                withContext(Dispatchers.IO) {
                    MediaVaultStore.exportAllZip(
                        context,
                        MediaVaultStore.list(context, includeTrash = false),
                        uri,
                    )
                }
            }.onSuccess { message = "已导出 ZIP。导出文件未经媒体空间加密。" }
                .onFailure { operationFailed("批量导出失败。请检查文件及目标位置。", it) }
            busy = false
        }
    }

    val importManyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            var imported = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    runCatching {
                        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "媒体文件"
                        MediaVaultStore.import(context, uri, name)
                    }.onSuccess { imported++ }.onFailure { failed++ }
                }
            }
            message = "批量导入完成：成功 $imported，失败 $failed"
            refresh()
            busy = false
        }
    }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(
            modifier = Modifier.settingsGlassSurface(shape = SettingsHeaderShape),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text("加密媒体空间") },
            actions = { TextButton(enabled = !busy, onClick = onLock) { Text("锁定") } },
        )
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                LiquidGlassCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("本地 AES-GCM 加密", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "仅处理你主动导入的文件；不扫描微信聊天数据库或媒体目录。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (indexReady) {
                            Text("已使用 ${formatSize(usedBytes)} / $capacityMiB MiB（含回收站）")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MediaVaultStore.capacityOptionsMiB.forEach { option ->
                                    TextButton(
                                        enabled = !busy && option != capacityMiB,
                                        onClick = {
                                            MediaVaultStore.setCapacityMiB(context, option)
                                            capacityMiB = option
                                        },
                                    ) { Text("$option MiB") }
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = indexReady && !busy,
                                onClick = { importLauncher.launch(arrayOf("*/*")) },
                            ) { Text("导入文件") }
                            Button(
                                enabled = indexReady && !busy,
                                onClick = { importManyLauncher.launch(arrayOf("*/*")) },
                            ) { Text("批量导入") }
                            Button(
                                enabled = indexReady && !busy,
                                onClick = { scope.launch { refresh(!showTrash) } },
                            ) { Text(if (showTrash) "查看正常文件" else "查看回收站") }
                        }
                        if (!showTrash) {
                            Button(
                                enabled = indexReady && !busy,
                                onClick = { zipExportLauncher.launch("escareal-media.zip") },
                            ) { Text("导出全部 ZIP") }
                        }
                        message?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (indexReady && items.isEmpty()) {
                item { Text(if (showTrash) "回收站为空" else "媒体空间为空") }
            }

            items(items, key = { it.id }) { item ->
                LiquidGlassCard {
                    Column(Modifier.padding(14.dp)) {
                        Text(item.displayName, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${formatSize(item.size)} · ${item.id.take(8)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (item.legacyEncryption && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        withContext(Dispatchers.IO) { MediaVaultStore.migrateLegacy(context, item) }
                                        message = "已升级为需身份认证的加密格式。"
                                        refresh()
                                    } catch (error: Exception) {
                                        operationFailed("暂无法迁移。原文件已保留。迁移限 32 MiB 以内。", error)
                                    } finally {
                                        busy = false
                                    }
                                }
                            }) { Text("升级旧加密格式") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!item.trashed) {
                                TextButton(
                                    enabled = indexReady && !busy,
                                    onClick = {
                                        pendingExport = item
                                        exportLauncher.launch(item.displayName)
                                    },
                                ) { Text("导出") }
                                TextButton(
                                    enabled = indexReady && !busy,
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    MediaVaultStore.moveToTrash(context, item)
                                                }
                                            }.onSuccess { refresh() }
                                                .onFailure { message = "移入回收站失败：${it.message}" }
                                        }
                                    },
                                ) { Text("移入回收站") }
                            } else {
                                TextButton(
                                    enabled = indexReady && !busy,
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    MediaVaultStore.restore(context, item)
                                                }
                                            }.onSuccess { refresh() }
                                                .onFailure { message = "恢复失败：${it.message}" }
                                        }
                                    },
                                ) { Text("恢复") }
                                TextButton(
                                    enabled = indexReady && !busy,
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    MediaVaultStore.deletePermanently(context, item)
                                                }
                                            }.onSuccess { refresh(true) }
                                                .onFailure { message = "删除失败：${it.message}" }
                                        }
                                    },
                                ) { Text("永久删除") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return "${DecimalFormat("0.0").format(value)} ${units[unit]}"
}
