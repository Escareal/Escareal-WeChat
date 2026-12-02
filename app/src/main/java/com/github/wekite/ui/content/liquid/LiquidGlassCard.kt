package com.github.wekite.ui.content.liquid

import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.github.wekite.ui.utils.theme.ThemeSettings
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalSettingsGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
private val CardShape = RoundedCornerShape(26.dp)

/** Captures only the native settings artwork. No app content or screenshots are sampled. */
@Composable
internal fun LiquidSettingsScene(content: @Composable () -> Unit) {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    val useEffects = Build.VERSION.SDK_INT >= 31 && power?.isPowerSaveMode != true
    val backdrop = if (useEffects) rememberLayerBackdrop() else null

    val base by animateColorAsState(
        if (dark) Color(0xFF0B1622) else Color(0xFFEAF4FB),
        tween(260),
        label = "settingsGlassBackground",
    )
    val accent by animateColorAsState(
        if (ThemeSettings.customColor) scheme.primary else if (dark) Color(0xFF55A9D8) else Color(0xFF87CDF3),
        tween(260),
        label = "settingsGlassAccent",
    )

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.matchParentSize()
                .then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier)
                .drawWithCache {
                    val width = size.width
                    val height = size.height
                    val radius = size.maxDimension
                    val mint = Brush.radialGradient(
                        listOf(accent.copy(alpha = if (dark) 0.32f else 0.42f), Color.Transparent),
                        center = Offset(width * 0.08f, height * 0.07f),
                        radius = (radius * 0.62f).coerceAtLeast(1f),
                    )
                    val iris = Brush.radialGradient(
                        listOf(Color(0xFFB7CBDD).copy(alpha = if (dark) 0.26f else 0.22f), Color.Transparent),
                        center = Offset(width * 0.94f, height * 0.40f),
                        radius = (radius * 0.66f).coerceAtLeast(1f),
                    )
                    val lake = Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.17f), Color.Transparent),
                        center = Offset(width * 0.24f, height * 0.98f),
                        radius = (radius * 0.54f).coerceAtLeast(1f),
                    )
                    onDrawBehind {
                        drawRect(base)
                        drawRect(mint)
                        drawRect(iris)
                        drawRect(lake)
                        // Native ribbons provide real local detail for the refraction lens.
                        repeat(5) { i ->
                            val x = width * (0.1f + i * 0.22f)
                            drawCircle(Color.White.copy(alpha = if (dark) 0.10f else 0.48f),
                                radius = width * 0.36f, center = Offset(x, height * (0.12f + i * 0.19f)),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.dp.toPx()))
                        }
                    }
                },
        )
        CompositionLocalProvider(LocalSettingsGlassBackdrop provides backdrop, content = content)
    }
}

@Composable
internal fun Modifier.settingsGlassSurface(
    shape: RoundedCornerShape = CardShape,
    useLens: Boolean = true,
    backdrop: Backdrop? = LocalSettingsGlassBackdrop.current,
): Modifier {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val tint = if (dark) Color(0xFF192431) else Color.White
    val edge = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.34f else 0.94f),
            scheme.primary.copy(alpha = if (dark) 0.13f else 0.10f),
            Color.White.copy(alpha = if (dark) 0.16f else 0.61f),
        ),
    )

    return clip(shape)
        .then(
            if (backdrop != null && useLens) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        blur(5.dp.toPx(), 5.dp.toPx())
                        lens(refractionHeight = 22.dp.toPx(), refractionAmount = 14.dp.toPx(), depthEffect = true, chromaticAberration = 0.12f)
                    },
                    onDrawSurface = { drawRect(tint.copy(alpha = if (dark) 0.53f else 0.34f)) },
                )
            } else {
                Modifier.background(
                    Brush.verticalGradient(
                        listOf(
                            tint.copy(alpha = if (dark) 0.92f else 0.88f),
                            tint.copy(alpha = if (dark) 0.77f else 0.69f),
                        ),
                    ),
                )
            },
        )
        .border(1.dp, edge, shape)
}

/** Rounded native material used by every settings category. */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    var lightPoint by remember { mutableStateOf(Offset.Zero) }
    val strength by animateFloatAsState(if (pressed) 1f else 0f, spring(), label = "glassLight")
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, spring(), label = "glassPress")
    val interaction = remember { MutableInteractionSource() }
    val actionModifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        pressed = event.changes.any { it.pressed }
                        event.changes.firstOrNull { it.pressed }?.let { lightPoint = it.position }
                    }
                } finally { pressed = false }
            }
        }.then(if (onClick == null) Modifier else Modifier.clickable(
            interactionSource = interaction, indication = null, onClick = onClick))

    Column(
        modifier = modifier.fillMaxWidth()
            .then(actionModifier)
            .shadow(5.dp, CardShape, clip = false)
            .settingsGlassSurface()
            .drawWithContent {
                drawContent()
                if (strength > 0.001f) {
                    drawRect(Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.25f * strength), Color.Transparent),
                        center = lightPoint, radius = size.maxDimension.coerceAtLeast(1f)))
                }
            },
        content = content,
    )
}
