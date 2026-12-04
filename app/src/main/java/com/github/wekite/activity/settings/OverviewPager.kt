package com.github.wekite.activity.settings

import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Auto_awesome
import com.composables.icons.materialsymbols.outlined.Checklist
import com.composables.icons.materialsymbols.outlined.Dark_mode
import com.composables.icons.materialsymbols.outlined.Devices
import com.composables.icons.materialsymbols.outlined.Imagesearch_roller
import com.composables.icons.materialsymbols.outlined.Light_mode
import com.composables.icons.materialsymbols.outlined.Open_in_new
import com.composables.icons.materialsymbols.outlined.Palette
import com.composables.icons.materialsymbols.outlined.Refresh
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.constants.PackageNames
import com.github.wekite.features.core.FeaturesProvider
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.loader.target.InstanceControl
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.LiquidGlassConfirmModal
import com.github.wekite.ui.content.liquid.LiquidGlassScaffold
import com.github.wekite.ui.content.liquid.LiquidGlassSectionHeader
import com.github.wekite.ui.ios26.Ios26GlassFusedCluster
import com.github.wekite.ui.ios26.Ios26GlassOrbButton
import com.github.wekite.ui.ios26.Ios26GlassPillButton
import com.github.wekite.ui.ios26.Ios26GlassVariant
import com.github.wekite.ui.ios26.Ios26GroupedCard
import com.github.wekite.ui.ios26.Ios26HairlineDivider
import com.github.wekite.ui.ios26.Ios26ListRow
import com.github.wekite.ui.ios26.Ios26SegmentedControl
import com.github.wekite.ui.ios26.Ios26Spacing
import com.github.wekite.ui.ios26.Ios26SwitchRow
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Palette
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

/**
 * Ground-up Apple iOS 26 Home / Overview Screen (shared by External Hub & In-WeChat Settings).
 *
 * Strictly separates:
 * - Plane 0 (Content): Solid `#FFFFFF` / `#1C1C1E` InsetGrouped cards with `30×30dp` `r=7dp`
 *   system-colored icon badges, `0.5dp` hairline dividers, flat `Ios26SegmentedControl`, and `Ios26Switch`.
 * - Plane 1 (Floating Controls): Top `Ios26GlassOrbButton` / `Ios26GlassFusedCluster` (real liquid-fusing
 *   AGSL glass!), collapsing title pill, soft scroll edge blur, and ONE single `Tinted` `#0088FF` CTA.
 */
@Composable
internal fun OverviewPager(
    shellMode: AppShellMode,
    onOpenCategory: (String) -> Unit,
    onJumpToSettings: () -> Unit,
) {
    val activity = LocalComponentActivity.current
    val iosPalette = LocalIos26Palette.current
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
    val beautifyTotal = beautifySuiteFeatures.size.coerceAtLeast(LIQUID_BEAUTIFY_SUITE_NAMES.size)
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
            "微信模块化控制中心 · v${BuildConfig.VERSION_NAME}"
        } else {
            "微信内置控制中心 · v${BuildConfig.VERSION_NAME}"
        },
        bottomInset = bottomInset,
        trailingActions = { backdrop ->
            val themeIcon = if (iosPalette.dark) MaterialSymbols.Outlined.Light_mode else MaterialSymbols.Outlined.Dark_mode
            val themeDesc = if (iosPalette.dark) "切换到浅色模式" else "切换到深色模式"
            val toggleTheme = {
                ThemeSettings.updateThemeMode(if (iosPalette.dark) AppThemeMode.LIGHT else AppThemeMode.DARK)
            }

            if (shellMode == AppShellMode.IN_WECHAT) {
                // Real iOS 26 GlassGroup: two 44dp floating glass orbs fusing via Quilez smin!
                Ios26GlassFusedCluster(
                    icons = listOf(
                        themeIcon to themeDesc,
                        MaterialSymbols.Outlined.Refresh to "重启微信",
                    ),
                    onItemClick = { idx ->
                        if (idx == 0) toggleTheme() else showRestartConfirm = true
                    },
                    backdrop = backdrop,
                )
            } else {
                Ios26GlassOrbButton(
                    icon = themeIcon,
                    contentDescription = themeDesc,
                    onClick = toggleTheme,
                    backdrop = backdrop,
                )
            }
        },
    ) {
        // 1. Top Apple Profile / Product Hero InsetGrouped Card
        item(key = "overview_hero") {
            if (shellMode == AppShellMode.IN_WECHAT) {
                AccountGlassCard(showInstanceToggle = true)
            } else {
                ExternalHubProfileCard(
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

        // 2. Quick Controls Grouped Card (Beautify Suite + Beautify Details + Enabled Features)
        item(key = "overview_quick_controls") {
            LiquidGlassSectionHeader(title = "快捷控制")
            Ios26GroupedCard {
                Ios26SwitchRow(
                    title = "液态玻璃美化套装",
                    subtitle = "底栏、悬浮顶栏与输入框 · 已激活 $activeBeautifyCount/$beautifyTotal",
                    icon = MaterialSymbols.Outlined.Auto_awesome,
                    iconBg = iosPalette.blue,
                    checked = beautifySuiteOn,
                    onCheckedChange = { target ->
                        if (shellMode == AppShellMode.IN_WECHAT && !InstanceRuntime.enabled()) {
                            showToast(activity, "请先开启上方「当前实例总开关」")
                            return@Ios26SwitchRow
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
                )
                Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                Ios26ListRow(
                    title = "界面美化细节",
                    subtitle = "底栏模糊度、聊天悬浮栏与自定义背景",
                    icon = MaterialSymbols.Outlined.Imagesearch_roller,
                    iconBg = iosPalette.indigo,
                    trailingText = "$activeBeautifyCount/$beautifyTotal",
                    showChevron = true,
                    onClick = { onOpenCategory("界面美化") },
                )
                Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                Ios26ListRow(
                    title = "已启用功能",
                    subtitle = "集中管理当前开启的模块功能",
                    icon = MaterialSymbols.Outlined.Checklist,
                    iconBg = iosPalette.green,
                    trailingText = "$enabledCount/${allSwitchFeatures.size}",
                    showChevron = true,
                    onClick = { onOpenCategory(ENABLED_FEATURES_CATEGORY) },
                )
            }
        }

        // 3. Appearance Grouped Card (Flat iOS 26 Segmented Control + More Settings Disclosure)
        item(key = "overview_appearance") {
            LiquidGlassSectionHeader(title = "外观")
            Ios26GroupedCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Ios26SegmentedControl(
                        options = AppThemeMode.entries.map { it.displayName },
                        selectedIndex = AppThemeMode.entries.indexOf(ThemeSettings.themeMode).coerceAtLeast(0),
                        onSelect = { idx ->
                            ThemeSettings.updateThemeMode(AppThemeMode.entries[idx])
                        },
                    )
                }
                Ios26HairlineDivider(startInset = 16.dp)
                Ios26ListRow(
                    title = "外观与材质设置",
                    subtitle = "强调色、动态壁纸取色与微信联动",
                    icon = MaterialSymbols.Outlined.Palette,
                    iconBg = iosPalette.orange,
                    trailingText = ThemeSettings.themeMode.displayName,
                    showChevron = true,
                    onClick = onJumpToSettings,
                )
            }
        }

        // 4. External Hub Only: Multi-User / Clone WeChat Root Manager
        if (shellMode == AppShellMode.EXTERNAL_HUB) {
            item(key = "overview_external_instances") {
                LiquidGlassSectionHeader(title = "主微信与分身")
                ExternalInstanceManagerCard()
            }
        }
    }
}

@Composable
private fun ExternalHubProfileCard(
    enabledCount: Int,
    totalCount: Int,
    onOpenWeChat: () -> Unit,
) {
    val iosPalette = LocalIos26Palette.current
    val badgeShape = RoundedCornerShape(14.dp)

    Ios26GroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(badgeShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                iosPalette.blue,
                                iosPalette.cyan,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.escareal_glass_mark),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Escareal WeChat",
                    style = Ios26Typography.title3Emphasized,
                    color = iosPalette.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "版本 ${BuildConfig.VERSION_NAME} · 已启用 $enabledCount / $totalCount 项",
                    style = Ios26Typography.footnote,
                    color = iosPalette.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "外部与微信内共享同一套 iOS 26 设计系统",
                    style = Ios26Typography.footnote,
                    color = iosPalette.labelTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Ios26HairlineDivider(startInset = 16.dp)

        // Single prominent Tinted Liquid Glass CTA on Overview (strict Apple max-1-Tinted discipline).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Ios26GlassPillButton(
                text = "前往微信体验",
                onClick = onOpenWeChat,
                backdrop = null,
                variant = Ios26GlassVariant.TINTED,
                tint = iosPalette.accent,
                leadingIcon = MaterialSymbols.Outlined.Open_in_new,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ExternalInstanceManagerCard() {
    val iosPalette = LocalIos26Palette.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var instances by remember { mutableStateOf(emptyList<InstanceControl.Instance>()) }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("扫描本机主微信（User 0）与分身/多用户实例（需 Root 授权）") }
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

    Ios26GroupedCard {
        Ios26ListRow(
            title = "多用户与分身作用域",
            subtitle = statusText,
            icon = MaterialSymbols.Outlined.Devices,
            iconBg = iosPalette.cyan,
        )

        if (instances.isNotEmpty()) {
            instances.forEach { inst ->
                Ios26HairlineDivider(startInset = 16.dp)
                val injectLabel = when {
                    inst.loaded && inst.menuReady -> "已注入 · 入口就绪"
                    inst.loaded -> "已检测到注入"
                    inst.running -> "运行中 · 未确认注入"
                    else -> "未运行"
                }
                Ios26SwitchRow(
                    title = WeChatTargets.labelFor(inst.userId),
                    subtitle = "User ${inst.userId} · $injectLabel",
                    checked = inst.enabled,
                    enabled = !busy,
                    onCheckedChange = { next -> runScanOrToggle(inst.userId, next) },
                )
            }
        }

        Ios26HairlineDivider(startInset = 16.dp)

        // Authentic Apple Settings full-width tinted action row (like "Sign Out" / "Check Now")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = !busy,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = { runScanOrToggle() },
                )
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (busy) "正在检测实例…" else "检测主微信与分身",
                style = Ios26Typography.bodyEmphasized,
                color = if (busy) iosPalette.labelTertiary else iosPalette.accent,
                textAlign = TextAlign.Center,
            )
        }
    }
}
