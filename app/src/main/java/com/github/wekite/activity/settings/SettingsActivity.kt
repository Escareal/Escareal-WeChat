package com.github.wekite.activity.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Block
import com.composables.icons.materialsymbols.outlined.Camera
import com.composables.icons.materialsymbols.outlined.Chat
import com.composables.icons.materialsymbols.outlined.Dashboard
import com.composables.icons.materialsymbols.outlined.Imagesearch_roller
import com.composables.icons.materialsymbols.outlined.Package_2
import com.composables.icons.materialsymbols.outlined.Settings
import com.composables.icons.materialsymbols.outlined.Tune
import com.composables.icons.materialsymbols.outlined.Wand_stars
import com.composables.icons.materialsymbols.outlinedfilled.Dashboard
import com.composables.icons.materialsymbols.outlinedfilled.Settings
import com.composables.icons.materialsymbols.outlinedfilled.Tune
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.MiuixStackNavigator
import com.github.wekite.ui.content.liquid.LiquidDockTab
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassFloatingDock
import com.github.wekite.ui.content.liquid.LiquidGlassSwitch
import com.github.wekite.ui.content.liquid.LiquidSettingsScene
import com.github.wekite.ui.content.liquid.LiquidType
import com.github.wekite.ui.content.liquid.LocalLiquidPalette
import com.github.wekite.ui.content.liquid.LocalSettingsGlassBackdrop
import com.github.wekite.ui.content.liquid.groupedGlassSurface
import com.github.wekite.ui.content.liquid.rememberCombinedBackdrop
import com.github.wekite.ui.utils.theme.ModuleTheme
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.WeLogger
import com.github.wekite.utils.android.showToast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

const val EXTRA_SHOW_UPDATES = "dev.escareal.wechat.SHOW_UPDATES"

val LocalComponentActivity = staticCompositionLocalOf<ComponentActivity> { error("not provided") }

@Stable
internal class InstanceEnabledStateHolder(initialEnabled: Boolean) {
    var enabled by mutableStateOf(initialEnabled)
        private set

    fun setLocal(value: Boolean) {
        enabled = value
    }

    fun refresh(): Boolean {
        val actual = InstanceRuntime.enabled()
        enabled = actual
        return actual
    }
}

internal val LocalInstanceEnabledState = staticCompositionLocalOf<InstanceEnabledStateHolder> {
    error("LocalInstanceEnabledState not provided")
}

internal val LocalIsTopSettingsScreen = staticCompositionLocalOf { true }

internal object SettingsFeatureToggleBus {
    var revision by mutableIntStateOf(0)
        private set

    fun notifyChanged() {
        revision++
    }
}

@Keep
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CompositionLocalProvider(LocalComponentActivity provides this) {
                val dark = ThemeSettings.themeMode.resolve()
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                ModuleTheme(darkTheme = dark) {
                    EscarealLiquidApp(
                        shellMode = AppShellMode.IN_WECHAT,
                        onFinish = { finish() },
                    )
                }
            }
        }
    }
}

val FEATURE_CATEGORIES = listOf(
    "界面美化" to MaterialSymbols.Outlined.Imagesearch_roller,
    "聊天" to MaterialSymbols.Outlined.Chat,
    "去广告" to MaterialSymbols.Outlined.Block,
    "朋友圈" to MaterialSymbols.Outlined.Camera,
    "小程序" to MaterialSymbols.Outlined.Package_2,
    "系统与隐私" to MaterialSymbols.Outlined.Wand_stars,
)

private val LIQUID_DOCK_TABS = listOf(
    LiquidDockTab("概览", MaterialSymbols.Outlined.Dashboard, MaterialSymbols.OutlinedFilled.Dashboard),
    LiquidDockTab("功能", MaterialSymbols.Outlined.Tune, MaterialSymbols.OutlinedFilled.Tune),
    LiquidDockTab("设置", MaterialSymbols.Outlined.Settings, MaterialSymbols.OutlinedFilled.Settings),
)

private sealed interface SettingsNavTarget {
    data object Main : SettingsNavTarget
    data class Category(val name: String) : SettingsNavTarget
    data class Section(val section: SettingsSection) : SettingsNavTarget
    data object Search : SettingsNavTarget
    data object License : SettingsNavTarget
}

/**
 * Unified iOS 26 Liquid Glass Application Shell shared identically by BOTH:
 * - External standalone launcher app ([AppShellMode.EXTERNAL_HUB])
 * - Built-in WeChat Settings ([AppShellMode.IN_WECHAT])
 */
@Composable
fun EscarealLiquidApp(
    shellMode: AppShellMode,
    onFinish: () -> Unit,
    darkOverride: Boolean? = null,
    initialTab: Int = 0,
    skipWelcome: Boolean = false,
) {
    val activity = LocalComponentActivity.current
    val instanceState = remember { InstanceEnabledStateHolder(runCatching { InstanceRuntime.enabled() }.getOrDefault(true)) }
    var welcomeDismissedForSession by rememberSaveable { mutableStateOf(skipWelcome) }

    DisposableEffect(activity, instanceState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                runCatching { instanceState.refresh() }
                SettingsFeatureToggleBus.notifyChanged()
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val stack = remember { mutableStateListOf<SettingsNavTarget>(SettingsNavTarget.Main) }
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(0, LIQUID_DOCK_TABS.lastIndex),
        pageCount = { LIQUID_DOCK_TABS.size },
    )
    val scope = rememberCoroutineScope()

    CompositionLocalProvider(LocalInstanceEnabledState provides instanceState) {
        MiuixStackNavigator(stack = stack, onExitRoot = onFinish) { screen, push, pop ->
            val isTopScreen = screen == stack.lastOrNull()
            CompositionLocalProvider(LocalIsTopSettingsScreen provides isTopScreen) {
                LiquidSettingsScene(darkOverride = darkOverride) {
                    if (screen == SettingsNavTarget.Main && !skipWelcome) {
                        ProjectWelcomeDialog(
                            dismissedForSession = welcomeDismissedForSession,
                            onDismissForSession = { welcomeDismissedForSession = true },
                        )
                    }
                    when (screen) {
                        SettingsNavTarget.Main -> MainLiquidPagerScreen(
                            shellMode = shellMode,
                            pagerState = pagerState,
                            onOpenCategory = { push(SettingsNavTarget.Category(it)) },
                            onOpenSearch = { push(SettingsNavTarget.Search) },
                            onOpenLicense = { push(SettingsNavTarget.License) },
                            onOpenSection = { push(SettingsNavTarget.Section(it)) },
                        )

                        is SettingsNavTarget.Category -> CategoryDetailScreen(
                            categoryName = screen.name,
                            onBack = pop,
                        )

                        is SettingsNavTarget.Section -> SettingsPager(
                            section = screen.section,
                            onBack = pop,
                            onOpenLicense = { push(SettingsNavTarget.License) },
                            onOpenSection = { push(SettingsNavTarget.Section(it)) },
                        )

                        SettingsNavTarget.Search -> GlobalSearchScreen(
                            onBack = pop,
                        )

                        SettingsNavTarget.License -> LicenseScreen(
                            onBack = pop,
                        )
                    }
                }
            }
        }
    }

    BackHandler(enabled = stack.size == 1 && pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }
}

@Composable
private fun MainLiquidPagerScreen(
    shellMode: AppShellMode,
    pagerState: PagerState,
    onOpenCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLicense: () -> Unit,
    onOpenSection: (SettingsSection) -> Unit,
) {
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()
    val contentBackdrop = rememberLayerBackdrop()
    val sceneBackdrop = LocalSettingsGlassBackdrop.current
    val dockBackdrop = if (sceneBackdrop != null) rememberCombinedBackdrop(sceneBackdrop, contentBackdrop) else contentBackdrop

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (sceneBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { it },
            ) { page ->
                when (page) {
                    0 -> OverviewPager(
                        shellMode = shellMode,
                        onOpenCategory = onOpenCategory,
                        onJumpToSettings = { scope.launch { pagerState.animateScrollToPage(2) } },
                        onOpenSearch = onOpenSearch,
                    )
                    1 -> FeaturesPager(
                        shellMode = shellMode,
                        onOpenCategory = onOpenCategory,
                    )
                    else -> SettingsPager(
                        onOpenLicense = onOpenLicense,
                        onOpenSection = onOpenSection,
                    )
                }
            }
        }

        // Signature Apple iOS 26 Floating Glass Tab Dock + Detached Circular Search Orb
        LiquidGlassFloatingDock(
            modifier = Modifier.align(Alignment.BottomCenter),
            tabs = LIQUID_DOCK_TABS,
            selectedIndex = { pagerState.targetPage },
            progress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            isTracking = { isDragged },
            onSelected = { idx -> scope.launch { pagerState.animateScrollToPage(idx) } },
            backdrop = if (sceneBackdrop != null) dockBackdrop else null,
            onSearchClick = onOpenSearch,
        )
    }
}

val CONTENT_BOTTOM_INSET = 104.dp

@Composable
internal fun contentBottomInset(hasFloatingBar: Boolean = true): Dp {
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    return (SettingsUiLogic.computeBottomInsetDp(navBottomDp, hasFloatingBar) + if (hasFloatingBar) 12 else 0).dp
}

@Composable
fun Modifier.groupedCardItem(index: Int, count: Int): Modifier =
    fillMaxWidth().groupedGlassSurface(index, count)

// ---------------------------------------------------------------------------
//  Shared Feature Row (100% Bespoke iOS 26 Liquid Glass — Zero Miuix Controls)
// ---------------------------------------------------------------------------

@Composable
internal fun FeatureEntryRow(
    item: BaseFeature,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FeatureRow(
        item = item,
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
    if (LocalIsTopSettingsScreen.current) {
        item.Ui()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeatureRow(
    item: BaseFeature,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalLiquidPalette.current

    if (item !is SwitchFeature) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.name,
                style = LiquidType.rowTitle,
                color = palette.textPrimary,
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                )
            }
        }
        return
    }

    val context = LocalComponentActivity.current
    val configKey = item.name
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)
    var showHelp by remember(item.name) { mutableStateOf(false) }
    val requiresRestart = remember(item.name) { FeatureUiMetadata.requiresRestart(item.name) }
    val riskWarning = remember(item.name) { FeatureUiMetadata.riskWarning(item.name) }
    val helpSummary = remember(item.name, item.description) {
        FeatureUiMetadata.helpSummary(item.name, item.description)
    }

    DisposableEffect(item, configKey) {
        val callback = Runnable { latestOnCheckedChange(item.isEnabled) }
        item.addToggleCompletionCallback(callback)
        onDispose { item.removeToggleCompletionCallback(callback) }
    }

    fun toggle(requested: Boolean) {
        if (context.packageName == com.github.wekite.constants.PackageNames.WECHAT && !InstanceRuntime.enabled()) {
            showToast(context, "请先启用当前微信实例并自行重启微信")
            return
        }
        if (item.onBeforeToggle(requested, context)) {
            WePrefs.putBool(configKey, requested)
            item.isEnabled = requested
            latestOnCheckedChange(requested)
            if (requiresRestart) {
                showToast(context, "「${item.name}」已保存，重启微信后生效")
            } else {
                showToast(context, "「${item.name}」已${if (requested) "开启" else "关闭"}（立即生效）")
            }
        }
    }

    val clickableItem = item as? ClickableFeature
    val rowClick: () -> Unit = if (clickableItem != null) {
        {
            runCatching { clickableItem.onClick(context) }
                .onFailure { WeLogger.e("SettingsActivity", "onClick failed for ${item.displayName}", it) }
        }
    } else {
        { toggle(!checked) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = rowClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = LiquidType.rowTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (clickableItem != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.accentSoft)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Outlined.Settings,
                                contentDescription = "可配置功能",
                                modifier = Modifier.size(12.dp),
                                tint = palette.accent,
                            )
                            Text(
                                text = "配置",
                                style = LiquidType.micro,
                                fontSize = 10.sp,
                                color = palette.accent,
                            )
                        }
                    }
                }

                // Tactile circular Liquid Glass help trigger
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (showHelp) palette.accentSoft else palette.recessedWell)
                        .border(
                            width = 0.9.dp,
                            color = if (showHelp) palette.accent.copy(alpha = 0.55f) else palette.recessedBorder,
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { showHelp = !showHelp },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (showHelp) palette.accent else palette.textSecondary,
                    )
                }
            }

            if (requiresRestart) {
                LiquidGlassBadge(
                    text = "需重启微信",
                    accent = palette.accent,
                    dark = palette.isDark,
                )
            }

            if (riskWarning != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.warning.copy(alpha = if (palette.isDark) 0.16f else 0.10f))
                        .border(0.75.dp, palette.warning.copy(alpha = if (palette.isDark) 0.34f else 0.22f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 5.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(palette.warning),
                    )
                    Text(
                        text = riskWarning,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            AnimatedVisibility(visible = showHelp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.recessedWell)
                        .border(0.75.dp, palette.recessedBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = helpSummary,
                        style = LiquidType.rowBody,
                        color = palette.textSecondary,
                    )
                }
            }
        }

        if (clickableItem == null || !clickableItem.noSwitchWidget) {
            LiquidGlassSwitch(
                checked = checked,
                contentDescription = item.name,
                onCheckedChange = { toggle(it) },
            )
        }
    }
}
