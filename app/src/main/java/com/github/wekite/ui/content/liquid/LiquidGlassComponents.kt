package com.github.wekite.ui.content.liquid

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Close
import com.composables.icons.materialsymbols.outlined.Search
import com.github.wekite.ui.ios26.Ios26GlassPillButton
import com.github.wekite.ui.ios26.Ios26GlassVariant
import com.github.wekite.ui.ios26.Ios26Radii
import com.github.wekite.ui.ios26.Ios26SecondaryPillButton
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Palette
import com.github.wekite.ui.ios26.ios26LiquidGlass

/**
 * Selects the higher-contrast foreground (black or white) against [background]
 * using the exact WCAG 2.1 luminance contrast ratio formula.
 */
fun contrastForegroundFor(background: Color): Color {
    val l = background.luminance()
    val blackContrast = (l + 0.05f) / 0.05f
    val whiteContrast = 1.05f / (l + 0.05f)
    return if (blackContrast >= whiteContrast) Color.Black else Color.White
}

enum class LiquidButtonStyle {
    PRIMARY,
    SECONDARY,
    DESTRUCTIVE,
}

/**
 * Apple iOS 26 capsule button:
 * - [LiquidButtonStyle.PRIMARY]: Prominent Tinted Liquid Glass (`#0088FF` / `#0091FF` — max 1 CTA/screen).
 * - [LiquidButtonStyle.DESTRUCTIVE]: Prominent Tinted Liquid Glass (`#FF383C` / `#FF4245`).
 * - [LiquidButtonStyle.SECONDARY]: Crisp solid `fillTertiary` capsule (avoids glass-on-glass inside cards/alerts).
 */
@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LiquidButtonStyle = LiquidButtonStyle.SECONDARY,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val iosPalette = LocalIos26Palette.current
    when (style) {
        LiquidButtonStyle.PRIMARY -> Ios26GlassPillButton(
            text = text,
            onClick = onClick,
            backdrop = null,
            variant = Ios26GlassVariant.TINTED,
            tint = iosPalette.accent,
            leadingIcon = icon,
            enabled = enabled,
            modifier = modifier,
        )
        LiquidButtonStyle.DESTRUCTIVE -> Ios26GlassPillButton(
            text = text,
            onClick = onClick,
            backdrop = null,
            variant = Ios26GlassVariant.TINTED,
            tint = iosPalette.red,
            leadingIcon = icon,
            enabled = enabled,
            modifier = modifier,
        )
        LiquidButtonStyle.SECONDARY -> Ios26SecondaryPillButton(
            text = text,
            onClick = onClick,
            leadingIcon = icon,
            textColor = iosPalette.labelPrimary,
            enabled = enabled,
            modifier = modifier,
        )
    }
}

/**
 * Kept for debug preview compatibility (`LiquidGlassDemoActivity`); not exposed in production screens.
 */
@Composable
fun LiquidGlassSearchBar(
    state: TextFieldState,
    placeholder: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iosPalette = LocalIos26Palette.current
    val reducedMotion = LocalReducedMotion.current
    val backdrop = LocalSettingsGlassBackdrop.current
    val hasQuery = state.text.isNotEmpty()
    val clearInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .ios26LiquidGlass(
                backdrop = backdrop,
                variant = Ios26GlassVariant.REGULAR_SMALL,
                cornerRadius = 24.dp,
                palette = iosPalette,
            )
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = MaterialSymbols.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = iosPalette.labelSecondary,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (!hasQuery) {
                Text(
                    text = placeholder,
                    style = Ios26Typography.callout,
                    color = iosPalette.labelTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
            BasicTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = placeholder },
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = Ios26Typography.callout.copy(color = iosPalette.labelPrimary),
                cursorBrush = SolidColor(iosPalette.accent),
            )
        }
        AnimatedVisibility(
            visible = hasQuery,
            enter = if (reducedMotion) EnterTransition.None else fadeIn() + scaleIn(initialScale = 0.7f),
            exit = if (reducedMotion) ExitTransition.None else fadeOut() + scaleOut(targetScale = 0.7f),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(iosPalette.fillTertiary)
                    .clickable(
                        interactionSource = clearInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClear,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Outlined.Close,
                    contentDescription = "清除",
                    modifier = Modifier.size(16.dp),
                    tint = iosPalette.labelSecondary,
                )
            }
        }
    }
}

/**
 * Authentic Apple iOS 26 Settings icon badge: crisp solid system-colored rounded square (`r=7dp`)
 * with pure white foreground glyph — zero muddy translucent borders.
 */
@Composable
fun LiquidGlassIconWell(
    icon: ImageVector,
    accent: Color,
    dark: Boolean,
    size: Dp = 30.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = Ios26Radii.iconWell,
    active: Boolean = true,
) {
    val bg = if (active) accent else accent.copy(alpha = if (dark) 0.45f else 0.55f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = Color.White,
        )
    }
}

/**
 * Clean borderless Apple iOS 26 capsule tag with tabular numbers.
 */
@Composable
fun LiquidGlassBadge(
    text: String,
    accent: Color,
    dark: Boolean,
    showDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    Row(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (dark) 0.22f else 0.12f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Text(
            text = text,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            softWrap = false,
        )
    }
}
