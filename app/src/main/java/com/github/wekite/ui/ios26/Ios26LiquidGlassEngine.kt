package com.github.wekite.ui.ios26

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Apple iOS 26 Liquid Glass Material Variants (strictly iOS 26 recipes — NOT iOS 27):
 * - [REGULAR_SMALL]: Floating nav orbs (44dp), nav capsules, floating Tab Bar (62dp). Frost 7dp.
 * - [REGULAR_MEDIUM]: Alerts (r=34dp), Context Menus (r=34dp), Banners. Frost 12dp.
 * - [REGULAR_LARGE]: Partial Sheets (r=38dp). Frost 14dp.
 * - [CLEAR]: Pressed Tab Loupe, Pressed Switch/Slider Lens, Media Overlays. Frost 3..5dp, n=2 quarter-circle bevel.
 * - [TINTED]: ONE prominent primary CTA per screen (94% white backing + 85% linear-burn accent). Frost 7dp.
 */
enum class Ios26GlassVariant {
    REGULAR_SMALL,
    REGULAR_MEDIUM,
    REGULAR_LARGE,
    CLEAR,
    TINTED,
}

@Immutable
data class Ios26GlassRecipe(
    val frostDp: Dp,
    val refraction: Float,
    val depthDp: Dp,
    val bevelExponent: Float,
    val dispersion: Float,
    val splay: Float,
    val lightStrength: Float,
    val shadowElevation: Dp,
    val shadowAlpha: Float,
) {
    companion object {
        fun forVariant(variant: Ios26GlassVariant): Ios26GlassRecipe = when (variant) {
            Ios26GlassVariant.REGULAR_SMALL -> Ios26GlassRecipe(
                frostDp = 7.dp,
                refraction = 1.0f,
                depthDp = 16.dp,
                bevelExponent = 4.0f,
                dispersion = 0.06f,
                splay = 0.06f,
                lightStrength = 0.80f,
                shadowElevation = 12.dp,
                shadowAlpha = 0.14f,
            )
            Ios26GlassVariant.REGULAR_MEDIUM -> Ios26GlassRecipe(
                frostDp = 12.dp,
                refraction = 1.0f,
                depthDp = 16.dp,
                bevelExponent = 4.0f,
                dispersion = 0.04f,
                splay = 0.06f,
                lightStrength = 0.62f,
                shadowElevation = 16.dp,
                shadowAlpha = 0.14f,
            )
            Ios26GlassVariant.REGULAR_LARGE -> Ios26GlassRecipe(
                frostDp = 14.dp,
                refraction = 1.0f,
                depthDp = 16.dp,
                bevelExponent = 4.0f,
                dispersion = 0.03f,
                splay = 0.06f,
                lightStrength = 0.60f,
                shadowElevation = 20.dp,
                shadowAlpha = 0.16f,
            )
            Ios26GlassVariant.CLEAR -> Ios26GlassRecipe(
                frostDp = 4.dp,
                refraction = 0.85f,
                depthDp = 16.dp,
                bevelExponent = 2.0f,
                dispersion = 0.10f,
                splay = 0.0f,
                lightStrength = 0.55f,
                shadowElevation = 12.dp,
                shadowAlpha = 0.20f,
            )
            Ios26GlassVariant.TINTED -> Ios26GlassRecipe(
                frostDp = 7.dp,
                refraction = 1.0f,
                depthDp = 16.dp,
                bevelExponent = 4.0f,
                dispersion = 0.04f,
                splay = 0.06f,
                lightStrength = 0.62f,
                shadowElevation = 14.dp,
                shadowAlpha = 0.16f,
            )
        }
    }
}

private const val IOS26_SHADER_COMMON = """
uniform shader content;
uniform float2 resolution;
uniform float2 offset;
uniform float pt;
uniform float cornerRadius;
uniform float depth;
uniform float refraction;
uniform float bevelExponent;
uniform float dispersion;
uniform float splay;
uniform float lightStrength;
uniform float darkMode;
uniform float clearMode;
uniform float tintedMode;
uniform float4 accent;
uniform float3 touch;
uniform float knobFaceOpacity;

float2 safe_normalize(float2 v) {
    return v * inversesqrt(max(dot(v, v), 0.000001));
}

float lum(float3 c) {
    return dot(c, float3(0.30, 0.59, 0.11));
}

// W3C non-separable blend-mode ClipColor (matches Apple/Figma Luminosity blend).
float3 clip_color(float3 c) {
    float l = lum(c);
    float n = min(c.r, min(c.g, c.b));
    float x = max(c.r, max(c.g, c.b));
    if (n < 0.0) {
        c = float3(l) + (c - float3(l)) * (l / max(l - n, 0.00001));
    }
    if (x > 1.0) {
        c = float3(l) + (c - float3(l)) * ((1.0 - l) / max(x - l, 0.00001));
    }
    return clamp(c, 0.0, 1.0);
}

float3 set_lum(float3 c, float l) {
    return clip_color(c + float3(l - lum(c)));
}

// Figma/Apple sRGB Fill+Shadow tone mapping: avoids flat milky 2020 glassmorphism.
float3 figma_tone(float3 c) {
    float originalLum = lum(c);
    float lift = mix(0.055, 0.025, darkMode);
    float lighten = mix(0.24, 0.03, darkMode);
    float darken = mix(0.03, 0.28, darkMode);
    float material = 1.0 - 0.84 * clearMode;

    c += (1.0 - c) * lift * material;
    c = mix(c, float3(1.0), lighten * material);
    c = mix(c, min(c, float3(0.22)), darken * material);

    float targetLum = mix(
        originalLum,
        mix(0.88, 0.22, darkMode),
        mix(0.26, 0.22, darkMode) * material
    );
    return set_lum(c, clamp(targetLum, 0.0, 1.0));
}

float3 sample_rgb(float2 sampleCoord) {
    float4 s = float4(content.eval(sampleCoord));
    return clamp(s.rgb / max(s.a, 0.00001), 0.0, 1.0);
}

float bevel_slope(float d, float depthPx) {
    float t = clamp(-d / max(depthPx, 0.001), 0.0, 1.0);
    float u = 1.0 - t;
    float un = pow(max(u, 0.0), bevelExponent);
    return (un / max(u, 0.0001)) * pow(max(1.0 - un, 0.0001), (1.0 / bevelExponent) - 1.0);
}

// Snell refraction using atan to prevent asin(>1) NaN black rim artifacts.
float refract_offset_d(float slope, float depthPx) {
    float eta = 1.5;
    float incident = atan(max(slope, 0.0));
    float transmitted = asin(clamp(sin(incident) / eta, -0.999, 0.999));
    float angle = clamp(incident - transmitted, 0.0, 1.38);
    return min(depthPx * tan(angle), depthPx * 1.15);
}
"""

private const val IOS26_SINGLE_SDF = """
float sdf(float2 p) {
    float2 halfSize = max(resolution * 0.5, float2(0.001));
    float r = clamp(cornerRadius, 0.0, min(halfSize.x, halfSize.y));
    float2 q = abs(p - halfSize) - (halfSize - float2(r));
    float2 outside = max(q, float2(0.0));

    // Apple continuous squircle corner (superellipse n = 2.79).
    float n = 2.79;
    float scale = max(max(outside.x, outside.y), 0.0001);
    float2 v = outside / scale;
    float lp = scale * pow(pow(v.x, n) + pow(v.y, n), 1.0 / n);
    return lp + min(max(q.x, q.y), 0.0) - r;
}
"""

private const val IOS26_FUSED_SDF = """
uniform float4 blob0;
uniform float4 blob1;
uniform float4 blob2;
uniform float4 blob3;
uniform float blobCount;
uniform float unionRadiusK;

float capsule_sdf(float2 p, float4 blob) {
    float2 h = max(blob.zw, float2(0.001));
    float r = min(h.x, h.y);
    float2 q = abs(p - blob.xy) - (h - float2(r));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

// Inigo Quilez polynomial smooth union for authentic iOS 26 liquid neck fusing.
float smin_liquid(float a, float b, float k) {
    if (k <= 0.0001) return min(a, b);
    float h = max(k - abs(a - b), 0.0);
    return min(a, b) - 0.25 * h * h / k;
}

float sdf(float2 p) {
    float d = capsule_sdf(p, blob0);
    if (blobCount > 1.5) d = smin_liquid(d, capsule_sdf(p, blob1), unionRadiusK);
    if (blobCount > 2.5) d = smin_liquid(d, capsule_sdf(p, blob2), unionRadiusK);
    if (blobCount > 3.5) d = smin_liquid(d, capsule_sdf(p, blob3), unionRadiusK);
    return d;
}
"""

private const val IOS26_SHADER_MAIN = """
float2 softened_normal(float2 p) {
    float e = max(0.35 * pt, 0.25);
    float2 grad = float2(
        sdf(p + float2(e, 0.0)) - sdf(p - float2(e, 0.0)),
        sdf(p + float2(0.0, e)) - sdf(p - float2(0.0, e))
    );
    float2 normal = safe_normalize(grad);

    // Core Animation gradientOvalization equivalent: smooth normal across corner diagonals.
    float2 halfSize = max(resolution * 0.5, float2(1.0));
    float2 rel = p - halfSize;
    float2 axis = abs(rel / halfSize);
    float w = max(axis.x, axis.y);
    float g = min(axis.x, axis.y);
    float diag = 2.0 / (1.0 + exp(clamp((w - g) / 0.12, 0.0, 40.0)));
    float2 radial = safe_normalize(rel);
    return safe_normalize(mix(normal, radial, 0.22 * diag));
}

half4 main(float2 coord) {
    float2 p = coord + offset;
    float d = sdf(p);
    float aa = max(0.55 * pt, 0.5);
    float coverage = 1.0 - smoothstep(-aa, aa, d);
    if (coverage <= 0.001) {
        return half4(0.0);
    }

    float2 normal = softened_normal(p);
    float depthPx = max(depth, 0.001);
    float t = clamp(-d / depthPx, 0.0, 1.0);
    float3 c;

    if (t < 0.999 && refraction > 0.001) {
        float slope = bevel_slope(d, depthPx);
        float offsetD = refract_offset_d(slope, depthPx) * refraction;
        float2 refrShift = -normal * offsetD;
        float bevelBand = 1.0 - t;
        float fringe = dispersion * bevelBand * bevelBand;
        if (fringe > 0.001) {
            c = float3(
                sample_rgb(coord + refrShift * (1.0 + fringe)).r,
                sample_rgb(coord + refrShift).g,
                sample_rgb(coord + refrShift * (1.0 - fringe)).b
            );
        } else {
            c = sample_rgb(coord + refrShift);
        }
    } else {
        c = sample_rgb(coord);
    }

    c = figma_tone(c);

    // Tinted prominent glass (94% white backing + linear burn accent at 85% strength).
    if (tintedMode > 0.5) {
        float3 backed = mix(c, float3(1.0), 0.94);
        float3 burned = max(backed + accent.rgb - float3(1.0), float3(0.0));
        c = mix(c, burned, 0.85 * accent.a);
    }

    // Crisp iOS 26 lit rim line: top-left 315 deg primary + opposite bounce, NO fake 1px white outline!
    float2 toLight = float2(-0.70710678, -0.70710678);
    float facing = dot(normal, toLight);
    float litArc = splay + (1.0 - splay) * pow(max(facing, 0.0), 2.0);
    float oppArc = splay + (0.4 - splay) * pow(max(-facing, 0.0), 2.0);
    float dir = (facing > 0.0) ? litArc : oppArc;
    float line = exp(min(d, 0.0) / max(0.32 * pt * (1.0 + splay), 0.75));
    float lumaG = lum(c);
    float3 vivid = float3(lumaG) + (c - float3(lumaG)) * 2.0;
    float3 highlight = clamp(vivid * 1.45 + float3(0.08), 0.0, 1.0);
    c = mix(c, highlight, clamp(line * dir * lightStrength * 1.85, 0.0, 0.92));

    // Switch knob face melts center-out (rim stays glassy longest while lifting).
    float face = clamp(knobFaceOpacity, 0.0, 1.0);
    if (face > 0.001) {
        c = mix(c, float3(1.0), pow(face, 1.0 + 3.0 * (1.0 - t)));
    }

    // Live Screen-blend finger touch glow.
    float touchRadius = max(44.0 * pt, min(resolution.x, resolution.y));
    float2 td = (p - touch.xy) / touchRadius;
    float glow = exp(-3.5 * dot(td, td)) * clamp(touch.z, 0.0, 1.0);
    c += float3(0.22 * glow) * (float3(1.0) - clamp(c, 0.0, 1.0));

    return half4(clamp(c, 0.0, 1.0) * coverage, coverage);
}
"""

const val IOS26_GLASS_AGSL_SHADER: String =
    IOS26_SHADER_COMMON + IOS26_SINGLE_SDF + IOS26_SHADER_MAIN

const val IOS26_FUSED_GROUP_AGSL_SHADER: String =
    IOS26_SHADER_COMMON + IOS26_FUSED_SDF + IOS26_SHADER_MAIN

@Stable
class Ios26GlassInteractionState {
    var position: Offset by mutableStateOf(Offset.Unspecified)
        internal set
    var isPressed: Boolean by mutableStateOf(false)
        internal set

    internal val glow = Animatable(0f)
    internal val press = Animatable(0f)

    val touchStrength: Float get() = glow.value
    val pressProgress: Float get() = press.value
}

@Composable
fun rememberIos26GlassInteractionState(): Ios26GlassInteractionState =
    remember { Ios26GlassInteractionState() }

/**
 * Observes pointer presses without consuming events, driving iOS 26 liquid press swell & touch glow.
 */
fun Modifier.ios26LiquidTouch(
    state: Ios26GlassInteractionState,
    enabled: Boolean = true,
    reducedMotion: Boolean = false,
    pressScale: Float = 1.0f,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    if (!enabled) return@composed this

    this
        .graphicsLayer {
            if (!reducedMotion && pressScale > 1f) {
                val s = 1f + (pressScale - 1f) * state.pressProgress
                scaleX = s
                scaleY = s
            }
        }
        .pointerInput(state, reducedMotion) {
            var animJob: Job? = null
            fun animate(pressed: Boolean) {
                animJob?.cancel()
                animJob = scope.launch {
                    if (reducedMotion) {
                        state.press.snapTo(if (pressed) 1f else 0f)
                        state.glow.snapTo(if (pressed) 1f else 0f)
                    } else {
                        launch {
                            state.press.animateTo(
                                targetValue = if (pressed) 1f else 0f,
                                animationSpec = if (pressed) tween(100) else Ios26Motion.pressSwellSpring,
                            )
                        }
                        launch {
                            state.glow.animateTo(
                                targetValue = if (pressed) 1f else 0f,
                                animationSpec = tween(if (pressed) 100 else 250),
                            )
                        }
                    }
                }
            }
            try {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    state.position = down.position
                    state.isPressed = true
                    animate(true)
                    try {
                        var tracking = true
                        while (tracking) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) {
                                tracking = false
                            } else {
                                state.position = ch.position
                            }
                        }
                    } finally {
                        state.isPressed = false
                        animate(false)
                    }
                }
            } finally {
                state.isPressed = false
                animate(false)
            }
        }
}

@Immutable
data class Ios26GlassBlob(
    val center: DpOffset,
    val size: DpSize,
)

@Immutable
class Ios26FusedGroup(
    blobs: List<Ios26GlassBlob>,
    val unionRadius: Dp = 14.dp,
) {
    val blobs: List<Ios26GlassBlob> = blobs.toList()
    init {
        require(this.blobs.size in 1..4)
    }
}

@Immutable
data class Ios26SquircleShape(val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }.coerceIn(0f, min(size.width, size.height).coerceAtLeast(0f) / 2f)
        if (r <= 0.5f) return Outline.Rectangle(Rect(Offset.Zero, size))
        val path = Path()
        val exp = 2.0 / 2.79
        fun corner(cx: Float, cy: Float, startAngle: Double, first: Boolean) {
            for (step in 0..20) {
                val angle = startAngle + step * PI / 40.0
                val c = cos(angle)
                val s = sin(angle)
                val x = cx + r * (sign(c) * abs(c).pow(exp)).toFloat()
                val y = cy + r * (sign(s) * abs(s).pow(exp)).toFloat()
                if (first && step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        corner(size.width - r, r, -PI / 2.0, true)
        corner(size.width - r, size.height - r, 0.0, false)
        corner(r, size.height - r, PI / 2.0, false)
        corner(r, r, PI, false)
        path.close()
        return Outline.Generic(path)
    }
}

private class Ios26BlobOutline(private val group: Ios26FusedGroup) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        Outline.Generic(
            Path().apply {
                group.blobs.forEach { blob ->
                    val cx = blob.center.x.toPx()
                    val cy = blob.center.y.toPx()
                    val hx = blob.size.width.toPx() / 2f
                    val hy = blob.size.height.toPx() / 2f
                    val r = min(hx, hy)
                    addRoundRect(RoundRect(Rect(cx - hx, cy - hy, cx + hx, cy + hy), CornerRadius(r, r)))
                }
            },
        )
    }
}

/**
 * Applies authentic Apple iOS 26 Liquid Glass material over a captured [backdrop].
 * Reserve EXCLUSIVELY for the floating functional/navigation layer (bars, orbs, alerts, partial sheets,
 * pressed lenses) — NEVER apply to scrollable content cards or list rows.
 */
@Composable
fun Modifier.ios26LiquidGlass(
    backdrop: Backdrop?,
    variant: Ios26GlassVariant = Ios26GlassVariant.REGULAR_SMALL,
    cornerRadius: Dp = Ios26Radii.pill,
    palette: Ios26Palette = LocalIos26Palette.current,
    tint: Color = palette.accent,
    interactionState: Ios26GlassInteractionState? = null,
    knobFaceOpacity: Float = 0f,
    fusedGroup: Ios26FusedGroup? = null,
    drawShadow: Boolean = true,
    powerSaveMode: Boolean = false,
): Modifier {
    val recipe = remember(variant) { Ios26GlassRecipe.forVariant(variant) }
    val effectiveTint = tint.takeIf { it != Color.Unspecified } ?: palette.accent
    val surfaceShape = remember(cornerRadius, fusedGroup) {
        fusedGroup?.let(::Ios26BlobOutline) ?: Ios26SquircleShape(cornerRadius)
    }
    val canUseBackdrop = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !powerSaveMode
    val canUseAgsl = canUseBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()

    val elevated = if (drawShadow) {
        shadow(
            elevation = if (powerSaveMode) recipe.shadowElevation * 0.5f else recipe.shadowElevation,
            shape = surfaceShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = recipe.shadowAlpha),
            spotColor = Color.Black.copy(alpha = recipe.shadowAlpha),
        )
    } else {
        this
    }

    if (canUseBackdrop && backdrop != null) {
        return elevated.drawBackdrop(
            backdrop = backdrop,
            shape = { if (fusedGroup != null && canUseAgsl) RectangleShape else surfaceShape },
            effects = {
                val frostPx = recipe.frostDp.toPx()
                if (frostPx > 0.5f) {
                    blur(frostPx, frostPx)
                }
                if (canUseAgsl) {
                    val sf = downscaleFactor.coerceAtLeast(1).toFloat()
                    val depthPx = recipe.depthDp.toPx()
                    if (padding < depthPx) {
                        padding = depthPx
                    }
                    val isFused = fusedGroup != null
                    val pos = interactionState?.position
                        ?.takeIf { it.x.isFinite() && it.y.isFinite() }
                        ?: Offset(size.width / 2f, size.height / 2f)

                    runtimeShaderEffect(
                        key = if (isFused) "Ios26FusedGroupV1" else "Ios26GlassSingleV1",
                        shaderString = if (isFused) IOS26_FUSED_GROUP_AGSL_SHADER else IOS26_GLASS_AGSL_SHADER,
                        uniformShaderName = "content",
                    ) {
                        setFloatUniform("resolution", (size.width / sf).coerceAtLeast(1f), (size.height / sf).coerceAtLeast(1f))
                        setFloatUniform("offset", -padding / sf, -padding / sf)
                        setFloatUniform("pt", density / sf)
                        setFloatUniform("cornerRadius", cornerRadius.toPx() / sf)
                        setFloatUniform("depth", depthPx / sf)
                        setFloatUniform("refraction", recipe.refraction)
                        setFloatUniform("bevelExponent", recipe.bevelExponent)
                        setFloatUniform("dispersion", recipe.dispersion)
                        setFloatUniform("splay", recipe.splay)
                        setFloatUniform("lightStrength", recipe.lightStrength)
                        setFloatUniform("darkMode", if (palette.dark) 1f else 0f)
                        setFloatUniform("clearMode", if (variant == Ios26GlassVariant.CLEAR) 1f else 0f)
                        setFloatUniform("tintedMode", if (variant == Ios26GlassVariant.TINTED) 1f else 0f)
                        setFloatUniform("accent", effectiveTint.red, effectiveTint.green, effectiveTint.blue, effectiveTint.alpha)
                        setFloatUniform("touch", pos.x / sf, pos.y / sf, interactionState?.touchStrength ?: 0f)
                        setFloatUniform("knobFaceOpacity", knobFaceOpacity.coerceIn(0f, 1f))
                        if (fusedGroup != null) {
                            val pressBoost = 1f + 0.65f * (interactionState?.pressProgress ?: 0f)
                            setFloatUniform("blobCount", fusedGroup.blobs.size.toFloat())
                            setFloatUniform("unionRadiusK", (fusedGroup.unionRadius.toPx() * pressBoost) / sf)
                            repeat(4) { i ->
                                val b = fusedGroup.blobs.getOrNull(i)
                                setFloatUniform(
                                    "blob$i",
                                    (b?.center?.x?.toPx() ?: 0f) / sf,
                                    (b?.center?.y?.toPx() ?: 0f) / sf,
                                    ((b?.size?.width?.toPx() ?: 0f) * 0.5f) / sf,
                                    ((b?.size?.height?.toPx() ?: 0f) * 0.5f) / sf,
                                )
                            }
                        }
                    }
                }
            },
            onDrawSurface = {
                if (!canUseAgsl) {
                    val fill = when (variant) {
                        Ios26GlassVariant.TINTED -> effectiveTint.copy(alpha = 0.85f)
                        Ios26GlassVariant.CLEAR -> if (palette.dark) Color(0x40202024) else Color(0x40FFFFFF)
                        else -> if (palette.dark) Color(0xA61C1C1E) else Color(0xBAFFFFFF)
                    }
                    drawRect(fill)
                }
            },
        )
    }

    return elevated
        .clip(surfaceShape)
        .drawBehind {
            val outline = surfaceShape.createOutline(size, layoutDirection, this)
            val fill = when (variant) {
                Ios26GlassVariant.TINTED -> effectiveTint.copy(alpha = 0.92f)
                Ios26GlassVariant.CLEAR -> if (palette.dark) Color(0x55202024) else Color(0x55FFFFFF)
                Ios26GlassVariant.REGULAR_MEDIUM, Ios26GlassVariant.REGULAR_LARGE ->
                    if (palette.dark) Color(0xEA1C1C20) else Color(0xF2F7F7FA)
                else -> if (palette.dark) Color(0xDC1C1C1E) else Color(0xE8FFFFFF)
            }
            drawOutline(outline, fill)
            val sheenAlpha = when (variant) {
                Ios26GlassVariant.TINTED -> 0.18f
                else -> if (palette.dark) 0.08f else 0.34f
            }
            drawOutline(
                outline = outline,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = sheenAlpha),
                        Color.Transparent,
                        Color.White.copy(alpha = sheenAlpha * 0.25f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            if (knobFaceOpacity > 0f) {
                drawOutline(outline, Color.White.copy(alpha = knobFaceOpacity.coerceIn(0f, 1f)))
            }
        }
}

enum class Ios26ScrollEdge {
    TOP,
    BOTTOM,
}

/**
 * Apple iOS 26 Soft Scroll Edge Effect (design-rules.md §5):
 * Soft 10dp backdrop blur behind a smooth vertical alpha fade + subtle grouped background mist,
 * allowing scrollable content to glide seamlessly under floating Liquid Glass navigation/tab bars.
 */
@Composable
fun Ios26ScrollEdgeEffect(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    edge: Ios26ScrollEdge = Ios26ScrollEdge.TOP,
    height: Dp = 56.dp,
    progress: Float = 1f,
    palette: Ios26Palette = LocalIos26Palette.current,
) {
    val bg = palette.bgGroupedPrimary
    val scrimColors = remember(edge, bg) {
        if (edge == Ios26ScrollEdge.TOP) {
            listOf(bg.copy(alpha = 0.92f), bg.copy(alpha = 0.62f), Color.Transparent)
        } else {
            listOf(Color.Transparent, bg.copy(alpha = 0.58f), bg.copy(alpha = 0.88f))
        }
    }
    val maskColors = remember(edge) {
        if (edge == Ios26ScrollEdge.TOP) {
            listOf(Color.White, Color.White.copy(alpha = 0.55f), Color.Transparent)
        } else {
            listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.White)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = progress.coerceIn(0f, 1f)
            },
    ) {
        if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(maskColors),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = {
                            val r = 10.dp.toPx()
                            blur(r, r)
                        },
                    ),
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(scrimColors)),
        )
    }
}
