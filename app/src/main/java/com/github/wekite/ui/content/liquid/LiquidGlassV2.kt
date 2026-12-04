package com.github.wekite.ui.content.liquid

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Optical material tiers modeled after Apple iOS 26 Liquid Glass depth hierarchy:
 * - [SHEET]: Layer 1 frosted structural glass panel (balanced backdrop blur + crisp bevel).
 * - [FLOATING_BAR]: Layer 2 floating navigation / toolbar capsule (strong lens rim + depth).
 * - [LENS_PILL]: Layer 2.5 elevated interactive pill / toggle with prominent optical bevel & dispersion.
 * - [DROPLET]: Layer 3 crystal-clear optical loupe / dragging droplet (minimal blur, maximum refraction).
 */
enum class GlassTier {
    SHEET,
    FLOATING_BAR,
    LENS_PILL,
    DROPLET,
}

@Immutable
data class LiquidGlassSpec(
    val blurRadius: Dp,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val chromaticAberration: Float,
    val rimWidth: Dp,
    val lightTintAlpha: Float,
    val darkTintAlpha: Float,
    val lightSpecularStrength: Float,
    val darkSpecularStrength: Float,
    val innerShadowStrength: Float,
    val elevation: Dp,
    val enableVibrancy: Boolean = true,
    val magnifyStrength: Float = 0f,
) {
    companion object {
        fun forTier(tier: GlassTier): LiquidGlassSpec = when (tier) {
            GlassTier.SHEET -> LiquidGlassSpec(
                blurRadius = 10.dp,
                refractionHeight = 24.dp,
                refractionAmount = 20.dp,
                chromaticAberration = 0.22f,
                rimWidth = 1.8.dp,
                lightTintAlpha = 0.18f,
                darkTintAlpha = 0.16f,
                lightSpecularStrength = 0.95f,
                darkSpecularStrength = 0.88f,
                innerShadowStrength = 0.14f,
                elevation = 8.dp,
                magnifyStrength = 0.0f,
            )
            GlassTier.FLOATING_BAR -> LiquidGlassSpec(
                blurRadius = 5.dp,
                refractionHeight = 28.dp,
                refractionAmount = 28.dp,
                chromaticAberration = 0.36f,
                rimWidth = 2.2.dp,
                lightTintAlpha = 0.14f,
                darkTintAlpha = 0.14f,
                lightSpecularStrength = 1.00f,
                darkSpecularStrength = 0.94f,
                innerShadowStrength = 0.16f,
                elevation = 14.dp,
                magnifyStrength = 0.06f,
            )
            GlassTier.LENS_PILL -> LiquidGlassSpec(
                blurRadius = 3.5.dp,
                refractionHeight = 24.dp,
                refractionAmount = 28.dp,
                chromaticAberration = 0.38f,
                rimWidth = 2.1.dp,
                lightTintAlpha = 0.12f,
                darkTintAlpha = 0.12f,
                lightSpecularStrength = 1.00f,
                darkSpecularStrength = 0.96f,
                innerShadowStrength = 0.16f,
                elevation = 12.dp,
                magnifyStrength = 0.075f,
            )
            GlassTier.DROPLET -> LiquidGlassSpec(
                blurRadius = 1.5.dp,
                refractionHeight = 30.dp,
                refractionAmount = 34.dp,
                chromaticAberration = 0.44f,
                rimWidth = 2.6.dp,
                lightTintAlpha = 0.06f,
                darkTintAlpha = 0.08f,
                lightSpecularStrength = 1.00f,
                darkSpecularStrength = 0.98f,
                innerShadowStrength = 0.18f,
                elevation = 16.dp,
                magnifyStrength = 0.12f,
            )
        }
    }
}

/**
 * Interactive dynamic light state for a Liquid Glass surface.
 * Read only inside deferred draw/shader scopes so pointer movement never triggers recomposition.
 */
@Stable
class LiquidGlassInteractionState {
    var lightDirX by mutableFloatStateOf(-0.62f)
    var lightDirY by mutableFloatStateOf(-0.78f)
    var pressBoost by mutableFloatStateOf(0f)

    fun updateLightFromPointer(pointer: Offset, size: IntSize) {
        if (size.width <= 0 || size.height <= 0) return
        val nx = (pointer.x / size.width - 0.5f) * 2f
        val ny = (pointer.y / size.height - 0.5f) * 2f
        val len = hypot(nx.toDouble(), ny.toDouble()).toFloat()
        if (len < 0.05f) {
            resetLight()
            return
        }
        lightDirX = (nx / len).coerceIn(-1f, 1f)
        lightDirY = (ny / len).coerceIn(-1f, 1f)
    }

    fun resetLight() {
        lightDirX = -0.62f
        lightDirY = -0.78f
    }
}

@Composable
fun rememberLiquidGlassInteractionState(): LiquidGlassInteractionState =
    remember { LiquidGlassInteractionState() }

/**
 * Applies real-time hardware-accelerated iOS 26 Liquid Glass material over a captured [backdrop].
 *
 * Single fused AGSL optical pass on top of hardware RenderEffect blur:
 * 1. Real backdrop vibrancy & GPU blur (samples underlying layer, never blurs self).
 * 2. Fused AGSL shader:
 *    - Analytic rounded-rect SDF with centered quadrant corner radius lookup
 *    - Safe guarded normalization (zero NaN risk) and portable ascending smoothstep
 *    - Curved bevel refraction + 3-tap RGB chromatic dispersion (120Hz & battery friendly)
 *    - Proper premultiplied alpha handling
 *    - Dynamic dual-arc Fresnel specular rim highlight + opposite-edge caustic reflection
 *    - Adaptive Light/Dark optical glass tint and subtle inner thickness shadow
 */
@Composable
fun Modifier.ios26LiquidGlass(
    backdrop: Backdrop?,
    dark: Boolean,
    tier: GlassTier = GlassTier.SHEET,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    spec: LiquidGlassSpec = LiquidGlassSpec.forTier(tier),
    interactionState: LiquidGlassInteractionState? = null,
    powerSaveMode: Boolean = false,
): Modifier {
    val canUseBackdrop = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !powerSaveMode
    val canUseAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !powerSaveMode && isRuntimeShaderSupported()

    val shadowTint = if (dark) Color.Black.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.14f)
    val baseTint = if (dark) Color(0xFF1C1C1E) else Color.White
    val tintAlpha = if (dark) spec.darkTintAlpha else spec.lightTintAlpha
    val baseSpecular = if (dark) spec.darkSpecularStrength else spec.lightSpecularStrength

    return this
        .shadow(
            elevation = if (powerSaveMode) (spec.elevation * 0.5f) else spec.elevation,
            shape = shape,
            clip = false,
            ambientColor = shadowTint,
            spotColor = shadowTint,
        )
        .clip(shape)
        .then(
            if (canUseBackdrop) {
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        if (spec.enableVibrancy) {
                            vibrancy()
                        }
                        val blurPx = spec.blurRadius.toPx()
                        if (blurPx > 0.5f) {
                            blur(blurPx, blurPx)
                        }
                        if (canUseAgsl) {
                            // Read interaction state inside the deferred effects pass to avoid recomposition.
                            val lightX = interactionState?.lightDirX ?: -0.62f
                            val lightY = interactionState?.lightDirY ?: -0.78f
                            val specularStrength = baseSpecular + (interactionState?.pressBoost ?: 0f) * 0.22f
                            ios26OpticalLensPass(
                                refractionHeight = spec.refractionHeight.toPx(),
                                refractionAmount = spec.refractionAmount.toPx(),
                                chromaticAberration = spec.chromaticAberration,
                                rimWidth = spec.rimWidth.toPx(),
                                lightDirX = lightX,
                                lightDirY = lightY,
                                specularStrength = specularStrength,
                                innerShadowStrength = spec.innerShadowStrength,
                                tintR = baseTint.red,
                                tintG = baseTint.green,
                                tintB = baseTint.blue,
                                tintAlpha = tintAlpha,
                                isDark = dark,
                                magnifyStrength = spec.magnifyStrength,
                            )
                        }
                    },
                    onDrawSurface = {
                        if (!canUseAgsl) {
                            drawRect(baseTint.copy(alpha = (tintAlpha + 0.18f).coerceAtMost(0.65f)))
                        }
                    },
                )
            } else {
                val fallbackBorder = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.34f else 0.88f),
                        Color.White.copy(alpha = if (dark) 0.08f else 0.26f),
                        Color.White.copy(alpha = if (dark) 0.20f else 0.62f),
                    ),
                )
                Modifier
                    .background(baseTint.copy(alpha = if (dark) 0.80f else 0.84f))
                    .border(1.dp, fallbackBorder, shape)
            },
        )
}

/**
 * Adds volume-preserving liquid spring squash/stretch, subtle 3D perspective tilt,
 * and live pointer-tracking specular light without per-move coroutine churn.
 */
fun Modifier.liquidTouchDeform(
    interactionState: LiquidGlassInteractionState,
    reducedMotion: Boolean = false,
    maxTiltDegrees: Float = 4.2f,
    maxStretch: Float = 0.045f,
    allowConsumedMoves: Boolean = false,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val latestState by rememberUpdatedState(interactionState)
    val latestTilt by rememberUpdatedState(maxTiltDegrees)
    val latestStretch by rememberUpdatedState(maxStretch)
    val latestAllowConsumed by rememberUpdatedState(allowConsumedMoves)

    val scaleAnim = remember { Animatable(Offset(1f, 1f), Offset.VectorConverter) }
    val tiltAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var liveDragActive by remember { mutableStateOf(false) }
    var liveScale by remember { mutableStateOf(Offset(1f, 1f)) }
    var liveTilt by remember { mutableStateOf(Offset.Zero) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val releaseSpring = remember {
        spring<Offset>(
            dampingRatio = 0.56f,
            stiffness = 420f,
        )
    }
    val pressSpring = remember {
        spring<Offset>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 700f,
        )
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            activeJob?.cancel()
            liveDragActive = false
            liveScale = Offset(1f, 1f)
            liveTilt = Offset.Zero
            scaleAnim.snapTo(Offset(1f, 1f))
            tiltAnim.snapTo(Offset.Zero)
            latestState.pressBoost = 0f
            latestState.resetLight()
        }
    }

    this
        .onSizeChanged { boxSize = it }
        .graphicsLayer {
            val s = if (reducedMotion) Offset(1f, 1f) else if (liveDragActive) liveScale else scaleAnim.value
            val t = if (reducedMotion) Offset.Zero else if (liveDragActive) liveTilt else tiltAnim.value
            scaleX = s.x
            scaleY = s.y
            rotationX = t.x
            rotationY = t.y
            cameraDistance = 12f * density
        }
        .pointerInput(reducedMotion, interactionState) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerId = down.id
                var completedNormally = false
                try {
                    latestState.pressBoost = 1f
                    latestState.updateLightFromPointer(down.position, boxSize)

                    if (!reducedMotion) {
                        val nx = if (boxSize.width > 0) (down.position.x / boxSize.width - 0.5f) * 2f else 0f
                        val ny = if (boxSize.height > 0) (down.position.y / boxSize.height - 0.5f) * 2f else 0f
                        val targetScale = Offset(1f + latestStretch * 0.65f, 1f - latestStretch * 0.45f)
                        val targetTilt = Offset(-ny * latestTilt, nx * latestTilt)
                        liveScale = targetScale
                        liveTilt = targetTilt
                        activeJob?.cancel()
                        activeJob = scope.launch {
                            launch { scaleAnim.animateTo(targetScale, pressSpring) }
                            launch { tiltAnim.animateTo(targetTilt, pressSpring) }
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val tracked = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!tracked.pressed) {
                            completedNormally = true
                            break
                        }
                        if (!latestAllowConsumed && tracked.isConsumed) {
                            break
                        }
                        latestState.updateLightFromPointer(tracked.position, boxSize)
                        if (!reducedMotion && boxSize.width > 0 && boxSize.height > 0) {
                            val nx = ((tracked.position.x / boxSize.width) - 0.5f).coerceIn(-0.6f, 0.6f) * 2f
                            val ny = ((tracked.position.y / boxSize.height) - 0.5f).coerceIn(-0.6f, 0.6f) * 2f
                            val stretchX = 1f + (abs(nx) - abs(ny)) * latestStretch * 0.7f
                            val stretchY = 1f + (abs(ny) - abs(nx)) * latestStretch * 0.7f
                            liveDragActive = true
                            liveScale = Offset(stretchX, stretchY)
                            liveTilt = Offset(-ny * latestTilt, nx * latestTilt)
                        }
                    }
                } finally {
                    val endScale = liveScale
                    val endTilt = liveTilt
                    liveDragActive = false
                    latestState.pressBoost = 0f
                    latestState.resetLight()
                    activeJob?.cancel()
                    if (!reducedMotion) {
                        activeJob = scope.launch {
                            scaleAnim.snapTo(endScale)
                            tiltAnim.snapTo(endTilt)
                            if (completedNormally) {
                                launch { scaleAnim.animateTo(Offset(1f, 1f), releaseSpring) }
                                launch { tiltAnim.animateTo(Offset.Zero, releaseSpring) }
                            } else {
                                scaleAnim.snapTo(Offset(1f, 1f))
                                tiltAnim.snapTo(Offset.Zero)
                            }
                        }
                    }
                }
            }
        }
}

internal fun BackdropEffectScope.ios26OpticalLensPass(
    refractionHeight: Float,
    refractionAmount: Float,
    chromaticAberration: Float,
    rimWidth: Float,
    lightDirX: Float,
    lightDirY: Float,
    specularStrength: Float,
    innerShadowStrength: Float,
    tintR: Float,
    tintG: Float,
    tintB: Float,
    tintAlpha: Float,
    isDark: Boolean,
    magnifyStrength: Float = 0f,
) {
    if (!isRuntimeShaderSupported()) return
    val radii = extractCornerRadii() ?: return
    val sf = downscaleFactor.coerceAtLeast(1).toFloat()
    val safeRefractionAmount = refractionAmount.coerceAtLeast(0f)
    if (padding < safeRefractionAmount) {
        padding = safeRefractionAmount
    }

    val scaledRadii = FloatArray(radii.size) { radii[it] / sf }

    runtimeShaderEffect(
        key = "Ios26LiquidGlassOpticsV3",
        shaderString = IOS26_LIQUID_GLASS_OPTICS_SHADER,
        uniformShaderName = "content",
    ) {
        setFloatUniform("size", size.width / sf, size.height / sf)
        setFloatUniform("offset", -padding / sf, -padding / sf)
        setFloatUniform("cornerRadii", scaledRadii)
        setFloatUniform("refractionHeight", refractionHeight.coerceAtLeast(0f) / sf)
        setFloatUniform("refractionAmount", -safeRefractionAmount / sf)
        setFloatUniform("chromaticAberration", chromaticAberration.coerceAtLeast(0f))
        setFloatUniform("rimWidth", (rimWidth / sf).coerceAtLeast(1f))
        setFloatUniform("lightDir", lightDirX, lightDirY)
        setFloatUniform("specularStrength", specularStrength)
        setFloatUniform("innerShadowStrength", innerShadowStrength)
        setFloatUniform("tintColor", tintR, tintG, tintB, tintAlpha)
        setFloatUniform("isDark", if (isDark) 1f else 0f)
        setFloatUniform("magnifyStrength", magnifyStrength.coerceIn(0f, 0.18f))
    }
}

private fun BackdropEffectScope.extractCornerRadii(): FloatArray? {
    val cornerShape = shape as? RoundedCornerShape ?: return null
    val sizePx = size
    val maxRadius = sizePx.minDimension / 2f
    val isLtr = layoutDirection == LayoutDirection.Ltr
    val topLeft = if (isLtr) cornerShape.topStart.toPx(sizePx, this) else cornerShape.topEnd.toPx(sizePx, this)
    val topRight = if (isLtr) cornerShape.topEnd.toPx(sizePx, this) else cornerShape.topStart.toPx(sizePx, this)
    val bottomRight = if (isLtr) cornerShape.bottomEnd.toPx(sizePx, this) else cornerShape.bottomStart.toPx(sizePx, this)
    val bottomLeft = if (isLtr) cornerShape.bottomStart.toPx(sizePx, this) else cornerShape.bottomEnd.toPx(sizePx, this)
    return floatArrayOf(
        topLeft.fastCoerceAtMost(maxRadius),
        topRight.fastCoerceAtMost(maxRadius),
        bottomRight.fastCoerceAtMost(maxRadius),
        bottomLeft.fastCoerceAtMost(maxRadius),
    )
}

/**
 * Single-pass fused AGSL optical shader for iOS 26 Liquid Glass:
 * - Centered quadrant corner radius lookup
 * - Guarded safeNormalize (no NaN on zero vectors)
 * - Portable ascending smoothstep everywhere
 * - Proper premultiplied alpha unpremultiply -> shade -> premultiply
 * - Curved bevel refraction + 3-tap RGB chromatic dispersion
 * - Dynamic dual-arc Fresnel specular rim highlight + opposite-edge caustic bounce
 */
private const val IOS26_LIQUID_GLASS_OPTICS_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float chromaticAberration;
uniform float rimWidth;
uniform float2 lightDir;
uniform float specularStrength;
uniform float innerShadowStrength;
uniform float4 tintColor;
uniform float isDark;
uniform float magnifyStrength;

float2 safeNormalize(float2 v, float2 fallback) {
    float len2 = dot(v, v);
    return len2 > 0.000001 ? v * inversesqrt(len2) : fallback;
}

float radiusAt(float2 p, float4 r) {
    if (p.x >= 0.0) {
        return (p.y <= 0.0) ? r.y : r.z;
    } else {
        return (p.y <= 0.0) ? r.x : r.w;
    }
}

float sdRoundedRect(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

float2 gradSdRoundedRect(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    if (q.x >= 0.0 || q.y >= 0.0) {
        float2 mq = max(q, 0.0);
        return sign(p) * safeNormalize(mq, float2(0.0, -1.0));
    } else {
        float gx = step(q.y, q.x);
        return sign(p) * float2(gx, 1.0 - gx);
    }
}

float curvedBevel(float x) {
    float cx = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - cx * cx));
}

half3 toStraightRgb(half4 c) {
    return c.a > 0.001 ? (c.rgb / c.a) : half3(0.0);
}

half4 main(float2 coord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 centered = (coord + offset) - halfSize;
    float radius = radiusAt(centered, cornerRadii);
    float sd = sdRoundedRect(centered, halfSize, radius);
    float depth = max(-sd, 0.0);

    float2 normal = gradSdRoundedRect(centered, halfSize, min(radius * 1.35, min(halfSize.x, halfSize.y)));
    float2 radialDir = safeNormalize(centered, float2(0.0, 0.0));

    // 1. Interior convex optical magnification (for floating pills & droplets) + curved edge bevel refraction
    float2 refractedCoord = coord;
    if (magnifyStrength > 0.001) {
        float2 normCenter = centered / halfSize;
        float r2 = clamp(dot(normCenter, normCenter), 0.0, 1.0);
        float domePull = (1.0 - r2 * 0.45) * magnifyStrength;
        refractedCoord -= centered * domePull;
    }

    float bevelFactor = 0.0;
    if (refractionHeight > 0.5 && abs(refractionAmount) > 0.01 && depth < refractionHeight) {
        float t = 1.0 - (depth / refractionHeight);
        bevelFactor = curvedBevel(t);
        float d = bevelFactor * refractionAmount;
        float2 bendDir = safeNormalize(normal + 0.38 * radialDir, normal);
        refractedCoord += d * bendDir;
    }

    // 2. 3-tap RGB chromatic edge dispersion with premultiplied alpha preservation
    half4 gTap = content.eval(refractedCoord);
    half outAlpha = gTap.a;
    half3 baseRgb;
    if (chromaticAberration > 0.001 && bevelFactor > 0.01) {
        float2 disp = normal * (bevelFactor * refractionAmount * chromaticAberration * 0.46);
        half4 rTap = content.eval(refractedCoord + disp);
        half4 bTap = content.eval(refractedCoord - disp);
        baseRgb = half3(toStraightRgb(rTap).r, toStraightRgb(gTap).g, toStraightRgb(bTap).b);
        outAlpha = clamp((rTap.a + gTap.a + bTap.a) / 3.0, 0.0, 1.0);
    } else {
        baseRgb = toStraightRgb(gTap);
    }

    // 3. Adaptive optical glass tint + subtle upper dome sheen
    half3 glassRgb = mix(baseRgb, half3(tintColor.rgb), half(tintColor.a));
    float topDome = clamp(1.0 - ((centered.y + halfSize.y) / max(size.y, 1.0)), 0.0, 1.0);
    half domeSheen = half(pow(topDome, 2.4) * (isDark > 0.5 ? 0.075 : 0.14));
    glassRgb = clamp(glassRgb + half3(domeSheen), half3(0.0), half3(1.0));

    // 4. Subtle pure-neutral crystal bevel thickness shadow (makes glass unmistakably tangible on pure white & OLED black)
    float innerFadeOut = 1.0 - smoothstep(0.0, max(refractionHeight * 0.85, 1.0), depth);
    float innerFadeIn = smoothstep(0.0, max(rimWidth * 1.2, 1.0), depth);
    float innerBand = innerFadeOut * innerFadeIn;
    half shadowAmt = half(innerBand * innerShadowStrength * (isDark > 0.5 ? 0.45 : 0.42));
    glassRgb = mix(glassRgb, half3(0.0, 0.0, 0.0), shadowAmt);

    // 5. Dynamic Fresnel + Dual-Arc Specular Rim Highlight + 360-degree crystal edge hairline
    float2 lDir = safeNormalize(lightDir, float2(-0.62, -0.78));
    float primaryDot = max(0.0, dot(normal, lDir));
    float causticDot = max(0.0, dot(normal, -lDir));

    float sharpRim = 1.0 - smoothstep(0.0, max(rimWidth, 1.0), depth);
    float fineEdge = 1.0 - smoothstep(0.0, max(rimWidth * 0.55, 0.8), depth);
    float bevelSheen = 1.0 - smoothstep(0.0, max(refractionHeight * 0.58, 1.0), depth);

    float fresnel = pow(sharpRim, 1.20);
    float specArc = pow(primaryDot, 2.2) * 0.98 + pow(causticDot, 3.0) * 0.52 + 0.24;
    float sheenArc = pow(primaryDot, 1.8) * 0.32 + pow(causticDot, 2.8) * 0.16;

    half3 specColor = (isDark > 0.5)
        ? half3(0.96, 0.98, 1.0)
        : half3(1.0, 1.0, 1.0);

    // On pure white canvas, give the unlit outer edge a razor-thin cool crystal contour so glass capsules pop cleanly.
    if (isDark <= 0.5) {
        half unlitContour = half(fineEdge * (1.0 - clamp(primaryDot, 0.0, 1.0)) * 0.16);
        glassRgb = mix(glassRgb, half3(0.0, 0.0, 0.0), unlitContour);
    }

    half rimGlow = half(clamp(fresnel * specArc * specularStrength, 0.0, 0.98));
    half hairlineGlow = half(clamp(fineEdge * (isDark > 0.5 ? 0.32 : 0.48), 0.0, 0.58));
    half softGlow = half(clamp(bevelSheen * sheenArc * specularStrength * 0.48, 0.0, 0.42));

    glassRgb = mix(glassRgb, specColor, max(rimGlow, hairlineGlow));
    glassRgb = clamp(glassRgb + specColor * softGlow, half3(0.0), half3(1.0));

    half finalAlpha = max(outAlpha, half(tintColor.a));
    return half4(glassRgb * finalAlpha, finalAlpha);
}
"""
