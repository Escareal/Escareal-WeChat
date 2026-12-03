package com.github.wekite.activity.settings


import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Account_circle
import com.composables.icons.materialsymbols.outlined.Block
import com.composables.icons.materialsymbols.outlined.Brightness_medium
import com.composables.icons.materialsymbols.outlined.Build_circle
import com.composables.icons.materialsymbols.outlined.Close
import com.composables.icons.materialsymbols.outlined.Colorize
import com.composables.icons.materialsymbols.outlined.Contrast
import com.composables.icons.materialsymbols.outlined.Delete_forever
import com.composables.icons.materialsymbols.outlined.Download
import com.composables.icons.materialsymbols.outlined.Frame_bug
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Label
import com.composables.icons.materialsymbols.outlined.License
import com.composables.icons.materialsymbols.outlined.Notifications
import com.composables.icons.materialsymbols.outlined.Palette
import com.composables.icons.materialsymbols.outlined.Search
import com.composables.icons.materialsymbols.outlined.Style
import com.composables.icons.materialsymbols.outlined.Sync
import com.composables.icons.materialsymbols.outlined.Upload
import com.composables.icons.materialsymbols.outlined.Wallpaper
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.tencent.mm.ui.LauncherUI
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.activity.MainActivity
import com.github.wekite.activity.TransparentActivity
import com.github.wekite.constants.Preferences
import com.github.wekite.dexkit.cache.DexCacheManager
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.features.api.update.GitHubReleaseClient
import com.github.wekite.features.api.update.UpdateChannel
import com.github.wekite.features.api.update.UpdateDownloader
import com.github.wekite.features.api.update.UpdateInfo
import com.github.wekite.features.api.update.UpdateInstaller
import com.github.wekite.features.items.chat.AntiMessageRecall
import com.github.wekite.features.items.chat.GroupKeywordAlerts
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.MiuixSmallTitle
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.AppColorSpec
import com.github.wekite.ui.utils.theme.AppPaletteStyle
import com.github.wekite.ui.utils.theme.AppThemeMode
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.WeLogger
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.android.showToastSuspend
import com.github.wekite.utils.formatEpoch
import com.github.wekite.utils.serialization.DefaultJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.ColorPicker
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

// ---------------------------------------------------------------------------
//  Page 2 — Settings
// ---------------------------------------------------------------------------

enum class SettingsSection(val title: String, val summary: String, val icon: ImageVector) {
    Recall("消息防撤回", "撤回提示及额外提醒", MaterialSymbols.Outlined.Sync),
    Friends("好友管理", "本机核对、标记和历史", MaterialSymbols.Outlined.Account_circle),
    Keywords("群聊关键词", "按群匹配和免打扰", MaterialSymbols.Outlined.Notifications),
    Appearance("外观与交互", "主题、颜色和玻璃模糊", MaterialSymbols.Outlined.Palette),
    Updates("版本更新", "检查渠道和校验安装包", MaterialSymbols.Outlined.Download),
    About("关于模块", "版本和开放源代码许可", MaterialSymbols.Outlined.License),
}

@Composable
fun SettingsPager(
    onOpenLicense: () -> Unit,
    section: SettingsSection? = null,
    onBack: (() -> Unit)? = null,
    onOpenSection: ((SettingsSection) -> Unit)? = null,
) {
    val context = LocalComponentActivity.current

    var showClearConfirm by remember { mutableStateOf(false) }
    var showResetAdapter by remember { mutableStateOf(false) }

    ClearConfigDialog(show = showClearConfirm, onDismiss = { showClearConfirm = false })
    ResetAdapterDialog(show = showResetAdapter, onDismiss = { showResetAdapter = false })
    val bottomInset = contentBottomInset(hasFloatingBar = section == null)

    MiuixListScaffold(
        title = section?.title ?: "设置",
        navigationIcon = onBack?.let { back -> { SettingsBackButton(onClick = back) } },
    ) {
        if (section == null) {
            // Account info & instance isolation cards — shown at top of Settings tab.
            item {
                Spacer(Modifier.height(12.dp))
                AccountGlassCard()
                InstanceSelectionCard()
            }

            if (onOpenSection != null) {
                item {
                    MiuixSmallTitle(text = "工具", modifier = Modifier.padding(top = 12.dp))
                    LiquidGlassCard {
                        PrefArrow(
                            title = SettingsSection.Friends.title,
                            summary = SettingsSection.Friends.summary,
                            icon = SettingsSection.Friends.icon,
                            onClick = { onOpenSection(SettingsSection.Friends) },
                        )
                    }
                }
            }
        }

        if (section != null) {
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PrefIcon(section.icon)
                    Text(section.summary, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
        }

        val feature = when (section) {
            SettingsSection.Recall -> AntiMessageRecall
            SettingsSection.Keywords -> GroupKeywordAlerts
            else -> null
        }
        if (feature != null) {
            item {
                LiquidGlassCard {
                    FeatureEntryRow(
                        item = feature,
                        checked = featureChecked(feature),
                        onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                    )
                }
            }
        }

        if (section == SettingsSection.Friends) {
            item { FriendStatusCard(context) }
        }

        if (section == null || section == SettingsSection.Appearance) {
            // 界面
            item {
                MiuixSmallTitle(text = "界面", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    ThemeSection()
                }
            }
        }

        if (section == null) {
            // 隐私授权
            item {
                MiuixSmallTitle(text = "数据访问保护", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    PrefSwitch(
                        key = Preferences.ALLOW_WECHAT_DB_ACCESS,
                        title = "允许微信数据库访问",
                        summary = "默认关闭。开启后部分增强功能会直接读取/修改当前微信用户的聊天、联系人或朋友圈数据库；仅作用于当前微信用户，不会上传。改动需重启微信生效。",
                        icon = MaterialSymbols.Outlined.Block,
                    )
                    GlassDivider()
                    PrefSwitch(
                        key = Preferences.ALLOW_CORE_MESSAGE_ACCESS,
                        title = "允许核心消息读取",
                        summary = "默认开启。供防撤回、关键词、自动缓存和群聊免打扰等功能读取当前微信用户的消息表；关闭后相关功能会停用。仅当前用户，不上传。",
                        icon = MaterialSymbols.Outlined.Block,
                        default = true,
                    )
                }
            }
        }

        if (section == null) {
            // 调试 (原「兼容」卡片已并入此处)
            item {
                MiuixSmallTitle(text = "调试", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    PrefSwitch(
                        key = Preferences.VERBOSE_LOG,
                        title = "详细日志",
                        summary = "仅用于本地故障定位；保持关闭以减少写盘",
                        icon = MaterialSymbols.Outlined.Frame_bug,
                    )
                    GlassDivider()
                    PrefSwitch(
                        key = Preferences.SHOW_STARTUP_TOAST,
                        title = "显示加载完成 Toast",
                        summary = "全部功能加载完成后显示 Toast 提示",
                        icon = MaterialSymbols.Outlined.Notifications,
                    )
                    GlassDivider()
                    PrefSwitch(
                        key = Preferences.NO_DEX_RESOLVE,
                        title = "禁用版本适配",
                        summary = "不弹出 DEX 查找对话框，未适配功能将不会被加载",
                        icon = MaterialSymbols.Outlined.Block,
                    )
                    GlassDivider()
                    PrefArrow(
                        title = "重置适配信息",
                        summary = "清除 DEX 缓存, 等待下次启动时重新适配",
                        icon = MaterialSymbols.Outlined.Build_circle,
                        onClick = { showResetAdapter = true },
                    )
                }
            }
        }

        if (section == null || section == SettingsSection.Updates) {
            // 更新
            item {
                MiuixSmallTitle(text = "更新", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    UpdateSection(context)
                }
            }
        }

        if (section == null) {
            // 配置
            item {
                MiuixSmallTitle(text = "配置", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    PrefArrow(
                        title = "导出配置",
                        summary = "将模块配置导出为 JSON",
                        icon = MaterialSymbols.Outlined.Upload,
                        onClick = { exportConfig(context) },
                    )
                    GlassDivider()
                    PrefArrow(
                        title = "导入配置",
                        summary = "从 JSON 导入模块配置; JSON 中的配置将会与现有配置合并, 覆盖所有已存在的配置",
                        icon = MaterialSymbols.Outlined.Download,
                        onClick = { importConfig(context) },
                    )
                    GlassDivider()
                    PrefArrow(
                        title = "清除配置",
                        summary = "清除全部模块配置 (警告: 此操作不可逆!)",
                        icon = MaterialSymbols.Outlined.Delete_forever,
                        onClick = { showClearConfirm = true },
                    )
                }
            }
        }

        if (section == null || section == SettingsSection.About) {
            // 关于
            item {
                MiuixSmallTitle(text = "关于", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    PrefArrow(
                        title = "版本",
                        summary = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.COMMIT_HASH}",
                        icon = MaterialSymbols.Outlined.Label,
                    )
                    GlassDivider()
                    PrefArrow(
                        title = "构建提交时间",
                        summary = formatEpoch(BuildConfig.BUILD_TIMESTAMP, true),
                        icon = MaterialSymbols.Outlined.Build_circle,
                    )
                    GlassDivider()
                    PrefArrow(
                        title = "开放源代码许可",
                        summary = "本项目使用的开放源代码库许可",
                        icon = MaterialSymbols.Outlined.License,
                        onClick = onOpenLicense,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(bottomInset)) }
    }
}

// ---------------------------------------------------------------------------
//  Update — public GitHub Releases only, no token, no author server
// ---------------------------------------------------------------------------

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object NoUpdate : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Downloading(val progress: Int, val paused: Boolean) : UpdateUiState
    data class Ready(val file: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

@Suppress("DEPRECATION")
private fun openModuleActivity(context: ComponentActivity, destination: String? = null) {
    val intent = Intent().setClassName(BuildConfig.APPLICATION_ID, MainActivity::class.java.name)
    destination?.let { intent.putExtra(it, true) }
    try {
        // A result request makes the caller identity available to MainActivity.
        context.startActivityForResult(intent, 0x4553)
    } catch (_: android.content.ActivityNotFoundException) {
        showToast(context, "当前系统用户下未安装 Escareal WeChat。")
    }
}

@Composable
internal fun UpdateSection(context: ComponentActivity) {
    if (context.packageName != BuildConfig.APPLICATION_ID) {
        BasicComponent(
            title = "检查更新",
            summary = "更新下载和安装验证由 Escareal WeChat 模块处理。",
            onClick = { openModuleActivity(context, EXTRA_SHOW_UPDATES) },
        )
        return
    }
    val scope = rememberCoroutineScope()
    var channel by remember {
        mutableStateOf(UpdateChannel.fromWire(WePrefs.getStringOrDef("update_channel", "stable")))
    }
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var downloader by remember { mutableStateOf<UpdateDownloader?>(null) }
    var autoCheck by remember { mutableStateOf(WePrefs.getBoolOrDef("update_check_on_open", false)) }

    val check: () -> Unit = {
        if (state !is UpdateUiState.Checking && downloader == null) {
            state = UpdateUiState.Checking
            WePrefs.putLong("update_last_check_${channel.wireName}", System.currentTimeMillis())
            scope.launch {
                state = try {
                    val info = GitHubReleaseClient.findLatest(channel, BuildConfig.VERSION_CODE)
                    if (info == null) UpdateUiState.NoUpdate else UpdateUiState.Available(info)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    UpdateUiState.Error(error.message ?: "检查更新失败")
                }
            }
        }
    }

    LaunchedEffect(channel, autoCheck) {
        val now = System.currentTimeMillis()
        val previous = WePrefs.getLongOrDef("update_last_check_${channel.wireName}", 0L)
        if (autoCheck && previous <= now && now - previous >= 24 * 60 * 60 * 1000L) check()
    }

    SwitchPreference(
        title = "打开更新页时检查",
        summary = "默认关闭；各渠道每 24 小时最多自动检查一次。",
        checked = autoCheck,
        onCheckedChange = {
            autoCheck = it
            WePrefs.putBool("update_check_on_open", it)
        },
    )

    val download: (UpdateInfo) -> Unit = { info ->
        val d = UpdateDownloader(context)
        downloader = d
        state = UpdateUiState.Downloading(0, false)
        scope.launch {
            try {
                var lastProgress = -1
                val file = d.download(info) { done, total ->
                    val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                    if (percent == lastProgress) return@download
                    lastProgress = percent
                    context.runOnUiThread {
                        if (downloader === d) {
                            val paused = (state as? UpdateUiState.Downloading)?.paused == true
                            state = UpdateUiState.Downloading(percent, paused)
                        }
                    }
                }
                state = UpdateUiState.Ready(file)
            } catch (e: CancellationException) {
                if (downloader === d) state = UpdateUiState.Idle
                throw e
            } catch (e: Exception) {
                if (downloader === d) state = UpdateUiState.Error(e.message ?: "下载失败")
            } finally {
                if (downloader === d) downloader = null
            }
        }
    }

    EnumDropdown(
        title = "更新渠道",
        entries = UpdateChannel.entries,
        selected = channel,
        labelOf = { it.displayName },
        summary = "稳定版只接收 Stable；测试版接收 Beta。GitHub Releases 为唯一更新源。",
        icon = MaterialSymbols.Outlined.Sync,
        onSelected = {
            if (state !is UpdateUiState.Checking && downloader == null) {
                channel = it
                WePrefs.putString("update_channel", it.wireName)
                state = UpdateUiState.Idle
            }
        },
    )

    BasicComponent(
        title = "当前版本",
        summary = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        startAction = { PrefIcon(MaterialSymbols.Outlined.Label) },
    )

    when (val s = state) {
        UpdateUiState.Idle -> BasicComponent(
            title = "更新状态",
            summary = "检查当前渠道的 GitHub Releases。下载与安装须主动确认。",
        )
        UpdateUiState.Checking -> BasicComponent(
            title = "更新状态",
            summary = "正在读取 GitHub Releases…",
        )
        UpdateUiState.NoUpdate -> BasicComponent(
            title = "更新状态",
            summary = "当前已是最新版本，或该渠道没有更高版本。",
        )
        is UpdateUiState.Available -> {
            BasicComponent(
                title = "发现新版本 ${s.info.manifest.versionName}",
                summary = buildString {
                    append(s.info.manifest.publishedAt.ifBlank { "发布时间未知" })
                    append("\n")
                    append(s.info.manifest.releaseNotes.ifBlank { "无更新日志" })
                },
                startAction = { PrefIcon(MaterialSymbols.Outlined.Download) },
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                TextButton(
                    text = "下载并校验",
                    onClick = { download(s.info) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
        is UpdateUiState.Downloading -> {
            BasicComponent(
                title = if (s.paused) "下载已暂停 ${s.progress}%" else "正在下载 ${s.progress}%",
                summary = "下载完成后会校验 SHA-256 和 APK 签名证书。",
                startAction = { PrefIcon(MaterialSymbols.Outlined.Download) },
            )
            val fraction = (s.progress.coerceIn(0, 100)) / 100f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.primary),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = if (s.paused) "继续" else "暂停",
                    onClick = {
                        val d = downloader
                        if (s.paused) {
                            d?.resume()
                            state = UpdateUiState.Downloading(s.progress, false)
                        } else {
                            d?.pause()
                            state = UpdateUiState.Downloading(s.progress, true)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "取消",
                    onClick = {
                        downloader?.cancel()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        is UpdateUiState.Ready -> {
            BasicComponent(
                title = "APK 已校验",
                summary = "文件已核对 SHA-256 和签名。若系统要求安装授权，请授权后返回此页，再打开安装器确认。",
                startAction = { PrefIcon(MaterialSymbols.Outlined.Build_circle) },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                TextButton(
                    text = "打开系统安装器",
                    onClick = {
                        try {
                            UpdateInstaller.install(context, s.file)
                        } catch (e: Exception) {
                            state = UpdateUiState.Error(e.message ?: "无法打开安装器")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
        is UpdateUiState.Error -> {
            BasicComponent(
                title = "更新失败",
                summary = s.message,
                startAction = { PrefIcon(MaterialSymbols.Outlined.Close) },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                TextButton(
                    text = "重试检查",
                    onClick = check,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }

    val phase = when (state) {
        UpdateUiState.Idle -> SettingsUiLogic.UpdatePhase.IDLE
        UpdateUiState.Checking -> SettingsUiLogic.UpdatePhase.CHECKING
        UpdateUiState.NoUpdate -> SettingsUiLogic.UpdatePhase.NO_UPDATE
        is UpdateUiState.Available -> SettingsUiLogic.UpdatePhase.AVAILABLE
        is UpdateUiState.Downloading -> SettingsUiLogic.UpdatePhase.DOWNLOADING
        is UpdateUiState.Ready -> SettingsUiLogic.UpdatePhase.READY
        is UpdateUiState.Error -> SettingsUiLogic.UpdatePhase.ERROR
    }
    val checkButton = SettingsUiLogic.updateCheckButtonSpec(phase)
    if (checkButton.visible) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            TextButton(
                text = checkButton.label,
                enabled = checkButton.enabled,
                onClick = check,
                modifier = Modifier.weight(1f),
                colors = if (phase == SettingsUiLogic.UpdatePhase.IDLE || phase == SettingsUiLogic.UpdatePhase.NO_UPDATE) {
                    ButtonDefaults.textButtonColorsPrimary()
                } else {
                    ButtonDefaults.textButtonColors()
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------
//  Profile card — account info at the top of the Settings tab
// ---------------------------------------------------------------------------

/** A miuix dropdown bound to an enum's entries. */
@Composable
private fun <T> EnumDropdown(
    title: String,
    entries: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelected: (T) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    WindowDropdownPreference(
        title = title,
        summary = summary,
        items = entries.map(labelOf),
        selectedIndex = entries.indexOf(selected).coerceAtLeast(0),
        enabled = enabled,
        startAction = icon?.let { { PrefIcon(it) } },
        onSelectedIndexChange = { onSelected(entries[it]) },
    )
}

@Composable
private fun ThemeSection() {
    EnumDropdown(
        title = "主题模式",
        entries = AppThemeMode.entries,
        selected = ThemeSettings.themeMode,
        labelOf = { it.displayName },
        onSelected = { ThemeSettings.updateThemeMode(it) },
        icon = MaterialSymbols.Outlined.Brightness_medium,
    )

    var customColor by remember { mutableStateOf(ThemeSettings.customColor) }
    SwitchPreference(
        title = "自定义颜色",
        summary = "使用调色板样式生成配色, 而非 Miuix 默认蓝",
        startAction = { PrefIcon(MaterialSymbols.Outlined.Palette) },
        checked = customColor,
        onCheckedChange = {
            customColor = it
            ThemeSettings.updateCustomColor(it)
        },
    )

    var showColorPicker by remember { mutableStateOf(false) }
    SeedColorPickerDialog(show = showColorPicker, onDismiss = { showColorPicker = false })

    AnimatedVisibility(visible = customColor) {
        Column {
            var dynamicWallpaper by remember { mutableStateOf(ThemeSettings.dynamicWallpaper) }
            SwitchPreference(
                title = "动态壁纸取色",
                summary = "使用系统壁纸的强调色作为种子\n需系统 Android SDK >= 31",
                startAction = { PrefIcon(MaterialSymbols.Outlined.Wallpaper) },
                checked = dynamicWallpaper,
                onCheckedChange = {
                    dynamicWallpaper = it
                    ThemeSettings.updateDynamicWallpaper(it)
                },
            )
            AnimatedVisibility(visible = !dynamicWallpaper) {
                BasicComponent(
                    title = "种子颜色",
                    summary = "点击选择配色的种子颜色",
                    startAction = { PrefIcon(MaterialSymbols.Outlined.Colorize) },
                    onClick = { showColorPicker = true },
                    endActions = {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(ThemeSettings.seedColor)),
                        )
                    },
                )
            }
            EnumDropdown(
                title = "调色板样式",
                entries = AppPaletteStyle.entries,
                selected = ThemeSettings.paletteStyle,
                labelOf = { it.displayName },
                onSelected = {
                    ThemeSettings.updatePaletteStyle(it)
                    // Keep the stored spec valid for the new style.
                    if (!it.supportsSpec2025 && ThemeSettings.colorSpec == AppColorSpec.SPEC_2025) {
                        ThemeSettings.updateColorSpec(AppColorSpec.SPEC_2021)
                    }
                },
                icon = MaterialSymbols.Outlined.Style,
            )
            val spec2025Supported = ThemeSettings.paletteStyle.supportsSpec2025
            EnumDropdown(
                title = "颜色规格",
                entries = if (spec2025Supported) AppColorSpec.entries else listOf(AppColorSpec.SPEC_2021),
                selected = ThemeSettings.effectiveColorSpec,
                labelOf = { it.displayName },
                onSelected = { ThemeSettings.updateColorSpec(it) },
                enabled = spec2025Supported,
                summary = if (!spec2025Supported) "当前调色板样式仅支持 Material 3 (2021)" else null,
                icon = MaterialSymbols.Outlined.Contrast,
            )

            var applyToWechat by remember { mutableStateOf(ThemeSettings.applyToWechat) }
            SwitchPreference(
                title = "同时对微信生效",
                summary = "将自定义配色应用到微信本身",
                startAction = { PrefIcon(MaterialSymbols.Outlined.Sync) },
                checked = applyToWechat,
                onCheckedChange = {
                    applyToWechat = it
                    ThemeSettings.updateApplyToWechat(it)
                    CoroutineScope(Dispatchers.Main).launch { showToastSuspend("重启微信生效") }
                },
            )
        }
    }
}

/** miuix color-picker dialog for the custom seed color; commits to ThemeSettings on confirm. */
@Composable
private fun SeedColorPickerDialog(show: Boolean, onDismiss: () -> Unit) {
    var picked by remember(show) { mutableStateOf(Color(ThemeSettings.seedColor)) }

    WindowDialog(show = show, title = "自定义颜色", onDismissRequest = onDismiss) {
        Column {
            ColorPicker(
                color = picked,
                onColorChanged = { picked = it },
            )
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "重置",
                    onClick = { picked = Color(ThemeSettings.DEFAULT_SEED_COLOR) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = "确定",
                    onClick = {
                        ThemeSettings.updateSeedColor(picked.toArgb())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Preference helper composables
// ---------------------------------------------------------------------------

@Composable
private fun PrefSwitch(
    key: String,
    title: String,
    summary: String,
    icon: ImageVector,
    default: Boolean = false,
) {
    // Keyed on shared preference revision so config import/clear immediately refreshes persisted values.
    val revision = SettingsFeatureToggleBus.revision
    var checked by remember(key, default, revision) { mutableStateOf(WePrefs.getBoolOrDef(key, default)) }
    SwitchPreference(
        title = title,
        summary = summary,
        startAction = { PrefIcon(icon) },
        checked = checked,
        onCheckedChange = {
            checked = it
            WePrefs.putBool(key, it)
        },
    )
}

@Composable
private fun PrefArrow(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    if (onClick == null) {
        // Informational row: no trailing arrow, no ripple.
        BasicComponent(
            title = title,
            summary = summary,
            startAction = icon?.let { { PrefIcon(it) } },
        )
    } else {
        ArrowPreference(
            title = title,
            summary = summary,
            startAction = icon?.let { { PrefIcon(it) } },
            onClick = onClick,
        )
    }
}

@Composable
private fun PrefIcon(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.padding(end = 6.dp),
        tint = MiuixTheme.colorScheme.onBackground,
    )
}
// ---------------------------------------------------------------------------
//  Config import / export / clear
// ---------------------------------------------------------------------------

private fun isRetiredAiPreference(key: String): Boolean =
    key.startsWith("ai_chat_") || key.startsWith("ai_sum_") ||
        key == "wekite_ai_analyze" || key == "wekite_ai_auto" || key == "wekite_ai_group_all"

// Never let a config file silently grant direct database access.
private fun isImportForbiddenPreference(key: String): Boolean =
    isRetiredAiPreference(key) ||
        key == Preferences.ALLOW_WECHAT_DB_ACCESS ||
        key == Preferences.ALLOW_CORE_MESSAGE_ACCESS

private fun exportConfig(context: Context) {
    TransparentActivity.launch(context) {
        val exportLauncher = registerForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri == null) {
                finish()
                return@registerForActivityResult
            }
            lifecycleScope.launch(Dispatchers.IO) {
                val exportJson = run {
                    val map = WePrefs.default.getAll()
                    val jsonObject = buildJsonObject {
                        for ((key, value) in map) {
                            if (isImportForbiddenPreference(key)) continue
                            when (value) {
                                is Boolean -> put(key, value)
                                is Int -> put(key, value)
                                is Long -> put(key, value)
                                is Float -> put(key, value)
                                is Double -> put(key, value)
                                is String -> put(key, value)
                                is Set<*> -> put(key, buildJsonArray {
                                    @Suppress("UNCHECKED_CAST")
                                    (value as Set<String>).forEach { add(it) }
                                })

                                null -> put(key, JsonNull)
                            }
                        }
                    }
                    DefaultJson.encodeToString(jsonObject)
                }
                runCatching {
                    HostInfo.application.contentResolver.openOutputStream(uri, "w")!!.use { fos ->
                        fos.writer().use { it.write(exportJson) }
                    }
                }.onFailure {
                    showToastSuspend("导出失败，请检查存储权限后重试")
                    WeLogger.e("WePrefs", "failed to export", it)
                }.onSuccess { showToastSuspend("配置已导出") }
                withContext(Dispatchers.Main) { finish() }
            }
        }
        exportLauncher.launch("wekite_prefs_backup.json")
    }
}

private fun importConfig(context: Context) {
    TransparentActivity.launch(context) {
        val importLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri == null) {
                finish()
                return@registerForActivityResult
            }
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching {
                    val jsonString = LauncherUI.getInstance()!!.contentResolver.openInputStream(uri)?.use { fis ->
                        fis.reader().readText()
                    } ?: return@launch
                    val jsonObject = DefaultJson.parseToJsonElement(jsonString).jsonObject
                    for ((key, element) in jsonObject) {
                if (isImportForbiddenPreference(key)) continue
                        when (element) {
                            is JsonNull -> WePrefs.default.remove(key)
                            is JsonPrimitive -> when {
                                element.isString -> WePrefs.default.putString(key, element.content)
                                element.booleanOrNull != null && (element.content == "true" || element.content == "false") ->
                                    WePrefs.putBool(key, element.boolean)

                                element.longOrNull != null && element.intOrNull == null ->
                                    WePrefs.putLong(key, element.long)

                                element.intOrNull != null -> WePrefs.putInt(key, element.int)
                                element.floatOrNull != null -> WePrefs.putFloat(key, element.float)
                            }

                            is JsonArray -> WePrefs.default.putStringSet(
                                key,
                                element.mapTo(HashSet()) { it.jsonPrimitive.content }
                            )

                            else -> Unit
                        }
                    }
                }.onFailure {
                    showToastSuspend("导入失败，请确认文件为有效 JSON 配置")
                    WeLogger.e("WePrefs", "failed to import", it)
                }.onSuccess {
                    withContext(Dispatchers.Main) { SettingsFeatureToggleBus.notifyChanged() }
                    showToastSuspend("配置已导入，部分配置需重启微信生效")
                }
                withContext(Dispatchers.Main) { finish() }
            }
        }
        importLauncher.launch(arrayOf("application/json"))
    }
}

// ---------------------------------------------------------------------------
//  Dialogs (miuix WindowDialog)
// ---------------------------------------------------------------------------

@Composable
private fun ClearConfigDialog(show: Boolean, onDismiss: () -> Unit) {
    MiuixConfirmDialog(
        show = show,
        title = "清除全部模块配置",
        message = "将清空当前微信实例的所有偏好设置与功能开关，此操作不可恢复。清除后部分配置需重启微信生效。",
        confirmText = "清除全部配置",
        isDestructive = true,
        onDismiss = onDismiss,
        onConfirm = {
            onDismiss()
            CoroutineScope(Dispatchers.IO).launch {
                showToastSuspend("正在清除…")
                WePrefs.default.clear()
                withContext(Dispatchers.Main) { SettingsFeatureToggleBus.notifyChanged() }
                showToastSuspend("配置已清除，部分配置需重启微信生效")
            }
        },
    )
}

@Composable
private fun ResetAdapterDialog(show: Boolean, onDismiss: () -> Unit) {
    MiuixConfirmDialog(
        show = show,
        title = "重置 DEX 适配缓存",
        message = "将删除全部 DEX 适配缓存，下次重启微信时会重新执行版本适配。",
        confirmText = "重置适配缓存",
        isDestructive = true,
        onDismiss = onDismiss,
        onConfirm = {
            onDismiss()
            CoroutineScope(Dispatchers.IO).launch {
                showToastSuspend("正在清除…")
                val ok = DexCacheManager.clearAllCache()
                showToastSuspend(if (ok) "适配缓存已清除，重启微信后重新适配" else "清除失败，请检查 Root 权限后重试")
            }
        },
    )
}

@Composable
private fun MiuixConfirmDialog(
    show: Boolean,
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    dismissText: String = "取消",
    isDestructive: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    WindowDialog(show = show, title = title, onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isDestructive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.error.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.error,
                    )
                    Text(
                        text = "不可逆操作，请确认后再继续",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.error,
                    )
                }
            }
            Text(text = message, lineHeight = 20.sp)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(text = dismissText, onClick = onDismiss, modifier = Modifier.weight(1f))
                TextButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

/** Single-button (dismiss only) miuix dialog. */
// ---------------------------------------------------------------------------
//  Open-source license screen
// ---------------------------------------------------------------------------

@Composable
fun LicenseScreen(onBack: () -> Unit) {
    val resources = LocalResources.current
    val bottomInset = contentBottomInset(hasFloatingBar = false)
    val libraries = remember(resources) {
        val json = resources.openRawResource(R.raw.aboutlibraries)
            .bufferedReader()
            .use { it.readText() }
        Libs.Builder().withJson(json).build().libraries
    }

    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    val filtered = remember(query, libraries) {
        if (query.isBlank()) libraries
        else libraries.filter { lib ->
            lib.name.contains(query, ignoreCase = true) ||
                    lib.developers.any { it.name?.contains(query, ignoreCase = true) == true } ||
                    lib.description?.contains(query, ignoreCase = true) == true
        }
    }

    MiuixListScaffold(
        title = "开放源代码库",
        navigationIcon = { SettingsBackButton(onClick = onBack) },
    ) {
        item {
            TextField(
                state = queryState,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth(),
                label = "搜索库",
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { queryState.clearText() }) {
                            Icon(
                                imageVector = MaterialSymbols.Outlined.Close,
                                contentDescription = "清除",
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                },
            )
        }

        item {
            MiuixSmallTitle(
                text = if (query.isBlank()) "${libraries.size} 个库" else "${filtered.size}/${libraries.size} 个库",
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateGlassCard(
                    icon = MaterialSymbols.Outlined.Search,
                    title = "未找到与「${query.trim()}」匹配的开源库",
                    subtitle = "尝试更换关键词，或清除搜索查看全部依赖许可。",
                    actionLabel = "清除搜索",
                    onAction = { queryState.clearText() },
                )
            }
        } else {
            items(filtered, key = { it.uniqueId }) { library ->
                LibraryRow(library, modifier = Modifier.padding(top = 12.dp))
            }
        }

        item { Spacer(Modifier.height(bottomInset)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryRow(library: Library, modifier: Modifier = Modifier) {
    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = library.name,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                library.artifactVersion?.let { version ->
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = version,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            val author = library.developers.firstOrNull()?.name ?: library.organization?.name
            if (!author.isNullOrBlank()) {
                Text(
                    text = author,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            library.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                    text = desc,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (library.licenses.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    library.licenses.forEach { license ->
                        Text(
                            text = license.name,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
