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
import com.github.wekite.ui.ios26.Ios26Colors
import com.github.wekite.ui.utils.theme.ThemeSettings

/**
 * Unified Apple iOS 26 control palette for feature configuration dialogs
 * launched inside WeChat via `showComposeDialog`.
 */
@Composable
fun dialogSwitchColors(): SwitchColors {
    val dark = ThemeSettings.themeMode.resolve()
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = if (dark) Ios26Colors.greenDark else Ios26Colors.green,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = if (dark) Color(0x3D767680) else Color(0x1F767680),
        uncheckedBorderColor = Color.Transparent,
    )
}

@Composable
fun dialogSliderColors(): SliderColors {
    val dark = ThemeSettings.themeMode.resolve()
    val accent = if (dark) Ios26Colors.blueDark else Ios26Colors.blue
    return SliderDefaults.colors(
        thumbColor = Color.White,
        activeTrackColor = accent,
        inactiveTrackColor = if (dark) Color(0x3D767680) else Color(0x1F767680),
    )
}

@Composable
fun dialogListItemColors(): ListItemColors {
    val dark = ThemeSettings.themeMode.resolve()
    return ListItemDefaults.colors(
        containerColor = Color.Transparent,
        headlineColor = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000),
        supportingColor = if (dark) Color(0x99EBEBF5) else Color(0x993C3C43),
    )
}

@Composable
fun dialogRadioButtonColors(): RadioButtonColors {
    val dark = ThemeSettings.themeMode.resolve()
    return RadioButtonDefaults.colors(
        selectedColor = if (dark) Ios26Colors.blueDark else Ios26Colors.blue,
        unselectedColor = if (dark) Color(0x4DEBEBF5) else Color(0x4D3C3C43),
    )
}

@Composable
fun dialogChipColors(): Pair<Color, Color> {
    val dark = ThemeSettings.themeMode.resolve()
    val container = if (dark) Color(0x3D767680) else Color(0x1F767680)
    val content = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000)
    return container to content
}
