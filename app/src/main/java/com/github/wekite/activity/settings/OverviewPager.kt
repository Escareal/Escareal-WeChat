package com.github.wekite.activity.settings

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Auto_awesome
import com.composables.icons.materialsymbols.outlined.Brightness_medium
import com.composables.icons.materialsymbols.outlined.Checklist
import com.composables.icons.materialsymbols.outlined.Chevron_right
import com.composables.icons.materialsymbols.outlined.Dark_mode
import com.composables.icons.materialsymbols.outlined.Devices
import com.composables.icons.materialsymbols.outlined.Imagesearch_roller
import com.composables.icons.materialsymbols.outlined.Light_mode
import com.composables.icons.materialsymbols.outlined.Open_in_new
import com.composables.icons.materialsymbols.outlined.Refresh
import com.composables.icons.materialsymbols.outlined.Tune
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.constants.PackageNames
import com.github.wekite.features.core.FeaturesProvider
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.loader.target.InstanceControl
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.GlassTier
import com.github.wekite.ui.content.liquid.LiquidButtonStyle
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassButton
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.LiquidGlassConfirmModal
import com.github.wekite.ui.content.liquid.LiquidGlassIconWell
import com.github.wekite.ui.content.liquid.LiquidGlassOrbButton
import com.github.wekite.ui.content.liquid.LiquidGlassScaffold
import com.github.wekite.ui.content.liquid.LiquidGlassSectionHeader
import com.github.wekite.ui.content.liquid.LiquidGlassSegmentedControl
import com.github.wekite.ui.content.liquid.LiquidGlassSwitch
import com.github.wekite.ui.content.liquid.LiquidGlassSwitchRow
import com.github.wekite.ui.content.liquid.LiquidType
import com.github.wekite.ui.content.liquid.LocalLiquidPalette
import com.github.wekite.ui.utils.theme.AppThemeMode
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.restartHost
import com.topjohnwu.superuser.Shell

/**
 * Beautification features controlled together by the one-tap iOS 26 Liquid Glass Beautify Suite.
 */
private val LIQUID_BEAUTIFY_SUITE_NAMES = listOf(
    "美化首页底部导航栏",
    "悬浮标题栏",
    "悬浮输入框",
    "聊天界面沉浸",
    "隐藏对话列表分割线",
)

enum class AppShellMode {
    IN_WECHAT,
    EXTERNAL_HUB,
}

@Composable
internal fun OverviewPager(
    shellMode: AppShellMode,
    onOpenCategory: (String) -> Unit,
    onJumpToSettings: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val activity = LocalComponentActivity.current
    val palette = LocalLiquidPalette.current
    val revision = SettingsFeatureToggleBus.revision
    val bottomInset = contentBottomInset(hasFloatingBar = true)
    var showRestartConfirm by remember { mutableStateOf(false) }

    val allSwitchFeatures = remember {
        FeaturesProvider.ALL_HOOK_ITEMS
            .associateBy { it.name }
            .values
            .filterIsInstance<SwitchFeature>()
            .toList()
    }
    val enabledCount = remember(revision, allSwitchFeatures) {
        allSwitchFeatures.count(::isFeatureCurrentlyEnabled)
    }
    val beautifySuiteFeatures = remember(allSwitchFeatures) {
        allSwitchFeatures.filter { it.name in LIQUID_BEAUTIFY_SUITE_NAMES }
    }
    val activeBeautifyCount = remember(revision, beautifySuiteFeatures) {
        beautifySuiteFeatures.count(::isFeatureCurrentlyEnabled)
    }
    val beautifySuiteOn = beautifySuiteFeatures.isNotEmpty() && activeBeautifyCount == beautifySuiteFeatures.size

    LiquidGlassConfirmModal(
        show = showRestartConfirm,
        title = "立即重启微信",
        message = "重启后可立即应用已修改的界面美化、导航栏与功能开关配置。",
        confirmText = "立即重启",
        onDismiss = { showRestartConfirm = false },
        onConfirm = {
            showRestartConfirm = false
            runCatching { restartHost() }
                .onFailure { showToast(activity, "自动重启失败，请手动划掉微信后重新打开") }
        },
    )

    LiquidGlassScaffold(
        title = "Escareal",
        subtitle = if (shellMode == AppShellMode.EXTERNAL_HUB) {
            "iOS 26 液态玻璃控制中心 · v${BuildConfig.VERSION_NAME}"
        } else {
            "微信内液态玻璃控制中心 · v${BuildConfig.VERSION_NAME}"
        },
        bottomInset = bottomInset,
        trailingActions = { backdrop ->
            LiquidGlassOrbButton(
                icon = if (palette.isDark) MaterialSymbols.Outlined.Light_mode else MaterialSymbols.Outlined.Dark_mode,
                contentDescription = if (palette.isDark) "切换到浅色模式" else "切换到深色模式",
                backdrop = backdrop,
                onClick = {
                    val next = if (palette.isDark) AppThemeMode.LIGHT else AppThemeMode.DARK
                    ThemeSettings.updateThemeMode(next)
                },
            )
            if (shellMode == AppShellMode.IN_WECHAT) {
                LiquidGlassOrbButton(
                    icon = MaterialSymbols.Outlined.Refresh,
                    contentDescription = "重启微信",
                    backdrop = backdrop,
                    onClick = { showRestartConfirm = true },
                )
            }
        },
    ) {
        // 1. Hero Card: Live WeChat Account (inside WeChat) OR External Module Hub Card
        item(key = "overview_hero") {
            if (shellMode == AppShellMode.IN_WECHAT) {
                AccountGlassCard(showInstanceToggle = true)
            } else {
                ExternalHubHeroCard(
                    enabledCount = enabledCount,
                    totalCount = allSwitchFeatures.size,
                    onOpenWeChat = {
                        val launch = activity.packageManager.getLaunchIntentForPackage(PackageNames.WECHAT)
                        if (launch != null) {
                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { activity.startActivity(launch) }
                                .onFailure { showToast(activity, "无法打开微信，请从桌面启动") }
                        } else {
                            showToast(activity, "未检测到已安装的微信客户端")
                        }
                    },
                )
            }
        }

        // 2. Signature Hero Control: One-Tap iOS 26 Liquid Glass Beautification Suite
        item(key = "overview_beautify_suite") {
            Spacer(Modifier.height(14.dp))
            LiquidGlassBeautifyHeroCard(
                activeCount = activeBeautifyCount,
                totalCount = beautifySuiteFeatures.size.coerceAtLeast(LIQUID_BEAUTIFY_SUITE_NAMES.size),
                allEnabled = beautifySuiteOn,
                onToggleAll = { target ->
                    if (shellMode == AppShellMode.IN_WECHAT && !InstanceRuntime.enabled()) {
                        showToast(activity, "请先开启上方「当前实例总开关」")
                        return@LiquidGlassBeautifyHeroCard
                    }
                    var accepted = 0
                    beautifySuiteFeatures.forEach { feature ->
                        if (feature.onBeforeToggle(target, activity)) {
                            WePrefs.putBool(feature.name, target)
                            feature.isEnabled = target
                            accepted++
                        }
                    }
                    SettingsFeatureToggleBus.notifyChanged()
                    val total = beautifySuiteFeatures.size
                    val msg = when {
                        accepted == 0 -> "美化开关未变更（功能前置校验未通过）"
                        accepted < total -> "已更新 $accepted / $total 项美化功能，其余项需要单独配置，重启微信生效"
                        target -> "已一键开启全部 iOS 26 液态玻璃美化，重启微信生效"
                        else -> "已关闭液态玻璃美化套装，重启微信生效"
                    }
                    showToast(activity, msg)
                },
                onOpenBeautify = { onOpenCategory("界面美化") },
            )
        }

        // 3. Tactile 2x2 Control Bento
        item(key = "overview_bento_grid") {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OverviewMetricTile(
                    icon = MaterialSymbols.Outlined.Checklist,
                    accent = palette.success,
                    title = "已启用功能",
                    metric = "$enabledCount / ${allSwitchFeatures.size}",
                    subtitle = "点击查看运行列表",
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenCategory(ENABLED_FEATURES_CATEGORY) },
                )
                OverviewMetricTile(
                    icon = MaterialSymbols.Outlined.Tune,
                    accent = palette.accent,
                    title = "快速检索",
                    metric = "${FEATURE_CATEGORIES.size} 大模块",
                    subtitle = "全局搜索所有开关",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSearch,
                )
            }
        }

        // 4. Instant Appearance Segmented Control right on Overview
        item(key = "overview_appearance_quick") {
            LiquidGlassSectionHeader(
                title = "外观与材质模式",
                trailing = {
                    LiquidGlassBadge(
                        text = ThemeSettings.themeMode.displayName,
                        accent = palette.accent,
                        dark = palette.isDark,
                    )
                },
            )
            LiquidGlassCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassSegmentedControl(
                        options = AppThemeMode.entries.map { it.displayName },
                        selectedIndex = AppThemeMode.entries.indexOf(ThemeSettings.themeMode).coerceAtLeast(0),
                        onSelect = { idx ->
                            ThemeSettings.updateThemeMode(AppThemeMode.entries[idx])
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "自定义主题色、动态壁纸取色与微信全局联动",
                            style = LiquidType.caption,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        LiquidGlassButton(
                            text = "更多设置",
                            onClick = onJumpToSettings,
                            style = LiquidButtonStyle.SECONDARY,
                        )
                    }
                }
            }
        }

        // 5. External Hub Only: Multi-User / Clone WeChat Root Manager directly in module process
        if (shellMode == AppShellMode.EXTERNAL_HUB) {
            item(key = "overview_external_instances") {
                LiquidGlassSectionHeader(title = "主微信与分身实例")
                ExternalInstanceManagerCard()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExternalHubHeroCard(
    enabledCount: Int,
    totalCount: Int,
    onOpenWeChat: () -> Unit,
) {
    val palette = LocalLiquidPalette.current
    val markShape = RoundedCornerShape(16.dp)
    LiquidGlassCard(tier = GlassTier.SHEET) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(markShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    palette.accent.copy(alpha = if (palette.isDark) 0.36f else 0.22f),
                                    palette.accent.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                                ),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.24f else 0.78f), markShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.escareal_glass_mark),
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Escareal WeChat",
                        style = LiquidType.cardTitle,
                        fontSize = 19.sp,
                        color = palette.textPrimary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LiquidGlassBadge(
                            text = "v${BuildConfig.VERSION_NAME}",
                            accent = palette.accent,
                            dark = palette.isDark,
                        )
                        LiquidGlassBadge(
                            text = "已启用 $enabledCount / $totalCount",
                            accent = palette.success,
                            dark = palette.isDark,
                            showDot = true,
                        )
                    }
                }
            }

            Text(
                text = "外部控制中心与微信内置设置共享同一套 iOS 26 Liquid Glass 设计系统，可随时调整主题、管理多开实例并检查更新。",
                style = LiquidType.rowBody,
                color = palette.textSecondary,
            )

            LiquidGlassButton(
                text = "前往微信体验",
                icon = MaterialSymbols.Outlined.Open_in_new,
                style = LiquidButtonStyle.PRIMARY,
                onClick = onOpenWeChat,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LiquidGlassBeautifyHeroCard(
    activeCount: Int,
    totalCount: Int,
    allEnabled: Boolean,
    onToggleAll: (Boolean) -> Unit,
    onOpenBeautify: () -> Unit,
) {
    val palette = LocalLiquidPalette.current
    val highlightBrush = Brush.linearGradient(
        listOf(
            palette.accent.copy(alpha = if (palette.isDark) 0.22f else 0.12f),
            Color.Transparent,
        ),
    )

    LiquidGlassCard(
        tier = GlassTier.SHEET,
        onClick = onOpenBeautify,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(highlightBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassIconWell(
                    icon = MaterialSymbols.Outlined.Auto_awesome,
                    accent = palette.accent,
                    dark = palette.isDark,
                    size = 44.dp,
                    iconSize = 23.dp,
                    cornerRadius = 12.dp,
                    active = true,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "iOS 26 液态玻璃美化套装",
                        style = LiquidType.cardTitle,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "底栏、聊天悬浮顶栏/输入框、沉浸边到边一键统一",
                        style = LiquidType.rowBody,
                        color = palette.textSecondary,
                        maxLines = 2,
                    )
                }
                LiquidGlassSwitch(
                    checked = allEnabled,
                    contentDescription = "iOS 26 液态玻璃美化套装",
                    onCheckedChange = onToggleAll,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiquidGlassBadge(
                    text = "已激活 $activeCount / $totalCount 项",
                    accent = if (activeCount > 0) palette.accent else palette.textTertiary,
                    dark = palette.isDark,
                    showDot = activeCount > 0,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "自定义细节与背景",
                        style = LiquidType.caption,
                        color = palette.accent,
                    )
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Chevron_right,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewMetricTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    metric: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalLiquidPalette.current
    LiquidGlassCard(
        modifier = modifier.semantics(mergeDescendants = true) {},
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 132.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                LiquidGlassIconWell(
                    icon = icon,
                    accent = accent,
                    dark = palette.isDark,
                    size = 40.dp,
                    iconSize = 21.dp,
                    cornerRadius = 12.dp,
                    active = true,
                )
                Icon(
                    imageVector = MaterialSymbols.Outlined.Chevron_right,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.textTertiary,
                )
            }

            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = metric,
                    style = LiquidType.cardTitle.copy(fontFeatureSettings = "tnum"),
                    fontSize = 18.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = title,
                    style = LiquidType.caption,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = LiquidType.micro,
                    fontWeight = FontWeight.Normal,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ExternalInstanceManagerCard() {
    val palette = LocalLiquidPalette.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var instances by remember { mutableStateOf(emptyList<InstanceControl.Instance>()) }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("点击下方按钮扫描本机主微信（User 0）与分身/多用户微信实例（需 Root 授权）。") }
    val tokenHolder = remember {
        object {
            var active = true
            var seq = 0
            var timeoutRunnable: Runnable? = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tokenHolder.active = false
            tokenHolder.seq++
            tokenHolder.timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            tokenHolder.timeoutRunnable = null
        }
    }

    fun runScanOrToggle(userId: Int? = null, enabled: Boolean = true) {
        if (busy) return
        val requestId = ++tokenHolder.seq
        busy = true
        statusText = if (userId == null) "正在扫描微信与分身实例…" else "正在更新 User $userId 配置…"

        tokenHolder.timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        val timeout = Runnable {
            if (!tokenHolder.active || tokenHolder.seq != requestId) return@Runnable
            tokenHolder.seq++
            busy = false
            statusText = "扫描超时（15 秒），请确认已为 Escareal WeChat 授予 Root 权限后重试。"
        }
        tokenHolder.timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, 15_000L)

        Shell.cmd(InstanceControl.script(userId, enabled)).submit { result ->
            mainHandler.post {
                if (!tokenHolder.active || tokenHolder.seq != requestId) return@post
                tokenHolder.timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
                tokenHolder.timeoutRunnable = null
                busy = false
                if (result.isSuccess) {
                    val parsed = InstanceControl.parse(result.out)
                    instances = parsed
                    statusText = if (parsed.isEmpty()) {
                        "未检测到微信实例，请确认已安装微信并授予 Root 权限。"
                    } else {
                        "共发现 ${parsed.size} 个微信实例；修改后请重启对应微信生效。"
                    }
                } else {
                    statusText = "扫描失败：请确认已为 Escareal WeChat 授予 Root 权限。"
                }
            }
        }
    }

    LiquidGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassIconWell(
                    icon = MaterialSymbols.Outlined.Devices,
                    accent = palette.accent,
                    dark = palette.isDark,
                    size = 36.dp,
                    iconSize = 19.dp,
                    cornerRadius = 10.dp,
                    active = true,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "多用户与分身作用域核对",
                        style = LiquidType.rowTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = statusText,
                        style = LiquidType.rowBody,
                        color = palette.textSecondary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }

            if (instances.isNotEmpty()) {
                GlassDivider(horizontalPadding = 0.dp)
                instances.forEachIndexed { idx, inst ->
                    val injectLabel = when {
                        inst.loaded && inst.menuReady -> "已注入 · 入口就绪"
                        inst.loaded -> "已检测到注入"
                        inst.running -> "运行中 · 未确认注入"
                        else -> "未运行"
                    }
                    LiquidGlassSwitchRow(
                        title = WeChatTargets.labelFor(inst.userId),
                        summary = "User ${inst.userId} · $injectLabel",
                        checked = inst.enabled,
                        enabled = !busy,
                        onCheckedChange = { next -> runScanOrToggle(inst.userId, next) },
                    )
                    if (idx < instances.lastIndex) {
                        GlassDivider(horizontalPadding = 0.dp)
                    }
                }
            }

            LiquidGlassButton(
                text = if (busy) "正在检测实例…" else "检测主微信与分身",
                enabled = !busy,
                style = LiquidButtonStyle.SECONDARY,
                onClick = { runScanOrToggle() },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
