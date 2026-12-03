package com.github.wekite.ui.content.liquid

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.github.wekite.activity.settings.SettingsUiLogic
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.WeLogger
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val LocalSettingsGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
internal val LocalSettingsLensEnabled = staticCompositionLocalOf { false }
internal val LocalReducedMotion = staticCompositionLocalOf { false }
private val CardShape = RoundedCornerShape(24.dp)

private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var current: Context? = this
    while (current != null) {
        if (current is LifecycleOwner) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}

@SuppressLint("UnspecifiedRegisterReceiverFlag")
@Composable
private fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val lifecycle = remember(context) { context.findLifecycleOwner()?.lifecycle }
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var powerSave by remember(power) { mutableStateOf(power?.isPowerSaveMode == true) }

    DisposableEffect(context, lifecycle, power) {
        if (power == null) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                powerSave = power.isPowerSaveMode
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        // Use platform registerReceiver directly: on API 28-32 inside the WeChat host process,
        // AndroidX RECEIVER_NOT_EXPORTED may require a host-declared dynamic receiver permission.
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            true
        }.onFailure {
            WeLogger.w("LiquidGlass", "Failed to register power-save receiver: ${it.javaClass.simpleName}")
        }.getOrDefault(false)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                powerSave = power.isPowerSaveMode
            }
        }
        lifecycle?.addObserver(observer)
        powerSave = power.isPowerSaveMode

        onDispose {
            lifecycle?.removeObserver(observer)
            if (registered) runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return powerSave
}

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val lifecycle = remember(context) { context.findLifecycleOwner()?.lifecycle }
    fun readScale(): Float = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)

    var reduced by remember(context) { mutableStateOf(SettingsUiLogic.shouldReduceMotion(readScale())) }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduced = SettingsUiLogic.shouldReduceMotion(readScale())
            }
        }
        lifecycle?.addObserver(observer)
        reduced = SettingsUiLogic.shouldReduceMotion(readScale())
        onDispose { lifecycle?.removeObserver(observer) }
    }
    return reduced
}

/** Captures only the native settings artwork. No app content or screenshots are sampled. */
@Composable
internal fun LiquidSettingsScene(content: @Composable () -> Unit) {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val isPowerSave = rememberPowerSaveMode()
    val reducedMotion = rememberReducedMotion()
    val useBlurBackdrop = SettingsUiLogic.shouldEnableBlurBackdrop(Build.VERSION.SDK_INT, isPowerSave)
    val useLensRefraction = SettingsUiLogic.shouldEnableLensRefraction(Build.VERSION.SDK_INT, isPowerSave)
    val backdrop = if (useBlurBackdrop) rememberLayerBackdrop() else null
    val colorDuration = if (reducedMotion) 0 else 220

    val base by animateColorAsState(
        if (dark) Color(0xFF0A1420) else Color(0xFFEAF3FA),
        tween(colorDuration, easing = LinearOutSlowInEasing),
        label = "settingsGlassBackground",
    )
    val accent by animateColorAsState(
        if (ThemeSettings.customColor) scheme.primary else if (dark) Color(0xFF4FA6D8) else Color(0xFF79C4EE),
        tween(colorDuration, easing = LinearOutSlowInEasing),
        label = "settingsGlassAccent",
    )
    val secondaryGlow by animateColorAsState(
        if (dark) Color(0xFF8AA8C9) else Color(0xFFB7D6EE),
        tween(colorDuration, easing = LinearOutSlowInEasing),
        label = "settingsGlassSecondary",
    )

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier)
                .drawWithCache {
                    val width = size.width
                    val height = size.height
                    val radius = size.maxDimension
                    val topAura = Brush.radialGradient(
                        listOf(accent.copy(alpha = if (dark) 0.30f else 0.36f), Color.Transparent),
                        center = Offset(width * 0.10f, height * 0.06f),
                        radius = (radius * 0.60f).coerceAtLeast(1f),
                    )
                    val sideMist = Brush.radialGradient(
                        listOf(secondaryGlow.copy(alpha = if (dark) 0.22f else 0.30f), Color.Transparent),
                        center = Offset(width * 0.92f, height * 0.38f),
                        radius = (radius * 0.64f).coerceAtLeast(1f),
                    )
                    val bottomPool = Brush.radialGradient(
                        listOf(accent.copy(alpha = if (dark) 0.16f else 0.20f), Color.Transparent),
                        center = Offset(width * 0.22f, height * 0.96f),
                        radius = (radius * 0.56f).coerceAtLeast(1f),
                    )
                    val ribbonStroke = Stroke(width = 2.dp.toPx())
                    val softRingAlpha = if (dark) 0.07f else 0.24f
                    onDrawBehind {
                        drawRect(base)
                        drawRect(topAura)
                        drawRect(sideMist)
                        drawRect(bottomPool)
                        // Subtle native luminous arcs give the AGSL lens smooth optical texture without visual clutter.
                        repeat(4) { i ->
                            val cx = width * (0.14f + i * 0.26f)
                            val cy = height * (0.14f + i * 0.22f)
                            drawCircle(
                                color = Color.White.copy(alpha = softRingAlpha * (1f - i * 0.12f)),
                                radius = width * (0.34f + (i % 2) * 0.08f),
                                center = Offset(cx, cy),
                                style = ribbonStroke,
                            )
                        }
                    }
                },
        )
        CompositionLocalProvider(
            LocalSettingsGlassBackdrop provides backdrop,
            LocalSettingsLensEnabled provides useLensRefraction,
            LocalReducedMotion provides reducedMotion,
            content = content,
        )
    }
}

@Composable
internal fun Modifier.settingsGlassSurface(
    shape: RoundedCornerShape = CardShape,
    useLens: Boolean = true,
    backdrop: Backdrop? = LocalSettingsGlassBackdrop.current,
    showBorder: Boolean = true,
): Modifier {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val lensEnabled = LocalSettingsLensEnabled.current && useLens
    val tint = if (dark) Color(0xFF162230) else Color.White
    val edge = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.30f else 0.92f),
            scheme.primary.copy(alpha = if (dark) 0.14f else 0.10f),
            Color.White.copy(alpha = if (dark) 0.12f else 0.54f),
        ),
    )

    return clip(shape)
        .then(
            if (backdrop != null && useLens) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        blur(6.dp.toPx(), 6.dp.toPx())
                        if (lensEnabled) {
                            lens(
                                refractionHeight = 20.dp.toPx(),
                                refractionAmount = 13.dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = 0.10f,
                            )
                        }
                    },
                    onDrawSurface = {
                        drawRect(tint.copy(alpha = if (dark) 0.56f else 0.42f))
                        drawRect(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.06f else 0.18f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = size.height * 0.38f,
                            ),
                        )
                    },
                )
            } else {
                Modifier.background(
                    Brush.verticalGradient(
                        listOf(
                            tint.copy(alpha = if (dark) 0.90f else 0.88f),
                            tint.copy(alpha = if (dark) 0.78f else 0.72f),
                        ),
                    ),
                )
            },
        )
        .then(if (showBorder) Modifier.border(1.dp, edge, shape) else Modifier)
}

/**
 * Lightweight glass surface for virtualized rows in a grouped LazyColumn card.
 * Draws only the outer perimeter edge for single-row groups and avoids double-thick
 * horizontal borders between adjacent rows.
 */
@Composable
internal fun Modifier.groupedGlassSurface(index: Int, count: Int): Modifier {
    val dark = ThemeSettings.themeMode.resolve()
    val isFirst = index == 0
    val isLast = index == count - 1
    val top = if (isFirst) 24.dp else 0.dp
    val bottom = if (isLast) 24.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    val sideStroke = Color.White.copy(alpha = if (dark) 0.16f else 0.62f)
    val topHighlight = Color.White.copy(alpha = if (dark) 0.26f else 0.88f)

    return settingsGlassSurface(
        shape = shape,
        useLens = false,
        showBorder = count == 1,
    ).then(
        if (count > 1) {
            Modifier.drawWithCache {
                val strokePx = 1.dp.toPx()
                val half = strokePx / 2f
                val cornerPx = 24.dp.toPx().coerceAtMost((size.minDimension - strokePx).coerceAtLeast(0f) / 2f)
                val borderStroke = Stroke(width = strokePx)
                val cachedPath = when {
                    isFirst -> Path().apply {
                        moveTo(half, size.height)
                        lineTo(half, half + cornerPx)
                        arcTo(
                            rect = Rect(half, half, half + cornerPx * 2f, half + cornerPx * 2f),
                            startAngleDegrees = 180f,
                            sweepAngleDegrees = 90f,
                            forceMoveTo = false,
                        )
                        lineTo(size.width - half - cornerPx, half)
                        arcTo(
                            rect = Rect(
                                size.width - half - cornerPx * 2f,
                                half,
                                size.width - half,
                                half + cornerPx * 2f,
                            ),
                            startAngleDegrees = 270f,
                            sweepAngleDegrees = 90f,
                            forceMoveTo = false,
                        )
                        lineTo(size.width - half, size.height)
                    }
                    isLast -> Path().apply {
                        moveTo(half, 0f)
                        lineTo(half, size.height - half - cornerPx)
                        arcTo(
                            rect = Rect(
                                half,
                                size.height - half - cornerPx * 2f,
                                half + cornerPx * 2f,
                                size.height - half,
                            ),
                            startAngleDegrees = 180f,
                            sweepAngleDegrees = -90f,
                            forceMoveTo = false,
                        )
                        lineTo(size.width - half - cornerPx, size.height - half)
                        arcTo(
                            rect = Rect(
                                size.width - half - cornerPx * 2f,
                                size.height - half - cornerPx * 2f,
                                size.width - half,
                                size.height - half,
                            ),
                            startAngleDegrees = 90f,
                            sweepAngleDegrees = -90f,
                            forceMoveTo = false,
                        )
                        lineTo(size.width - half, 0f)
                    }
                    else -> null
                }
                onDrawBehind {
                    if (cachedPath != null) {
                        drawPath(cachedPath, color = if (isFirst) topHighlight else sideStroke, style = borderStroke)
                    } else {
                        drawLine(sideStroke, Offset(half, 0f), Offset(half, size.height), strokePx)
                        drawLine(sideStroke, Offset(size.width - half, 0f), Offset(size.width - half, size.height), strokePx)
                    }
                }
            }
        } else {
            Modifier
        },
    )
}

/** Subtle translucent divider matching the Liquid Glass card aesthetic. */
@Composable
internal fun GlassDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 18.dp,
) {
    val dark = ThemeSettings.themeMode.resolve()
    val color = if (dark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color(0xFF0E2A47).copy(alpha = 0.08f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(0.5.dp)
            .background(color),
    )
}

/** Rounded native material used by every settings category and panel. */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = ThemeSettings.themeMode.resolve()
    val reducedMotion = LocalReducedMotion.current
    val interactive = SettingsUiLogic.shouldEnablePressFeedback(onClick != null)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var lightPoint by remember { mutableStateOf(Offset.Zero) }

    // Opacity highlight uses ease-out tween (never a spring); press scale uses a zero-bounce spring.
    val strength by animateFloatAsState(
        targetValue = if (interactive && pressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 150,
            easing = LinearOutSlowInEasing,
        ),
        label = "glassLight",
    )
    val scale by animateFloatAsState(
        targetValue = if (interactive && pressed && !reducedMotion) 0.978f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "glassPress",
    )

    val actionModifier = if (interactive && onClick != null) {
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.firstOrNull { it.pressed }?.let { lightPoint = it.position }
                    }
                }
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    val shadowTint = if (dark) Color.Black.copy(alpha = 0.55f) else Color(0xFF5D8BB0).copy(alpha = 0.24f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(actionModifier)
            .shadow(
                elevation = if (dark) 6.dp else 5.dp,
                shape = CardShape,
                clip = false,
                ambientColor = shadowTint,
                spotColor = shadowTint,
            )
            .settingsGlassSurface()
            .drawWithContent {
                drawContent()
                if (interactive && strength > 0.001f) {
                    val origin = if (lightPoint == Offset.Zero) center else lightPoint
                    drawRect(
                        Brush.radialGradient(
                            listOf(
                                Color.White.copy(alpha = (if (dark) 0.18f else 0.30f) * strength),
                                Color.Transparent,
                            ),
                            center = origin,
                            radius = (size.maxDimension * 0.9f).coerceAtLeast(1f),
                        ),
                    )
                }
            },
        content = content,
    )
}
