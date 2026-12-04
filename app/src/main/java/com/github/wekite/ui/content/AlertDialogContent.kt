package com.github.wekite.ui.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.github.wekite.ui.content.animation.rememberRotatingRingAngle
import com.github.wekite.ui.content.animation.rotatingBorderRing
import com.github.wekite.ui.content.animation.staticBorderRing
import com.github.wekite.ui.ios26.Ios26Colors
import com.github.wekite.ui.ios26.Ios26Radii
import com.github.wekite.ui.ios26.Ios26SquircleShape
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.utils.theme.ThemeSettings

/**
 * Unified Apple iOS 26 RegularMedium Liquid Glass Alert (`r=34dp` squircle) container
 * for all in-WeChat feature configuration dialogs launched via `showComposeDialog`.
 */
@Composable
fun AlertDialogContent(
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)?,
    text: @Composable (() -> Unit)?,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    fillHeight: Boolean = false,
    borderColor: Color? = null,
    rotatingBorder: Boolean = false,
) {
    val dark = ThemeSettings.themeMode.resolve()
    val ringAngle = if (rotatingBorder) rememberRotatingRingAngle() else null
    val ringModifier = when {
        ringAngle != null -> Modifier.rotatingBorderRing(angle = ringAngle, cornerRadius = Ios26Radii.alert)
        borderColor != null -> Modifier.staticBorderRing(borderColor = borderColor, cornerRadius = Ios26Radii.alert)
        else -> Modifier
    }
    val modalFill = if (dark) Color(0xEC1C1C20) else Color(0xF5F7F7FA)
    val diagonalSheen = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.08f else 0.36f),
            Color.Transparent,
            Color.White.copy(alpha = if (dark) 0.02f else 0.08f),
        ),
    )
    val primaryInk = if (dark) Color(0xFFFFFFFF) else Color(0xFF000000)
    val secondaryInk = if (dark) Color(0x99EBEBF5) else Color(0x993C3C43)
    val accent = if (dark) Ios26Colors.blueDark else Ios26Colors.blue

    Surface(
        shape = Ios26SquircleShape(Ios26Radii.alert),
        tonalElevation = 0.dp,
        shadowElevation = 20.dp,
        color = modalFill,
        contentColor = primaryInk,
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.wrapContentHeight())
            .then(ringModifier),
    ) {
        DefaultColumn(
            modifier = Modifier
                .background(diagonalSheen)
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            if (icon != null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalContentColor provides accent) {
                        icon()
                    }
                }
            }
            title?.let {
                val customStyle = Ios26Typography.title3Emphasized.copy(
                    textAlign = TextAlign.Center,
                    color = primaryInk,
                )
                CompositionLocalProvider(
                    LocalTextStyle provides customStyle,
                    LocalContentColor provides primaryInk,
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        it()
                    }
                }
            }

            text?.let {
                val bodyStyle = Ios26Typography.subheadline
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    CompositionLocalProvider(
                        LocalTextStyle provides bodyStyle,
                        LocalContentColor provides secondaryInk,
                    ) {
                        it()
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                val buttonTextStyle = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                )
                CompositionLocalProvider(LocalTextStyle provides buttonTextStyle) {
                    dismissButton?.invoke()
                    confirmButton?.invoke()
                }
            }
        }
    }
}
