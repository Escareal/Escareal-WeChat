package com.github.wekite.activity.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Arrow_back
import com.composables.icons.materialsymbols.outlined.Block
import com.composables.icons.materialsymbols.outlined.Camera
import com.composables.icons.materialsymbols.outlined.Chat
import com.composables.icons.materialsymbols.outlined.Imagesearch_roller
import com.composables.icons.materialsymbols.outlined.Package_2
import com.composables.icons.materialsymbols.outlined.Settings
import com.composables.icons.materialsymbols.outlined.Tune
import com.composables.icons.materialsymbols.outlined.Wand_stars
import com.composables.icons.materialsymbols.outlinedfilled.Settings
import com.composables.icons.materialsymbols.outlinedfilled.Tune
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.FloatingBottomBar
import com.github.wekite.ui.content.FloatingBottomBarDefaults
import com.github.wekite.ui.content.FloatingBottomBarItem
import com.github.wekite.ui.content.MiuixStackNavigator
import com.github.wekite.ui.content.liquid.GlassTier
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.LiquidSettingsScene
import com.github.wekite.ui.content.liquid.LocalReducedMotion
import com.github.wekite.ui.content.liquid.LocalSettingsGlassBackdrop
import com.github.wekite.ui.content.liquid.groupedGlassSurface
import com.github.wekite.ui.content.liquid.ios26LiquidGlass
import com.github.wekite.ui.content.liquid.liquidTouchDeform
import com.github.wekite.ui.content.liquid.rememberCombinedBackdrop
import com.github.wekite.ui.content.liquid.rememberLiquidGlassInteractionState
import com.github.wekite.ui.content.liquid.settingsGlassSurface
import com.github.wekite.ui.utils.theme.ModuleTheme
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.WeLogger
import com.github.wekite.utils.android.showToast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import androidx.compose.material3.Icon as M3Icon
import androidx.compose.material3.Text as M3Text

const val EXTRA_SHOW_UPDATES = "dev.escareal.wechat.SHOW_UPDATES"

val LocalComponentActivity = staticCompositionLocalOf<ComponentActivity> { error("not provided") }

/**
 * Shared UI state for the current Android user's WeChat instance toggle.
 * Persisted truth always lives in [InstanceRuntime]; this holder keeps AccountGlassCard,
 * InstanceSelectionCard, and FeaturesPager instantaneously synchronized in the same Activity.
 */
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

/**
 * Shared revision bus for feature toggles and persisted preference refreshes (e.g. import/clear)
 * across FeaturesPager, CategoryDetailScreen, search results, and SettingsPager.
 */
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
            CompositionLocalProvider(
                LocalComponentActivity provides this
            ) {
                val dark = ThemeSettings.themeMode.resolve()
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                ModuleTheme(darkTheme = dark) {
                    SettingsRoot(onFinish = { finish() })
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Feature categories (name -> icon)
// ---------------------------------------------------------------------------

val FEATURE_CATEGORIES = listOf(
    "界面美化" to MaterialSymbols.Outlined.Imagesearch_roller,
    "聊天" to MaterialSymbols.Outlined.Chat,
    "去广告" to MaterialSymbols.Outlined.Block,
    "朋友圈" to MaterialSymbols.Outlined.Camera,
    "小程序" to MaterialSymbols.Outlined.Package_2,
    "系统与隐私" to MaterialSymbols.Outlined.Wand_stars,
)

// ---------------------------------------------------------------------------
//  Root: two-tab pager + floating bottom bar, with category & section drill-down
// ---------------------------------------------------------------------------

/** Navigation targets for the Settings activity's stack. */
private sealed interface SettingsNavTarget {
    data object Main : SettingsNavTarget
    data class Category(val name: String) : SettingsNavTarget
    data class Section(val section: SettingsSection) : SettingsNavTarget
    data object License : SettingsNavTarget
}

@Composable
private fun SettingsRoot(onFinish: () -> Unit) {
    val activity = LocalComponentActivity.current
    val instanceState = remember { InstanceEnabledStateHolder(InstanceRuntime.enabled()) }
    var welcomeDismissedForSession by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(activity, instanceState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                instanceState.refresh()
                SettingsFeatureToggleBus.notifyChanged()
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val stack = remember {
        mutableStateListOf<SettingsNavTarget>(SettingsNavTarget.Main)
    }
    val pagerState = rememberPagerState(pageCount = { TAB_ITEMS.size })
    val scope = rememberCoroutineScope()

    CompositionLocalProvider(LocalInstanceEnabledState provides instanceState) {
        MiuixStackNavigator(stack = stack, onExitRoot = onFinish) { screen, push, pop ->
            val isTopScreen = screen == stack.lastOrNull()
            CompositionLocalProvider(LocalIsTopSettingsScreen provides isTopScreen) {
                LiquidSettingsScene {
                    if (screen == SettingsNavTarget.Main) {
                        ProjectWelcomeDialog(
                            dismissedForSession = welcomeDismissedForSession,
                            onDismissForSession = { welcomeDismissedForSession = true },
                        )
                    }
                    when (screen) {
                        SettingsNavTarget.Main -> MainPagerScreen(
                            pagerState = pagerState,
                            onOpenCategory = { push(SettingsNavTarget.Category(it)) },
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

                        SettingsNavTarget.License -> LicenseScreen(
                            onBack = pop,
                        )
                    }
                }
            }
        }
    }

    // Back unwinds one level at a time: sub-screens first (handled by the navigator's own
    // predictive-back pop), then the first tab, then finish.
    BackHandler(enabled = stack.size == 1 && pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }
}

@Composable
private fun MainPagerScreen(
    pagerState: PagerState,
    onOpenCategory: (String) -> Unit,
    onOpenLicense: () -> Unit,
    onOpenSection: (SettingsSection) -> Unit,
) {
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()
    val contentBackdrop = rememberLayerBackdrop()
    val sceneBackdrop = LocalSettingsGlassBackdrop.current
    val backdrop = if (sceneBackdrop != null) rememberCombinedBackdrop(sceneBackdrop, contentBackdrop) else contentBackdrop
    val useBlur = sceneBackdrop != null
    val barBottomPadding = 12.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (useBlur) Modifier.layerBackdrop(contentBackdrop) else Modifier),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { it },
            ) { page ->
                when (page) {
                    0 -> FeaturesPager(onOpenCategory = onOpenCategory)
                    else -> SettingsPager(
                        onOpenLicense = onOpenLicense,
                        onOpenSection = onOpenSection,
                    )
                }
            }
        }

        val haptic = LocalHapticFeedback.current

        FloatingBottomBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(bottom = barBottomPadding),
            selectedIndex = { pagerState.targetPage },
            // Track the pager's fractional scroll 1:1 during a finger swipe; a tab *tap*
            // (programmatic animateScrollToPage, isDragged == false) springs the pill across
            // with the press/glass bulge instead of a flat translate.
            progress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            isTracking = { isDragged },
            onSelected = { scope.launch { pagerState.animateScrollToPage(it) } },
            backdrop = backdrop,
            tabsCount = TAB_ITEMS.size,
            isBlurEnabled = useBlur,
            // 与微信首页悬浮导航栏(ReplaceNavigationBar)宽度一致: 全宽-左右16dp
            fullWidth = true,
            darkTheme = ThemeSettings.themeMode.resolve(),
            colors = FloatingBottomBarDefaults.colors(
                containerColor = MiuixTheme.colorScheme.surfaceContainer,
                indicatorColor = MiuixTheme.colorScheme.primary,
                contentColor = MiuixTheme.colorScheme.onSurfaceSecondary,
                activeContentColor = MiuixTheme.colorScheme.primary,
            ),
        ) {
            // Key the fill crossfade to targetPage (same driver as the pill), not
            // settledPage — settledPage only updates when animateScrollToPage fully
            // finishes, so the icon would fill a beat after the pill has arrived.
            val target = pagerState.targetPage
            val reducedMotion = LocalReducedMotion.current
            TAB_ITEMS.forEachIndexed { index, item ->
                FloatingBottomBarItem(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                    modifier = Modifier.defaultMinSize(minWidth = 76.dp),
                ) {
                    Crossfade(
                        targetState = index == target,
                        animationSpec = tween(if (reducedMotion) 0 else 150),
                        label = "navIcon",
                    ) { selected ->
                        M3Icon(
                            imageVector = if (selected) item.filled else item.outlined,
                            contentDescription = item.label,
                        )
                    }
                    M3Text(
                        text = item.label,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (index == target) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private data class NavItem(val label: String, val outlined: ImageVector, val filled: ImageVector)

private val TAB_ITEMS = listOf(
    NavItem("功能", MaterialSymbols.Outlined.Tune, MaterialSymbols.OutlinedFilled.Tune),
    NavItem("设置", MaterialSymbols.Outlined.Settings, MaterialSymbols.OutlinedFilled.Settings),
)

/** Legacy constant kept for compatibility; prefer [contentBottomInset] for system bar awareness. */
val CONTENT_BOTTOM_INSET = 92.dp

/** Computes dynamic bottom clearance respecting system navigation bars and optional floating bar. */
@Composable
internal fun contentBottomInset(hasFloatingBar: Boolean = true): Dp {
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    return SettingsUiLogic.computeBottomInsetDp(navBottomDp, hasFloatingBar).dp
}

/** Unified circular iOS 26 Liquid Glass back button across all detail/sub-screens. */
@Composable
internal fun SettingsBackButton(onClick: () -> Unit) {
    val dark = ThemeSettings.themeMode.resolve()
    val reducedMotion = LocalReducedMotion.current
    val backdrop = LocalSettingsGlassBackdrop.current
    val interactionState = rememberLiquidGlassInteractionState()
    Box(
        modifier = Modifier
            .padding(start = 8.dp)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .liquidTouchDeform(
                    interactionState = interactionState,
                    reducedMotion = reducedMotion,
                    maxTiltDegrees = 5f,
                    maxStretch = 0.06f,
                )
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    dark = dark,
                    tier = GlassTier.LENS_PILL,
                    shape = RoundedCornerShape(999.dp),
                    interactionState = interactionState,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MaterialSymbols.Outlined.Arrow_back,
                contentDescription = "返回",
                modifier = Modifier.size(20.dp),
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
    }
}

internal val SettingsHeaderShape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)

// ---------------------------------------------------------------------------
//  Shared scaffold: miuix Scaffold + collapsing TopAppBar + scrollable column
// ---------------------------------------------------------------------------

@Composable
fun MiuixListScaffold(
    title: String,
    navigationIcon: @Composable (() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val scene = LocalSettingsGlassBackdrop.current
    val scrollingLayer = if (scene != null) rememberLayerBackdrop() else null
    val headerBackdrop = if (scrollingLayer != null && scene != null) {
        rememberCombinedBackdrop(scene, scrollingLayer)
    } else scene
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsHeaderShape)
                    .clipToBounds()
                    .settingsGlassSurface(
                        shape = SettingsHeaderShape,
                        backdrop = headerBackdrop,
                        tier = GlassTier.FLOATING_BAR,
                    ),
                color = Color.Transparent,
                title = title,
                scrollBehavior = scrollBehavior,
                navigationIcon = { navigationIcon?.invoke() },
            )
        },
        popupHost = {},
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .then(scrollingLayer?.let { Modifier.layerBackdrop(it) } ?: Modifier)
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 16.dp),
            contentPadding = innerPadding,
            overscrollEffect = null,
            content = content,
        )
    }
}

// ---------------------------------------------------------------------------
//  Grouped card: emit each row as its own LazyColumn item so the list stays
//  virtualized, while continuous perimeter strokes make rows read as one card.
// ---------------------------------------------------------------------------

/** Keeps long lists lazy, with a seamless grouped glass surface on each virtualized row. */
@Composable
fun Modifier.groupedCardItem(index: Int, count: Int): Modifier =
    fillMaxWidth().groupedGlassSurface(index, count)

// ---------------------------------------------------------------------------
//  Shared feature row (miuix) — used by category detail, search, and sections
// ---------------------------------------------------------------------------

/**
 * Unified feature entry that renders [FeatureRow] together with the feature's custom [BaseFeature.Ui]
 * only while its host screen is at the top of the navigation stack (preventing duplicate dialogs when
 * multiple screens remain composed simultaneously).
 */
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

@Composable
fun FeatureRow(
    item: BaseFeature,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    if (item !is SwitchFeature) {
        BasicComponent(
            title = item.name,
            summary = item.description.ifBlank { null },
        )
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
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme

    DisposableEffect(item, configKey) {
        val callback = Runnable { latestOnCheckedChange(item.isEnabled) }
        item.addToggleCompletionCallback(callback)
        onDispose { item.removeToggleCompletionCallback(callback) }
    }

    fun toggle(requested: Boolean) {
        if (!InstanceRuntime.enabled()) {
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
    BasicComponent(
        onClick = if (clickableItem != null) {
            {
                runCatching { clickableItem.onClick(context) }
                    .onFailure { WeLogger.e("SettingsActivity", "onClick failed for ${item.displayName}", it) }
            }
        } else {
            { toggle(!checked) }
        },
        endActions = {
            if (clickableItem == null || !clickableItem.noSwitchWidget) {
                Switch(checked = checked, onCheckedChange = { toggle(it) })
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = BasicComponentDefaults.titleColor().color,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (clickableItem != null) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Settings,
                        contentDescription = "可配置功能",
                        modifier = Modifier.size(16.dp),
                        tint = scheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.width(6.dp))
                // 小问号帮助按钮：点击展开重点说明
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (showHelp) scheme.primary.copy(alpha = 0.20f)
                            else scheme.onSurfaceVariantSummary.copy(alpha = 0.12f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (showHelp) scheme.primary.copy(alpha = 0.55f)
                            else scheme.onSurfaceVariantSummary.copy(alpha = 0.25f),
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showHelp = !showHelp },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (showHelp) scheme.primary else scheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (requiresRestart) {
                Text(
                    text = "需重启微信生效",
                    fontSize = 11.sp,
                    color = scheme.primary.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            if (riskWarning != null) {
                Text(
                    text = "⚠ $riskWarning",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = if (dark) Color(0xFFFFB74D) else Color(0xFFB45309),
                    modifier = Modifier.padding(top = 3.dp),
                )
            }

            AnimatedVisibility(visible = showHelp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, end = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (dark) Color.White.copy(alpha = 0.07f)
                            else Color(0xFF0E2A47).copy(alpha = 0.05f),
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = helpSummary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = BasicComponentDefaults.summaryColor().color,
                    )
                }
            }
        }
    }
}
