package com.github.wekite.ui.content.liquid

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Arrow_back
import com.composables.icons.materialsymbols.outlined.Check
import com.composables.icons.materialsymbols.outlined.Info
import com.github.wekite.activity.settings.SettingsUiLogic
import com.github.wekite.ui.ios26.Ios26Colors
import com.github.wekite.ui.ios26.Ios26FloatingTabBar
import com.github.wekite.ui.ios26.Ios26GlassAlert
import com.github.wekite.ui.ios26.Ios26GlassOrbButton
import com.github.wekite.ui.ios26.Ios26GlassPartialSheet
import com.github.wekite.ui.ios26.Ios26GlassPillButton
import com.github.wekite.ui.ios26.Ios26GlassVariant
import com.github.wekite.ui.ios26.Ios26GroupedCard
import com.github.wekite.ui.ios26.Ios26HairlineDivider
import com.github.wekite.ui.ios26.Ios26ListRow
import com.github.wekite.ui.ios26.Ios26Radii
import com.github.wekite.ui.ios26.Ios26ScrollEdge
import com.github.wekite.ui.ios26.Ios26ScrollEdgeEffect
import com.github.wekite.ui.ios26.Ios26SecondaryPillButton
import com.github.wekite.ui.ios26.Ios26SegmentedControl
import com.github.wekite.ui.ios26.Ios26Switch
import com.github.wekite.ui.ios26.Ios26TabItem
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Backdrop
import com.github.wekite.ui.ios26.LocalIos26Palette
import com.github.wekite.ui.ios26.ios26LiquidGlass
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

// =============================================================================
// 1. Semantic Palette & Typography Tokens (Strictly Apple iOS 26 — 2025)
// =============================================================================

@Immutable
data class LiquidPalette(
    val isDark: Boolean,
    val accent: Color,
    val accentSolid: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val divider: Color,
    val recessedWell: Color,
    val recessedBorder: Color,
    val modalSurface: Color,
    val modalRimTop: Color,
    val modalRimBottom: Color,
    val scrim: Color,
    val switchOnTrack: Color,
    val switchOffTrack: Color,
)

@Composable
fun rememberLiquidPalette(
    dark: Boolean,
    accentOverride: Color? = null,
): LiquidPalette {
    val accent = accentOverride?.takeIf { it != Color.Unspecified }
        ?: if (dark) Ios26Colors.blueDark else Ios26Colors.blue
    return remember(dark, accent) {
        if (dark) {
            LiquidPalette(
                isDark = true,
                accent = accent,
                accentSolid = accent,
                accentSoft = accent.copy(alpha = 0.22f),
                onAccent = contrastForegroundFor(accent),
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0x99EBEBF5),
                textTertiary = Color(0x4DEBEBF5),
                success = Ios26Colors.greenDark,
                warning = Ios26Colors.orangeDark,
                danger = Ios26Colors.redDark,
                divider = Color(0x8C545458),
                recessedWell = Color(0x3D767680),
                recessedBorder = Color.Transparent,
                modalSurface = Color(0xEA1C1C20),
                modalRimTop = Color.White.copy(alpha = 0.14f),
                modalRimBottom = Color.Transparent,
                scrim = Color(0x8F000000),
                switchOnTrack = Ios26Colors.greenDark,
                switchOffTrack = Color(0x3D767680),
            )
        } else {
            LiquidPalette(
                isDark = false,
                accent = accent,
                accentSolid = accent,
                accentSoft = accent.copy(alpha = 0.12f),
                onAccent = contrastForegroundFor(accent),
                textPrimary = Color(0xFF000000),
                textSecondary = Color(0x993C3C43),
                textTertiary = Color(0x4D3C3C43),
                success = Ios26Colors.green,
                warning = Ios26Colors.orange,
                danger = Ios26Colors.red,
                divider = Color(0x1F000000),
                recessedWell = Color(0x1F767680),
                recessedBorder = Color.Transparent,
                modalSurface = Color(0xF2F7F7FA),
                modalRimTop = Color.White.copy(alpha = 0.55f),
                modalRimBottom = Color.Transparent,
                scrim = Color(0x3B29293A),
                switchOnTrack = Ios26Colors.green,
                switchOffTrack = Color(0x1F767680),
            )
        }
    }
}

val LocalLiquidPalette = staticCompositionLocalOf {
    LiquidPalette(
        isDark = false,
        accent = Ios26Colors.blue,
        accentSolid = Ios26Colors.blue,
        accentSoft = Ios26Colors.blue.copy(alpha = 0.12f),
        onAccent = Color.White,
        textPrimary = Color(0xFF000000),
        textSecondary = Color(0x993C3C43),
        textTertiary = Color(0x4D3C3C43),
        success = Ios26Colors.green,
        warning = Ios26Colors.orange,
        danger = Ios26Colors.red,
        divider = Color(0x1F000000),
        recessedWell = Color(0x1F767680),
        recessedBorder = Color.Transparent,
        modalSurface = Color(0xF2F7F7FA),
        modalRimTop = Color.White.copy(alpha = 0.55f),
        modalRimBottom = Color.Transparent,
        scrim = Color(0x3B29293A),
        switchOnTrack = Ios26Colors.green,
        switchOffTrack = Color(0x1F767680),
    )
}

object LiquidType {
    val largeTitle = Ios26Typography.largeTitleEmphasized
    val floatingTitle = Ios26Typography.headline
    val sectionTitle = Ios26Typography.footnote
    val cardTitle = Ios26Typography.headline
    val rowTitle = Ios26Typography.body
    val rowBody = Ios26Typography.footnote
    val caption = Ios26Typography.footnote
    val micro = Ios26Typography.caption2Emphasized
}

// =============================================================================
// 2. Plane 1 Floating iOS 26 Navigation Bar + Edge-to-Edge LiquidGlassScaffold
// =============================================================================

@Composable
fun LiquidGlassOrbButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalIos26Backdrop.current,
    tint: Color = LocalIos26Palette.current.labelPrimary,
    orbSize: Dp = Ios26Radii.navOrb,
    iconSize: Dp = 23.dp,
    tier: GlassTier = GlassTier.LENS_PILL,
    spec: LiquidGlassSpec = LiquidGlassSpec.forTier(tier),
    enabled: Boolean = true,
) {
    Box(modifier = modifier) {
        Ios26GlassOrbButton(
            icon = icon,
            contentDescription = contentDescription,
            onClick = onClick,
            backdrop = backdrop,
            variant = if (tier == GlassTier.DROPLET) Ios26GlassVariant.CLEAR else Ios26GlassVariant.REGULAR_SMALL,
            iconTint = tint,
            enabled = enabled,
        )
    }
}

/**
 * Ground-up Apple iOS 26 Navigation Scaffold:
 * - Plane 0 scrollable InsetGrouped content (`LazyColumn`) receives ONLY `sceneBackdrop` (zero RenderNode cycles).
 * - Plane 1 floating navigation chrome (`Ios26ScrollEdgeEffect(TOP)`, Back `44dp` Orb, Collapsing `RegularSmall`
 *   Title Pill, and trailing `Ios26GlassFusedCluster` / Orbs) receives `combinedBackdrop` so real scrolling cards
 *   softly blur and optically refract behind the floating glass header.
 */
@Composable
fun LiquidGlassScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailingActions: (@Composable RowScope.(Backdrop?) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomInset: Dp = 104.dp,
    headerExtra: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val iosPalette = LocalIos26Palette.current
    val sceneBackdrop = LocalIos26Backdrop.current
    val scrollLayerBackdrop = if (sceneBackdrop != null) rememberLayerBackdrop() else null
    val headerBackdrop = if (sceneBackdrop != null && scrollLayerBackdrop != null) {
        rememberCombinedBackdrop(sceneBackdrop, scrollLayerBackdrop)
    } else {
        sceneBackdrop
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hasTopChrome = onBack != null || trailingActions != null
    val contentTopPadding = if (hasTopChrome) statusBarTop + 62.dp else statusBarTop + 18.dp

    val density = LocalDensity.current
    val collapseDistancePx = with(density) { (if (subtitle.isNullOrBlank()) 64.dp else 88.dp).toPx() }
    val collapse by remember(listState, collapseDistancePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / collapseDistancePx).coerceIn(0f, 1f)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Plane 0 Content Layer: strictly receives ONLY sceneBackdrop (never scrollLayerBackdrop).
        CompositionLocalProvider(
            LocalIos26Backdrop provides sceneBackdrop,
            LocalSettingsGlassBackdrop provides sceneBackdrop,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(scrollLayerBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentTopPadding,
                    bottom = bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                item(key = "__ios26_large_title__") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 14.dp)
                            .graphicsLayer { alpha = (1f - collapse * 1.35f).coerceIn(0f, 1f) },
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = title,
                            style = Ios26Typography.largeTitleEmphasized,
                            color = iosPalette.labelPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = Ios26Typography.subheadline,
                                color = iosPalette.labelSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        headerExtra?.invoke()
                    }
                }
                content()
            }
        }

        // Plane 1 Floating Navigation Chrome: receives combinedBackdrop (scene + live scrolled content).
        CompositionLocalProvider(
            LocalIos26Backdrop provides headerBackdrop,
            LocalSettingsGlassBackdrop provides headerBackdrop,
        ) {
            Ios26ScrollEdgeEffect(
                backdrop = headerBackdrop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                edge = Ios26ScrollEdge.TOP,
                height = statusBarTop + 84.dp,
                progress = collapse,
                palette = iosPalette,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = statusBarTop + 6.dp, start = 12.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (onBack != null) {
                        Ios26GlassOrbButton(
                            icon = MaterialSymbols.Outlined.Arrow_back,
                            contentDescription = "返回",
                            onClick = onBack,
                            backdrop = headerBackdrop,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (collapse > 0.01f) {
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .graphicsLayer {
                                    alpha = collapse
                                    translationY = (1f - collapse) * 8.dp.toPx()
                                }
                                .ios26LiquidGlass(
                                    backdrop = headerBackdrop,
                                    variant = Ios26GlassVariant.REGULAR_SMALL,
                                    cornerRadius = 22.dp,
                                    palette = iosPalette,
                                )
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title,
                                style = Ios26Typography.headline,
                                color = iosPalette.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    trailingActions?.invoke(this, headerBackdrop)
                }
            }
        }
    }
}

// =============================================================================
// 3. Authentic Apple iOS 26 Switch (64x28dp track, 39x24dp knob melting to CLEAR)
// =============================================================================

@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = LocalIos26Palette.current.green,
    contentDescription: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    Ios26Switch(
        checked = checked,
        onCheckedChange = { next ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCheckedChange(next)
        },
        modifier = modifier,
        enabled = enabled,
    )
}

// =============================================================================
// 4. Flat Apple iOS 26 Segmented Control (Plane 0 — NOT Glass)
// =============================================================================

@Composable
fun LiquidGlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    Ios26SegmentedControl(
        options = options,
        selectedIndex = safeIndex,
        onSelect = { idx ->
            if (idx != safeIndex) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(idx)
            }
        },
        modifier = modifier,
    )
}

// =============================================================================
// 5. Apple iOS 26 InsetGrouped Sections & Rows
// =============================================================================

@Composable
fun LiquidGlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val iosPalette = LocalIos26Palette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = Ios26Typography.footnote,
            color = iosPalette.labelSecondary,
            modifier = Modifier.semantics { heading() },
        )
        trailing?.invoke()
    }
}

@Composable
fun LiquidGlassRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    iconAccent: Color = LocalIos26Palette.current.accent,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    trailingText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Ios26ListRow(
            title = title,
            subtitle = summary?.takeIf { it.isNotBlank() },
            icon = icon,
            iconBg = if (icon != null) iconAccent else null,
            trailingText = trailingText?.takeIf { it.isNotBlank() },
            showChevron = showChevron,
            enabled = enabled,
            onClick = onClick,
            trailing = trailing,
        )
    }
}

@Composable
fun LiquidGlassSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    iconAccent: Color = LocalIos26Palette.current.accent,
    enabled: Boolean = true,
) {
    LiquidGlassRow(
        title = title,
        summary = summary,
        icon = icon,
        iconAccent = iconAccent,
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        modifier = modifier,
        trailing = {
            LiquidGlassSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                contentDescription = title,
            )
        },
    )
}

@Composable
fun LiquidGlassStatusBanner(
    text: String,
    accent: Color,
    icon: ImageVector = MaterialSymbols.Outlined.Info,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val iosPalette = LocalIos26Palette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = if (iosPalette.dark) 0.18f else 0.11f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = accent,
        )
        Text(
            text = text,
            style = Ios26Typography.footnote,
            color = iosPalette.labelPrimary,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Ios26SecondaryPillButton(
                text = actionLabel,
                onClick = onAction,
            )
        }
    }
}

// =============================================================================
// 6. Signature Apple iOS 26 Floating Liquid Glass Bottom Tab Bar + Scroll Edge
// =============================================================================

@Immutable
data class LiquidDockTab(
    val label: String,
    val outlined: ImageVector,
    val filled: ImageVector,
)

@Composable
fun LiquidGlassFloatingDock(
    tabs: List<LiquidDockTab>,
    selectedIndex: () -> Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    isTracking: (() -> Boolean)? = null,
    onSearchClick: (() -> Unit)? = null,
) {
    if (tabs.isEmpty()) return
    val iosPalette = LocalIos26Palette.current
    val haptic = LocalHapticFeedback.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val iosTabs = remember(tabs) {
        tabs.map { Ios26TabItem(label = it.label, outlined = it.outlined, filled = it.filled) }
    }
    val current = selectedIndex().coerceIn(0, iosTabs.lastIndex)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Soft 10dp Apple Scroll Edge Effect so cards glide & blur gracefully beneath the Tab Bar.
        Ios26ScrollEdgeEffect(
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            edge = Ios26ScrollEdge.BOTTOM,
            height = 96.dp + navBottom,
            progress = 1f,
            palette = iosPalette,
        )

        Ios26FloatingTabBar(
            tabs = iosTabs,
            selectedIndex = current,
            onSelected = { idx ->
                if (idx != current) {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
                onSelected(idx)
            },
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp + navBottom),
        )
    }
}

// =============================================================================
// 7. Apple iOS 26 Liquid Glass Alerts (r=34dp) & Partial Sheets (r=38dp)
// =============================================================================

@Composable
fun LiquidGlassModal(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    subtitle: String? = null,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!show) return
    val iosPalette = LocalIos26Palette.current
    val maxModalHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    val blocker = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = dismissOnClickOutside,
            dismissOnBackPress = dismissOnBackPress,
        ),
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(0f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && window != null) {
                runCatching {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    val lp = window.attributes
                    lp.blurBehindRadius = 40
                    window.attributes = lp
                }
            }
        }

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(iosPalette.alertScrim)
                    .clickable(
                        enabled = dismissOnClickOutside,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .widthIn(max = 420.dp)
                    .heightIn(max = maxModalHeight)
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        backdrop = null,
                        variant = Ios26GlassVariant.REGULAR_MEDIUM,
                        cornerRadius = Ios26Radii.alert,
                        palette = iosPalette,
                    )
                    .clickable(
                        interactionSource = blocker,
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = title,
                        style = Ios26Typography.title2Emphasized,
                        color = iosPalette.labelPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = Ios26Typography.footnote,
                            color = iosPalette.labelSecondary,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
                if (footer != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = footer,
                    )
                }
            }
        }
    }
}

@Composable
fun LiquidGlassConfirmModal(
    show: Boolean,
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    dismissText: String = "取消",
    isDestructive: Boolean = false,
) {
    val iosPalette = LocalIos26Palette.current
    val stackButtons = SettingsUiLogic.shouldStackDialogButtons(LocalDensity.current.fontScale)
    val confirmTint = if (isDestructive) iosPalette.red else iosPalette.accent

    Ios26GlassAlert(
        show = show,
        title = title,
        message = message,
        onDismiss = onDismiss,
        content = if (isDestructive) {
            {
                LiquidGlassStatusBanner(
                    text = "不可逆操作，请确认后再继续",
                    accent = iosPalette.red,
                )
            }
        } else null,
        actions = {
            if (stackButtons) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Ios26GlassPillButton(
                        text = confirmText,
                        onClick = onConfirm,
                        backdrop = null,
                        variant = Ios26GlassVariant.TINTED,
                        tint = confirmTint,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Ios26SecondaryPillButton(
                        text = dismissText,
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Ios26SecondaryPillButton(
                    text = dismissText,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                Ios26GlassPillButton(
                    text = confirmText,
                    onClick = onConfirm,
                    backdrop = null,
                    variant = Ios26GlassVariant.TINTED,
                    tint = confirmTint,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    )
}

@Composable
fun <T> LiquidGlassOptionSheet(
    show: Boolean,
    title: String,
    entries: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onDismiss: () -> Unit,
    onSelected: (T) -> Unit,
) {
    val iosPalette = LocalIos26Palette.current
    Ios26GlassPartialSheet(
        show = show,
        title = title,
        onDismiss = onDismiss,
    ) {
        Ios26GroupedCard {
            entries.forEachIndexed { idx, entry ->
                val isSelected = entry == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = {
                                onSelected(entry)
                                onDismiss()
                            },
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = labelOf(entry),
                        style = Ios26Typography.body,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) iosPalette.accent else iosPalette.labelPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Check,
                            contentDescription = "已选中",
                            modifier = Modifier.size(20.dp),
                            tint = iosPalette.accent,
                        )
                    }
                }
                if (idx < entries.lastIndex) {
                    Ios26HairlineDivider(startInset = 16.dp)
                }
            }
        }
    }
}
