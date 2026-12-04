package com.github.wekite.ui.ios26

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Block
import com.composables.icons.materialsymbols.outlined.Check
import com.composables.icons.materialsymbols.outlined.Dark_mode
import com.composables.icons.materialsymbols.outlined.Dashboard
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Label
import com.composables.icons.materialsymbols.outlined.Light_mode
import com.composables.icons.materialsymbols.outlined.Notifications
import com.composables.icons.materialsymbols.outlined.Palette
import com.composables.icons.materialsymbols.outlined.Refresh
import com.composables.icons.materialsymbols.outlined.Settings
import com.composables.icons.materialsymbols.outlined.Sync
import com.composables.icons.materialsymbols.outlined.Tune
import kotlin.math.sin
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * Debug-only showcase. Launch with the Boolean intent extra "dark" to choose
 * the initial appearance, for example through the existing debug launcher.
 */
class Ios26ShowcaseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialDark = intent.getBooleanExtra("dark", false)

        setContent {
            var dark by remember { mutableStateOf(initialDark) }
            var reducedMotion by remember { mutableStateOf(false) }
            var accentIndex by remember { mutableIntStateOf(0) }

            val accents = remember {
                listOf(
                    Ios26Colors.blue,
                    Ios26Colors.purple,
                    Ios26Colors.pink,
                    Ios26Colors.teal,
                )
            }

            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }

            Ios26Scene(
                dark = dark,
                accentOverride = accents[accentIndex],
                reducedMotion = reducedMotion,
            ) {
                Ios26ShowcaseScreen(
                    dark = dark,
                    reducedMotion = reducedMotion,
                    onToggleDark = { dark = !dark },
                    onReducedMotionChange = { reducedMotion = it },
                    onCycleAccent = {
                        accentIndex = (accentIndex + 1) % accents.size
                    },
                    onResetAppearance = {
                        dark = initialDark
                        reducedMotion = false
                        accentIndex = 0
                    },
                )
            }
        }
    }
}

@Composable
private fun Ios26ShowcaseScreen(
    dark: Boolean,
    reducedMotion: Boolean,
    onToggleDark: () -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onCycleAccent: () -> Unit,
    onResetAppearance: () -> Unit,
) {
    val palette = LocalIos26Palette.current
    val sceneBackdrop = LocalIos26Backdrop.current
    val listState = rememberLazyListState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSegment by remember { mutableIntStateOf(1) }
    var notifications by remember { mutableStateOf(true) }
    var backgroundSync by remember { mutableStateOf(false) }
    var showAlert by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var previewInteractions by remember { mutableIntStateOf(0) }

    // This capture sits beneath the floating bar, so it cannot capture the bar.
    val contentBackdrop = rememberLayerBackdrop()

    val tabs = remember {
        listOf(
            Ios26TabItem(
                label = "Overview",
                outlined = MaterialSymbols.Outlined.Dashboard,
                filled = MaterialSymbols.Outlined.Dashboard,
            ),
            Ios26TabItem(
                label = "Settings",
                outlined = MaterialSymbols.Outlined.Settings,
                filled = MaterialSymbols.Outlined.Settings,
            ),
            Ios26TabItem(
                label = "About",
                outlined = MaterialSymbols.Outlined.Info,
                filled = MaterialSymbols.Outlined.Info,
            ),
        )
    }

    val tabBackdrop = if (sceneBackdrop != null) {
        com.github.wekite.ui.content.liquid.rememberCombinedBackdrop(
            sceneBackdrop,
            contentBackdrop,
        )
    } else {
        contentBackdrop
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(contentBackdrop)
        ) {
            Ios26Scaffold(
                title = when (selectedTab) {
                    1 -> "Settings"
                    2 -> "About"
                    else -> "Liquid Glass"
                },
                subtitle = "Escareal WeChat · iOS 26",
                listState = listState,
                bottomInset = 124.dp,
                trailingActions = {
                    Ios26GlassFusedCluster(
                        icons = listOf(
                            (
                                if (dark) {
                                    MaterialSymbols.Outlined.Light_mode
                                } else {
                                    MaterialSymbols.Outlined.Dark_mode
                                }
                                ) to if (dark) {
                                "Use light appearance"
                            } else {
                                "Use dark appearance"
                            },
                            MaterialSymbols.Outlined.Palette to "Change accent",
                            MaterialSymbols.Outlined.Refresh to "Reset demo",
                        ),
                        onItemClick = { index ->
                            when (index) {
                                0 -> onToggleDark()
                                1 -> onCycleAccent()
                                2 -> {
                                    onResetAppearance()
                                    selectedTab = 0
                                    selectedSegment = 1
                                    notifications = true
                                    backgroundSync = false
                                    previewInteractions = 0
                                }
                            }
                        },
                    )
                },
            ) {
                item(key = "banner") {
                    Spacer(Modifier.height(20.dp))
                    Ios26RefractionBanner(
                        onGlassClick = { previewInteractions++ },
                    )
                }

                item(key = "banner-footer") {
                    Ios26SectionFooter(
                        "Press the capsules as the landscape moves. " +
                            "The three treatments sample the same live backdrop."
                    )
                }

                item(key = "appearance-header") {
                    Ios26SectionHeader(
                        title = "APPEARANCE",
                        trailing = {
                            Text(
                                text = if (dark) "Dark" else "Light",
                                style = Ios26Typography.footnote,
                                color = palette.accent,
                            )
                        },
                    )
                }

                item(key = "appearance-card") {
                    Ios26GroupedCard(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Ios26ListRow(
                            title = "Appearance",
                            subtitle = "Switch instantly using the top toolbar.",
                            icon = if (dark) {
                                MaterialSymbols.Outlined.Dark_mode
                            } else {
                                MaterialSymbols.Outlined.Light_mode
                            },
                            iconBg = palette.indigo,
                            trailingText = if (dark) "Dark" else "Light",
                            showChevron = true,
                            onClick = onToggleDark,
                        )

                        Ios26HairlineDivider()

                        Ios26ListRow(
                            title = "Accent Color",
                            icon = MaterialSymbols.Outlined.Palette,
                            iconBg = palette.pink,
                            showChevron = true,
                            onClick = onCycleAccent,
                            trailing = {
                                Box(
                                    Modifier
                                        .size(21.dp)
                                        .background(palette.accent, CircleShape)
                                )
                            },
                        )

                        Ios26HairlineDivider()

                        Ios26SwitchRow(
                            title = "Reduce Motion",
                            subtitle = "Keep state changes immediate.",
                            icon = MaterialSymbols.Outlined.Tune,
                            iconBg = palette.grayForShowcase(),
                            checked = reducedMotion,
                            onCheckedChange = onReducedMotionChange,
                        )

                        Ios26HairlineDivider()

                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Content Density",
                                style = Ios26Typography.body,
                                color = palette.labelPrimary,
                            )
                            Spacer(Modifier.height(12.dp))
                            Ios26SegmentedControl(
                                options = listOf("Compact", "Default", "Roomy"),
                                selectedIndex = selectedSegment,
                                onSelect = { selectedSegment = it },
                            )
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = when (selectedSegment) {
                                    0 -> "Compact preview selected."
                                    2 -> "Roomy preview selected."
                                    else -> "Default preview selected."
                                },
                                style = Ios26Typography.footnote,
                                color = palette.labelSecondary,
                            )
                        }
                    }
                }

                item(key = "appearance-footer") {
                    Ios26SectionFooter(
                        "Grouped cards, icon tiles and the segmented thumb " +
                            "remain crisp solid surfaces."
                    )
                }

                item(key = "switches-header") {
                    Ios26SectionHeader("CONTROLS")
                }

                item(key = "switches-card") {
                    Ios26GroupedCard(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Ios26SwitchRow(
                            title = "Notifications",
                            subtitle = "Press or drag the white switch knob.",
                            icon = MaterialSymbols.Outlined.Notifications,
                            iconBg = palette.red,
                            checked = notifications,
                            onCheckedChange = { notifications = it },
                            onInfoClick = { showInfo = true },
                        )

                        Ios26HairlineDivider()

                        Ios26SwitchRow(
                            title = "Background Sync",
                            icon = MaterialSymbols.Outlined.Sync,
                            iconBg = palette.green,
                            checked = backgroundSync,
                            onCheckedChange = { backgroundSync = it },
                        )

                        Ios26HairlineDivider()

                        Ios26SwitchRow(
                            title = "Unavailable Option",
                            icon = MaterialSymbols.Outlined.Block,
                            iconBg = palette.orange,
                            checked = false,
                            onCheckedChange = {},
                            enabled = false,
                        )
                    }
                }

                item(key = "switches-footer") {
                    Ios26SectionFooter(
                        "The 64 × 28 track stays solid. During interaction, " +
                            "the 39 × 24 knob expands and melts into a clear lens."
                    )
                }

                item(key = "navigation-header") {
                    Ios26SectionHeader("FLOATING ACTIONS")
                }

                item(key = "navigation-actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Ios26GlassOrbButton(
                                icon = MaterialSymbols.Outlined.Info,
                                contentDescription = "Show component information",
                                onClick = { showInfo = true },
                            )

                            Ios26GlassFusedCluster(
                                icons = listOf(
                                    MaterialSymbols.Outlined.Settings to
                                        "Open sheet",
                                    MaterialSymbols.Outlined.Notifications to
                                        "Open alert",
                                ),
                                onItemClick = { index ->
                                    if (index == 0) {
                                        showSheet = true
                                    } else {
                                        showAlert = true
                                    }
                                },
                            )

                            Spacer(Modifier.weight(1f))

                            Text(
                                text = "$previewInteractions taps",
                                style = Ios26Typography.footnote,
                                color = palette.labelSecondary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Ios26GlassPillButton(
                                text = "Show Alert",
                                onClick = { showAlert = true },
                                modifier = Modifier.weight(1f),
                            )
                            Ios26GlassPillButton(
                                text = "Open Sheet",
                                onClick = { showSheet = true },
                                variant = Ios26GlassVariant.TINTED,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                item(key = "navigation-footer") {
                    Ios26SectionFooter(
                        "Hold either toolbar cluster to reveal the shared " +
                            "liquid neck between its circular controls."
                    )
                }

                item(key = "details-header") {
                    Ios26SectionHeader("DETAILS")
                }

                item(key = "details-card") {
                    Ios26GroupedCard(
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Ios26ListRow(
                            title = "Selected Tab",
                            icon = MaterialSymbols.Outlined.Dashboard,
                            iconBg = palette.blue,
                            trailingText = tabs[selectedTab].label,
                        )

                        Ios26HairlineDivider()

                        Ios26ListRow(
                            title = "Surface Language",
                            subtitle = "Solid content. Floating optical controls.",
                            icon = MaterialSymbols.Outlined.Label,
                            iconBg = palette.teal,
                            showChevron = true,
                            onClick = { showInfo = true },
                        )

                        Ios26HairlineDivider()

                        Ios26ListRow(
                            title = "Reset Preview",
                            icon = MaterialSymbols.Outlined.Refresh,
                            iconBg = palette.red,
                            destructive = true,
                            onClick = { showAlert = true },
                        )
                    }
                }

                item(key = "details-footer") {
                    Ios26SectionFooter(
                        "Scroll to collapse the large title into its floating " +
                            "glass pill. Tap or drag the bottom tabs to move " +
                            "their temporary clear selection lens."
                    )
                }
            }
        }

        Ios26FloatingTabBar(
            tabs = tabs,
            selectedIndex = selectedTab,
            onSelected = { selectedTab = it },
            backdrop = tabBackdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .widthIn(max = 480.dp),
        )

        // Overlay surfaces sample the completed content beneath them.
        androidx.compose.runtime.CompositionLocalProvider(
            LocalIos26Backdrop provides tabBackdrop
        ) {
            Ios26GlassAlert(
                show = showAlert,
                title = "Reset the preview?",
                message = "Return the demo controls and appearance to their " +
                    "initial values.",
                onDismiss = { showAlert = false },
                actions = {
                    ShowcaseAlertAction(
                        text = "Cancel",
                        prominent = false,
                        onClick = { showAlert = false },
                    )
                    ShowcaseAlertAction(
                        text = "Reset",
                        prominent = true,
                        onClick = {
                            onResetAppearance()
                            selectedTab = 0
                            selectedSegment = 1
                            notifications = true
                            backgroundSync = false
                            previewInteractions = 0
                            showAlert = false
                        },
                    )
                },
            )

            Ios26GlassAlert(
                show = showInfo,
                title = "A separate floating plane",
                message = "Content uses solid grouped surfaces. Navigation " +
                    "and transient controls use the live scene beneath them.",
                onDismiss = { showInfo = false },
                content = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Check,
                            contentDescription = null,
                            tint = palette.green,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Light and dark appearances",
                            style = Ios26Typography.footnote,
                            color = palette.labelSecondary,
                        )
                    }
                },
                actions = {
                    ShowcaseAlertAction(
                        text = "Got It",
                        prominent = true,
                        onClick = { showInfo = false },
                    )
                },
            )

            Ios26GlassPartialSheet(
                show = showSheet,
                title = "Make it yours",
                subtitle = "An inset, floating partial sheet.",
                onDismiss = { showSheet = false },
            ) {
                Text(
                    text = "A little more room",
                    style = Ios26Typography.title3Emphasized,
                    color = palette.labelPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "This sheet uses the large regular glass treatment. " +
                        "Its grabber, close control and actions stay visually " +
                        "quiet while the scene remains visible underneath.",
                    style = Ios26Typography.body,
                    color = palette.labelSecondary,
                )

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Reduce Motion",
                            style = Ios26Typography.bodyEmphasized,
                            color = palette.labelPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Use immediate transitions.",
                            style = Ios26Typography.footnote,
                            color = palette.labelSecondary,
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Ios26Switch(
                        checked = reducedMotion,
                        onCheckedChange = onReducedMotionChange,
                    )
                }

                Spacer(Modifier.height(24.dp))

                // Solid concentric actions avoid a second glass surface.
                Button(
                    onClick = { showSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = "Done",
                        style = Ios26Typography.bodyEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.ShowcaseAlertAction(
    text: String,
    prominent: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalIos26Palette.current

    Button(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .height(44.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (prominent) {
                palette.accent
            } else {
                palette.fillTertiary
            },
            contentColor = if (prominent) {
                Color.White
            } else {
                palette.labelPrimary
            },
        ),
        elevation = null,
    ) {
        Text(
            text = text,
            style = Ios26Typography.bodyEmphasized,
        )
    }
}

@Composable
private fun Ios26RefractionBanner(
    onGlassClick: () -> Unit,
) {
    val bannerBackdrop = rememberLayerBackdrop()
    val reducedMotion = LocalIos26ReducedMotion.current

    val phase = if (reducedMotion) {
        0.35f
    } else {
        val transition = rememberInfiniteTransition(
            label = "ios26-landscape"
        )
        val animatedPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 9_000,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ios26-landscape-phase",
        )
        animatedPhase
    }

    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(264.dp)
            .clip(Ios26SquircleShape(26.dp)),
    ) {
        Canvas(
            Modifier
                .matchParentSize()
                .layerBackdrop(bannerBackdrop)
        ) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF39238D),
                        Color(0xFFEF69AD),
                        Color(0xFFFFAD71),
                        Color(0xFFFFD89A),
                    ),
                    start = Offset(w * 0.12f, 0f),
                    end = Offset(w * 0.88f, h * 0.72f),
                )
            )

            val sun = Offset(
                x = w * (0.72f - phase * 0.13f),
                y = h * (0.25f + phase * 0.035f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF8D8).copy(alpha = 0.65f),
                        Color(0xFFFFC394).copy(alpha = 0f),
                    ),
                    center = sun,
                    radius = w * 0.32f,
                ),
                radius = w * 0.32f,
                center = sun,
            )
            drawCircle(
                color = Color(0xFFFFF3CB),
                radius = h * 0.115f,
                center = sun,
            )

            val distantMountains = Path().apply {
                moveTo(0f, h * 0.57f)
                cubicTo(
                    w * 0.09f, h * 0.43f,
                    w * 0.15f, h * 0.54f,
                    w * 0.26f, h * 0.36f,
                )
                cubicTo(
                    w * 0.39f, h * 0.56f,
                    w * 0.45f, h * 0.27f,
                    w * 0.57f, h * 0.40f,
                )
                cubicTo(
                    w * 0.74f, h * 0.58f,
                    w * 0.82f, h * 0.33f,
                    w, h * 0.47f,
                )
                lineTo(w, h * 0.78f)
                lineTo(0f, h * 0.78f)
                close()
            }
            drawPath(
                path = distantMountains,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF7F57AA),
                        Color(0xFF3D5C9F),
                    ),
                    startY = h * 0.28f,
                    endY = h * 0.78f,
                ),
            )

            val nearMountains = Path().apply {
                moveTo(0f, h * 0.72f)
                cubicTo(
                    w * 0.15f, h * 0.49f,
                    w * 0.23f, h * 0.72f,
                    w * 0.35f, h * 0.58f,
                )
                cubicTo(
                    w * 0.48f, h * 0.46f,
                    w * 0.58f, h * 0.72f,
                    w * 0.70f, h * 0.56f,
                )
                cubicTo(
                    w * 0.82f, h * 0.43f,
                    w * 0.93f, h * 0.66f,
                    w, h * 0.58f,
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = nearMountains,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF113F72),
                        Color(0xFF147F91),
                        Color(0xFF0C5967),
                    )
                ),
            )

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF59D8D5),
                        Color(0xFF168CAE),
                        Color(0xFF144777),
                    ),
                    startY = h * 0.71f,
                    endY = h,
                ),
                topLeft = Offset(0f, h * 0.71f),
                size = Size(w, h * 0.29f),
            )

            // Small moving highlights make live refraction easy to inspect.
            repeat(21) { index ->
                val fraction = index / 20f
                val ripple = sin(
                    (fraction * 17f + phase * 5f).toDouble()
                ).toFloat()
                val centerX = w * (
                    0.12f + ((index * 37) % 79) / 100f
                    ) + ripple * w * 0.035f
                val y = h * (0.735f + fraction * 0.245f)
                val halfWidth = w * (0.025f + fraction * 0.09f)

                drawLine(
                    color = (
                        if (index % 3 == 0) {
                            Color(0xFFFFD6A7)
                        } else {
                            Color(0xFFB6FFF0)
                        }
                        ).copy(alpha = 0.25f + fraction * 0.3f),
                    start = Offset(centerX - halfWidth, y),
                    end = Offset(centerX + halfWidth, y),
                    strokeWidth = 1.dp.toPx() + fraction * 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.25f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = h * 0.48f,
                )
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(20.dp)
        ) {
            Text(
                text = "Light, in motion.",
                style = Ios26Typography.title2Emphasized,
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "One landscape. Three optical treatments.",
                style = Ios26Typography.footnote,
                color = Color.White.copy(alpha = 0.88f),
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Ios26GlassPillButton(
                text = "Regular",
                onClick = onGlassClick,
                backdrop = bannerBackdrop,
                variant = Ios26GlassVariant.REGULAR_SMALL,
                modifier = Modifier.weight(1f),
            )
            Ios26GlassPillButton(
                text = "Clear",
                onClick = onGlassClick,
                backdrop = bannerBackdrop,
                variant = Ios26GlassVariant.CLEAR,
                modifier = Modifier.weight(1f),
            )
            Ios26GlassPillButton(
                text = "Tinted",
                onClick = onGlassClick,
                backdrop = bannerBackdrop,
                variant = Ios26GlassVariant.TINTED,
                tint = Color(0xFF007AFF),
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "LIVE LANDSCAPE",
            color = Color.White.copy(alpha = 0.78f),
            style = Ios26Typography.caption2.copy(
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp, top = 12.dp),
        )
    }
}

private fun Ios26Palette.grayForShowcase(): Color =
    if (dark) Color(0xFF636366) else Color(0xFF8E8E93)
