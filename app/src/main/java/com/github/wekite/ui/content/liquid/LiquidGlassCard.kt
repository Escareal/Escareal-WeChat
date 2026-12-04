package com.github.wekite.ui.content.liquid

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.github.wekite.activity.settings.SettingsUiLogic
import com.github.wekite.ui.ios26.Ios26GlassVariant
import com.github.wekite.ui.ios26.Ios26Radii
import com.github.wekite.ui.ios26.Ios26Scene
import com.github.wekite.ui.ios26.Ios26SquircleShape
import com.github.wekite.ui.ios26.LocalIos26Backdrop
import com.github.wekite.ui.ios26.LocalIos26Palette
import com.github.wekite.ui.ios26.ios26LiquidGlass
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.WeLogger
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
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
        val resolver = context.contentResolver
        val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = SettingsUiLogic.shouldReduceMotion(readScale())
            }
        }
        val registered = runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                contentObserver,
            )
            true
        }.getOrDefault(false)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduced = SettingsUiLogic.shouldReduceMotion(readScale())
            }
        }
        lifecycle?.addObserver(lifecycleObserver)
        reduced = SettingsUiLogic.shouldReduceMotion(readScale())
        onDispose {
            lifecycle?.removeObserver(lifecycleObserver)
            if (registered) runCatching { resolver.unregisterContentObserver(contentObserver) }
        }
    }
    return reduced
}

/**
 * Root Apple iOS 26 grouped canvas scene (`#F2F2F7` Light / `#000000` Dark).
 * Bridges both the new `com.github.wekite.ui.ios26.*` locals and legacy `LocalLiquidPalette`
 * locals so every screen renders on the exact unified iOS 26 two-plane architecture.
 */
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
    val accentSeed = if (ThemeSettings.customColor) scheme.primary else null
    val palette = rememberLiquidPalette(dark = dark, accentOverride = accentSeed)

    Ios26Scene(
        dark = dark,
        accentOverride = accentSeed,
        reducedMotion = reducedMotion,
        enableBackdrop = useBlurBackdrop,
    ) {
        val sceneBackdrop = LocalIos26Backdrop.current
        CompositionLocalProvider(
            LocalSettingsGlassBackdrop provides sceneBackdrop,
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
 * Strictly enforces Apple iOS 26 two-plane discipline:
 * - [GlassTier.SHEET]: Plane 0 solid Apple InsetGrouped card (`#FFFFFF` Light / `#1C1C1E` Dark),
 *   `26dp` continuous squircle, ZERO glass blur and ZERO perimeter border.
 * - [GlassTier.FLOATING_BAR], [GlassTier.LENS_PILL], [GlassTier.DROPLET]: Plane 1 true AGSL
 *   Apple iOS 26 Liquid Glass (`RegularSmall` or `Clear`).
 */
@Composable
internal fun Modifier.settingsGlassSurface(
    shape: RoundedCornerShape = CardShape,
    useLens: Boolean = true,
    backdrop: Backdrop? = LocalSettingsGlassBackdrop.current,
    showBorder: Boolean = true,
    tier: GlassTier = GlassTier.SHEET,
    interactionState: LiquidGlassInteractionState? = null,
): Modifier {
    val iosPalette = LocalIos26Palette.current
    if (tier == GlassTier.SHEET) {
        return clip(Ios26SquircleShape(Ios26Radii.card))
            .background(iosPalette.bgGroupedSecondary)
    }
    val variant = when (tier) {
        GlassTier.DROPLET -> Ios26GlassVariant.CLEAR
        else -> Ios26GlassVariant.REGULAR_SMALL
    }
    val lensEnabled = LocalSettingsLensEnabled.current && useLens
    return ios26LiquidGlass(
        backdrop = if (useLens) backdrop else null,
        variant = variant,
        cornerRadius = Ios26Radii.pill,
        palette = iosPalette,
        powerSaveMode = !lensEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
    )
}

/**
 * Plane 0 solid Apple iOS 26 InsetGrouped surface for virtualized rows in a LazyColumn.
 * Crisp `#FFFFFF` (Light) / `#1C1C1E` (Dark) with `26dp` rounded outer corners and zero borders.
 */
@Composable
internal fun Modifier.groupedGlassSurface(index: Int, count: Int): Modifier {
    val iosPalette = LocalIos26Palette.current
    if (count <= 1) {
        return clip(Ios26SquircleShape(Ios26Radii.card))
            .background(iosPalette.bgGroupedSecondary)
    }
    val isFirst = index == 0
    val isLast = index == count - 1
    val top = if (isFirst) Ios26Radii.card else 0.dp
    val bottom = if (isLast) Ios26Radii.card else 0.dp
    val sliceShape = RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomEnd = bottom,
        bottomStart = bottom,
    )
    return clip(sliceShape).background(iosPalette.bgGroupedSecondary)
}

/** Authentic Apple iOS 26 0.5dp non-opaque hairline separator. */
@Composable
internal fun GlassDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    startPadding: Dp = horizontalPadding,
    endPadding: Dp = 0.dp,
) {
    val iosPalette = LocalIos26Palette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = endPadding)
            .height(0.5.dp)
            .background(iosPalette.separatorNonOpaque),
    )
}

/**
 * Plane 0 Apple iOS 26 InsetGrouped Content Card (`#FFFFFF` Light / `#1C1C1E` Dark, `26dp` squircle).
 * Content containers are crisp solid grouped surfaces — Liquid Glass is reserved exclusively for
 * floating navigation, toolbars, tab bars, alerts, sheets, and pressed lenses.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tier: GlassTier = GlassTier.SHEET,
    content: @Composable ColumnScope.() -> Unit,
) {
    val iosPalette = LocalIos26Palette.current
    val interactive = SettingsUiLogic.shouldEnablePressFeedback(onClick != null)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val surfaceModifier = if (tier == GlassTier.SHEET) {
        Modifier
            .clip(Ios26SquircleShape(Ios26Radii.card))
            .background(iosPalette.bgGroupedSecondary)
            .then(
                if (interactive && pressed) Modifier.background(iosPalette.fillTertiary) else Modifier,
            )
    } else {
        Modifier.settingsGlassSurface(tier = tier)
    }

    val clickModifier = if (interactive && onClick != null) {
        Modifier.clickable(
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
            .then(surfaceModifier)
            .then(clickModifier),
        content = content,
    )
}
