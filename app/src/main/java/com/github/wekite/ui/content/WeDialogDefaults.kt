package com.github.wekite.ui.content

import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.github.wekite.ui.utils.theme.ThemeSettings

/**
 * Unified iOS 26 Liquid Glass control palette for feature configuration dialogs
 * launched inside WeChat via [com.github.wekite.ui.utils.showComposeDialog].
 */
@Composable
fun dialogSwitchColors(): SwitchColors {
    val dark = ThemeSettings.themeMode.resolve()
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = if (dark) Color(0xFF30D158) else Color(0xFF34C759),
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = if (dark) Color.White.copy(alpha = 0.16f) else Color(0xFF0B1F3A).copy(alpha = 0.14f),
        uncheckedBorderColor = if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
    )
}

@Composable
fun dialogSliderColors(): SliderColors {
    val dark = ThemeSettings.themeMode.resolve()
    val accent = if (dark) Color(0xFF40A9FF) else Color(0xFF007AFF)
    return SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = accent,
        inactiveTrackColor = if (dark) Color.White.copy(alpha = 0.14f) else Color(0xFF0B1F3A).copy(alpha = 0.12f),
    )
}

@Composable
fun dialogListItemColors(): ListItemColors {
    val dark = ThemeSettings.themeMode.resolve()
    return ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = if (dark) Color(0xFFF5F8FF) else Color(0xFF0A1220),
        supportingColor = if (dark) Color(0xFFB5C4DA) else Color(0xFF36455C),
    )
}

@Composable
fun dialogRadioButtonColors(): RadioButtonColors {
    val dark = ThemeSettings.themeMode.resolve()
    return RadioButtonDefaults.colors(
        selectedColor = if (dark) Color(0xFF40A9FF) else Color(0xFF007AFF),
        unselectedColor = if (dark) Color(0xFF8C9EB8) else Color(0xFF52627A),
    )
}

@Composable
fun dialogChipColors(): Pair<Color, Color> {
    val dark = ThemeSettings.themeMode.resolve()
    val container = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFF0B1F3A).copy(alpha = 0.08f)
    val content = if (dark) Color(0xFFF5F8FF) else Color(0xFF0A1220)
    return container to content
}
