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
private val CardShape = RoundedCornerShape(26.dp)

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
internal fun LiquidSettingsScene(
    darkOverride: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val dark = darkOverride ?: ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val isPowerSave = rememberPowerSaveMode()
    val reducedMotion = rememberReducedMotion()
    val useBlurBackdrop = SettingsUiLogic.shouldEnableBlurBackdrop(Build.VERSION.SDK_INT, isPowerSave)
    val useLensRefraction = SettingsUiLogic.shouldEnableLensRefraction(Build.VERSION.SDK_INT, isPowerSave)
    val backdrop = if (useBlurBackdrop) rememberLayerBackdrop() else null
    val accentSeed = if (ThemeSettings.customColor) scheme.primary else null
    val palette = rememberLiquidPalette(dark = dark, accentOverride = accentSeed)

    val base = if (dark) Color(0xFF060A14) else Color(0xFFECF2FB)
    val primaryAura = if (ThemeSettings.customColor) scheme.primary else if (dark) Color(0xFF1D6FFF) else Color(0xFF3E9BFF)
    val secondaryGlow = if (dark) Color(0xFF6D28D9) else Color(0xFFA78BFA)
    val tertiaryMist = if (dark) Color(0xFF0891B2) else Color(0xFF38D9C5)
    val warmPearl = if (dark) Color(0xFF38BDF8) else Color(0xFFFFFFFF)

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
                        listOf(primaryAura.copy(alpha = if (dark) 0.42f else 0.34f), Color.Transparent),
                        center = Offset(width * 0.12f, height * 0.06f),
                        radius = (radius * 0.56f).coerceAtLeast(1f),
                    )
                    val sideMist = Brush.radialGradient(
                        listOf(secondaryGlow.copy(alpha = if (dark) 0.36f else 0.28f), Color.Transparent),
                        center = Offset(width * 0.92f, height * 0.34f),
                        radius = (radius * 0.58f).coerceAtLeast(1f),
                    )
                    val bottomPool = Brush.radialGradient(
                        listOf(tertiaryMist.copy(alpha = if (dark) 0.30f else 0.30f), Color.Transparent),
                        center = Offset(width * 0.18f, height * 0.86f),
                        radius = (radius * 0.56f).coerceAtLeast(1f),
                    )
                    val lowerRightLift = Brush.radialGradient(
                        listOf(warmPearl.copy(alpha = if (dark) 0.16f else 0.58f), Color.Transparent),
                        center = Offset(width * 0.82f, height * 0.78f),
                        radius = (radius * 0.48f).coerceAtLeast(1f),
                    )
                    val ribbonStroke = Stroke(width = 1.6.dp.toPx())
                    val softRingAlpha = if (dark) 0.11f else 0.34f
                    onDrawBehind {
                        drawRect(base)
                        drawRect(topAura)
                        drawRect(sideMist)
                        drawRect(bottomPool)
                        drawRect(lowerRightLift)
                        // Sculpted luminous optical rings give AGSL lens bevels vivid real refraction cues.
                        repeat(4) { i ->
                            val cx = width * (0.14f + i * 0.26f)
                            val cy = height * (0.12f + i * 0.23f)
                            drawCircle(
                                color = Color.White.copy(alpha = softRingAlpha * (1f - i * 0.12f)),
                                radius = width * (0.34f + (i % 2) * 0.10f),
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
            LocalLiquidPalette provides palette,
            content = content,
        )
    }
}

/** Legacy pre-V2 glass surface kept only for BEFORE-vs-AFTER comparison in LiquidGlassDemoActivity. */
@Composable
internal fun Modifier.settingsGlassSurfaceLegacy(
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

@Composable
internal fun Modifier.settingsGlassSurface(
    shape: RoundedCornerShape = CardShape,
    useLens: Boolean = true,
    backdrop: Backdrop? = LocalSettingsGlassBackdrop.current,
    showBorder: Boolean = true,
    tier: GlassTier = GlassTier.SHEET,
    interactionState: LiquidGlassInteractionState? = null,
): Modifier {
    val dark = LocalLiquidPalette.current.isDark
    val lensEnabled = LocalSettingsLensEnabled.current && useLens
    if (backdrop != null && useLens) {
        return ios26LiquidGlass(
            backdrop = backdrop,
            dark = dark,
            tier = tier,
            shape = shape,
            interactionState = interactionState,
            powerSaveMode = !lensEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        )
    }
    return settingsGlassSurfaceLegacy(
        shape = shape,
        useLens = false,
        backdrop = backdrop,
        showBorder = showBorder,
    )
}

/**
 * Lightweight glass surface for virtualized rows in a grouped LazyColumn card.
 * Draws only the outer perimeter edge for single-row groups and avoids double-thick
 * horizontal borders between adjacent rows.
 */
@Composable
internal fun Modifier.groupedGlassSurface(index: Int, count: Int): Modifier {
    val dark = LocalLiquidPalette.current.isDark
    val backdrop = LocalSettingsGlassBackdrop.current
    val isFirst = index == 0
    val isLast = index == count - 1
    val top = if (isFirst) 26.dp else 0.dp
    val bottom = if (isLast) 26.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)

    if (count == 1) {
        return settingsGlassSurface(shape = shape, useLens = true, showBorder = true, tier = GlassTier.SHEET)
    }

    // For multi-row virtualized groups (e.g. search results), use seamless backdrop blur + tint WITHOUT
    // per-row top/bottom AGSL bevel pillows, and draw ONE unbroken crystal perimeter across the whole group!
    val sideStroke = Color.White.copy(alpha = if (dark) 0.22f else 0.78f)
    val topHighlight = Color.White.copy(alpha = if (dark) 0.34f else 0.96f)
    val baseTint = if (dark) Color(0xFF0A1322).copy(alpha = 0.42f) else Color(0xFFFAFDFE).copy(alpha = 0.56f)

    return clip(shape)
        .then(
            if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(20.dp.toPx(), 20.dp.toPx())
                    },
                    onDrawSurface = { drawRect(baseTint) },
                )
            } else {
                Modifier.background(if (dark) Color(0xCC111C2D) else Color(0xE0F8FBFF))
            },
        )
        .drawWithCache {
            val strokePx = 1.dp.toPx()
            val half = strokePx / 2f
            val cornerPx = 26.dp.toPx().coerceAtMost((size.minDimension - strokePx).coerceAtLeast(0f) / 2f)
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
                        rect = Rect(size.width - half - cornerPx * 2f, half, size.width - half, half + cornerPx * 2f),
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
                        rect = Rect(half, size.height - half - cornerPx * 2f, half + cornerPx * 2f, size.height - half),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = -90f,
                        forceMoveTo = false,
                    )
                    lineTo(size.width - half - cornerPx, size.height - half)
                    arcTo(
                        rect = Rect(size.width - half - cornerPx * 2f, size.height - half - cornerPx * 2f, size.width - half, size.height - half),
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
}

/** Subtle translucent divider matching the Liquid Glass card aesthetic. */
@Composable
internal fun GlassDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 18.dp,
    startPadding: Dp = horizontalPadding,
    endPadding: Dp = horizontalPadding,
) {
    val palette = LocalLiquidPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding)
            .height(0.5.dp)
            .background(palette.divider),
    )
}

/** Rounded native iOS 26 Liquid Glass V2 material used by every settings category and panel. */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tier: GlassTier = GlassTier.SHEET,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactive = SettingsUiLogic.shouldEnablePressFeedback(onClick != null)
    val interaction = remember { MutableInteractionSource() }
    val glassInteraction = rememberLiquidGlassInteractionState()

    val actionModifier = if (interactive && onClick != null) {
        Modifier
            .liquidTouchDeform(
                interactionState = glassInteraction,
                reducedMotion = reducedMotion,
                maxTiltDegrees = 3.2f,
                maxStretch = 0.036f,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(actionModifier)
            .settingsGlassSurface(
                tier = tier,
                interactionState = if (interactive) glassInteraction else null,
            ),
        content = content,
    )
}
