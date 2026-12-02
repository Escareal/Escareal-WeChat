package com.github.wekite.activity.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.Keep
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Account_circle
import com.composables.icons.materialsymbols.outlined.Add_circle
import com.composables.icons.materialsymbols.outlined.Article
import com.composables.icons.materialsymbols.outlined.Bug_report
import com.composables.icons.materialsymbols.outlined.Call
import com.composables.icons.materialsymbols.outlined.Camera
import com.composables.icons.materialsymbols.outlined.Chat
import com.composables.icons.materialsymbols.outlined.Checklist
import com.composables.icons.materialsymbols.outlined.Comedy_mask
import com.composables.icons.materialsymbols.outlined.Contact_page
import com.composables.icons.materialsymbols.outlined.Contacts
import com.composables.icons.materialsymbols.outlined.Home
import com.composables.icons.materialsymbols.outlined.Imagesearch_roller
import com.composables.icons.materialsymbols.outlined.Movie
import com.composables.icons.materialsymbols.outlined.Newspaper
import com.composables.icons.materialsymbols.outlined.Notifications
import com.composables.icons.materialsymbols.outlined.Package_2
import com.composables.icons.materialsymbols.outlined.Payments
import com.composables.icons.materialsymbols.outlined.Settings
import com.composables.icons.materialsymbols.outlined.Terminal
import com.composables.icons.materialsymbols.outlined.Tune
import com.composables.icons.materialsymbols.outlined.Wand_stars
import com.composables.icons.materialsymbols.outlinedfilled.Article
import com.composables.icons.materialsymbols.outlinedfilled.Home
import com.composables.icons.materialsymbols.outlinedfilled.Settings
import com.composables.icons.materialsymbols.outlinedfilled.Tune
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.utils.theme.ThemeSettings
import androidx.compose.ui.graphics.Color
import com.github.wekite.ui.content.FloatingBottomBar
import com.github.wekite.ui.content.FloatingBottomBarDefaults
import com.github.wekite.ui.content.FloatingBottomBarItem
import com.github.wekite.ui.content.MiuixStackNavigator
import com.github.wekite.ui.content.liquid.LiquidSettingsScene
import com.github.wekite.ui.content.liquid.LocalSettingsGlassBackdrop
import com.github.wekite.ui.content.liquid.rememberCombinedBackdrop
import com.github.wekite.ui.content.liquid.settingsGlassSurface
import androidx.core.view.WindowCompat
import com.github.wekite.ui.utils.theme.ModuleTheme
import com.github.wekite.utils.WeLogger
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Icon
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
                    if (intent.getBooleanExtra(EXTRA_SHOW_UPDATES, false)) {
                        LiquidSettingsScene {
                            MiuixListScaffold(title = "版本更新", navigationIcon = {
                                top.yukonga.miuix.kmp.basic.TextButton(text = "返回", onClick = { finish() })
                            }) { item { com.github.wekite.ui.content.liquid.LiquidGlassCard { UpdateSection(this@SettingsActivity) } } }
                        }
                    } else SettingsRoot(onFinish = { finish() }, showUpdates = false)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Feature categories (name -> icon)
// ---------------------------------------------------------------------------

val FEATURE_CATEGORIES = listOf(
    "聊天" to MaterialSymbols.Outlined.Chat,
    "联系人与群组" to MaterialSymbols.Outlined.Contacts,
    "红包与支付" to MaterialSymbols.Outlined.Payments,
    "朋友圈" to MaterialSymbols.Outlined.Camera,
    "音视频通话" to MaterialSymbols.Outlined.Call,
    "界面美化" to MaterialSymbols.Outlined.Imagesearch_roller,
    "公众号" to MaterialSymbols.Outlined.Newspaper,
    "小程序" to MaterialSymbols.Outlined.Package_2,
    "系统与隐私" to MaterialSymbols.Outlined.Wand_stars,
)

// ---------------------------------------------------------------------------
//  Root: three-tab pager + floating bottom bar, with category drill-down
// ---------------------------------------------------------------------------

/** Navigation targets for the Settings activity's stack. */
private sealed interface SettingsNavTarget {
    data object Main : SettingsNavTarget
    data class Category(val name: String) : SettingsNavTarget
    data class Section(val section: SettingsSection) : SettingsNavTarget
    data object License : SettingsNavTarget
}

@Composable
private fun SettingsRoot(onFinish: () -> Unit, showUpdates: Boolean) {
    val stack = remember {
        mutableStateListOf<SettingsNavTarget>(SettingsNavTarget.Main).apply {
            if (showUpdates) add(SettingsNavTarget.Section(SettingsSection.Updates))
        }
    }
    val pagerState = rememberPagerState(pageCount = { TAB_ITEMS.size })
    val scope = rememberCoroutineScope()

    MiuixStackNavigator(stack = stack, onExitRoot = onFinish) { screen, push, pop ->
        LiquidSettingsScene {
            if (!showUpdates && screen == SettingsNavTarget.Main) ProjectWelcomeDialog()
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
                )

                SettingsNavTarget.License -> LicenseScreen(
                    onBack = pop,
                )
            }
        }
    }

    // Back unwinds one level at a time: sub-screens first (handled by the navigator's own
    // predictive-back pop), then the home tab, then finish. Enabled only at the stack root so
    // this handler never shadows the navigator's — it is registered later, so it would
    // otherwise win and collapse the stack and the tab in a single press.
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
                    else -> SettingsPager(onOpenLicense = onOpenLicense)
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
                        animationSpec = tween(200),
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
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible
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

/** Bottom padding so scrollable content clears the floating bar. */
val CONTENT_BOTTOM_INSET = 88.dp

internal val SettingsHeaderShape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)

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
                modifier = Modifier.settingsGlassSurface(shape = SettingsHeaderShape, backdrop = headerBackdrop),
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
                .fillMaxHeight()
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
//  virtualized, while the per-corner squircle background makes the rows read as
//  one continuous card (round top on the first row, round bottom on the last).
// ---------------------------------------------------------------------------

/** Keeps long lists lazy, with a lightweight glass surface on each virtualized row. */
@Composable
fun Modifier.groupedCardItem(index: Int, count: Int): Modifier {
    val top = if (index == 0) 26.dp else 0.dp
    val bottom = if (index == count - 1) 26.dp else 0.dp
    return fillMaxWidth()
        .settingsGlassSurface(RoundedCornerShape(top, top, bottom, bottom), useLens = false)
}

// ---------------------------------------------------------------------------
//  Shared feature row (miuix) — used by category detail and search
// ---------------------------------------------------------------------------

@Composable
fun FeatureRow(
    item: BaseFeature,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val context = LocalComponentActivity.current
    val configKey = item.name

    DisposableEffect(configKey) {
        (item as SwitchFeature).setToggleCompletionCallback { onCheckedChange(item.isEnabled) }
        onDispose {}
    }

    fun toggle(requested: Boolean) {
        item as SwitchFeature
        if (!com.github.wekite.loader.target.InstanceRuntime.enabled()) {
            com.github.wekite.utils.android.showToast(context, "请先启用当前微信实例并自行重启微信")
            return
        }
        if (item.onBeforeToggle(requested, context)) {
            WePrefs.putBool(configKey, requested)
            item.isEnabled = requested
            onCheckedChange(requested)
        }
    }

    when (item) {
        is ClickableFeature -> BasicComponent(
            onClick = {
                runCatching { item.onClick(context) }
                    .onFailure { WeLogger.e("SettingsActivity", "onClick failed for ${item.displayName}", it) }
            },
            endActions = {
                if (!item.noSwitchWidget) {
                    Switch(checked = checked, onCheckedChange = { toggle(it) })
                }
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = BasicComponentDefaults.titleColor().color,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = MaterialSymbols.Outlined.Settings,
                    contentDescription = "Configurable",
                    modifier = Modifier
                        .padding(end = if (!item.noSwitchWidget) 8.dp else 0.dp)
                        .size(20.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text(
                text = item.description,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = BasicComponentDefaults.summaryColor().color,
            )
        }

        is SwitchFeature -> SwitchPreference(
            title = item.name,
            summary = item.description,
            checked = checked,
            onCheckedChange = { toggle(it) },
        )
    }
}
