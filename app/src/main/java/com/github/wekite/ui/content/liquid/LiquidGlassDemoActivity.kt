package com.github.wekite.ui.content.liquid

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import kotlin.math.roundToInt

/**
 * Standalone hardware-accelerated Liquid Glass V2 Demo Activity (debug-only).
 *
 * Renders BEFORE vs AFTER side-by-side over a rich static-at-rest optical backdrop
 * (zero idle GPU drain), with Light/Dark mode switch, multi-layer glass hierarchy,
 * AGSL bevel refraction + RGB dispersion, dynamic Fresnel specular highlights,
 * and interactive press/drag deformation.
 */
class LiquidGlassDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialDark = intent?.getBooleanExtra("dark", false) ?: false
        setContent {
            var dark by remember { mutableStateOf(initialDark) }
            val scheme = if (dark) darkColorScheme() else lightColorScheme()
            MiuixTheme(colors = scheme) {
                LiquidGlassDemoScreen(
                    dark = dark,
                    onToggleDark = { dark = !dark },
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassDemoScreen(
    dark: Boolean,
    onToggleDark: () -> Unit,
) {
    val baseBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dropletSize by remember { mutableStateOf(IntSize.Zero) }
    var dropletOffset by remember {
        mutableStateOf(
            with(density) { Offset(24.dp.toPx(), 540.dp.toPx()) },
        )
    }

    val dropletInteraction = rememberLiquidGlassInteractionState()
    val pillInteraction = rememberLiquidGlassInteractionState()
    val cardInteraction = rememberLiquidGlassInteractionState()

    val primaryText = if (dark) Color(0xFFF3F8FF) else Color(0xFF0A1929)
    val secondaryText = if (dark) Color(0xFFC2D4E8) else Color(0xFF243B53)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { newSize ->
                containerSize = newSize
                val maxX = (newSize.width - dropletSize.width).coerceAtLeast(0).toFloat()
                val maxY = (newSize.height - dropletSize.height).coerceAtLeast(0).toFloat()
                dropletOffset = Offset(
                    dropletOffset.x.coerceIn(0f, maxX),
                    dropletOffset.y.coerceIn(0f, maxY),
                )
            },
    ) {
        // LAYER 0: Rich optical backdrop (static at rest for zero idle power drain,
        // high-contrast orbs + diagonal bars + bold typography to reveal real AGSL refraction).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(baseBackdrop),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bg = if (dark) {
                    Brush.verticalGradient(listOf(Color(0xFF071320), Color(0xFF0E2136), Color(0xFF08101C)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFFD6EAFF), Color(0xFFF1E4FF), Color(0xFFD2F5EE)))
                }
                drawRect(bg)

                val w = size.width
                val h = size.height

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF00B8FF).copy(alpha = if (dark) 0.72f else 0.78f), Color.Transparent),
                        center = Offset(w * 0.22f, h * 0.22f),
                        radius = w * 0.55f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFF4D9D).copy(alpha = if (dark) 0.62f else 0.70f), Color.Transparent),
                        center = Offset(w * 0.80f, h * 0.44f),
                        radius = w * 0.52f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF5B5BFF).copy(alpha = if (dark) 0.64f else 0.68f), Color.Transparent),
                        center = Offset(w * 0.28f, h * 0.76f),
                        radius = w * 0.58f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF00E5A0).copy(alpha = if (dark) 0.50f else 0.62f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.85f),
                        radius = w * 0.48f,
                    ),
                )

                val stripeColor = if (dark) Color.White.copy(alpha = 0.16f) else Color(0xFF0A2540).copy(alpha = 0.13f)
                val step = 32.dp.toPx()
                var y = 0f
                while (y < h + w) {
                    drawLine(
                        color = stripeColor,
                        start = Offset(0f, y),
                        end = Offset(w, y - w * 0.35f),
                        strokeWidth = 3.dp.toPx(),
                    )
                    y += step
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 72.dp),
                verticalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                repeat(6) { idx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "OPTICAL LAYER 0${idx + 1}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = if (dark) Color.White.copy(alpha = 0.24f) else Color(0xFF0A2540).copy(alpha = 0.20f),
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    when (idx % 3) {
                                        0 -> Color(0xFF00A8FF)
                                        1 -> Color(0xFFFF3B8D)
                                        else -> Color(0xFF00D68F)
                                    },
                                ),
                        )
                    }
                }
            }
        }

        // LAYER 1 + LAYER 2: Side-by-side BEFORE vs AFTER cards + Floating Glass Bar
        CompositionLocalProvider(
            LocalSettingsGlassBackdrop provides baseBackdrop,
            LocalSettingsLensEnabled provides (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Liquid Glass V2 材质对比",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                        )
                        Text(
                            text = "API ${Build.VERSION.SDK_INT} · AGSL 实时背景折射与镜面高光",
                            fontSize = 12.sp,
                            color = secondaryText,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .liquidTouchDeform(pillInteraction)
                            .ios26LiquidGlass(
                                backdrop = baseBackdrop,
                                dark = dark,
                                tier = GlassTier.LENS_PILL,
                                shape = RoundedCornerShape(999.dp),
                                interactionState = pillInteraction,
                            )
                            .clickable(onClick = onToggleDark)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = if (dark) "切换浅色" else "切换深色",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                        )
                    }
                }

                // === BEFORE: Old Flat Milky Semi-Transparent Card ===
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsGlassSurfaceLegacy(
                            shape = RoundedCornerShape(24.dp),
                            useLens = true,
                            backdrop = baseBackdrop,
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "改进前 · 旧版半透明毛玻璃",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                    )
                    Text(
                        text = "弱模糊 (6dp) + 高不透明遮罩 (42%~56%) + 静态 1dp 边框，边缘折射与高光被遮罩压平。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = secondaryText,
                    )
                }

                // === AFTER: New iOS 26 Optical Liquid Glass Sheet ===
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidTouchDeform(cardInteraction)
                        .ios26LiquidGlass(
                            backdrop = baseBackdrop,
                            dark = dark,
                            tier = GlassTier.SHEET,
                            shape = RoundedCornerShape(26.dp),
                            interactionState = cardInteraction,
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "改进后 · 新版 iOS 26 光学液态玻璃（可按压形变）",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                    )
                    Text(
                        text = "18dp 实时背景模糊 + Vibrancy 增艳 + 单 Pass AGSL SDF 边缘折射 + 3 采样色散 + 动态双弧镜面高光。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = secondaryText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("折射棱镜", "镜面高光", "弹性形变").forEach { tag ->
                            val chipState = rememberLiquidGlassInteractionState()
                            Box(
                                modifier = Modifier
                                    .liquidTouchDeform(chipState, maxStretch = 0.06f)
                                    .ios26LiquidGlass(
                                        backdrop = baseBackdrop,
                                        dark = dark,
                                        tier = GlassTier.LENS_PILL,
                                        shape = RoundedCornerShape(999.dp),
                                        interactionState = chipState,
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = tag,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText,
                                )
                            }
                        }
                    }
                }

                // === AFTER Layer 2: Floating Liquid Navigation Capsule ===
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .ios26LiquidGlass(
                            backdrop = baseBackdrop,
                            dark = dark,
                            tier = GlassTier.FLOATING_BAR,
                            shape = RoundedCornerShape(999.dp),
                        )
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("微信", "通讯录", "发现", "我").forEachIndexed { idx, label ->
                        val tabState = rememberLiquidGlassInteractionState()
                        Box(
                            modifier = Modifier
                                .liquidTouchDeform(tabState, maxStretch = 0.07f)
                                .then(
                                    if (idx == 0) {
                                        Modifier.ios26LiquidGlass(
                                            backdrop = baseBackdrop,
                                            dark = dark,
                                            tier = GlassTier.LENS_PILL,
                                            shape = RoundedCornerShape(999.dp),
                                            interactionState = tabState,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (idx == 0) primaryText else secondaryText,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(140.dp))
            }
        }

        // LAYER 3: Draggable Crystal Liquid Glass Droplet with dynamic container clamping
        Box(
            modifier = Modifier
                .offset { IntOffset(dropletOffset.x.roundToInt(), dropletOffset.y.roundToInt()) }
                .size(width = 196.dp, height = 74.dp)
                .onSizeChanged { dropletSize = it }
                .pointerInput(containerSize, dropletSize) {
                    detectDragGestures(
                        onDragEnd = { dropletInteraction.resetLight() },
                        onDragCancel = { dropletInteraction.resetLight() },
                    ) { change, dragAmount ->
                        change.consume()
                        val maxX = (containerSize.width - dropletSize.width).coerceAtLeast(0).toFloat()
                        val maxY = (containerSize.height - dropletSize.height).coerceAtLeast(0).toFloat()
                        dropletOffset = Offset(
                            x = (dropletOffset.x + dragAmount.x).coerceIn(0f, maxX),
                            y = (dropletOffset.y + dragAmount.y).coerceIn(0f, maxY),
                        )
                    }
                }
                .liquidTouchDeform(
                    interactionState = dropletInteraction,
                    maxTiltDegrees = 6f,
                    maxStretch = 0.08f,
                    allowConsumedMoves = true,
                )
                .ios26LiquidGlass(
                    backdrop = baseBackdrop,
                    dark = dark,
                    tier = GlassTier.DROPLET,
                    shape = RoundedCornerShape(999.dp),
                    interactionState = dropletInteraction,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "可拖动液态玻璃滴",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText,
                )
                Text(
                    text = "实时光学折射 · 动态高光",
                    fontSize = 10.sp,
                    color = secondaryText,
                )
            }
        }
    }
}
