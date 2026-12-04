package com.github.wekite.ui.content

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import com.github.wekite.ui.content.animation.rememberRotatingRingAngle
import com.github.wekite.ui.content.animation.rotatingBorderRing
import com.github.wekite.ui.content.animation.staticBorderRing
import com.github.wekite.ui.utils.theme.ThemeSettings

/**
 * Unified iOS 26 Liquid Glass modal container for all in-WeChat feature configuration dialogs
 * launched via [com.github.wekite.ui.utils.showComposeDialog].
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
        ringAngle != null -> Modifier.rotatingBorderRing(angle = ringAngle, cornerRadius = 30.dp)
        borderColor != null -> Modifier.staticBorderRing(borderColor = borderColor, cornerRadius = 30.dp)
        else -> Modifier
    }
    val modalGradient = if (dark) {
        Brush.verticalGradient(listOf(Color(0xEE182438), Color(0xE80E1625)))
    } else {
        Brush.verticalGradient(listOf(Color(0xF6FAFDFE), Color(0xEEEDF4FD)))
    }
    val rimBrush = if (dark) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.34f), Color(0xFF40A9FF).copy(alpha = 0.24f), Color.White.copy(alpha = 0.10f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.96f), Color(0xFF007AFF).copy(alpha = 0.16f), Color(0xFF0B1F3A).copy(alpha = 0.12f)))
    }
    val primaryInk = if (dark) Color(0xFFF5F8FF) else Color(0xFF0A1220)
    val secondaryInk = if (dark) Color(0xFFB5C4DA) else Color(0xFF36455C)

    Surface(
        shape = RoundedCornerShape(30.dp),
        tonalElevation = 0.dp,
        shadowElevation = 22.dp,
        color = Color.Transparent,
        contentColor = primaryInk,
        border = if (ringAngle == null && borderColor == null) BorderStroke(1.1.dp, rimBrush) else null,
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.wrapContentHeight())
            .then(ringModifier),
    ) {
        DefaultColumn(
            modifier = Modifier
                .background(modalGradient)
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            if (icon != null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                        icon()
                    }
                }
            }
            title?.let {
                val customStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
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
                val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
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
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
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
