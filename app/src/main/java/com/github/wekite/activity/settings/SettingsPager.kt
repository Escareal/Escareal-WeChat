package com.github.wekite.activity.settings


import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Block
import com.composables.icons.materialsymbols.outlined.Brightness_medium
import com.composables.icons.materialsymbols.outlined.Build_circle
import com.composables.icons.materialsymbols.outlined.Close
import com.composables.icons.materialsymbols.outlined.Colorize
import com.composables.icons.materialsymbols.outlined.Contrast
import com.composables.icons.materialsymbols.outlined.Delete_forever
import com.composables.icons.materialsymbols.outlined.Frame_bug
import com.composables.icons.materialsymbols.outlined.Group
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Label
import com.composables.icons.materialsymbols.outlined.License
import com.composables.icons.materialsymbols.outlined.Notifications
import com.composables.icons.materialsymbols.outlined.Palette
import com.composables.icons.materialsymbols.outlined.Search
import com.composables.icons.materialsymbols.outlined.Style
import com.composables.icons.materialsymbols.outlined.Sync
import com.composables.icons.materialsymbols.outlined.Wallpaper
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import android.content.Intent
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.activity.UpdateActivity
import com.github.wekite.constants.Preferences
import com.github.wekite.dexkit.cache.DexCacheManager
import com.github.wekite.features.api.update.GitHubReleaseClient
import com.github.wekite.features.api.update.UpdateChannel
import com.github.wekite.features.api.update.UpdateDownloader
import com.github.wekite.features.api.update.UpdateInfo
import com.github.wekite.features.api.update.UpdateInstaller
import com.github.wekite.features.items.chat.AntiMessageRecall
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.MiuixSmallTitle
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.AppColorSpec
import com.github.wekite.ui.utils.theme.AppPaletteStyle
import com.github.wekite.ui.utils.theme.AppThemeMode
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.android.showToastSuspend
import com.github.wekite.utils.formatEpoch
import com.github.wekite.utils.restartHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    Appearance("外观与交互", "主题、颜色和玻璃模糊", MaterialSymbols.Outlined.Palette),
    About("关于模块", "版本更新、QQ群与开放源代码许可", MaterialSymbols.Outlined.License),
}

@Composable
fun SettingsPager(
    onOpenLicense: () -> Unit,
    section: SettingsSection? = null,
    onBack: (() -> Unit)? = null,
    onOpenSection: ((SettingsSection) -> Unit)? = null,
) {
    val context = LocalComponentActivity.current

    var showClearAndResetConfirm by remember { mutableStateOf(false) }
    var restartAfterClearDexOk by remember { mutableStateOf<Boolean?>(null) }

    ClearAndResetDialog(
        show = showClearAndResetConfirm,
        onDismiss = { showClearAndResetConfirm = false },
        onCleared = { dexOk -> restartAfterClearDexOk = dexOk },
    )
    RestartWeChatPromptDialog(
        show = restartAfterClearDexOk != null,
        dexCleared = restartAfterClearDexOk == true,
        onDismiss = { restartAfterClearDexOk = null },
    )
    val bottomInset = contentBottomInset(hasFloatingBar = section == null)

    MiuixListScaffold(
        title = section?.title ?: "设置",
        navigationIcon = onBack?.let { back -> { SettingsBackButton(onClick = back) } },
    ) {
        if (section == null) {
            // Current account card shown at top of Settings tab.
            item {
                Spacer(Modifier.height(12.dp))
                AccountGlassCard()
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
                        summary = "默认关闭。开启后部分高级功能可直接读取/修改当前微信用户的数据库；仅本地生效，改动需重启微信。",
                        icon = MaterialSymbols.Outlined.Block,
                    )
                    GlassDivider()
                    PrefSwitch(
                        key = Preferences.ALLOW_CORE_MESSAGE_ACCESS,
                        title = "允许核心消息读取",
                        summary = "默认开启。供防撤回、朋友圈防撤回和群聊免打扰等功能读取当前微信用户消息；仅本地生效。",
                        icon = MaterialSymbols.Outlined.Block,
                        default = true,
                    )
                }
            }
        }

        if (section == null) {
            // 调试与重置
            item {
                MiuixSmallTitle(text = "调试与重置", modifier = Modifier.padding(top = 12.dp))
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
                        title = "清除配置并重置适配",
                        summary = "一键清空模块配置和 DEX 适配缓存，完成后可一键重启微信",
                        icon = MaterialSymbols.Outlined.Delete_forever,
                        onClick = { showClearAndResetConfirm = true },
                    )
                }
            }
        }

        if (section == null || section == SettingsSection.About) {
            // 关于 (版本与检查更新合并为一行 + 官方 QQ 群 + 开源许可)
            item {
                MiuixSmallTitle(text = "关于", modifier = Modifier.padding(top = 12.dp))
                LiquidGlassCard {
                    MergedVersionUpdateRow(context)
                    GlassDivider()
                    PrefArrow(
                        title = "官方交流 QQ 群",
                        summary = "${FeatureUiMetadata.OFFICIAL_QQ_GROUP}（点击复制群号）",
                        icon = MaterialSymbols.Outlined.Group,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText("Escareal QQ Group", FeatureUiMetadata.OFFICIAL_QQ_GROUP),
                            )
                            showToast(context, "已复制官方 QQ 群号：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}")
                        },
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
                        summary = "本项目使用的第三方开源库与许可协议",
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
//  Merged Version + In-Place GitHub Releases Update (no separate page/toggles)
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

@Composable
private fun MergedVersionUpdateRow(context: ComponentActivity) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var downloader by remember { mutableStateOf<UpdateDownloader?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    val checkUpdate: () -> Unit = {
        if (state !is UpdateUiState.Checking && downloader == null) {
            state = UpdateUiState.Checking
            showUpdateDialog = true
            scope.launch {
                val next = try {
                    val info = GitHubReleaseClient.findLatest(UpdateChannel.STABLE, BuildConfig.VERSION_CODE, context)
                    if (info == null) UpdateUiState.NoUpdate else UpdateUiState.Available(info)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    UpdateUiState.Error(error.message ?: "检查更新失败，请检查网络后重试")
                }
                state = next
                when (next) {
                    is UpdateUiState.Available -> showUpdateDialog = true
                    UpdateUiState.NoUpdate -> {
                        showUpdateDialog = false
                        showToast(context, "当前已是最新版本 (${BuildConfig.VERSION_NAME})")
                    }
                    is UpdateUiState.Error -> showUpdateDialog = true
                    else -> Unit
                }
            }
        }
    }

    val startDownload: (UpdateInfo) -> Unit = { info ->
        if (context.packageName != BuildConfig.APPLICATION_ID) {
            runCatching {
                val intent = Intent().apply {
                    setClassName(BuildConfig.APPLICATION_ID, UpdateActivity::class.java.name)
                    putExtra(UpdateActivity.EXTRA_MANIFEST_JSON, info.manifest.toJsonString())
                    putExtra(UpdateActivity.EXTRA_MIRROR_PREFIX, info.mirrorPrefix)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                showUpdateDialog = false
                context.startActivity(intent)
            }.onFailure { err ->
                state = UpdateUiState.Error(err.message ?: "无法拉起 Escareal 更新程序，请确认模块已安装")
                showUpdateDialog = true
            }
        } else {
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
    }

    val statusSuffix = when (val s = state) {
        UpdateUiState.Idle -> "点击检查 GitHub 更新"
        UpdateUiState.Checking -> "正在检查更新…"
        UpdateUiState.NoUpdate -> "已是最新版本"
        is UpdateUiState.Available -> "发现新版本 ${s.info.manifest.versionName} · 点击更新"
        is UpdateUiState.Downloading -> "正在下载 ${s.progress}%"
        is UpdateUiState.Ready -> "安装包已校验 · 点击安装"
        is UpdateUiState.Error -> "检查失败，点击重试"
    }

    PrefArrow(
        title = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        summary = "${BuildConfig.COMMIT_HASH} · $statusSuffix",
        icon = MaterialSymbols.Outlined.Label,
        onClick = {
            when (state) {
                is UpdateUiState.Available,
                is UpdateUiState.Downloading,
                is UpdateUiState.Ready -> showUpdateDialog = true
                else -> checkUpdate()
            }
        },
    )

    WindowDialog(
        show = showUpdateDialog && (state is UpdateUiState.Checking || state is UpdateUiState.Available || state is UpdateUiState.Downloading || state is UpdateUiState.Ready || state is UpdateUiState.Error),
        title = "GitHub 版本更新",
        onDismissRequest = { if (state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking) showUpdateDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (val s = state) {
                UpdateUiState.Checking -> {
                    Text(
                        text = "正在检查更新（直连超时将自动切换国内加速线路）…",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                is UpdateUiState.Available -> {
                    Text(
                        text = "新版本：${s.info.manifest.versionName}（${s.info.manifest.publishedAt.ifBlank { "最新发行版" }}）",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = s.info.manifest.releaseNotes.ifBlank { "修复已知问题并优化体验。" },
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = "稍后",
                            onClick = { showUpdateDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "下载并校验",
                            onClick = { startDownload(s.info) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
                is UpdateUiState.Downloading -> {
                    Text(text = if (s.paused) "下载已暂停 ${s.progress}%" else "正在从 GitHub 下载 ${s.progress}%")
                    val fraction = s.progress.coerceIn(0, 100) / 100f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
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
                        modifier = Modifier.fillMaxWidth(),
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
                                showUpdateDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is UpdateUiState.Ready -> {
                    Text(text = "安装包已通过 SHA-256 与签名校验，可立即安装。")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = "稍后",
                            onClick = { showUpdateDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "立即安装",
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
                    Text(text = s.message, color = MiuixTheme.colorScheme.error)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = "关闭",
                            onClick = { showUpdateDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "重试",
                            onClick = checkUpdate,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
                else -> Unit
            }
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
//  Dialogs (miuix WindowDialog)
// ---------------------------------------------------------------------------

@Composable
private fun ClearAndResetDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onCleared: (Boolean) -> Unit,
) {
    MiuixConfirmDialog(
        show = show,
        title = "清除配置并重置适配",
        message = "将同时清空当前微信实例的全部模块配置与 DEX 适配缓存，恢复到初始状态。清除完成后可一键重启微信使其生效。",
        confirmText = "确认清除",
        isDestructive = true,
        onDismiss = onDismiss,
        onConfirm = {
            onDismiss()
            CoroutineScope(Dispatchers.IO).launch {
                showToastSuspend("正在清除配置与适配缓存…")
                WePrefs.default.clear()
                val dexOk = DexCacheManager.clearAllCache()
                withContext(Dispatchers.Main) {
                    SettingsFeatureToggleBus.notifyChanged()
                    onCleared(dexOk)
                }
            }
        },
    )
}

@Composable
private fun RestartWeChatPromptDialog(
    show: Boolean,
    dexCleared: Boolean,
    onDismiss: () -> Unit,
) {
    MiuixConfirmDialog(
        show = show,
        title = if (dexCleared) "清除完成，是否立即重启微信？" else "配置已清除（适配缓存清理失败）",
        message = if (dexCleared) {
            "模块配置与 DEX 适配缓存已全部清空。点击「立即重启微信」会自动重启宿主并重新加载。"
        } else {
            "模块配置已清空，但 DEX 适配缓存清除失败（请检查存储/Root 权限）。仍可立即重启微信应用配置。"
        },
        confirmText = "立即重启微信",
        dismissText = "稍后手动重启",
        isDestructive = false,
        onDismiss = onDismiss,
        onConfirm = {
            onDismiss()
            runCatching { restartHost() }
                .onFailure { showToast("自动重启失败，请手动划掉微信后重新打开") }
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
