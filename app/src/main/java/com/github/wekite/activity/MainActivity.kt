package com.github.wekite.activity

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Open_in_new
import com.composables.icons.materialsymbols.outlined.Settings
import com.composables.icons.materialsymbols.outlinedfilled.Check_circle
import com.composables.icons.materialsymbols.outlinedfilled.Info
import com.composables.icons.materialsymbols.outlinedfilled.More_vert
import com.composables.icons.materialsymbols.outlinedfilled.Warning
import com.topjohnwu.superuser.Shell
import com.github.wekite.BuildConfig
import com.github.wekite.activity.media.MediaVaultActivity
import com.github.wekite.activity.settings.EXTRA_SHOW_MEDIA
import com.github.wekite.activity.settings.EXTRA_SHOW_UPDATES
import com.github.wekite.activity.settings.SettingsActivity
import com.github.wekite.constants.PackageNames
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.loader.target.ZygiskDeployer
import com.github.wekite.ui.content.Button
import com.github.wekite.ui.content.DefaultColumn
import com.github.wekite.ui.content.IconButton
import com.github.wekite.ui.content.TextButton
import com.github.wekite.ui.utils.theme.ModuleAppTheme
import com.github.wekite.utils.android.androidUserId
import com.github.wekite.utils.android.getEnabled
import com.github.wekite.utils.android.setEnabled
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.formatEpoch
import com.github.wekite.utils.hook_status.HookStatus
import com.github.wekite.utils.registerBshSnapshotDecompileLaunchers

class MainActivity : ComponentActivity() {

    private val prefs by lazy { getPreferences(MODE_PRIVATE) }

    private var isLaunchingWeChat = false

    override fun onStop() {
        super.onStop()
        if (isLaunchingWeChat) {
            isLaunchingWeChat = false
            finishAndRemoveTask()
        }
    }

    private val selectFileLauncher = registerBshSnapshotDecompileLaunchers()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(EXTRA_SHOW_MEDIA, false)) {
            startActivity(android.content.Intent(this, MediaVaultActivity::class.java))
            finish()
            return
        }
        if (intent.getBooleanExtra(EXTRA_SHOW_UPDATES, false)) {
            startActivity(android.content.Intent(this, SettingsActivity::class.java).putExtra(EXTRA_SHOW_UPDATES, true))
            finish()
            return
        }

        enableEdgeToEdge()

        if (BuildConfig.HAS_LIBXPOSED_ENTRY) {
            runCatching { HookStatus.init(this) }
        }

        setContent {
            ModuleAppTheme {
                AppContent(selectFileLauncher)
            }
        }
    }

    private data class ActivationState(
        val isActivated: Boolean,
        val title: String,
        val desc: String,
        val color: Color
    )

    @Composable
    private fun AppContent(resultLauncher: ActivityResultLauncher<String>) {
        val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

        var showMenu by remember { mutableStateOf(false) }
        var showAboutDialog by remember { mutableStateOf(false) }
        var showConfirmDeleteModuleDataDialog by remember { mutableStateOf(false) }
        var showNoRootDialog by remember { mutableStateOf(false) }
        var showModifyHostPkgNameDialog by remember { mutableStateOf(false) }
        var shortcutError by remember { mutableStateOf<String?>(null) }
        var targetScan by remember {
            mutableStateOf(WeChatTargets.ScanResult(false, 0, emptyList()))
        }
        val xposedService by HookStatus.xposedService.collectAsState()
        val xposedActive by remember(xposedService) {
            mutableStateOf(xposedService?.scope?.contains(PackageNames.WECHAT) == true)
        }
        var selectedUserIds by remember {
            mutableStateOf(
                prefs.getStringSet("target_user_ids", emptySet())
                    ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
            )
        }
        var deployStatus by remember { mutableStateOf<ZygiskDeployer.Status?>(null) }
        var rootCheckState by remember { mutableStateOf("idle") } // idle/loading/ok/error
        var rootCheckMessage by remember { mutableStateOf<String?>(null) }
        var statusRequestId by remember { mutableStateOf(0) }
        val statusHandler = remember { Handler(Looper.getMainLooper()) }

        val refreshRootStatus: () -> Unit = {
            val requestId = ++statusRequestId
            rootCheckState = "loading"
            rootCheckMessage = null
            val timeout = Runnable {
                if (statusRequestId == requestId && rootCheckState == "loading") {
                    rootCheckState = "error"
                    rootCheckMessage = "状态检查超时（5 秒）。Root 授权被拒绝或 Shell 未响应；不会自动重试，请检查 KernelSU 授权后点击重试。"
                }
            }
            statusHandler.postDelayed(timeout, 5_000L)
            Shell.cmd(ZygiskDeployer.statusScript()).submit { result ->
                statusHandler.removeCallbacks(timeout)
                if (statusRequestId != requestId) return@submit
                if (result.isSuccess) {
                    deployStatus = ZygiskDeployer.parseStatus(result.out)
                    rootCheckState = "ok"
                    rootCheckMessage = "状态检查完成。"
                } else {
                    rootCheckState = "error"
                    rootCheckMessage = "状态检查失败：${(result.out + result.err).joinToString("\n").ifBlank { "未知错误" }}"
                }
            }
        }

        val scanTargets: () -> Unit = {
            val requestId = ++statusRequestId
            rootCheckState = "loading"
            rootCheckMessage = null
            val timeout = Runnable {
                if (statusRequestId == requestId && rootCheckState == "loading") {
                    rootCheckState = "error"
                    rootCheckMessage = "微信用户扫描超时（5 秒）。请确认 KernelSU Root 已授权。"
                }
            }
            statusHandler.postDelayed(timeout, 5_000L)
            Shell.cmd(WeChatTargets.enumScript()).submit { result ->
                statusHandler.removeCallbacks(timeout)
                if (statusRequestId != requestId) return@submit
                if (result.isSuccess) {
                    val scan = WeChatTargets.parseScan(result.out)
                    val weChatUsers = scan.targets.filter { it.hasWeChat }.map { it.userId }.toSet()
                    targetScan = scan
                    selectedUserIds = selectedUserIds.intersect(weChatUsers)
                    rootCheckState = "ok"
                    rootCheckMessage = "微信用户扫描完成。"
                } else {
                    rootCheckState = "error"
                    rootCheckMessage = "微信用户扫描失败：${(result.out + result.err).joinToString("\n").ifBlank { "未知错误" }}"
                }
            }
        }

        var showDeployConfirm by remember { mutableStateOf(false) }
        var pendingRootAction by remember { mutableStateOf<String?>(null) }
        var deployMessage by remember { mutableStateOf<String?>(null) }

        val toggleTarget: (Int) -> Unit = { userId ->
            val newSet = if (userId in selectedUserIds) selectedUserIds - userId else selectedUserIds + userId
            selectedUserIds = newSet
            prefs.edit { putStringSet("target_user_ids", newSet.map { it.toString() }.toSet()) }
            if (xposedActive) {
                deployMessage = "已保存选择；Vector 作用域为包级，按用户隔离需 Zygisk 模式。"
            } else {
                Shell.cmd(WeChatTargets.syncScript(newSet, targetScan.targets)).submit { result ->
                    if (!result.isSuccess) shortcutError = "同步注入目标失败"
                }
            }
        }

        val installDeployer: () -> Unit = {
            Thread {
                val staged = ZygiskDeployer.stage(this@MainActivity)
                if (staged.isFailure) {
                    deployMessage = "解压内置组件失败: ${staged.exceptionOrNull()?.message}"
                } else {
                    Shell.cmd(ZygiskDeployer.deployScript(staged.getOrThrow())).submit { result ->
                        val text = (result.out + result.err).joinToString("\n").ifBlank { "完成" }
                        deployMessage = if (result.isSuccess) text else "安装失败: $text"
                        refreshRootStatus()
                    }
                }
            }.start()
        }

        var isLauncherIconEnabled by remember {
            mutableStateOf(
                ComponentName(
                    this,
                    "com.github.wekite.activity.MainActivityAlias"
                ).getEnabled(this)
            )
        }

        @Composable
        fun rememberActivationState(): ActivationState {
            val xposedService by HookStatus.xposedService.collectAsState()
            val isHookEnabled = remember(xposedService) {
                xposedService?.scope?.contains(PackageNames.WECHAT) == true
            }

            return remember(isHookEnabled, xposedService) {
                ActivationState(
                    isActivated = isHookEnabled,
                    title = if (isHookEnabled) "已激活" else "未激活",
                    desc = xposedService?.let {
                        "${it.frameworkName} ${it.frameworkVersion} " +
                                "(${it.frameworkVersionCode}), API ${it.apiVersion}"
                    } ?: "未检测到 Xposed 框架, 请确认已在管理器中启用模块并勾选微信",
                    color = if (isHookEnabled) Color(0xFF4CAF50) else Color(0xFFF44336)
                )
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = BuildConfig.TAG,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                            .copy(alpha = 0.9f)
                    ),
                    actions = {
                        IconButton(onClick = { showMenu = !showMenu }) {
                            Icon(
                                MaterialSymbols.OutlinedFilled.More_vert,
                                contentDescription = "Menu"
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("设置宿主包名") },
                                onClick = {
                                    showMenu = false
                                    showModifyHostPkgNameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("清除模块数据") },
                                onClick = {
                                    showMenu = false
                                    showConfirmDeleteModuleDataDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("反编译 BeanShell 快照") },
                                onClick = {
                                    showMenu = false
                                    resultLauncher.launch("*/*")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isLauncherIconEnabled) "隐藏桌面图标" else "显示桌面图标") },
                                onClick = {
                                    showMenu = false
                                    val componentName = ComponentName(
                                        this@MainActivity,
                                        "com.github.wekite.activity.MainActivityAlias"
                                    )
                                    val newState = !isLauncherIconEnabled
                                    componentName.setEnabled(this@MainActivity, newState)
                                    isLauncherIconEnabled = newState
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("关于") },
                                onClick = {
                                    showMenu = false
                                    showAboutDialog = true
                                }
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(top = 16.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // The activation card relies on the libxposed service, which is only
                // bound when the module ships the libxposed entry point (standard flavor).
                if (BuildConfig.HAS_LIBXPOSED_ENTRY) {
                    val activationState = rememberActivationState()
                    Card(
                        colors = CardDefaults.cardColors(containerColor = activationState.color),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (activationState.isActivated) MaterialSymbols.OutlinedFilled.Check_circle else MaterialSymbols.OutlinedFilled.Warning,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = activationState.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = activationState.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                MaterialSymbols.OutlinedFilled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("构建信息", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        InfoItem("构建提交哈希", BuildConfig.COMMIT_HASH)
                        Spacer(modifier = Modifier.height(8.dp))
                        InfoItem(
                            "构建提交时间",
                            formatEpoch(BuildConfig.BUILD_TIMESTAMP, true)
                        )
                    }
                }

                ElevatedCard(
                    onClick = {
                        if (!(Shell.isAppGrantedRoot() ?: false)) {
                            showNoRootDialog = true
                        } else {
                            val userId = androidUserId
                            val hostPkg = PackageNames.WECHAT
                            Shell.cmd(
                                "am force-stop --user $userId $hostPkg",
                                "am start --user $userId -n $hostPkg/${PackageNames.WECHAT}.ui.LauncherUI"
                            ).submit { result ->
                                if (result.isSuccess) {
                                    finishAndRemoveTask()
                                } else {
                                    shortcutError = (result.out + result.err)
                                        .joinToString("\n")
                                        .ifBlank { "无法启动微信 (包名: $hostPkg)" }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Open_in_new,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "打开微信",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "一键强行停止并启动微信",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                MaterialSymbols.OutlinedFilled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("目标微信", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (xposedActive) {
                            Text(
                                "当前由 ${xposedService?.frameworkName ?: "Xposed"} 按包作用域注入。主微信/分身微信的独立勾选仅用于 Zygisk 模式；Vector 本身不按用户区分。",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (!targetScan.rootGranted) {
                            Text("Root 状态未确认：不自动申请 Root；可在下方“注入组件”卡片点击“扫描微信用户”。", style = MaterialTheme.typography.bodySmall)
                        } else if (targetScan.userCount == 0) {
                            Text("Root 已授予，但未识别 Android 用户空间", style = MaterialTheme.typography.bodySmall)
                        } else if (targetScan.targets.none { it.hasWeChat }) {
                            Text("已识别 ${targetScan.userCount} 个用户，但未安装微信", style = MaterialTheme.typography.bodySmall)
                        } else {
                            targetScan.targets.filter { it.hasWeChat }.forEach { target ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { toggleTarget(target.userId) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = target.userId in selectedUserIds,
                                        onCheckedChange = { toggleTarget(target.userId) }
                                    )
                                    Text(
                                        WeChatTargets.labelFor(target.userId),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            Text(
                                "未勾选的微信不会被注入模块",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                MaterialSymbols.OutlinedFilled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("运行状态 / Root 高级（可选）", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (xposedActive) {
                            Text(
                                "当前由 ${xposedService?.frameworkName ?: "Xposed"} 激活（API ${xposedService?.apiVersion ?: "?"}）；作用域包含 ${PackageNames.WECHAT}。普通功能无需 Root。",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "安装本 APK → 在 Vector 启用模块 → 勾选微信作用域 → 重启微信即可生效。",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Text("未检测到 Xposed 框架服务；请在 Vector 中启用本模块并勾选微信作用域。", style = MaterialTheme.typography.bodySmall)
                        }
                        val st = deployStatus
                        if (st == null) {
                            Text("Root/Zygisk 状态未检查；不会自动申请 Root。", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text(
                                when {
                                    st.installed -> "本模块 Zygisk 组件：已安装 ${st.version.orEmpty()} (${st.versionCode.orEmpty()})"
                                    else -> "本模块 Zygisk 组件：未安装（Xposed 模式可不安装）"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                if (st.rootGranted) "KernelSU Root：已授权（uid 0）"
                                else "KernelSU Root：未授权；Root 状态检查不完整",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (st.updatePending) Text("检测到本项目未完成更新，可清理后重试")
                            if (st.disabled) Text("本模块 Zygisk 组件当前已禁用")
                            if (st.zygiskProvider != null) {
                                val state = buildString {
                                    append("检测到 Zygisk 提供者：").append(st.zygiskProvider)
                                    st.zygiskModuleId?.let { append("（").append(it).append("）") }
                                    if (st.zygiskEnabled) append("；模块已启用") else append("；模块未启用或含 disable/remove 标记")
                                    if (st.zygiskRunning) append("；守护进程运行中") else append("；未检测到守护进程")
                                }
                                Text(state, style = MaterialTheme.typography.bodySmall)
                            } else if (st.rootGranted) {
                                Text("未检测到 Zygisk 提供者；不会安装 Zygisk Next，也不会改动 Vector/bindhosts。", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { showDeployConfirm = true }) { Text("安装/更新本模块组件") }
                            TextButton(onClick = {
                                pendingRootAction = if (deployStatus?.disabled == true) "启用" else "禁用"
                            }) { Text(if (deployStatus?.disabled == true) "启用" else "禁用") }
                            TextButton(onClick = { pendingRootAction = "卸载" }) { Text("卸载") }
                            TextButton(onClick = { pendingRootAction = "清理残留" }) { Text("清理残留") }
                            TextButton(onClick = refreshRootStatus) { Text("检查状态") }
                            TextButton(onClick = scanTargets) { Text("扫描微信用户") }
                        }
                        if (rootCheckState == "loading") {
                            Text("正在检查…（5 秒超时，可点击重试）", style = MaterialTheme.typography.bodySmall)
                        }
                        rootCheckMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        deployMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }

                ElevatedCard(
                    onClick = {
                        val hostPkg =
                            prefs.getString("host_pkg_name", PackageNames.WECHAT)!!
                        try {
                            startActivity(com.github.wekite.utils.android.Intent {
                                setClassName(hostPkg, "${PackageNames.WECHAT}.ui.LauncherUI")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                putExtra(BuildConfig.TAG, "1")
                            })
                            isLaunchingWeChat = true
                        } catch (e: Exception) {
                            shortcutError = e.message
                                ?: "无法打开微信 (包名: $hostPkg)"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "打开模块设置",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "打开微信内的模块设置",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (showModifyHostPkgNameDialog) {
                    var pkgName by remember {
                        mutableStateOf(
                            prefs.getString(
                                "host_pkg_name",
                                PackageNames.WECHAT
                            )!!
                        )
                    }

                    AlertDialog(
                        onDismissRequest = { showModifyHostPkgNameDialog = false },
                        title = { Text("设置宿主包名") },
                        text = {
                            DefaultColumn {
                                Text("本选项控制模块应用首页三个快捷方式打开的目标微信包名, 适用于通过修改包名而非多用户实现多微信共存的用户")

                                TextField(
                                    label = { Text("宿主包名 (默认为 com.tencent.mm)") },
                                    value = pkgName,
                                    onValueChange = { pkgName = it }
                                )
                            }

                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showModifyHostPkgNameDialog = false
                            }) { Text("取消") }
                        },
                        confirmButton = {
                            Button(onClick = {
                                showModifyHostPkgNameDialog = false
                                prefs.edit {
                                    putString("host_pkg_name", pkgName)
                                }
                            }) { Text("确定") }
                        })
                }

                pendingRootAction?.let { action ->
                    AlertDialog(
                        onDismissRequest = { pendingRootAction = null },
                        title = { Text("确认${action}注入组件") },
                        text = {
                            Text(
                                when (action) {
                                    "卸载" -> "将停用本项目的 Root 注入并清理 Escareal 配置和缓存。重启后由 Root 管理器移除本项目，公开导出的文件保留。"
                                    "禁用" -> "将使用 Root 写入 /data/adb/modules/escareal_wechat/disable，重启微信后不再注入。"
                                    "清理残留" -> "仅清理本项目 modules_update/escareal_wechat 暂存目录；若主模块目录缺少有效 module.prop 也会删除，不触碰其他模块或微信数据。"
                                    else -> "将使用 Root 删除 /data/adb/modules/escareal_wechat/disable，重启微信后按目标白名单恢复注入。"
                                }
                            )
                        },
                        dismissButton = { TextButton(onClick = { pendingRootAction = null }) { Text("取消") } },
                        confirmButton = {
                            Button(onClick = {
                                pendingRootAction = null
                                val script = when (action) {
                                    "卸载" -> runCatching { ZygiskDeployer.uninstallScript(this@MainActivity) }
                                        .getOrElse {
                                            deployMessage = "无法读取 Escareal 卸载脚本。"
                                            return@Button
                                        }
                                    "禁用" -> ZygiskDeployer.disableScript()
                                    "清理残留" -> ZygiskDeployer.cleanupPartialScript()
                                    else -> ZygiskDeployer.enableScript()
                                }
                                Shell.cmd(script).submit { result ->
                                    deployMessage = (result.out + result.err).joinToString("\n")
                                    refreshRootStatus()
                                }
                            }) { Text("确认") }
                        }
                    )
                }

                if (showDeployConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDeployConfirm = false },
                        title = { Text("安装/更新注入组件") },
                        text = {
                            DefaultColumn {
                                Text("将使用 Root 把内置 Zygisk 模块写入以下路径。不会修改系统分区、其他模块或微信数据。更新会先备份旧模块，失败时自动回滚。")
                                Text("目标目录：/data/adb/modules/escareal_wechat（更新时先写入 modules_update）")
                                Text("Root 操作：cp -a / chown / chmod / 备份 / 失败回滚")
                                Text("文件清单：\n${ZygiskDeployer.filePlan()}")
                                Text("安装或更新后需重启手机生效。")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeployConfirm = false }) { Text("取消") }
                        },
                        confirmButton = {
                            Button(onClick = {
                                showDeployConfirm = false
                                installDeployer()
                            }) { Text("确认安装") }
                        }
                    )
                }

                if (showConfirmDeleteModuleDataDialog) {
                    AlertDialog(
                        onDismissRequest = { showConfirmDeleteModuleDataDialog = false },
                        title = { Text("恢复模块配置") },
                        text = { Text("请在微信内的 Escareal WeChat 设置清除本模块配置。微信无法打开时，请先在 KernelSU 管理器停用 Escareal WeChat，再重新启动微信。") },
                        confirmButton = {
                            Button(onClick = { showConfirmDeleteModuleDataDialog = false }) { Text("确定") }
                        }
                    )
                }

                if (showNoRootDialog) {
                    AlertDialog(
                        onDismissRequest = { showNoRootDialog = false },
                        title = { Text("未授予 Root 权限") },
                        text = { Text("请授予 Root 权限以执行此操作") },
                        confirmButton = {
                            Button(onClick = {
                                showNoRootDialog = false
                            }) { Text("确定") }
                        })
                }

                shortcutError?.let { error ->
                    AlertDialog(
                        onDismissRequest = { shortcutError = null },
                        title = { Text("操作失败") },
                        text = { Text(error) },
                        confirmButton = {
                            Button(onClick = {
                                shortcutError = null
                            }) { Text("确定") }
                        })
                }

                HorizontalDivider(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .alpha(0.1f),
                    color = MaterialTheme.colorScheme.onSurface
                )

            }

            if (showAboutDialog) {
                AlertDialog(
                    onDismissRequest = { showAboutDialog = false },
                    title = { Text(text = "关于") },
                    text = {
                        Column {
                            Text("${BuildConfig.TAG} 是一款基于 Xposed 框架的开源免费微信模块")
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("版本: ${BuildConfig.VERSION_NAME}")
                            Text("版本号: ${BuildConfig.VERSION_CODE}")
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showAboutDialog = false }) {
                            Text("确定")
                        }
                    },
                )
            }
        }
    }

    @Composable
    private fun InfoItem(label: String, value: String) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
