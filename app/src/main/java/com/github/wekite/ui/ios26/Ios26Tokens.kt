package com.github.wekite.ui.ios26

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Apple iOS 26 System Colors, Semantic Palette, Typography, Geometry & Motion Tokens.
 * Strictly calibrated to iOS 26 (2025) — blue #0088FF / #0091FF, red #FF383C / #FF4245.
 */
object Ios26Colors {
    val blue = Color(0xFF0088FF)
    val blueDark = Color(0xFF0091FF)
    val red = Color(0xFFFF383C)
    val redDark = Color(0xFFFF4245)
    val green = Color(0xFF34C759)
    val greenDark = Color(0xFF30D158)
    val orange = Color(0xFFFF8D28)
    val orangeDark = Color(0xFFFF9F0A)
    val yellow = Color(0xFFFFCC00)
    val mint = Color(0xFF00C8B3)
    val teal = Color(0xFF00C3D0)
    val cyan = Color(0xFF00C0E8)
    val cyanDark = Color(0xFF32ADE6)
    val indigo = Color(0xFF6155F5)
    val indigoDark = Color(0xFF7D7AFF)
    val purple = Color(0xFFCB30E0)
    val purpleDark = Color(0xFFDA5CEB)
    val pink = Color(0xFFFF2D55)
    val brown = Color(0xFFAC7F5E)
}

@Immutable
data class Ios26Palette(
    val dark: Boolean,
    val accent: Color,
    val blue: Color,
    val red: Color,
    val green: Color,
    val orange: Color,
    val yellow: Color,
    val mint: Color,
    val teal: Color,
    val cyan: Color,
    val indigo: Color,
    val purple: Color,
    val pink: Color,
    // Plane 0 — Content Layer (Solid Apple Grouped Surfaces, NEVER Glass)
    val bgGroupedPrimary: Color,
    val bgGroupedSecondary: Color,
    val bgGroupedTertiary: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val labelQuaternary: Color,
    val fillPrimary: Color,
    val fillSecondary: Color,
    val fillTertiary: Color,
    val fillQuaternary: Color,
    val separatorNonOpaque: Color,
    val separatorOpaque: Color,
    val tabUnselected: Color,
    val alertScrim: Color,
)

internal fun createIos26Palette(
    dark: Boolean,
    accentOverride: Color? = null,
): Ios26Palette {
    fun select(light: Color, night: Color) = if (dark) night else light

    val blue = select(Ios26Colors.blue, Ios26Colors.blueDark)

    return Ios26Palette(
        dark = dark,
        accent = accentOverride?.takeIf { it != Color.Unspecified } ?: blue,
        blue = blue,
        red = select(Ios26Colors.red, Ios26Colors.redDark),
        green = select(Ios26Colors.green, Ios26Colors.greenDark),
        orange = select(Ios26Colors.orange, Ios26Colors.orangeDark),
        yellow = Ios26Colors.yellow,
        mint = Ios26Colors.mint,
        teal = Ios26Colors.teal,
        cyan = select(Ios26Colors.cyan, Ios26Colors.cyanDark),
        indigo = select(Ios26Colors.indigo, Ios26Colors.indigoDark),
        purple = select(Ios26Colors.purple, Ios26Colors.purpleDark),
        pink = Ios26Colors.pink,
        bgGroupedPrimary = select(Color(0xFFF2F2F7), Color(0xFF000000)),
        bgGroupedSecondary = select(Color(0xFFFFFFFF), Color(0xFF1C1C1E)),
        bgGroupedTertiary = select(Color(0xFFF2F2F7), Color(0xFF2C2C2E)),
        labelPrimary = select(Color(0xFF000000), Color(0xFFFFFFFF)),
        labelSecondary = select(Color(0x993C3C43), Color(0x99EBEBF5)),
        labelTertiary = select(Color(0x4D3C3C43), Color(0x4DEBEBF5)),
        labelQuaternary = select(Color(0x2E3C3C43), Color(0x2EEBEBF5)),
        fillPrimary = select(Color(0x33787878), Color(0x5C787880)),
        fillSecondary = select(Color(0x29787880), Color(0x52787880)),
        fillTertiary = select(Color(0x1F767680), Color(0x3D767680)),
        fillQuaternary = select(Color(0x14747480), Color(0x2E747480)),
        separatorNonOpaque = select(Color(0x1F000000), Color(0x8C545458)),
        separatorOpaque = select(Color(0xFFC6C6C8), Color(0xFF38383A)),
        tabUnselected = select(Color(0xCC1C1C1E), Color(0xB8FFFFFF)),
        alertScrim = select(Color(0x3B29293A), Color(0x8F000000)),
    )
}

@Composable
fun rememberIos26Palette(
    dark: Boolean,
    accentOverride: Color? = null,
): Ios26Palette = remember(dark, accentOverride) {
    createIos26Palette(dark, accentOverride)
}

val LocalIos26Palette = staticCompositionLocalOf {
    createIos26Palette(dark = false)
}

object Ios26Typography {
    val largeTitleEmphasized = TextStyle(
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = 0.40.sp,
        fontWeight = FontWeight.Bold,
    )
    val title2Emphasized = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.26).sp,
        fontWeight = FontWeight.Bold,
    )
    val title3Emphasized = TextStyle(
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.45).sp,
        fontWeight = FontWeight.SemiBold,
    )
    val headline = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.43).sp,
        fontWeight = FontWeight.SemiBold,
    )
    val body = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.43).sp,
        fontWeight = FontWeight.Normal,
    )
    val bodyEmphasized = body.copy(fontWeight = FontWeight.SemiBold)
    val callout = TextStyle(
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.31).sp,
        fontWeight = FontWeight.Normal,
    )
    val subheadline = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.23).sp,
        fontWeight = FontWeight.Normal,
    )
    val footnote = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.08).sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    )
    val caption2 = TextStyle(
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.06.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    )
    val caption2Emphasized = caption2.copy(fontWeight = FontWeight.SemiBold)
}

object Ios26Radii {
    val card = 26.dp
    val alert = 34.dp
    val menu = 34.dp
    val partialSheet = 38.dp
    val iconWell = 7.dp
    val pill = 999.dp
    val navOrb = 44.dp
    val tabBarHeight = 62.dp
    val switchWidth = 64.dp
    val switchHeight = 28.dp
    val switchKnobWidth = 39.dp
    val switchKnobHeight = 24.dp
}

object Ios26Spacing {
    val screenHorizontal = 16.dp
    val rowHorizontal = 16.dp
    val rowVertical = 11.dp
    val rowMinHeight = 44.dp
    val rowSubtitleMinHeight = 58.dp
    val iconSize = 30.dp
    val iconGap = 14.dp
    val separatorInsetWithIcon = 60.dp
    val sectionGap = 20.dp
}

object Ios26Motion {
    val snappySpring: SpringSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = 520f,
    )
    val pressSwellSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 430f,
    )
    val morphSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.86f,
        stiffness = 280f,
    )
    const val switchMeltDurationMs = 420
}
