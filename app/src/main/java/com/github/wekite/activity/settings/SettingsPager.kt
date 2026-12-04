package com.github.wekite.activity.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.composables.icons.materialsymbols.outlined.Style
import com.composables.icons.materialsymbols.outlined.Sync
import com.composables.icons.materialsymbols.outlined.Wallpaper
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.constants.Preferences
import com.github.wekite.dexkit.cache.DexCacheManager
import com.github.wekite.features.api.update.GitHubReleaseClient
import com.github.wekite.features.api.update.UpdateChannel
import com.github.wekite.features.api.update.UpdateConfig
import com.github.wekite.features.api.update.UpdateInfo
import com.github.wekite.features.items.chat.AntiMessageRecall
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidButtonStyle
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassButton
import com.github.wekite.ui.content.liquid.LiquidGlassConfirmModal
import com.github.wekite.ui.content.liquid.LiquidGlassModal
import com.github.wekite.ui.content.liquid.LiquidGlassOptionSheet
import com.github.wekite.ui.content.liquid.LiquidGlassScaffold
import com.github.wekite.ui.content.liquid.LiquidGlassSectionHeader
import com.github.wekite.ui.ios26.Ios26GroupedCard
import com.github.wekite.ui.ios26.Ios26HairlineDivider
import com.github.wekite.ui.ios26.Ios26ListRow
import com.github.wekite.ui.ios26.Ios26SegmentedControl
import com.github.wekite.ui.ios26.Ios26Spacing
import com.github.wekite.ui.ios26.Ios26SwitchRow
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Palette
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

// ---------------------------------------------------------------------------
//  Tab 3 — Settings (Authentic Apple iOS 26 Settings InsetGrouped Layout)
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
    val iosPalette = LocalIos26Palette.current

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
                Ios26GroupedCard {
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
                LiquidGlassSectionHeader(title = "外观与材质")
                Ios26GroupedCard {
                    ThemeSection()
                }
            }
        }

        if (section == null) {
            item(key = "settings_privacy") {
                LiquidGlassSectionHeader(title = "数据访问保护")
                Ios26GroupedCard {
                    PrefSwitch(
                        key = Preferences.ALLOW_WECHAT_DB_ACCESS,
                        title = "允许微信数据库访问",
                        summary = "默认关闭。开启后高级功能可读取/修改本机当前用户数据库；改动需重启微信。",
                        icon = MaterialSymbols.Outlined.Block,
                        iconBg = iosPalette.orange,
                    )
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    PrefSwitch(
                        key = Preferences.ALLOW_CORE_MESSAGE_ACCESS,
                        title = "允许核心消息读取",
                        summary = "默认开启。供防撤回、朋友圈防撤回和免打扰读取本机消息。",
                        icon = MaterialSymbols.Outlined.Sync,
                        iconBg = iosPalette.green,
                        default = true,
                    )
                }
            }
        }

        if (section == null) {
            item(key = "settings_debug") {
                LiquidGlassSectionHeader(title = "调试与重置")
                Ios26GroupedCard {
                    PrefSwitch(
                        key = Preferences.VERBOSE_LOG,
                        title = "详细日志",
                        summary = "仅用于本地故障定位；保持关闭以减少写盘",
                        icon = MaterialSymbols.Outlined.Frame_bug,
                        iconBg = iosPalette.indigo,
                    )
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    PrefSwitch(
                        key = Preferences.SHOW_STARTUP_TOAST,
                        title = "显示加载完成提示",
                        summary = "全部功能加载完成后显示 Toast 提示",
                        icon = MaterialSymbols.Outlined.Notifications,
                        iconBg = iosPalette.blue,
                    )
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    PrefSwitch(
                        key = Preferences.NO_DEX_RESOLVE,
                        title = "禁用版本适配",
                        summary = "不弹出 DEX 查找对话框，未适配功能将不会被加载",
                        icon = MaterialSymbols.Outlined.Block,
                        iconBg = iosPalette.orange,
                    )
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    Ios26ListRow(
                        title = "清除配置并重置适配",
                        subtitle = "清空模块配置与 DEX 缓存，完成后可重启微信",
                        icon = MaterialSymbols.Outlined.Delete_forever,
                        iconBg = iosPalette.red,
                        destructive = true,
                        showChevron = true,
                        onClick = { showClearAndResetConfirm = true },
                    )
                }
            }
        }

        if (section == null || section == SettingsSection.About) {
            item(key = "settings_about") {
                LiquidGlassSectionHeader(title = "关于与更新")
                Ios26GroupedCard {
                    MergedVersionUpdateRow(context)
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    Ios26ListRow(
                        title = "官方交流 QQ 群",
                        subtitle = "${FeatureUiMetadata.OFFICIAL_QQ_GROUP}（点击复制群号）",
                        icon = MaterialSymbols.Outlined.Group,
                        iconBg = iosPalette.cyan,
                        showChevron = true,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText("Escareal QQ Group", FeatureUiMetadata.OFFICIAL_QQ_GROUP),
                            )
                            showToast(context, "已复制官方 QQ 群号：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}")
                        },
                    )
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    Ios26ListRow(
                        title = "构建时间",
                        subtitle = formatEpoch(BuildConfig.BUILD_TIMESTAMP, true),
                        icon = MaterialSymbols.Outlined.Build_circle,
                        iconBg = Color(0xFF8E8E93),
                    )
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    Ios26ListRow(
                        title = "开放源代码许可",
                        subtitle = "第三方开源库与 GPL-3.0 协议",
                        icon = MaterialSymbols.Outlined.License,
                        iconBg = iosPalette.purple,
                        showChevron = true,
                        onClick = onOpenLicense,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Merged Version + Direct GitHub Releases Update (iOS 26 Glass Alert)
// ---------------------------------------------------------------------------

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object NoUpdate : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

@Composable
private fun MergedVersionUpdateRow(context: ComponentActivity) {
    val iosPalette = LocalIos26Palette.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    val openGitHubRepo: (String?) -> Unit = { preferredUrl ->
        val repo = UpdateConfig.publicRepository.ifBlank { "Escareal/Escareal-WeChat" }
        val targetUrl = preferredUrl?.takeIf { it.startsWith("https://") }
            ?: "https://github.com/$repo/releases/latest"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
            showUpdateDialog = false
        }.onFailure {
            showToast(context, "未找到可用浏览器，请手动访问 github.com/$repo")
        }
    }

    val checkUpdate: () -> Unit = {
        if (state !is UpdateUiState.Checking) {
            state = UpdateUiState.Checking
            showUpdateDialog = true
            scope.launch {
                val next = try {
                    val info = GitHubReleaseClient.findLatest(UpdateChannel.STABLE, BuildConfig.VERSION_CODE, context)
                    if (info == null) UpdateUiState.NoUpdate else UpdateUiState.Available(info)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    UpdateUiState.Error(error.message ?: "检查更新失败，可直接前往 GitHub 仓库查看")
                }
                state = next
                when (next) {
                    is UpdateUiState.Available -> showUpdateDialog = true
                    UpdateUiState.NoUpdate -> {
                        showUpdateDialog = false
                        showToast(context, "当前已是最新版本 ${BuildConfig.VERSION_NAME}")
                    }
                    is UpdateUiState.Error -> showUpdateDialog = true
                    else -> Unit
                }
            }
        }
    }

    val statusSuffix = when (val s = state) {
        UpdateUiState.Idle -> "点击检查 GitHub 最新版本"
        UpdateUiState.Checking -> "正在检查更新…"
        UpdateUiState.NoUpdate -> "已是最新版本"
        is UpdateUiState.Available -> "发现新版本 ${s.info.manifest.versionName} · 前往 GitHub"
        is UpdateUiState.Error -> "检查失败，点击重试或前往 GitHub"
    }

    Ios26ListRow(
        title = "版本 ${BuildConfig.VERSION_NAME}",
        subtitle = statusSuffix,
        icon = MaterialSymbols.Outlined.Label,
        iconBg = iosPalette.blue,
        showChevron = true,
        onClick = {
            when (state) {
                is UpdateUiState.Available -> showUpdateDialog = true
                else -> checkUpdate()
            }
        },
    )

    LiquidGlassModal(
        show = showUpdateDialog && (
            state is UpdateUiState.Checking ||
                state is UpdateUiState.Available ||
                state is UpdateUiState.Error
            ),
        title = "GitHub 版本更新",
        dismissOnClickOutside = state !is UpdateUiState.Checking,
        dismissOnBackPress = state !is UpdateUiState.Checking,
        onDismissRequest = {
            if (state !is UpdateUiState.Checking) {
                showUpdateDialog = false
            }
        },
    ) {
        when (val s = state) {
            UpdateUiState.Checking -> {
                Text(
                    text = "正在检测网络环境并查询 GitHub 最新发行版…",
                    style = Ios26Typography.callout,
                    color = iosPalette.labelSecondary,
                )
            }
            is UpdateUiState.Available -> {
                Text(
                    text = "发现新版本 v${s.info.manifest.versionName}",
                    style = Ios26Typography.headline,
                    color = iosPalette.labelPrimary,
                )
                Text(
                    text = s.info.manifest.releaseNotes.ifBlank { "修复已知问题并优化体验。" },
                    style = Ios26Typography.callout,
                    color = iosPalette.labelSecondary,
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
                        text = "前往 GitHub",
                        onClick = { openGitHubRepo(s.info.releaseUrl) },
                        style = LiquidButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            is UpdateUiState.Error -> {
                Text(
                    text = s.message,
                    style = Ios26Typography.callout,
                    color = iosPalette.red,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
                        text = "前往 GitHub",
                        onClick = { openGitHubRepo(null) },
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
//  Appearance Section (Flat iOS 26 Segmented Control + Partial Sheets)
// ---------------------------------------------------------------------------

@Composable
private fun ThemeSection() {
    val iosPalette = LocalIos26Palette.current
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
            style = Ios26Typography.body,
            color = iosPalette.labelPrimary,
        )
        Ios26SegmentedControl(
            options = AppThemeMode.entries.map { it.displayName },
            selectedIndex = AppThemeMode.entries.indexOf(ThemeSettings.themeMode).coerceAtLeast(0),
            onSelect = { ThemeSettings.updateThemeMode(AppThemeMode.entries[it]) },
        )
    }

    Ios26HairlineDivider(startInset = 16.dp)

    var customColor by remember { mutableStateOf(ThemeSettings.customColor) }
    Ios26SwitchRow(
        title = "自定义强调色",
        subtitle = "替代默认 iOS 26 蓝 (#0088FF)",
        icon = MaterialSymbols.Outlined.Palette,
        iconBg = iosPalette.pink,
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
            Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
            var dynamicWallpaper by remember { mutableStateOf(ThemeSettings.dynamicWallpaper) }
            Ios26SwitchRow(
                title = "动态壁纸取色",
                subtitle = "跟随系统壁纸强调色（Android 12+）",
                icon = MaterialSymbols.Outlined.Wallpaper,
                iconBg = iosPalette.teal,
                checked = dynamicWallpaper,
                onCheckedChange = {
                    dynamicWallpaper = it
                    ThemeSettings.updateDynamicWallpaper(it)
                },
            )
            AnimatedVisibility(visible = !dynamicWallpaper) {
                Column {
                    Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                    Ios26ListRow(
                        title = "种子颜色",
                        subtitle = "点击选择专属配色",
                        icon = MaterialSymbols.Outlined.Colorize,
                        iconBg = Color(ThemeSettings.seedColor),
                        showChevron = true,
                        onClick = { showColorPicker = true },
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(ThemeSettings.seedColor)),
                            )
                        },
                    )
                }
            }
            Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
            Ios26ListRow(
                title = "调色板样式",
                icon = MaterialSymbols.Outlined.Style,
                iconBg = iosPalette.indigo,
                trailingText = ThemeSettings.paletteStyle.displayName,
                showChevron = true,
                onClick = { showPaletteSheet = true },
            )
            Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
            Ios26ListRow(
                title = "颜色规格",
                subtitle = if (!spec2025Supported) "当前样式仅支持 Material 3 (2021)" else null,
                icon = MaterialSymbols.Outlined.Contrast,
                iconBg = iosPalette.blue,
                trailingText = ThemeSettings.effectiveColorSpec.displayName,
                enabled = spec2025Supported,
                showChevron = spec2025Supported,
                onClick = { if (spec2025Supported) showSpecSheet = true },
            )
            Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
            var applyToWechat by remember { mutableStateOf(ThemeSettings.applyToWechat) }
            Ios26SwitchRow(
                title = "同时对微信生效",
                subtitle = "应用到微信原生控件（重启微信生效）",
                icon = MaterialSymbols.Outlined.Sync,
                iconBg = iosPalette.green,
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
        subtitle = "实时预览并生成专属调色板",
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
    iconBg: Color,
    default: Boolean = false,
) {
    val revision = SettingsFeatureToggleBus.revision
    var checked by remember(key, default, revision) { mutableStateOf(WePrefs.getBoolOrDef(key, default)) }
    Ios26SwitchRow(
        title = title,
        subtitle = summary,
        icon = icon,
        iconBg = iconBg,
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
//  Open-Source License Screen (Clean InsetGrouped List — Zero Search Bar)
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

    LiquidGlassScaffold(
        title = "开放源代码许可",
        subtitle = "共 ${libraries.size} 个第三方开源组件",
        onBack = onBack,
        bottomInset = bottomInset,
    ) {
        itemsIndexed(libraries, key = { _, it -> it.uniqueId }) { index, library ->
            Column(modifier = Modifier.groupedCardItem(index, libraries.size)) {
                LibraryRow(library)
                if (index < libraries.lastIndex) {
                    GlassDivider(startPadding = 16.dp, endPadding = 0.dp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryRow(library: Library) {
    val iosPalette = LocalIos26Palette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = library.name,
                style = Ios26Typography.bodyEmphasized,
                color = iosPalette.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            library.artifactVersion?.let { version ->
                Spacer(Modifier.width(8.dp))
                Text(
                    text = version,
                    style = Ios26Typography.footnote,
                    color = iosPalette.labelTertiary,
                )
            }
        }

        val author = library.developers.firstOrNull()?.name ?: library.organization?.name
        if (!author.isNullOrBlank()) {
            Text(
                text = author,
                style = Ios26Typography.footnote,
                color = iosPalette.accent,
            )
        }

        library.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Text(
                text = desc,
                style = Ios26Typography.footnote,
                color = iosPalette.labelSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        if (library.licenses.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                library.licenses.forEach { license ->
                    LiquidGlassBadge(
                        text = license.name,
                        accent = iosPalette.accent,
                        dark = iosPalette.dark,
                    )
                }
            }
        }
    }
}
