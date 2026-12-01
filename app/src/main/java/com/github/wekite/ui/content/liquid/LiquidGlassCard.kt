package com.github.wekite.ui.content.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Lightweight glass surface for the module settings UI.
 *
 * It intentionally uses only a translucent surface, a faint highlight border
 * and a small shadow. There is no live blur here, so scrolling stays cheap.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val scheme = MiuixTheme.colorScheme
    val surface = scheme.surfaceContainerHigh
    val highlight = scheme.onSurface.copy(alpha = 0.10f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        surface.copy(alpha = 0.86f),
                        surface.copy(alpha = 0.62f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        highlight,
                        scheme.surface.copy(alpha = 0.22f),
                    ),
                ),
                shape = shape,
            ),
        content = content,
    )
}
