package com.github.wekite.ui.content.liquid

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.github.wekite.ui.utils.theme.ThemeSettings
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
 * iOS 26 Liquid Glass capsule button with hardware backdrop refraction,
 * volume-preserving spring deformation, dynamic specular highlight, and
 * contrast-verified foreground ink.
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
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val backdrop = LocalSettingsGlassBackdrop.current
    val interactionState = rememberLiquidGlassInteractionState()
    val clickInteraction = remember { MutableInteractionSource() }
    val focused by clickInteraction.collectIsFocusedAsState()
    val pillShape = remember { RoundedCornerShape(999.dp) }

    val solidFill = when (style) {
        LiquidButtonStyle.PRIMARY -> scheme.primary
        LiquidButtonStyle.DESTRUCTIVE -> if (dark) Color(0xFFE5484D) else Color(0xFFD92D20)
        LiquidButtonStyle.SECONDARY -> Color.Transparent
    }
    val contentColor = when (style) {
        LiquidButtonStyle.PRIMARY, LiquidButtonStyle.DESTRUCTIVE -> contrastForegroundFor(solidFill)
        LiquidButtonStyle.SECONDARY -> scheme.onBackground
    }
    val rimColor = when {
        focused -> scheme.primary
        style == LiquidButtonStyle.PRIMARY || style == LiquidButtonStyle.DESTRUCTIVE ->
            Color.White.copy(alpha = if (dark) 0.28f else 0.45f)
        else -> Color.White.copy(alpha = if (dark) 0.22f else 0.72f)
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .then(
                if (enabled) {
                    Modifier.liquidTouchDeform(
                        interactionState = interactionState,
                        reducedMotion = reducedMotion,
                        maxTiltDegrees = 3.8f,
                        maxStretch = 0.045f,
                    )
                } else Modifier,
            )
            .then(
                if (style == LiquidButtonStyle.SECONDARY) {
                    Modifier
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            dark = dark,
                            tier = GlassTier.LENS_PILL,
                            shape = pillShape,
                            interactionState = if (enabled) interactionState else null,
                        )
                        .then(if (focused) Modifier.border(2.dp, scheme.primary, pillShape) else Modifier)
                } else {
                    Modifier
                        .clip(pillShape)
                        .background(solidFill)
                        .border(if (focused) 2.dp else 1.dp, rimColor, pillShape)
                },
            )
            .clickable(
                enabled = enabled,
                interactionSource = clickInteraction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = contentColor,
                )
            }
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Floating iOS 26 Liquid Glass capsule search bar.
 * Samples live backdrop behind it instead of painting an opaque flat TextField box.
 */
@Composable
fun LiquidGlassSearchBar(
    state: TextFieldState,
    placeholder: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val backdrop = LocalSettingsGlassBackdrop.current
    val pillShape = remember { RoundedCornerShape(999.dp) }
    val hasQuery = state.text.isNotEmpty()
    val clearInteraction = remember { MutableInteractionSource() }
    val clearFocused by clearInteraction.collectIsFocusedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .ios26LiquidGlass(
                backdrop = backdrop,
                dark = dark,
                tier = GlassTier.FLOATING_BAR,
                shape = pillShape,
            )
            .padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = MaterialSymbols.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = scheme.onSurfaceVariantSummary,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (!hasQuery) {
                Text(
                    text = placeholder,
                    fontSize = 15.sp,
                    color = scheme.onSurfaceVariantSummary.copy(alpha = 0.80f),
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
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = scheme.onBackground,
                ),
                cursorBrush = SolidColor(scheme.primary),
            )
        }
        AnimatedVisibility(
            visible = hasQuery,
            enter = if (reducedMotion) EnterTransition.None else fadeIn() + scaleIn(initialScale = 0.7f),
            exit = if (reducedMotion) ExitTransition.None else fadeOut() + scaleOut(targetScale = 0.7f),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (dark) Color.White.copy(alpha = 0.14f) else Color(0xFF0A1929).copy(alpha = 0.08f),
                    )
                    .then(if (clearFocused) Modifier.border(1.5.dp, scheme.primary, CircleShape) else Modifier)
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
                    contentDescription = "清除搜索",
                    modifier = Modifier.size(16.dp),
                    tint = scheme.onBackground,
                )
            }
        }
    }
}

/**
 * Concentric iOS 26 optical glass icon well (outer card 26dp - 14dp padding = 12dp inner radius).
 */
@Composable
fun LiquidGlassIconWell(
    icon: ImageVector,
    accent: Color,
    dark: Boolean,
    size: Dp = 44.dp,
    iconSize: Dp = 23.dp,
    cornerRadius: Dp = 12.dp,
    active: Boolean = true,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = Brush.linearGradient(
        listOf(
            accent.copy(alpha = if (active) (if (dark) 0.34f else 0.22f) else (if (dark) 0.18f else 0.11f)),
            accent.copy(alpha = if (active) (if (dark) 0.16f else 0.10f) else (if (dark) 0.08f else 0.05f)),
        ),
    )
    val rimColor = if (active) {
        accent.copy(alpha = if (dark) 0.46f else 0.30f)
    } else {
        Color.White.copy(alpha = if (dark) 0.14f else 0.52f)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, rimColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = accent,
        )
    }
}

/**
 * Tabular-nums optical status/count pill badge with crisp inner specular hairline.
 */
@Composable
fun LiquidGlassBadge(
    text: String,
    accent: Color,
    dark: Boolean,
    showDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (dark) 0.22f else 0.13f))
            .border(0.75.dp, accent.copy(alpha = if (dark) 0.36f else 0.22f), shape)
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
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (dark) Color(0xFFF3F8FF) else Color(0xFF0A1929),
            maxLines = 1,
            softWrap = false,
        )
    }
}
