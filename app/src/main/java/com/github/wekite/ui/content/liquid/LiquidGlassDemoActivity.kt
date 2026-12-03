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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Block
import com.composables.icons.materialsymbols.outlined.Camera
import com.composables.icons.materialsymbols.outlined.Chat
import com.composables.icons.materialsymbols.outlined.Imagesearch_roller
import com.composables.icons.materialsymbols.outlined.Package_2
import com.composables.icons.materialsymbols.outlined.Wand_stars
import com.github.wekite.ui.utils.theme.AppThemeMode
import com.github.wekite.ui.utils.theme.ThemeSettings
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import kotlin.math.roundToInt

/**
 * Standalone hardware-accelerated Liquid Glass V2 Demo & Full UI Preview Activity (debug-only).
 * - default / mode="compare": BEFORE vs AFTER material comparison + draggable glass droplet
 * - mode="ui": Live full-screen preview of the upgraded Escareal WeChat iOS 26 Settings UI
 *   (LiquidGlassSearchBar, 6-category concentric LiquidGlassCard grid, LiquidGlassButtons,
 *   FloatingBottomBar) rendered over LiquidSettingsScene in Light or Dark mode.
 */
class LiquidGlassDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialDark = intent?.getBooleanExtra("dark", false) ?: false
        val mode = intent?.getStringExtra("mode") ?: "ui"
        setContent {
            var dark by remember { mutableStateOf(initialDark) }
            val scheme = if (dark) darkColorScheme() else lightColorScheme()
            MiuixTheme(colors = scheme) {
                if (mode == "compare") {
                    LiquidGlassDemoScreen(
                        dark = dark,
                        onToggleDark = { dark = !dark },
                    )
                } else {
                    FullSettingsUiPreviewScreen(
                        dark = dark,
                        onToggleDark = { dark = !dark },
                    )
                }
            }
        }
    }
}

@Composable
private fun FullSettingsUiPreviewScreen(
    dark: Boolean,
    onToggleDark: () -> Unit,
) {
    val queryState = rememberTextFieldState()
    var activeTab by remember { mutableIntStateOf(0) }
    val primaryText = if (dark) Color(0xFFF3F8FF) else Color(0xFF0A1929)
    val secondaryText = if (dark) Color(0xFFB5C7DC) else Color(0xFF334E68)

    LiquidSettingsScene(darkOverride = dark) {
        val backdrop = LocalSettingsGlassBackdrop.current
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Floating Glass Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ios26LiquidGlass(
                            backdrop = backdrop,
                            dark = dark,
                            tier = GlassTier.FLOATING_BAR,
                            shape = RoundedCornerShape(26.dp),
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Escareal WeChat",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                        )
                        Text(
                            text = "iOS 26 Liquid Glass · v1.0.0",
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontSize = 12.sp,
                            color = secondaryText,
                        )
                    }
                    LiquidGlassButton(
                        text = if (dark) "浅色" else "深色",
                        onClick = onToggleDark,
                        style = LiquidButtonStyle.SECONDARY,
                    )
                }

                // Floating Glass Search Bar
                LiquidGlassSearchBar(
                    state = queryState,
                    placeholder = "搜索功能名称或说明",
                    onClear = { queryState.clearText() },
                )

                // 6-Category Concentric Liquid Glass Grid
                val tiles = listOf(
                    Triple("界面美化", "4 / 7 已启用", MaterialSymbols.Outlined.Imagesearch_roller to (if (dark) Color(0xFF5AC8FA) else Color(0xFF007AFF))),
                    Triple("聊天", "6 / 9 已启用", MaterialSymbols.Outlined.Chat to (if (dark) Color(0xFF30D158) else Color(0xFF1F9D45))),
                    Triple("去广告", "5 / 6 已启用", MaterialSymbols.Outlined.Block to (if (dark) Color(0xFFFF9F0A) else Color(0xFFD97706))),
                    Triple("朋友圈", "2 / 4 已启用", MaterialSymbols.Outlined.Camera to (if (dark) Color(0xFFD49BFF) else Color(0xFF7C3AED))),
                    Triple("小程序", "2 / 3 已启用", MaterialSymbols.Outlined.Package_2 to (if (dark) Color(0xFF64D2FF) else Color(0xFF0284C7))),
                    Triple("系统与隐私", "3 / 7 已启用", MaterialSymbols.Outlined.Wand_stars to (if (dark) Color(0xFF93A8FF) else Color(0xFF4338CA))),
                )

                for (row in tiles.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        for ((title, subtitle, iconAndAccent) in row) {
                            val (icon, accent) = iconAndAccent
                            LiquidGlassCard(
                                modifier = Modifier.weight(1f),
                                onClick = {},
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 134.dp)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        LiquidGlassIconWell(
                                            icon = icon,
                                            accent = accent,
                                            dark = dark,
                                            active = true,
                                        )
                                        LiquidGlassBadge(
                                            text = "已启用",
                                            accent = accent,
                                            dark = dark,
                                            showDot = true,
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = title,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = primaryText,
                                        )
                                        Text(
                                            text = subtitle,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            fontSize = 12.sp,
                                            color = accent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Action Buttons Row Showcase
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
                        text = "检查更新",
                        onClick = {},
                        style = LiquidButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidGlassButton(
                        text = "立即重启微信",
                        onClick = {},
                        style = LiquidButtonStyle.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(92.dp))
            }

            // Floating iOS 26 Bottom Capsule Bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 22.dp)
                    .fillMaxWidth()
                    .height(60.dp)
                    .ios26LiquidGlass(
                        backdrop = backdrop,
                        dark = dark,
                        tier = GlassTier.FLOATING_BAR,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("功能", "设置").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .then(
                                if (selected) {
                                    Modifier.ios26LiquidGlass(
                                        backdrop = backdrop,
                                        dark = dark,
                                        tier = GlassTier.LENS_PILL,
                                        shape = RoundedCornerShape(999.dp),
                                    )
                                } else Modifier,
                            )
                            .clickable { activeTab = idx },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) primaryText else secondaryText,
                        )
                    }
                }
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
                val stripeColor = if (dark) Color.White.copy(alpha = 0.16f) else Color(0xFF0A2540).copy(alpha = 0.13f)
                val step = 32.dp.toPx()
                var y = 0f
                while (y < h + w) {
                    drawLine(stripeColor, Offset(0f, y), Offset(w, y - w * 0.35f), strokeWidth = 3.dp.toPx())
                    y += step
                }
            }
        }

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
                    Text("Liquid Glass V2 对比", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = primaryText)
                    Box(
                        modifier = Modifier
                            .liquidTouchDeform(pillInteraction)
                            .ios26LiquidGlass(baseBackdrop, dark, GlassTier.LENS_PILL, RoundedCornerShape(999.dp), interactionState = pillInteraction)
                            .clickable(onClick = onToggleDark)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(if (dark) "切换浅色" else "切换深色", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = primaryText)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsGlassSurfaceLegacy(RoundedCornerShape(24.dp), useLens = true, backdrop = baseBackdrop)
                        .padding(18.dp),
                ) {
                    Text("改进前 · 旧版半透明毛玻璃", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText)
                    Text("弱模糊 (6dp) + 高不透明遮罩 + 静态边框", fontSize = 12.sp, color = secondaryText)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidTouchDeform(cardInteraction)
                        .ios26LiquidGlass(baseBackdrop, dark, GlassTier.SHEET, RoundedCornerShape(26.dp), interactionState = cardInteraction)
                        .padding(18.dp),
                ) {
                    Text("改进后 · iOS 26 光学液态玻璃", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = primaryText)
                    Text("18dp 实时模糊 + AGSL SDF 折射 + 色散 + 动态双弧高光", fontSize = 12.sp, color = secondaryText)
                }
                Spacer(Modifier.height(140.dp))
            }
        }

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
                            (dropletOffset.x + dragAmount.x).coerceIn(0f, maxX),
                            (dropletOffset.y + dragAmount.y).coerceIn(0f, maxY),
                        )
                    }
                }
                .liquidTouchDeform(dropletInteraction, maxTiltDegrees = 6f, maxStretch = 0.08f, allowConsumedMoves = true)
                .ios26LiquidGlass(baseBackdrop, dark, GlassTier.DROPLET, RoundedCornerShape(999.dp), interactionState = dropletInteraction),
            contentAlignment = Alignment.Center,
        ) {
            Text("可拖动液态玻璃滴", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = primaryText)
        }
    }
}
