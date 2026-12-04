package com.github.wekite.activity.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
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
import com.composables.icons.materialsymbols.outlined.Build_circle
import com.composables.icons.materialsymbols.outlined.Colorize
import com.composables.icons.materialsymbols.outlined.Contrast
import com.composables.icons.materialsymbols.outlined.Delete_forever
import com.composables.icons.materialsymbols.outlined.Frame_bug
import com.composables.icons.materialsymbols.outlined.Group
import com.composables.icons.materialsymbols.outlined.Label
import com.composables.icons.materialsymbols.outlined.License
import com.composables.icons.materialsymbols.outlined.Notifications
import com.composables.icons.materialsymbols.outlined.Palette
import com.composables.icons.materialsymbols.outlined.Search
import com.composables.icons.materialsymbols.outlined.Style
import com.composables.icons.materialsymbols.outlined.Sync
import com.composables.icons.materialsymbols.outlined.Wallpaper
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.constants.Preferences
import com.github.wekite.dexkit.cache.DexCacheManager
import com.github.wekite.features.api.update.GitHubReleaseClient
import com.github.wekite.features.api.update.UpdateChannel
import com.github.wekite.features.api.update.UpdateDownloader
import com.github.wekite.features.api.update.UpdateInfo
import com.github.wekite.features.api.update.UpdateInstaller
import com.github.wekite.features.items.chat.AntiMessageRecall
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidButtonStyle
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassButton
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.LiquidGlassConfirmModal
import com.github.wekite.ui.content.liquid.LiquidGlassModal
import com.github.wekite.ui.content.liquid.LiquidGlassOptionSheet
import com.github.wekite.ui.content.liquid.LiquidGlassRow
import com.github.wekite.ui.content.liquid.LiquidGlassScaffold
import com.github.wekite.ui.content.liquid.LiquidGlassSearchBar
import com.github.wekite.ui.content.liquid.LiquidGlassSectionHeader
import com.github.wekite.ui.content.liquid.LiquidGlassSegmentedControl
import com.github.wekite.ui.content.liquid.LiquidGlassSwitchRow
import com.github.wekite.ui.content.liquid.LiquidType
import com.github.wekite.ui.content.liquid.LocalLiquidPalette
import com.github.wekite.ui.utils.theme.AppColorSpec
import com.github.wekite.ui.utils.theme.AppPaletteStyle
import com.github.wekite.ui.utils.theme.AppThemeMode
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.android.showToastSuspend
import com.github.wekite.utils.formatEpoch
import com.github.wekite.utils.restartHost
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ColorPicker
import java.io.File

// ---------------------------------------------------------------------------
//  Tab 3 — Settings (100% Bespoke iOS 26 Liquid Glass)
// ---------------------------------------------------------------------------

enum class SettingsSection(val title: String, val summary: String, val icon: ImageVector) {
    Recall("消息防撤回", "撤回提示及额外提醒", MaterialSymbols.Outlined.Sync),
    Appearance("外观与交互", "主题、颜色和液态玻璃材质", MaterialSymbols.Outlined.Palette),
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
    val palette = LocalLiquidPalette.current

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

    LiquidGlassScaffold(
        title = section?.title ?: "设置",
        subtitle = section?.summary ?: "主题材质、隐私保护、调试与在线更新",
        onBack = onBack,
        bottomInset = bottomInset,
    ) {
        val feature = when (section) {
            SettingsSection.Recall -> AntiMessageRecall
            else -> null
        }
        if (feature != null) {
            item(key = "section_feature") {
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
            item(key = "settings_appearance") {
                LiquidGlassSectionHeader(title = "外观与液态玻璃")
                LiquidGlassCard {
                    ThemeSection()
                }
            }
        }

        if (section == null) {
            item(key = "settings_privacy") {
                LiquidGlassSectionHeader(title = "数据访问保护")
                LiquidGlassCard {
                    PrefSwitch(
                        key = Preferences.ALLOW_WECHAT_DB_ACCESS,
                        title = "允许微信数据库访问",
                        summary = "默认关闭。开启后部分高级功能可直接读取/修改当前微信用户数据库；仅本地生效，改动需重启微信。",
                        icon = MaterialSymbols.Outlined.Block,
                        iconAccent = palette.warning,
                    )
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    PrefSwitch(
                        key = Preferences.ALLOW_CORE_MESSAGE_ACCESS,
                        title = "允许核心消息读取",
                        summary = "默认开启。供防撤回、朋友圈防撤回和群聊免打扰等功能读取当前微信用户消息；仅本地生效。",
                        icon = MaterialSymbols.Outlined.Sync,
                        iconAccent = palette.success,
                        default = true,
                    )
                }
            }
        }

        if (section == null) {
            item(key = "settings_debug") {
                LiquidGlassSectionHeader(title = "调试与重置")
                LiquidGlassCard {
                    PrefSwitch(
                        key = Preferences.VERBOSE_LOG,
                        title = "详细日志",
                        summary = "仅用于本地故障定位；保持关闭以减少写盘",
                        icon = MaterialSymbols.Outlined.Frame_bug,
                        iconAccent = palette.accent,
                    )
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    PrefSwitch(
                        key = Preferences.SHOW_STARTUP_TOAST,
                        title = "显示加载完成提示",
                        summary = "全部功能加载完成后显示 Toast 提示",
                        icon = MaterialSymbols.Outlined.Notifications,
                        iconAccent = palette.accent,
                    )
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    PrefSwitch(
                        key = Preferences.NO_DEX_RESOLVE,
                        title = "禁用版本适配",
                        summary = "不弹出 DEX 查找对话框，未适配功能将不会被加载",
                        icon = MaterialSymbols.Outlined.Block,
                        iconAccent = palette.warning,
                    )
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    LiquidGlassRow(
                        title = "清除配置并重置适配",
                        summary = "一键清空模块配置和 DEX 适配缓存，完成后可一键重启微信",
                        icon = MaterialSymbols.Outlined.Delete_forever,
                        iconAccent = palette.danger,
                        showChevron = true,
                        onClick = { showClearAndResetConfirm = true },
                    )
                }
            }
        }

        if (section == null || section == SettingsSection.About) {
            item(key = "settings_about") {
                LiquidGlassSectionHeader(title = "关于与更新")
                LiquidGlassCard {
                    MergedVersionUpdateRow(context)
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    LiquidGlassRow(
                        title = "官方交流 QQ 群",
                        summary = "${FeatureUiMetadata.OFFICIAL_QQ_GROUP}（点击复制群号）",
                        icon = MaterialSymbols.Outlined.Group,
                        iconAccent = palette.accent,
                        showChevron = true,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText("Escareal QQ Group", FeatureUiMetadata.OFFICIAL_QQ_GROUP),
                            )
                            showToast(context, "已复制官方 QQ 群号：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}")
                        },
                    )
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    LiquidGlassRow(
                        title = "构建提交时间",
                        summary = formatEpoch(BuildConfig.BUILD_TIMESTAMP, true),
                        icon = MaterialSymbols.Outlined.Build_circle,
                        iconAccent = palette.textSecondary,
                    )
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    LiquidGlassRow(
                        title = "开放源代码许可",
                        summary = "本项目使用的第三方开源库与许可协议",
                        icon = MaterialSymbols.Outlined.License,
                        iconAccent = palette.accent,
                        showChevron = true,
                        onClick = onOpenLicense,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Merged Version + In-Place GitHub Releases Update (Liquid Glass Modal)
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
    val palette = LocalLiquidPalette.current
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

    val statusSuffix = when (val s = state) {
        UpdateUiState.Idle -> "点击检查更新"
        UpdateUiState.Checking -> "正在检查更新…"
        UpdateUiState.NoUpdate -> "已是最新版本"
        is UpdateUiState.Available -> "发现新版本 ${s.info.manifest.versionName} · 点击更新"
        is UpdateUiState.Downloading -> "正在下载 ${s.progress}%"
        is UpdateUiState.Ready -> "安装包已校验 · 点击安装"
        is UpdateUiState.Error -> "检查失败，点击重试"
    }

    LiquidGlassRow(
        title = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        summary = "${BuildConfig.COMMIT_HASH} · $statusSuffix",
        icon = MaterialSymbols.Outlined.Label,
        iconAccent = palette.accent,
        showChevron = true,
        onClick = {
            when (state) {
                is UpdateUiState.Available,
                is UpdateUiState.Downloading,
                is UpdateUiState.Ready -> showUpdateDialog = true
                else -> checkUpdate()
            }
        },
    )

    LiquidGlassModal(
        show = showUpdateDialog && (
            state is UpdateUiState.Checking ||
                state is UpdateUiState.Available ||
                state is UpdateUiState.Downloading ||
                state is UpdateUiState.Ready ||
                state is UpdateUiState.Error
            ),
        title = "GitHub 版本更新",
        dismissOnClickOutside = state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking,
        dismissOnBackPress = state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking,
        onDismissRequest = {
            if (state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking) {
                showUpdateDialog = false
            }
        },
    ) {
        when (val s = state) {
            UpdateUiState.Checking -> {
                Text(
                    text = "正在自动检测网络环境并查询最新版本（国内自动优先加速线路）…",
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                )
            }
            is UpdateUiState.Available -> {
                Text(
                    text = "发现新版本：v${s.info.manifest.versionName}（${s.info.manifest.publishedAt.ifBlank { "最新发行版" }}）",
                    style = LiquidType.rowTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
                Text(
                    text = s.info.manifest.releaseNotes.ifBlank { "修复已知问题并优化体验。" },
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
                        text = "稍后",
                        onClick = { showUpdateDialog = false },
                        style = LiquidButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassButton(
                        text = "下载并校验",
                        onClick = { startDownload(s.info) },
                        style = LiquidButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            is UpdateUiState.Downloading -> {
                Text(
                    text = if (s.paused) "下载已暂停 · ${s.progress}%" else "正在下载并校验安装包 · ${s.progress}%",
                    style = LiquidType.rowTitle,
                    color = palette.textPrimary,
                )
                val fraction = s.progress.coerceIn(0, 100) / 100f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(palette.accent),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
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
                        style = LiquidButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassButton(
                        text = "取消",
                        onClick = {
                            downloader?.cancel()
                            showUpdateDialog = false
                        },
                        style = LiquidButtonStyle.DESTRUCTIVE,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            is UpdateUiState.Ready -> {
                Text(
                    text = "安装包已通过 SHA-256 与同证书签名校验，点击下方按钮直接调起系统安装器。",
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
                        text = "稍后",
                        onClick = { showUpdateDialog = false },
                        style = LiquidButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassButton(
                        text = "立即安装",
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                runCatching {
                                    UpdateInstaller.install(context, s.file)
                                }.onFailure { e ->
                                    context.runOnUiThread {
                                        state = UpdateUiState.Error(e.message ?: "无法打开安装器")
                                    }
                                }
                            }
                        },
                        style = LiquidButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            is UpdateUiState.Error -> {
                Text(
                    text = s.message,
                    style = LiquidType.rowBody,
                    color = palette.danger,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
                        text = "关闭",
                        onClick = { showUpdateDialog = false },
                        style = LiquidButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassButton(
                        text = "重试",
                        onClick = checkUpdate,
                        style = LiquidButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            else -> Unit
        }
    }
}

// ---------------------------------------------------------------------------
//  Appearance Section (Liquid Glass Segmented Control + Option Sheets + Color Picker)
// ---------------------------------------------------------------------------

@Composable
private fun ThemeSection() {
    val palette = LocalLiquidPalette.current
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showSpecSheet by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "主题模式",
            style = LiquidType.rowTitle,
            color = palette.textPrimary,
        )
        LiquidGlassSegmentedControl(
            options = AppThemeMode.entries.map { it.displayName },
            selectedIndex = AppThemeMode.entries.indexOf(ThemeSettings.themeMode).coerceAtLeast(0),
            onSelect = { ThemeSettings.updateThemeMode(AppThemeMode.entries[it]) },
        )
    }

    GlassDivider(horizontalPadding = 16.dp)

    var customColor by remember { mutableStateOf(ThemeSettings.customColor) }
    LiquidGlassSwitchRow(
        title = "自定义强调色",
        summary = "使用调色板生成专属玻璃光晕，替代默认冰蓝",
        icon = MaterialSymbols.Outlined.Palette,
        iconAccent = palette.accent,
        checked = customColor,
        onCheckedChange = {
            customColor = it
            ThemeSettings.updateCustomColor(it)
        },
    )

    SeedColorPickerDialog(show = showColorPicker, onDismiss = { showColorPicker = false })

    LiquidGlassOptionSheet(
        show = showPaletteSheet,
        title = "调色板样式",
        entries = AppPaletteStyle.entries,
        selected = ThemeSettings.paletteStyle,
        labelOf = { it.displayName },
        onDismiss = { showPaletteSheet = false },
        onSelected = {
            ThemeSettings.updatePaletteStyle(it)
            if (!it.supportsSpec2025 && ThemeSettings.colorSpec == AppColorSpec.SPEC_2025) {
                ThemeSettings.updateColorSpec(AppColorSpec.SPEC_2021)
            }
        },
    )

    val spec2025Supported = ThemeSettings.paletteStyle.supportsSpec2025
    LiquidGlassOptionSheet(
        show = showSpecSheet,
        title = "颜色规格",
        entries = if (spec2025Supported) AppColorSpec.entries else listOf(AppColorSpec.SPEC_2021),
        selected = ThemeSettings.effectiveColorSpec,
        labelOf = { it.displayName },
        onDismiss = { showSpecSheet = false },
        onSelected = { ThemeSettings.updateColorSpec(it) },
    )

    AnimatedVisibility(visible = customColor) {
        Column {
            GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
            var dynamicWallpaper by remember { mutableStateOf(ThemeSettings.dynamicWallpaper) }
            LiquidGlassSwitchRow(
                title = "动态壁纸取色",
                summary = "跟随系统壁纸强调色生成玻璃色散光晕（Android 12+）",
                icon = MaterialSymbols.Outlined.Wallpaper,
                iconAccent = palette.accent,
                checked = dynamicWallpaper,
                onCheckedChange = {
                    dynamicWallpaper = it
                    ThemeSettings.updateDynamicWallpaper(it)
                },
            )
            AnimatedVisibility(visible = !dynamicWallpaper) {
                Column {
                    GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
                    LiquidGlassRow(
                        title = "种子颜色",
                        summary = "点击自定义专属配色种子",
                        icon = MaterialSymbols.Outlined.Colorize,
                        iconAccent = Color(ThemeSettings.seedColor),
                        showChevron = true,
                        onClick = { showColorPicker = true },
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(ThemeSettings.seedColor))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.78f), CircleShape),
                            )
                        },
                    )
                }
            }
            GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
            LiquidGlassRow(
                title = "调色板样式",
                icon = MaterialSymbols.Outlined.Style,
                iconAccent = palette.accent,
                trailingText = ThemeSettings.paletteStyle.displayName,
                showChevron = true,
                onClick = { showPaletteSheet = true },
            )
            GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
            LiquidGlassRow(
                title = "颜色规格",
                summary = if (!spec2025Supported) "当前样式仅支持 Material 3 (2021)" else null,
                icon = MaterialSymbols.Outlined.Contrast,
                iconAccent = palette.accent,
                trailingText = ThemeSettings.effectiveColorSpec.displayName,
                enabled = spec2025Supported,
                showChevron = spec2025Supported,
                onClick = { if (spec2025Supported) showSpecSheet = true },
            )
            GlassDivider(startPadding = 64.dp, endPadding = 16.dp)
            var applyToWechat by remember { mutableStateOf(ThemeSettings.applyToWechat) }
            LiquidGlassSwitchRow(
                title = "同时对微信生效",
                summary = "将自定义配色应用到微信原生控件（重启微信生效）",
                icon = MaterialSymbols.Outlined.Sync,
                iconAccent = palette.success,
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

@Composable
private fun SeedColorPickerDialog(show: Boolean, onDismiss: () -> Unit) {
    var picked by remember(show) { mutableStateOf(Color(ThemeSettings.seedColor)) }

    LiquidGlassModal(
        show = show,
        title = "自定义种子颜色",
        subtitle = "实时预览并生成专属液态玻璃调色板",
        onDismissRequest = onDismiss,
    ) {
        ColorPicker(
            color = picked,
            onColorChanged = { picked = it },
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassButton(
                text = "重置",
                onClick = { picked = Color(ThemeSettings.DEFAULT_SEED_COLOR) },
                style = LiquidButtonStyle.SECONDARY,
                modifier = Modifier.weight(1f),
            )
            LiquidGlassButton(
                text = "取消",
                onClick = onDismiss,
                style = LiquidButtonStyle.SECONDARY,
                modifier = Modifier.weight(1f),
            )
            LiquidGlassButton(
                text = "确定",
                onClick = {
                    ThemeSettings.updateSeedColor(picked.toArgb())
                    onDismiss()
                },
                style = LiquidButtonStyle.PRIMARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PrefSwitch(
    key: String,
    title: String,
    summary: String,
    icon: ImageVector,
    iconAccent: Color = LocalLiquidPalette.current.accent,
    default: Boolean = false,
) {
    val revision = SettingsFeatureToggleBus.revision
    var checked by remember(key, default, revision) { mutableStateOf(WePrefs.getBoolOrDef(key, default)) }
    LiquidGlassSwitchRow(
        title = title,
        summary = summary,
        icon = icon,
        iconAccent = iconAccent,
        checked = checked,
        onCheckedChange = {
            checked = it
            WePrefs.putBool(key, it)
        },
    )
}

@Composable
private fun ClearAndResetDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onCleared: (Boolean) -> Unit,
) {
    LiquidGlassConfirmModal(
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
    LiquidGlassConfirmModal(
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

// ---------------------------------------------------------------------------
//  Open-Source License Screen (100% Liquid Glass)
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
    val query = queryState.text.toString().trim()
    val filtered = remember(query, libraries) {
        if (query.isBlank()) libraries
        else libraries.filter { lib ->
            lib.name.contains(query, ignoreCase = true) ||
                lib.developers.any { it.name?.contains(query, ignoreCase = true) == true } ||
                lib.description?.contains(query, ignoreCase = true) == true
        }
    }

    LiquidGlassScaffold(
        title = "开放源代码许可",
        subtitle = if (query.isBlank()) "共 ${libraries.size} 个第三方开源组件" else "匹配 ${filtered.size} / ${libraries.size} 个组件",
        onBack = onBack,
        bottomInset = bottomInset,
    ) {
        item(key = "license_search") {
            LiquidGlassSearchBar(
                state = queryState,
                placeholder = "搜索开源库名称或作者",
                onClear = { queryState.clearText() },
            )
            Spacer(Modifier.height(14.dp))
        }

        if (filtered.isEmpty()) {
            item(key = "license_empty") {
                EmptyStateGlassCard(
                    icon = MaterialSymbols.Outlined.Search,
                    title = "未找到与「$query」匹配的开源库",
                    subtitle = "尝试更换关键词，或清除搜索查看全部依赖许可。",
                    actionLabel = "清除搜索",
                    onAction = { queryState.clearText() },
                )
            }
        } else {
            items(filtered, key = { it.uniqueId }) { library ->
                LibraryRow(library, modifier = Modifier.padding(bottom = 12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryRow(library: Library, modifier: Modifier = Modifier) {
    val palette = LocalLiquidPalette.current
    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = library.name,
                    style = LiquidType.rowTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                library.artifactVersion?.let { version ->
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = version,
                        style = LiquidType.caption,
                        color = palette.textTertiary,
                    )
                }
            }

            val author = library.developers.firstOrNull()?.name ?: library.organization?.name
            if (!author.isNullOrBlank()) {
                Text(
                    text = author,
                    style = LiquidType.caption,
                    color = palette.accent,
                )
            }

            library.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                    text = desc,
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (library.licenses.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    library.licenses.forEach { license ->
                        LiquidGlassBadge(
                            text = license.name,
                            accent = palette.accent,
                            dark = palette.isDark,
                        )
                    }
                }
            }
        }
    }
}
