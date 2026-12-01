package com.github.wekite.activity.media

import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.github.wekite.features.api.media.MediaVaultStore
import com.github.wekite.ui.utils.theme.ModuleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat

@Keep
class MediaVaultActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        authenticate()
        setContent { ModuleTheme { VaultScreen() } }
    }

    private fun authenticate() {
        val manager = BiometricManager.from(this)
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) return
        BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    finish()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(MediaVaultStore.list(context)) }
    var showTrash by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<MediaVaultStore.Item?>(null) }

    fun refresh(trash: Boolean = showTrash) {
        showTrash = trash
        items = MediaVaultStore.list(context, includeTrash = trash)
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
                refresh()
                message = "已加密导入"
            }.onFailure { message = "导入失败：${it.message}" }
            busy = false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val item = pendingExport ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            runCatching {
                withContext(Dispatchers.IO) { MediaVaultStore.export(context, item, uri) }
            }.onSuccess { message = "已导出" }
                .onFailure { message = "导出失败：${it.message}" }
            busy = false
            pendingExport = null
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
            }.onSuccess { message = "已导出全部加密文件的 ZIP" }
                .onFailure { message = "批量导出失败：${it.message}" }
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
            refresh()
            message = "批量导入完成：成功 $imported，失败 $failed"
            busy = false
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("加密媒体空间") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("本地 AES-GCM 加密", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "仅处理你主动导入的文件；不扫描微信聊天数据库或媒体目录。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !busy,
                                onClick = { importLauncher.launch(arrayOf("*/*")) },
                            ) { Text("导入文件") }
                            Button(
                                enabled = !busy,
                                onClick = { importManyLauncher.launch(arrayOf("*/*")) },
                            ) { Text("批量导入") }
                            Button(
                                enabled = !busy,
                                onClick = { refresh(!showTrash) },
                            ) { Text(if (showTrash) "查看正常文件" else "查看回收站") }
                        }
                        if (!showTrash) {
                            Button(
                                enabled = !busy,
                                onClick = { zipExportLauncher.launch("escareal-media.zip") },
                            ) { Text("导出全部 ZIP") }
                        }
                        message?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item { Text(if (showTrash) "回收站为空" else "媒体空间为空") }
            }

            items(items, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(item.displayName, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${formatSize(item.size)} · ${item.id.take(8)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!item.trashed) {
                                TextButton(
                                    enabled = !busy,
                                    onClick = {
                                        pendingExport = item
                                        exportLauncher.launch(item.displayName)
                                    },
                                ) { Text("导出") }
                                TextButton(
                                    enabled = !busy,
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
                                    enabled = !busy,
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
                                    enabled = !busy,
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
