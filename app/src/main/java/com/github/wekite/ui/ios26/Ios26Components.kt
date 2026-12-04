package com.github.wekite.ui.ios26

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Arrow_back
import com.composables.icons.materialsymbols.outlined.Chevron_right
import com.composables.icons.materialsymbols.outlined.Close
import com.composables.icons.materialsymbols.outlined.Info
import com.github.wekite.ui.content.liquid.rememberCombinedBackdrop
import kotlin.math.abs
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

val LocalIos26Backdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalIos26ReducedMotion = staticCompositionLocalOf { false }

@Composable
fun Ios26Scene(
    dark: Boolean,
    accentOverride: Color? = null,
    reducedMotion: Boolean = false,
    enableBackdrop: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = rememberIos26Palette(dark, accentOverride)
    val sceneBackdrop = if (enableBackdrop) rememberLayerBackdrop() else null
    val colorScheme = remember(palette, dark) {
        if (dark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = Color.White,
                secondary = palette.accent,
                background = palette.bgGroupedPrimary,
                onBackground = palette.labelPrimary,
                surface = palette.bgGroupedSecondary,
                onSurface = palette.labelPrimary,
                onSurfaceVariant = palette.labelSecondary,
                error = palette.red,
                outline = palette.separatorOpaque,
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = Color.White,
                secondary = palette.accent,
                background = palette.bgGroupedPrimary,
                onBackground = palette.labelPrimary,
                surface = palette.bgGroupedSecondary,
                onSurface = palette.labelPrimary,
                onSurfaceVariant = palette.labelSecondary,
                error = palette.red,
                outline = palette.separatorOpaque,
            )
        }
    }

    CompositionLocalProvider(
        LocalIos26Palette provides palette,
        LocalIos26Backdrop provides sceneBackdrop,
        LocalIos26ReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(colorScheme = colorScheme) {
            Box(Modifier.fillMaxSize()) {
                // Capture only the opaque scene paint, independently of its children.
                Box(
                    Modifier
                        .matchParentSize()
                        .then(sceneBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier)
                        .background(palette.bgGroupedPrimary)
                )
                content()
            }
        }
    }
}

@Composable
fun Ios26SectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalIos26Palette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 32.dp,
                end = 32.dp,
                top = Ios26Spacing.sectionGap,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = Ios26Typography.footnote,
            color = palette.labelSecondary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun Ios26SectionFooter(text: String) {
    Text(
        text = text,
        style = Ios26Typography.footnote,
        color = LocalIos26Palette.current.labelSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 8.dp),
    )
}

@Composable
fun Ios26GroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalIos26Palette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Ios26SquircleShape(26.dp))
            .background(palette.bgGroupedSecondary),
        content = content,
    )
}

@Composable
fun Ios26HairlineDivider(
    startInset: Dp = Ios26Spacing.separatorInsetWithIcon,
) {
    Spacer(
        Modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(0.5.dp)
            .background(LocalIos26Palette.current.separatorNonOpaque)
    )
}

@Composable
fun Ios26IconBadge(
    icon: ImageVector,
    backgroundColor: Color,
    iconTint: Color = Color.White,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .background(backgroundColor, RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
fun Ios26ListRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconBg: Color? = null,
    trailingText: String? = null,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalIos26Palette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val titleColor = if (destructive) palette.red else palette.labelPrimary

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(
                min = if (subtitle == null) {
                    Ios26Spacing.rowMinHeight
                } else {
                    Ios26Spacing.rowSubtitleMinHeight
                }
            )
            .background(
                if (pressed && enabled) palette.fillTertiary else Color.Transparent
            )
            .then(clickModifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .padding(
                horizontal = Ios26Spacing.rowHorizontal,
                vertical = Ios26Spacing.rowVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Ios26IconBadge(
                icon = icon,
                backgroundColor = iconBg ?: palette.accent,
            )
            Spacer(Modifier.width(Ios26Spacing.iconGap))
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColor,
                style = Ios26Typography.body,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.labelSecondary,
                    style = Ios26Typography.footnote,
                )
            }
        }

        if (trailingText != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = trailingText,
                color = palette.labelSecondary,
                style = Ios26Typography.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp),
            )
        }

        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }

        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = MaterialSymbols.Outlined.Chevron_right,
                contentDescription = null,
                tint = palette.labelTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun Ios26Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalIos26Palette.current
    val reducedMotion = LocalIos26ReducedMotion.current
    val trackBackdrop = rememberLayerBackdrop()
    val interactionSource = remember { MutableInteractionSource() }
    val keyboardPressed by interactionSource.collectIsPressedAsState()
    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)
    val density = LocalDensity.current

    var pointerPressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    // 64 - 39 - two 2 dp end insets = 21 dp of knob travel.
    val travelPx = with(density) { 21.dp.toPx() }
    val insetPx = with(density) { 2.dp.toPx() }

    val position by animateFloatAsState(
        targetValue = if (dragging) dragFraction else if (checked) 1f else 0f,
        animationSpec = if (reducedMotion || dragging) {
            tween(durationMillis = 0)
        } else {
            Ios26Motion.snappySpring
        },
        label = "ios26-switch-position",
    )

    val melt by animateFloatAsState(
        targetValue = if (
            enabled && (pointerPressed || dragging || keyboardPressed)
        ) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) {
                0
            } else {
                Ios26Motion.switchMeltDurationMs
            }
        ),
        label = "ios26-switch-melt",
    )

    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.green else palette.fillTertiary,
        animationSpec = tween(if (reducedMotion) 0 else 160),
        label = "ios26-switch-track",
    )

    Box(
        modifier = modifier
            // The visible track remains exactly 64 × 28 dp.
            .size(width = 64.dp, height = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            )
            .pointerInput(enabled, travelPx) {
                if (!enabled) return@pointerInput

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    pointerPressed = true

                    val initialFraction = if (latestChecked) 1f else 0f
                    val touchSlop = viewConfiguration.touchSlop
                    var totalX = 0f
                    var totalY = 0f
                    var horizontalDrag = false
                    var released = false
                    var cancelled = false

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull {
                                it.id == down.id
                            } ?: break

                            if (change.isConsumed) {
                                cancelled = true
                                break
                            }

                            if (!change.pressed) {
                                released = true
                                change.consume()
                                break
                            }

                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y

                            if (
                                !horizontalDrag &&
                                abs(totalY) > touchSlop &&
                                abs(totalY) > abs(totalX)
                            ) {
                                cancelled = true
                                break
                            }

                            if (
                                !horizontalDrag &&
                                abs(totalX) > touchSlop &&
                                abs(totalX) >= abs(totalY)
                            ) {
                                horizontalDrag = true
                                dragging = true
                            }

                            if (horizontalDrag) {
                                dragFraction = (
                                    initialFraction + totalX / travelPx
                                ).coerceIn(0f, 1f)
                                change.consume()
                            }
                        }

                        if (released && !cancelled) {
                            latestOnCheckedChange(
                                if (horizontalDrag) {
                                    dragFraction >= 0.5f
                                } else {
                                    !latestChecked
                                }
                            )
                        }
                    } finally {
                        pointerPressed = false
                        dragging = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 64.dp, height = 28.dp)) {
            // The optical knob samples this track, never itself.
            Box(
                Modifier
                    .matchParentSize()
                    .layerBackdrop(trackBackdrop)
                    .background(palette.bgGroupedSecondary, CircleShape)
                    .background(trackColor, CircleShape)
            )

            val knobSurface = if (melt > 0.001f) {
                Modifier.ios26LiquidGlass(
                    backdrop = trackBackdrop,
                    variant = Ios26GlassVariant.CLEAR,
                    cornerRadius = 12.dp,
                    palette = palette,
                    tint = Color.White,
                    knobFaceOpacity = 1f - melt,
                    drawShadow = false,
                )
            } else {
                Modifier.background(Color.White, CircleShape)
            }

            Box(
                Modifier
                    .offset {
                        IntOffset(
                            x = (
                                insetPx +
                                    travelPx * position.coerceIn(0f, 1f)
                                ).roundToInt(),
                            y = insetPx.roundToInt(),
                        )
                    }
                    .size(width = 39.dp, height = 24.dp)
                    .graphicsLayer {
                        val scale = 1f + 0.18f * melt
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(2.dp, CircleShape, clip = false)
                    .then(knobSurface)
            )
        }
    }
}

@Composable
fun Ios26SwitchRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconBg: Color? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    onInfoClick: (() -> Unit)? = null,
) {
    val palette = LocalIos26Palette.current

    Ios26ListRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconBg = iconBg,
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onInfoClick != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                interactionSource = remember {
                                    MutableInteractionSource()
                                },
                                indication = null,
                                onClick = onInfoClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Info,
                            contentDescription = "About $title",
                            tint = palette.accent,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }

                Ios26Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled,
                    modifier = Modifier.semantics {
                        contentDescription = title
                    },
                )
            }
        },
    )
}

@Composable
fun Ios26SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(options.isNotEmpty()) { "A segmented control needs an option." }
    require(selectedIndex in options.indices) { "selectedIndex is out of range." }

    val palette = LocalIos26Palette.current
    val reducedMotion = LocalIos26ReducedMotion.current
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            Ios26Motion.snappySpring
        },
        label = "ios26-segment-position",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(CircleShape)
            .background(palette.fillTertiary)
            .padding(2.dp)
            .selectableGroup(),
    ) {
        val cellWidth = maxWidth / options.size
        val density = LocalDensity.current
        val cellWidthPx = with(density) { cellWidth.toPx() }

        Box(
            Modifier
                .offset {
                    IntOffset(
                        (
                            animatedIndex.coerceIn(
                                0f,
                                options.lastIndex.toFloat(),
                            ) * cellWidthPx
                            ).roundToInt(),
                        0,
                    )
                }
                .width(cellWidth)
                .fillMaxHeight()
                .shadow(1.5.dp, CircleShape, clip = false)
                .background(
                    if (palette.dark) Color(0xFF5A5A5E) else Color.White,
                    CircleShape,
                )
        )

        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, option ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = selectedIndex == index,
                            role = Role.Tab,
                            interactionSource = remember {
                                MutableInteractionSource()
                            },
                            indication = null,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        color = palette.labelPrimary,
                        style = Ios26Typography.subheadline.copy(
                            fontWeight = if (selectedIndex == index) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun Ios26GlassOrbButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    backdrop: Backdrop? = LocalIos26Backdrop.current,
    variant: Ios26GlassVariant = Ios26GlassVariant.REGULAR_SMALL,
    tint: Color = LocalIos26Palette.current.accent,
    iconTint: Color = LocalIos26Palette.current.labelPrimary,
    enabled: Boolean = true,
) {
    val palette = LocalIos26Palette.current
    val reducedMotion = LocalIos26ReducedMotion.current
    val touch = rememberIos26GlassInteractionState()
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .ios26LiquidTouch(
                state = touch,
                enabled = enabled,
                reducedMotion = reducedMotion,
                pressScale = 1.26f,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    variant = variant,
                    cornerRadius = 22.dp,
                    palette = palette,
                    tint = tint,
                    interactionState = touch,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

@Composable
fun Ios26GlassPillButton(
    text: String,
    onClick: () -> Unit,
    backdrop: Backdrop? = LocalIos26Backdrop.current,
    variant: Ios26GlassVariant = Ios26GlassVariant.REGULAR_SMALL,
    tint: Color = LocalIos26Palette.current.accent,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val palette = LocalIos26Palette.current
    val reducedMotion = LocalIos26ReducedMotion.current
    val touch = rememberIos26GlassInteractionState()
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor = if (variant == Ios26GlassVariant.TINTED) {
        Color.White
    } else {
        palette.labelPrimary
    }

    Box(
        modifier = modifier
            .height(44.dp)
            .widthIn(min = 88.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .ios26LiquidTouch(
                state = touch,
                enabled = enabled,
                reducedMotion = reducedMotion,
                pressScale = 1.06f,
            )
            .ios26LiquidGlass(
                backdrop = backdrop,
                variant = variant,
                cornerRadius = 22.dp,
                palette = palette,
                tint = tint,
                interactionState = touch,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = Ios26Typography.bodyEmphasized,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Crisp non-glass iOS 26 secondary pill button (fillTertiary) for use inside Alerts, Sheets,
 * and solid InsetGrouped cards so Liquid Glass is NEVER stacked on top of Liquid Glass.
 */
@Composable
fun Ios26SecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    textColor: Color = LocalIos26Palette.current.labelPrimary,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val palette = LocalIos26Palette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(44.dp)
            .widthIn(min = 88.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.42f }
            .clip(CircleShape)
            .background(if (pressed && enabled) palette.fillPrimary else palette.fillTertiary)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = Ios26Typography.bodyEmphasized,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun Ios26GlassFusedCluster(
    icons: List<Pair<ImageVector, String>>,
    onItemClick: (Int) -> Unit,
    backdrop: Backdrop? = LocalIos26Backdrop.current,
) {
    require(icons.size in 2..3) { "A fused cluster needs two or three icons." }

    val palette = LocalIos26Palette.current
    val reducedMotion = LocalIos26ReducedMotion.current
    val touch = rememberIos26GlassInteractionState()
    val sources = remember(icons.size) {
        List(icons.size) { MutableInteractionSource() }
    }
    val presses = sources.map { it.collectIsPressedAsState() }
    val pressedIndex = presses.indexOfFirst { it.value }

    val fusion by animateFloatAsState(
        targetValue = if (pressedIndex >= 0) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            Ios26Motion.snappySpring
        },
        label = "ios26-cluster-fusion",
    )
    val amount = fusion.coerceIn(0f, 1f)
    val fusedGroup = Ios26FusedGroup(
        blobs = icons.indices.map { index ->
            val diameter = 44f + if (index == pressedIndex) 4f * amount else 0f
            Ios26GlassBlob(
                center = DpOffset(
                    x = (24 + index * 48).dp,
                    y = 24.dp,
                ),
                size = DpSize(diameter.dp, diameter.dp),
            )
        },
        unionRadius = (2f + 20f * amount).dp,
    )

    Row(
        modifier = Modifier
            .size(width = (icons.size * 48).dp, height = 48.dp)
            .ios26LiquidTouch(
                state = touch,
                reducedMotion = reducedMotion,
                pressScale = 1f,
            )
            .ios26LiquidGlass(
                backdrop = backdrop,
                variant = Ios26GlassVariant.REGULAR_SMALL,
                cornerRadius = 24.dp,
                palette = palette,
                interactionState = touch,
                fusedGroup = fusedGroup,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icons.forEachIndexed { index, (icon, description) ->
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(
                        role = Role.Button,
                        interactionSource = sources[index],
                        indication = null,
                        onClick = { onItemClick(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = palette.labelPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
    }
}

@Composable
fun Ios26Scaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomInset: Dp = 104.dp,
    content: LazyListScope.() -> Unit,
) {
    val palette = LocalIos26Palette.current
    val sceneBackdrop = LocalIos26Backdrop.current
    val scrollLayerBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = if (sceneBackdrop != null) {
        rememberCombinedBackdrop(sceneBackdrop, scrollLayerBackdrop)
    } else {
        scrollLayerBackdrop
    }

    val density = LocalDensity.current
    val collapseDistancePx = with(density) {
        (if (subtitle == null) 76.dp else 104.dp).toPx()
    }
    val collapse by remember(listState, collapseDistancePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (
                    listState.firstVisibleItemScrollOffset /
                        collapseDistancePx
                    ).coerceIn(0f, 1f)
            }
        }
    }

    val statusBarInset = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
    val navigationBarInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()

    Box(Modifier.fillMaxSize()) {
        // Content plane ONLY receives sceneBackdrop (NEVER scrollLayerBackdrop!) to prevent RenderNode cycles.
        CompositionLocalProvider(LocalIos26Backdrop provides sceneBackdrop) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(scrollLayerBackdrop),
                contentPadding = PaddingValues(
                    top = statusBarInset + 80.dp,
                    bottom = bottomInset + navigationBarInset,
                ),
            ) {
                item(key = "ios26:scaffold:large-title") {
                    Column(
                        Modifier.padding(
                            start = Ios26Spacing.screenHorizontal,
                            end = Ios26Spacing.screenHorizontal,
                            bottom = 4.dp,
                        )
                    ) {
                        Text(
                            text = title,
                            style = Ios26Typography.largeTitleEmphasized,
                            color = palette.labelPrimary,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (subtitle != null) {
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = subtitle,
                                style = Ios26Typography.subheadline,
                                color = palette.labelSecondary,
                            )
                        }
                    }
                }
                content()
            }
        }

        // Floating functional chrome plane receives combinedBackdrop (scene + live scrolled content).
        CompositionLocalProvider(LocalIos26Backdrop provides combinedBackdrop) {
            Ios26ScrollEdgeEffect(
                backdrop = combinedBackdrop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                edge = Ios26ScrollEdge.TOP,
                height = statusBarInset + 92.dp,
                progress = collapse,
                palette = palette,
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    Ios26GlassOrbButton(
                        icon = MaterialSymbols.Outlined.Arrow_back,
                        contentDescription = "Back",
                        onClick = onBack,
                        backdrop = combinedBackdrop,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (collapse > 0.001f) {
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .graphicsLayer {
                                    alpha = collapse
                                    translationY = (1f - collapse) * 8.dp.toPx()
                                }
                                .ios26LiquidGlass(
                                    backdrop = combinedBackdrop,
                                    variant = Ios26GlassVariant.REGULAR_SMALL,
                                    cornerRadius = 22.dp,
                                    palette = palette,
                                )
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title,
                                style = Ios26Typography.headline,
                                color = palette.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (trailingActions != null) {
                    trailingActions()
                }
            }
        }
    }
}

data class Ios26TabItem(
    val label: String,
    val outlined: ImageVector,
    val filled: ImageVector,
)

@Composable
fun Ios26FloatingTabBar(
    tabs: List<Ios26TabItem>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    require(tabs.isNotEmpty()) { "A tab bar needs a tab." }
    require(selectedIndex in tabs.indices) { "selectedIndex is out of range." }

    val palette = LocalIos26Palette.current
    val reducedMotion = LocalIos26ReducedMotion.current
    val latestOnSelected by rememberUpdatedState(onSelected)
    val sources = remember(tabs.size) {
        List(tabs.size) { MutableInteractionSource() }
    }
    val presses = sources.map { it.collectIsPressedAsState() }
    val pressedIndex = presses.indexOfFirst { it.value }

    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }

    val lift by animateFloatAsState(
        targetValue = if (dragging || pressedIndex >= 0) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            Ios26Motion.snappySpring
        },
        label = "ios26-tab-lens-lift",
    )
    val lensAmount = lift.coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .selectableGroup(),
    ) {
        val density = LocalDensity.current
        val inset = 4.dp
        val cellWidth = (maxWidth - inset * 2) / tabs.size
        val cellWidthPx = with(density) { cellWidth.toPx() }
        val insetPx = with(density) { inset.toPx() }

        fun indexAt(x: Float): Float = (
            (x - insetPx) / cellWidthPx - 0.5f
            ).coerceIn(0f, tabs.lastIndex.toFloat())

        val targetIndex = when {
            dragging -> indexAt(dragX)
            pressedIndex >= 0 -> pressedIndex.toFloat()
            else -> selectedIndex.toFloat()
        }

        val animatedIndex by animateFloatAsState(
            targetValue = targetIndex,
            animationSpec = if (reducedMotion || dragging) {
                tween(0)
            } else {
                Ios26Motion.snappySpring
            },
            label = "ios26-tab-lens-position",
        )

        Box(
            Modifier
                .matchParentSize()
                .ios26LiquidGlass(
                    backdrop = backdrop,
                    variant = Ios26GlassVariant.REGULAR_SMALL,
                    cornerRadius = 31.dp,
                    palette = palette,
                )
        )

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (
                            insetPx +
                                animatedIndex.coerceIn(
                                    0f,
                                    tabs.lastIndex.toFloat(),
                                ) * cellWidthPx
                            ).roundToInt(),
                        y = insetPx.roundToInt(),
                    )
                }
                .width(cellWidth)
                .height(54.dp)
                .graphicsLayer {
                    scaleX = 1f + 0.035f * lensAmount
                    scaleY = 1f + 0.075f * lensAmount
                },
        ) {
            // Resting selection is a crisp neutral Apple burn/fill capsule (avoiding glass-on-glass).
            val restingFill = if (palette.dark) {
                Color.White.copy(alpha = 0.16f * (1f - lensAmount))
            } else {
                Color.Black.copy(alpha = 0.075f * (1f - lensAmount))
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(restingFill, CircleShape)
            )

            // Only interaction raises the selection into an optical lens.
            if (lensAmount > 0.001f) {
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = lensAmount }
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            variant = Ios26GlassVariant.CLEAR,
                            cornerRadius = 27.dp,
                            palette = palette,
                            knobFaceOpacity = 0f,
                            drawShadow = true,
                        )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tabs.size, cellWidthPx, insetPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { position ->
                            dragX = position.x
                            dragging = true
                        },
                        onDragCancel = { dragging = false },
                        onDragEnd = {
                            val index = (
                                (dragX - insetPx) / cellWidthPx - 0.5f
                                ).roundToInt().coerceIn(tabs.indices)
                            dragging = false
                            latestOnSelected(index)
                        },
                        onHorizontalDrag = { change, amount ->
                            dragX += amount
                            change.consume()
                        },
                    )
                }
                .padding(inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = selectedIndex == index
                val foreground = if (selected) {
                    palette.accent
                } else {
                    palette.tabUnselected
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = sources[index],
                            indication = null,
                            onClick = { onSelected(index) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (selected) tab.filled else tab.outlined,
                        contentDescription = null,
                        tint = foreground,
                        modifier = Modifier.size(23.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = foreground,
                        style = if (selected) {
                            Ios26Typography.caption2Emphasized
                        } else {
                            Ios26Typography.caption2
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun Ios26GlassAlert(
    show: Boolean,
    title: String,
    message: String? = null,
    dismissOnClickOutside: Boolean = true,
    dismissOnBackPress: Boolean = true,
    onDismiss: () -> Unit,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    if (!show) return

    val palette = LocalIos26Palette.current
    val blocker = remember { MutableInteractionSource() }
    val maxAlertHeight = LocalConfiguration.current.screenHeightDp.dp * 0.86f

    Ios26DialogLayer(
        onDismiss = onDismiss,
        dismissOnClickOutside = dismissOnClickOutside,
        dismissOnBackPress = dismissOnBackPress,
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 420.dp)
                .heightIn(max = maxAlertHeight)
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = null,
                    variant = Ios26GlassVariant.REGULAR_MEDIUM,
                    cornerRadius = 34.dp,
                    palette = palette,
                )
                .clickable(
                    interactionSource = blocker,
                    indication = null,
                    onClick = {},
                )
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = Ios26Typography.title2Emphasized,
                color = palette.labelPrimary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )

            if (message != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    style = Ios26Typography.callout,
                    color = palette.labelSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }

            if (content != null) {
                Spacer(Modifier.height(18.dp))
                content()
            }

            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

@Composable
fun Ios26GlassPartialSheet(
    show: Boolean,
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!show) return

    val palette = LocalIos26Palette.current
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    val blocker = remember { MutableInteractionSource() }

    Ios26DialogLayer(
        onDismiss = onDismiss,
        dismissOnClickOutside = true,
        dismissOnBackPress = true,
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .ios26LiquidGlass(
                        backdrop = null,
                        variant = Ios26GlassVariant.REGULAR_LARGE,
                        cornerRadius = 38.dp,
                        palette = palette,
                    )
                    .clickable(
                        interactionSource = blocker,
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 36.dp, height = 5.dp)
                            .background(palette.labelQuaternary, CircleShape)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = Ios26Typography.title2Emphasized,
                            color = palette.labelPrimary,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (subtitle != null) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = subtitle,
                                style = Ios26Typography.subheadline,
                                color = palette.labelSecondary,
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    // A solid secondary action avoids stacking glass on glass.
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable(
                                role = Role.Button,
                                interactionSource = remember {
                                    MutableInteractionSource()
                                },
                                indication = null,
                                onClick = onDismiss,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(palette.fillTertiary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Outlined.Close,
                                contentDescription = "Close sheet",
                                tint = palette.labelSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun Ios26DialogLayer(
    onDismiss: () -> Unit,
    dismissOnClickOutside: Boolean,
    dismissOnBackPress: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalIos26Palette.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current

        SideEffect {
            // The palette scrim below owns dimming; avoid a second window dim.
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
                    .background(palette.alertScrim)
                    .clickable(
                        interactionSource = remember {
                            MutableInteractionSource()
                        },
                        indication = null,
                        onClick = {
                            if (dismissOnClickOutside) onDismiss()
                        },
                    )
            )
            content()
        }
    }
}
