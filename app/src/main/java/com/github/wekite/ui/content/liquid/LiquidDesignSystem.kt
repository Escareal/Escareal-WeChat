package com.github.wekite.ui.content.liquid

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Arrow_back
import com.composables.icons.materialsymbols.outlined.Check
import com.composables.icons.materialsymbols.outlined.Chevron_right
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Search
import com.github.wekite.activity.settings.SettingsUiLogic
import com.github.wekite.ui.content.animation.DampedDragAnimation
import com.github.wekite.ui.content.animation.InteractiveHighlight
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

// =============================================================================
// 1. Semantic Palette, Typography & Motion Tokens (Apple iOS 26 Liquid Glass)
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
    // Separate luminous glass ink accent from filled primary button fill so BOTH text-on-glass
    // and white-on-button achieve high contrast (>= 5.2:1) in Light AND Dark modes.
    val accent = accentOverride ?: if (dark) Color(0xFF5AC8FA) else Color(0xFF0064E0)
    val accentSolid = accentOverride ?: if (dark) Color(0xFF0A66E6) else Color(0xFF0062D6)
    return remember(dark, accent, accentSolid) {
        if (dark) {
            LiquidPalette(
                isDark = true,
                accent = accent,
                accentSolid = accentSolid,
                accentSoft = accent.copy(alpha = 0.20f),
                onAccent = contrastForegroundFor(accentSolid),
                textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0xFFAEAEB2),
                textTertiary = Color(0xFF8E8E93),
                success = Color(0xFF32D74B),
                warning = Color(0xFFFFB340),
                danger = Color(0xFFFF453A),
                divider = Color.White.copy(alpha = 0.12f),
                recessedWell = Color.White.copy(alpha = 0.09f),
                recessedBorder = Color.White.copy(alpha = 0.16f),
                modalSurface = Color(0xCC1C1C1E),
                modalRimTop = Color.White.copy(alpha = 0.36f),
                modalRimBottom = Color.White.copy(alpha = 0.12f),
                scrim = Color.Black.copy(alpha = 0.58f),
                switchOnTrack = Color(0xFF30D158),
                switchOffTrack = Color.White.copy(alpha = 0.18f),
            )
        } else {
            LiquidPalette(
                isDark = false,
                accent = accent,
                accentSolid = accentSolid,
                accentSoft = accent.copy(alpha = 0.12f),
                onAccent = contrastForegroundFor(accentSolid),
                textPrimary = Color(0xFF000000),
                textSecondary = Color(0xFF6E6E73),
                textTertiary = Color(0xFF8E8E93),
                success = Color(0xFF1E9E47),
                warning = Color(0xFFB45309),
                danger = Color(0xFFD92D20),
                divider = Color.Black.copy(alpha = 0.08f),
                recessedWell = Color.Black.copy(alpha = 0.05f),
                recessedBorder = Color.Black.copy(alpha = 0.07f),
                modalSurface = Color(0xD8FFFFFF),
                modalRimTop = Color.White.copy(alpha = 0.98f),
                modalRimBottom = Color.Black.copy(alpha = 0.10f),
                scrim = Color.Black.copy(alpha = 0.28f),
                switchOnTrack = Color(0xFF34C759),
                switchOffTrack = Color.Black.copy(alpha = 0.14f),
            )
        }
    }
}

val LocalLiquidPalette = staticCompositionLocalOf {
    LiquidPalette(
        isDark = false,
        accent = Color(0xFF0064E0),
        accentSolid = Color(0xFF0062D6),
        accentSoft = Color(0x210064E0),
        onAccent = Color.White,
        textPrimary = Color(0xFF0A1220),
        textSecondary = Color(0xFF36455C),
        textTertiary = Color(0xFF52627A),
        success = Color(0xFF1E9E47),
        warning = Color(0xFFB45309),
        danger = Color(0xFFD92D20),
        divider = Color(0x1A0B1F3A),
        recessedWell = Color(0x0F0B1F3A),
        recessedBorder = Color(0xB8FFFFFF),
        modalSurface = Color(0xF0F6FAFF),
        modalRimTop = Color(0xF5FFFFFF),
        modalRimBottom = Color(0x1F0B1F3A),
        scrim = Color(0x5706101F),
        switchOnTrack = Color(0xFF34C759),
        switchOffTrack = Color(0x240B1F3A),
    )
}

object LiquidType {
    val largeTitle = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
    )
    val floatingTitle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    )
    val sectionTitle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    )
    val cardTitle = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    )
    val rowTitle = TextStyle(
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
    )
    val rowBody = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.5.sp,
        fontWeight = FontWeight.Normal,
    )
    val caption = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
    val micro = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
}

// =============================================================================
// 2. Detached Floating iOS 26 Top Bar + Edge-to-Edge LiquidGlassScaffold
// =============================================================================

@Composable
fun LiquidGlassOrbButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalSettingsGlassBackdrop.current,
    tint: Color = LocalLiquidPalette.current.textPrimary,
    orbSize: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    tier: GlassTier = GlassTier.LENS_PILL,
    spec: LiquidGlassSpec = LiquidGlassSpec.forTier(tier),
    enabled: Boolean = true,
) {
    val palette = LocalLiquidPalette.current
    val reducedMotion = LocalReducedMotion.current
    val glassInteraction = rememberLiquidGlassInteractionState()
    val clickInteraction = remember { MutableInteractionSource() }
    val focused by clickInteraction.collectIsFocusedAsState()
    val circleShape = remember { RoundedCornerShape(999.dp) }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clickable(
                enabled = enabled,
                interactionSource = clickInteraction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(orbSize)
                .then(
                    if (enabled) {
                        Modifier.liquidTouchDeform(
                            interactionState = glassInteraction,
                            reducedMotion = reducedMotion,
                            maxTiltDegrees = 5f,
                            maxStretch = 0.06f,
                        )
                    } else Modifier,
                )
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    dark = palette.isDark,
                    tier = tier,
                    spec = spec,
                    shape = circleShape,
                    interactionState = if (enabled) glassInteraction else null,
                )
                .then(if (focused) Modifier.border(2.dp, palette.accent, circleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = tint,
            )
        }
    }
}

/**
 * Ground-up iOS 26 Liquid Glass page scaffold:
 * - Content bleeds edge-to-edge underneath floating translucent orbs and pills.
 * - Editorial Large Title scrolls seamlessly into a detached floating Liquid Glass Title Pill.
 * - Live scrolling content is captured into a combined backdrop so top chrome refracts real items behind it.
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
    val palette = LocalLiquidPalette.current
    val reducedMotion = LocalReducedMotion.current
    val sceneBackdrop = LocalSettingsGlassBackdrop.current
    val scrollingLayer = if (sceneBackdrop != null) rememberLayerBackdrop() else null
    val headerBackdrop = if (scrollingLayer != null && sceneBackdrop != null) {
        rememberCombinedBackdrop(sceneBackdrop, scrollingLayer)
    } else sceneBackdrop

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hasTopChrome = onBack != null || trailingActions != null
    val topBarPaddingTop = statusBarTop + 6.dp
    val contentTopPadding = if (hasTopChrome) statusBarTop + 52.dp else statusBarTop + 14.dp

    val showFloatingTitle by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 72
        }
    }

    val pillShape = remember { RoundedCornerShape(999.dp) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .then(scrollingLayer?.let { Modifier.layerBackdrop(it) } ?: Modifier),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentTopPadding,
                bottom = bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "__liquid_large_title__") {
                val largeTitleAlpha by animateFloatAsState(
                    targetValue = if (showFloatingTitle) 0f else 1f,
                    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 160),
                    label = "largeTitleAlpha",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .padding(top = 4.dp, bottom = 14.dp)
                        .graphicsLayer { alpha = largeTitleAlpha },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = LiquidType.largeTitle,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = LiquidType.rowBody,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    headerExtra?.invoke()
                }
            }
            content()
        }

        // Clean edge-to-edge status bar scrim so scrolled content never collides with system clock/icons
        val topFadeColor = if (palette.isDark) Color.Black else Color.White
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 18.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0f to topFadeColor,
                        0.68f to topFadeColor.copy(alpha = 0.88f),
                        1f to Color.Transparent,
                    ),
                ),
        )

        // Detached floating iOS 26 top chrome (circular orbs + collapsing title pill, NO heavy slab!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = topBarPaddingTop, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (onBack != null) {
                    LiquidGlassOrbButton(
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
                androidx.compose.animation.AnimatedVisibility(
                    visible = showFloatingTitle,
                    enter = if (reducedMotion) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                            scaleIn(tween(200, easing = FastOutSlowInEasing), initialScale = 0.94f)
                    },
                    exit = if (reducedMotion) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f)
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .ios26LiquidGlass(
                                backdrop = headerBackdrop,
                                dark = palette.isDark,
                                tier = GlassTier.FLOATING_BAR,
                                shape = pillShape,
                            )
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = title,
                            style = LiquidType.floatingTitle,
                            color = palette.textPrimary,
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

// =============================================================================
// 3. Authentic Apple iOS 26 Liquid Glass Switch
// =============================================================================

@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = LocalLiquidPalette.current.switchOnTrack,
    contentDescription: String? = null,
) {
    val palette = LocalLiquidPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val trackWidth = 56.dp
    val trackHeight = 32.dp
    val thumbHeight = 26.dp
    val thumbRestWidth = 30.dp
    val thumbPressedWidth = 36.dp
    val trackPad = 3.dp

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 560f,
        ),
        label = "liquidSwitchProgress",
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed && enabled && !reducedMotion) thumbPressedWidth else thumbRestWidth,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 620f,
        ),
        label = "liquidSwitchThumbWidth",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) activeColor else palette.switchOffTrack,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "liquidSwitchTrack",
    )

    val density = LocalDensity.current
    val maxTravelPx = with(density) { (trackWidth - thumbWidth - trackPad * 2).toPx().coerceAtLeast(0f) }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .then(
                if (!contentDescription.isNullOrBlank()) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier,
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(trackHeight)
                .clip(CircleShape)
                .background(trackColor)
                .border(
                    width = if (focused) 2.dp else 0.75.dp,
                    color = when {
                        focused -> palette.accent
                        checked -> Color.White.copy(alpha = 0.28f)
                        else -> palette.recessedBorder
                    },
                    shape = CircleShape,
                )
                .padding(trackPad),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Elongated crystal glass thumb (morphs wider and glassier when pressed like iOS 26!)
            val thumbBrush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (pressed) 0.90f else 1.0f),
                    if (palette.isDark) Color(0xFFEAF3FF).copy(alpha = if (pressed) 0.78f else 0.94f)
                    else Color(0xFFF6FAFF).copy(alpha = if (pressed) 0.82f else 0.98f),
                ),
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset((maxTravelPx * thumbProgress).roundToInt(), 0) }
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .shadow(
                        elevation = if (pressed) 8.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.26f),
                        spotColor = Color.Black.copy(alpha = 0.26f),
                    )
                    .clip(CircleShape)
                    .background(thumbBrush)
                    .border(
                        width = 0.9.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White,
                                Color.White.copy(alpha = 0.35f),
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

// =============================================================================
// 4. iOS 26 Segmented Glass Control
// =============================================================================

@Composable
fun LiquidGlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLiquidPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var containerWidthPx by remember { mutableFloatStateOf(0f) }

    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val animatedIndex by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 480f,
        ),
        label = "segmentedPill",
    )

    val pillShape = remember { RoundedCornerShape(999.dp) }
    val innerPad = 3.dp
    val innerPadPx = with(density) { innerPad.toPx() }
    val segmentWidthPx = if (options.isNotEmpty()) {
        ((containerWidthPx - innerPadPx * 2f) / options.size).coerceAtLeast(0f)
    } else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(pillShape)
            .background(palette.recessedWell)
            .border(0.75.dp, palette.recessedBorder, pillShape)
            .onGloballyPositioned { containerWidthPx = it.size.width.toFloat() }
            .padding(innerPad),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (segmentWidthPx > 0f) {
            val thumbBg = if (palette.isDark) {
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.14f)),
                )
            } else {
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF0F6FF).copy(alpha = 0.88f)),
                )
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset((segmentWidthPx * animatedIndex).roundToInt(), 0) }
                    .width(with(density) { segmentWidthPx.toDp() })
                    .fillMaxHeight()
                    .shadow(
                        elevation = 4.dp,
                        shape = pillShape,
                        ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
                        spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
                    )
                    .clip(pillShape)
                    .background(thumbBg)
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.95f),
                        shape = pillShape,
                    ),
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == safeIndex
                val interaction = remember { MutableInteractionSource() }
                val focused by interaction.collectIsFocusedAsState()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .then(if (focused) Modifier.border(1.5.dp, palette.accent, pillShape) else Modifier)
                        .selectable(
                            selected = selected,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(idx)
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = LiquidType.caption,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// =============================================================================
// 5. Grouped Liquid Glass Sections & Inset Rows (Zero Miuix Controls)
// =============================================================================

@Composable
fun LiquidGlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalLiquidPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = LiquidType.sectionTitle,
            color = palette.textSecondary,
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
    iconAccent: Color = LocalLiquidPalette.current.accent,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    trailingText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalLiquidPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()

    val highlightAlpha by animateFloatAsState(
        targetValue = if (pressed && onClick != null && enabled) 1f else 0f,
        animationSpec = tween(100),
        label = "rowPressHighlight",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .background(
                if (palette.isDark) Color.White.copy(alpha = 0.08f * highlightAlpha)
                else Color(0xFF0A192F).copy(alpha = 0.05f * highlightAlpha),
            )
            .then(
                if (focused) Modifier.border(1.5.dp, palette.accent, RoundedCornerShape(14.dp))
                else Modifier,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            LiquidGlassIconWell(
                icon = icon,
                accent = iconAccent,
                dark = palette.isDark,
                size = 36.dp,
                iconSize = 19.dp,
                cornerRadius = 11.dp,
                active = true,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = LiquidType.rowTitle,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = LiquidType.rowBody,
                fontWeight = FontWeight.Medium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        trailing?.invoke()

        if (showChevron) {
            Icon(
                imageVector = MaterialSymbols.Outlined.Chevron_right,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = palette.textTertiary,
            )
        }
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
    iconAccent: Color = LocalLiquidPalette.current.accent,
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
    val palette = LocalLiquidPalette.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = if (palette.isDark) 0.16f else 0.10f))
            .border(0.85.dp, accent.copy(alpha = if (palette.isDark) 0.36f else 0.24f), shape)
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
            style = LiquidType.rowBody,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            LiquidGlassButton(
                text = actionLabel,
                onClick = onAction,
                style = LiquidButtonStyle.SECONDARY,
            )
        }
    }
}

// =============================================================================
// 6. Signature iOS 26 Floating Dock (3-Tab Optical Lens Pill + Detached Search Orb)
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
    isBlurEnabled: Boolean = true,
    blurRadiusOverride: Dp? = null,
    hideLabels: Boolean = false,
    onTabReselected: (Int) -> Unit = {},
    onTabReselectedLongPress: (Int) -> Unit = {},
    onTabLongPress: ((Int) -> Unit)? = null,
    tabBadge: (@Composable (index: Int) -> Unit)? = null,
) {
    val palette = LocalLiquidPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pillShape = remember { RoundedCornerShape(999.dp) }
    val effectiveBlurRadius = blurRadiusOverride ?: 6.dp
    val isGlassTransparent = isBlurEnabled && effectiveBlurRadius <= 0.dp
    val useRealBlur = isBlurEnabled && !isGlassTransparent && backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val onTabReselectedState = rememberUpdatedState(onTabReselected)
    val onTabReselectedLongPressState = rememberUpdatedState(onTabReselectedLongPress)
    val onTabLongPressState = rememberUpdatedState(onTabLongPress)

    val tabsCount = tabs.size.coerceAtLeast(1)
    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffset by remember(rubberBandPx, reducedMotion) {
        derivedStateOf {
            if (totalWidthPx == 0f || reducedMotion) 0f
            else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    var currentIndex by remember(selectedIndex) { mutableIntStateOf(selectedIndex()) }

    class AnimHolder { var instance: DampedDragAnimation? = null }
    val holder = remember { AnimHolder() }
    val dragAnim = remember(scope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = selectedIndex().toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.18f,
            canDrag = { offset ->
                val anim = holder.instance ?: return@DampedDragAnimation true
                if (tabWidthPx == 0f) return@DampedDragAnimation false
                val pad = with(density) { 4.dp.toPx() }
                val indicatorX = anim.value * tabWidthPx
                val globalTouchX = if (isLtr) pad + indicatorX + offset.x else totalWidthPx - pad - tabWidthPx - indicatorX + offset.x
                globalTouchX in 0f..totalWidthPx
            },
            onDragStarted = {},
            onDragStopped = {
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                val prev = currentIndex
                animateToValue(targetIndex.toFloat())
                if (targetIndex != prev) {
                    currentIndex = targetIndex
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onSelected(targetIndex)
                }
                scope.launch { offsetAnimation.animateTo(0f, spring(1f, 360f, 0.5f)) }
            },
            onDrag = { _, dragAmount ->
                if (tabWidthPx > 0f) {
                    updateValue(
                        (targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat()),
                    )
                    scope.launch { offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x) }
                }
            },
            onTap = {
                val index = value.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                onTabReselectedState.value(index)
            },
            onLongPress = {
                val index = value.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                onTabReselectedLongPressState.value(index)
            },
        ).also { holder.instance = it }
    }

    LaunchedEffect(selectedIndex, dragAnim, reducedMotion) {
        snapshotFlow { selectedIndex() }.collectLatest { idx ->
            currentIndex = idx
            if (isTracking?.invoke() != true) {
                if (reducedMotion) dragAnim.snapToValue(idx.toFloat())
                else dragAnim.animateToValue(idx.toFloat())
            }
        }
    }

    if (progress != null) {
        LaunchedEffect(dragAnim) {
            snapshotFlow { progress() }.collectLatest { value ->
                if (isTracking?.invoke() == true && !dragAnim.isDragging) {
                    dragAnim.snapToValue(value)
                }
            }
        }
    }

    val dockGlassSpec = remember(effectiveBlurRadius) {
        LiquidGlassSpec.forTier(GlassTier.FLOATING_BAR).copy(
            blurRadius = effectiveBlurRadius,
            lightTintAlpha = 0.14f,
            darkTintAlpha = 0.14f,
            refractionHeight = 28.dp,
            refractionAmount = 30.dp,
            chromaticAberration = 0.38f,
            magnifyStrength = 0.06f,
        )
    }

    val activeTabsBackdrop = rememberLayerBackdrop()
    val dockSurfaceBackdrop = rememberLayerBackdrop()
    val combinedLensBackdrop = rememberCombinedBackdrop(dockSurfaceBackdrop, activeTabsBackdrop)
    val interactiveHighlight = if (useRealBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        remember(scope, tabWidthPx) {
            InteractiveHighlight(
                animationScope = scope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dragAnim.value + 0.5f) * tabWidthPx + panelOffset
                        else size.width - (dragAnim.value + 0.5f) * tabWidthPx + panelOffset,
                        size.height / 2f,
                    )
                },
            )
        }
    } else null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp + navBottom),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val useAgslLensPill = useRealBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        // Main Floating Tab Pill
        Box(
            modifier = Modifier
                .weight(1f)
                .height(62.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Layer A: Frosted glass dock surface (captured into dockSurfaceBackdrop so the sliding droplet
            // ALWAYS refracts the already-blurred dock background, NEVER sharp unblurred text from behind!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = panelOffset }
                    .then(if (useAgslLensPill) Modifier.layerBackdrop(dockSurfaceBackdrop) else Modifier)
                    .then(
                        when {
                            isGlassTransparent -> Modifier
                            isBlurEnabled -> Modifier.ios26LiquidGlass(
                                backdrop = backdrop,
                                dark = palette.isDark,
                                tier = GlassTier.FLOATING_BAR,
                                spec = dockGlassSpec,
                                shape = pillShape,
                            )
                            else -> Modifier.ios26LiquidGlass(
                                backdrop = null,
                                dark = palette.isDark,
                                tier = GlassTier.FLOATING_BAR,
                                spec = dockGlassSpec,
                                shape = pillShape,
                            )
                        },
                    )
                    .then(interactiveHighlight?.modifier ?: Modifier),
            )

            // Fallback indicator rendered UNDER Layer B on API 28-32 / non-blur mode so it never washes out tab ink
            if (!useAgslLensPill && tabWidthPx > 0f) {
                val tabWidthDp = with(density) { tabWidthPx.toDp() }
                val fallbackFill = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.86f)
                val fallbackRim = if (palette.isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.96f)
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val offsetPx = dragAnim.value * tabWidthPx
                            translationX = if (isLtr) offsetPx + panelOffset else -offsetPx + panelOffset
                        }
                        .height(54.dp)
                        .width(tabWidthDp)
                        .clip(pillShape)
                        .background(fallbackFill)
                        .border(0.9.dp, fallbackRim, pillShape),
                )
            }

            // Layer B: Tab items with full Role.Tab selected semantics & visible keyboard focus ring
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        totalWidthPx = coords.size.width.toFloat()
                        val innerPx = totalWidthPx - with(density) { 8.dp.toPx() }
                        tabWidthPx = (innerPx / tabsCount).coerceAtLeast(0f)
                    }
                    .graphicsLayer { translationX = panelOffset }
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val target = selectedIndex()
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == target
                    val tabInteraction = remember { MutableInteractionSource() }
                    val tabFocused by tabInteraction.collectIsFocusedAsState()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .then(if (tabFocused) Modifier.border(2.dp, palette.accent, pillShape) else Modifier)
                            .then(
                                if (onTabLongPress != null) {
                                    Modifier.pointerInput(index) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val longPress = awaitLongPressOrCancellation(down.id)
                                            if (longPress != null) {
                                                longPress.consume()
                                                onTabLongPressState.value?.invoke(index)
                                            }
                                        }
                                    }
                                } else Modifier,
                            )
                            .selectable(
                                selected = isSelected,
                                interactionSource = tabInteraction,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                    if (isSelected) {
                                        onTabReselectedState.value(index)
                                    } else {
                                        onSelected(index)
                                    }
                                },
                            ),
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val iconContent: @Composable () -> Unit = {
                            Crossfade(
                                targetState = isSelected,
                                animationSpec = tween(if (reducedMotion) 0 else 150),
                                label = "dockTabIcon",
                            ) { selected ->
                                Icon(
                                    imageVector = if (selected) tab.filled else tab.outlined,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(22.dp),
                                    tint = if (selected) palette.accent else palette.textSecondary,
                                )
                            }
                        }
                        if (tabBadge != null) {
                            BadgedBox(badge = { tabBadge(index) }) {
                                iconContent()
                            }
                        } else {
                            iconContent()
                        }
                        if (!hideLabels) {
                            Text(
                                text = tab.label,
                                style = LiquidType.micro,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) palette.accent else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Layer C: Hidden magnified active icon layer captured for optical refraction through sliding droplet
            if (useAgslLensPill) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(activeTabsBackdrop)
                        .graphicsLayer { translationX = panelOffset }
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    val s = lerp(1f, 1.14f, dragAnim.pressProgress)
                                    scaleX = s
                                    scaleY = s
                                },
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val activeIcon: @Composable () -> Unit = {
                                Icon(
                                    imageVector = tab.filled,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = palette.accent,
                                )
                            }
                            if (tabBadge != null) {
                                BadgedBox(badge = { tabBadge(index) }) {
                                    activeIcon()
                                }
                            } else {
                                activeIcon()
                            }
                            if (!hideLabels) {
                                Text(
                                    text = tab.label,
                                    style = LiquidType.micro,
                                    color = palette.accent,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Layer D: Sliding optical AGSL Liquid Glass Droplet indicator (API 33+ with live backdrop)
            if (useAgslLensPill && tabWidthPx > 0f) {
                val tabWidthDp = with(density) { tabWidthPx.toDp() }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val offsetPx = dragAnim.value * tabWidthPx
                            translationX = if (isLtr) offsetPx + panelOffset else -offsetPx + panelOffset
                            if (!reducedMotion) {
                                scaleX = dragAnim.scaleX
                                scaleY = dragAnim.scaleY
                                val v = dragAnim.velocity / 10f
                                scaleX /= 1f - (v * 0.55f).fastCoerceIn(-0.14f, 0.14f)
                                scaleY *= 1f - (v * 0.20f).fastCoerceIn(-0.12f, 0.12f)
                            }
                        }
                        .then(interactiveHighlight?.gestureModifier ?: Modifier)
                        .then(dragAnim.modifier)
                        .height(54.dp)
                        .width(tabWidthDp)
                        .drawBackdrop(
                            backdrop = combinedLensBackdrop,
                            shape = { pillShape },
                            effects = {
                                val p = dragAnim.pressProgress
                                val tint = if (palette.isDark) Color(0xFF1A2942) else Color(0xFFFFFFFF)
                                ios26OpticalLensPass(
                                    refractionHeight = lerp(12f, 22f, p).dp.toPx(),
                                    refractionAmount = lerp(8f, 20f, p).dp.toPx(),
                                    chromaticAberration = lerp(0.12f, 0.32f, p),
                                    rimWidth = 1.9.dp.toPx(),
                                    lightDirX = -0.62f,
                                    lightDirY = -0.78f,
                                    specularStrength = if (palette.isDark) 0.72f else 0.94f,
                                    innerShadowStrength = 0.08f,
                                    tintR = tint.red,
                                    tintG = tint.green,
                                    tintB = tint.blue,
                                    tintAlpha = if (palette.isDark) lerp(0.18f, 0.08f, p) else lerp(0.28f, 0.12f, p),
                                    isDark = palette.isDark,
                                    magnifyStrength = lerp(0.02f, 0.08f, p),
                                )
                            },
                        ),
                )
            }
        }

        // Detached circular iOS 26 Search Orb
        if (onSearchClick != null) {
            LiquidGlassOrbButton(
                icon = MaterialSymbols.Outlined.Search,
                contentDescription = "搜索功能",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onSearchClick()
                },
                backdrop = backdrop,
                tint = palette.textPrimary,
                orbSize = 58.dp,
                iconSize = 23.dp,
                tier = GlassTier.FLOATING_BAR,
                spec = dockGlassSpec,
            )
        }
    }
}

// =============================================================================
// 7. iOS 26 Liquid Glass Modals & Option Sheets (Zero Opaque White Miuix Dialogs)
// =============================================================================

@Composable
fun LiquidGlassModal(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    subtitle: String? = null,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!show) return
    val palette = LocalLiquidPalette.current
    val reducedMotion = LocalReducedMotion.current
    val modalShape = remember { RoundedCornerShape(30.dp) }
    val scaleAnim = remember { Animatable(if (reducedMotion) 1f else 0.98f) }
    val alphaAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            launch { scaleAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
            launch { alphaAnim.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = dismissOnClickOutside,
            dismissOnBackPress = dismissOnBackPress,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    enabled = dismissOnClickOutside,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                )
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val modalGradient = Brush.verticalGradient(
                listOf(
                    if (palette.isDark) Color(0xF0172336) else Color(0xF6FAFDFE),
                    palette.modalSurface,
                ),
            )
            val rimBrush = Brush.linearGradient(
                listOf(
                    palette.modalRimTop,
                    palette.accent.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                    palette.modalRimBottom,
                ),
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 412.dp)
                    .graphicsLayer {
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                        alpha = alphaAnim.value
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = modalShape,
                color = Color.Transparent,
                shadowElevation = 24.dp,
                border = BorderStroke(1.1.dp, rimBrush),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(modalGradient)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = title,
                            style = LiquidType.cardTitle,
                            fontSize = 19.sp,
                            color = palette.textPrimary,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = LiquidType.rowBody,
                                color = palette.textSecondary,
                            )
                        }
                    }
                    content()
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
    val palette = LocalLiquidPalette.current
    val stackButtons = SettingsUiLogic.shouldStackDialogButtons(LocalDensity.current.fontScale)

    LiquidGlassModal(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        if (isDestructive) {
            LiquidGlassStatusBanner(
                text = "不可逆操作，请确认后再继续",
                accent = palette.danger,
            )
        }
        Text(
            text = message,
            style = LiquidType.rowBody,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(2.dp))
        val confirmStyle = if (isDestructive) LiquidButtonStyle.DESTRUCTIVE else LiquidButtonStyle.PRIMARY
        if (stackButtons) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassButton(
                    text = confirmText,
                    onClick = onConfirm,
                    style = confirmStyle,
                    modifier = Modifier.fillMaxWidth(),
                )
                LiquidGlassButton(
                    text = dismissText,
                    onClick = onDismiss,
                    style = LiquidButtonStyle.SECONDARY,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassButton(
                    text = dismissText,
                    onClick = onDismiss,
                    style = LiquidButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassButton(
                    text = confirmText,
                    onClick = onConfirm,
                    style = confirmStyle,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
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
    val palette = LocalLiquidPalette.current
    val rowShape = RoundedCornerShape(16.dp)
    LiquidGlassModal(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entries.forEach { entry ->
                val isSelected = entry == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(rowShape)
                        .background(if (isSelected) palette.accentSoft else palette.recessedWell)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) palette.accent.copy(alpha = 0.45f) else Color.Transparent,
                            shape = rowShape,
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = {
                                onSelected(entry)
                                onDismiss()
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = labelOf(entry),
                        style = LiquidType.rowTitle,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.accent else palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Check,
                            contentDescription = "已选中",
                            modifier = Modifier.size(20.dp),
                            tint = palette.accent,
                        )
                    }
                }
            }
        }
    }
}
