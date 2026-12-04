package com.github.wekite.features.items.chat

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import androidx.annotation.RequiresApi
import com.github.wekite.ui.content.liquid.IOS26_LIQUID_GLASS_OPTICS_SHADER
import com.github.wekite.utils.android.isDarkMode
import java.util.WeakHashMap
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared crystal-clear Apple iOS 26 Liquid Glass visual treatment for floating WeChat chat chrome
 * ([FloatingChatHeader] top bar and [FloatingChatFooter] bottom input bar), matching the exact
 * optical pipeline of the built-in settings bottom dock (`LiquidGlassFloatingDock` / `dockGlassSpec`):
 *
 * - **API 33+ (Android 13–17)**: Real-time hardware [RenderNode] live backdrop sampling of the
 *   scrolling chat list & wallpaper behind the floating bar + Vibrancy (1.5x saturation) +
 *   Gaussian blur (6dp) + fused AGSL [IOS26_LIQUID_GLASS_OPTICS_SHADER] (SDF edge refraction,
 *   3-tap RGB chromatic dispersion, dual-arc Fresnel specular rim, subtle dome sheen & tint).
 * - **API 31–32 (Android 12)**: Real-time hardware [RenderNode] backdrop blur + crystal specular rim.
 * - **API 28–30 (Android 9–11) / software**: Multi-layer neutral crystal glass gradient + dual-arc rim.
 */
internal object FloatingChatCardVisuals {

    // Exact dockGlassSpec parameters from LiquidDesignSystem.kt (LiquidGlassFloatingDock)
    private const val DOCK_BLUR_RADIUS_DP = 6f
    private const val DOCK_REFRACTION_HEIGHT_DP = 28f
    private const val DOCK_REFRACTION_AMOUNT_DP = 30f
    private const val DOCK_CHROMATIC_ABERRATION = 0.38f
    private const val DOCK_RIM_WIDTH_DP = 1.1f
    private const val DOCK_LIGHT_TINT_ALPHA = 0.14f
    private const val DOCK_DARK_TINT_ALPHA = 0.14f
    private const val DOCK_LIGHT_SPECULAR = 0.92f
    private const val DOCK_DARK_SPECULAR = 0.80f
    private const val DOCK_INNER_SHADOW = 0.09f
    private const val DOCK_MAGNIFY_STRENGTH = 0.055f

    private const val FALLBACK_LIGHT_TOP = 0xD6FFFFFF.toInt()
    private const val FALLBACK_LIGHT_BOTTOM = 0xB8F5F7FA.toInt()
    private const val FALLBACK_DARK_TOP = 0xC41C1C1E.toInt()
    private const val FALLBACK_DARK_BOTTOM = 0xAC121214.toInt()

    private const val LIGHT_SHADOW_TINT = 0x24000000
    private const val DARK_SHADOW_TINT = 0xB8000000.toInt()

    // Tag used to prevent floating top/bottom glass bars from recursively sampling each other.
    private const val TAG_FLOATING_GLASS_BAR = 0x7f1e0263

    private val isCapturingBackdrop = ThreadLocal.withInitial { false }

    private data class AppliedStyle(
        val dark: Boolean,
        val cornerRadiusDp: Int,
    )

    private val originalBackgrounds = WeakHashMap<View, Drawable?>()
    private val clearedChildBackgrounds = WeakHashMap<View, Drawable?>()
    private val appliedDrawables = WeakHashMap<View, LiquidGlassBackdropDrawable>()
    private val appliedStyles = WeakHashMap<View, AppliedStyle>()

    fun applyDarkSurface(
        view: View,
        cornerRadiusDp: Int,
        visibleHeightProvider: ((View) -> Int)? = null,
    ) {
        applyLiquidGlassSurface(view, cornerRadiusDp, visibleHeightProvider)
    }

    fun applyLiquidGlassSurface(
        view: View,
        cornerRadiusDp: Int,
        visibleHeightProvider: ((View) -> Int)? = null,
    ) {
        val dark = view.context.isDarkMode
        if (!originalBackgrounds.containsKey(view)) {
            originalBackgrounds[view] = view.background
        }
        view.setTag(TAG_FLOATING_GLASS_BAR, true)

        // Clear opaque solid ColorDrawables on immediate non-editable wrapper containers so WeChat's
        // native solid grey/black bar backgrounds do not cover the live Liquid Glass surface.
        if (view is ViewGroup) {
            clearOpaqueWrapperBackgrounds(view, depth = 0)
        }

        val style = AppliedStyle(dark, cornerRadiusDp)
        val existing = appliedDrawables[view]
        if (existing != null && appliedStyles[view] == style && view.background === existing) {
            existing.visibleHeightProvider = visibleHeightProvider
            return
        }

        existing?.detach()
        val drawable = LiquidGlassBackdropDrawable(
            targetView = view,
            dark = dark,
            cornerRadiusDp = cornerRadiusDp,
            visibleHeightProvider = visibleHeightProvider,
        )
        view.background = drawable
        drawable.attach()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val shadowColor = if (dark) DARK_SHADOW_TINT else LIGHT_SHADOW_TINT
            view.outlineAmbientShadowColor = shadowColor
            view.outlineSpotShadowColor = shadowColor
        }
        appliedDrawables[view] = drawable
        appliedStyles[view] = style
    }

    private fun clearOpaqueWrapperBackgrounds(group: ViewGroup, depth: Int) {
        if (depth > 3) return
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is EditText || child is Button || child is ImageView) continue
            if (child.javaClass.simpleName.contains("ChatFooterBottom", ignoreCase = true)) continue
            if (child is ViewGroup) {
                val bg = child.background
                if (bg is ColorDrawable && Color.alpha(bg.color) >= 0xB0) {
                    if (!clearedChildBackgrounds.containsKey(child)) {
                        clearedChildBackgrounds[child] = bg
                    }
                    child.background = null
                }
                clearOpaqueWrapperBackgrounds(child, depth + 1)
            }
        }
    }

    fun restoreOriginalBackground(view: View) {
        view.setTag(TAG_FLOATING_GLASS_BAR, null)
        if (view is ViewGroup) {
            restoreClearedChildren(view, depth = 0)
        }
        appliedDrawables.remove(view)?.detach()
        if (!originalBackgrounds.containsKey(view)) return
        view.background = originalBackgrounds.remove(view)
        appliedStyles.remove(view)
    }

    private fun restoreClearedChildren(group: ViewGroup, depth: Int) {
        if (depth > 3) return
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is ViewGroup) {
                if (clearedChildBackgrounds.containsKey(child) && child.background == null) {
                    child.background = clearedChildBackgrounds.remove(child)
                }
                restoreClearedChildren(child, depth + 1)
            }
        }
    }

    /**
     * Hardware-accelerated live Liquid Glass [Drawable] that samples the underlying WeChat chat
     * hierarchy behind [targetView] and applies the exact same Vibrancy + Gaussian Blur + AGSL
     * optical refraction / Fresnel specular rim shader used by the built-in settings bottom dock.
     */
    private class LiquidGlassBackdropDrawable(
        private val targetView: View,
        private val dark: Boolean,
        private val cornerRadiusDp: Int,
        var visibleHeightProvider: ((View) -> Int)?,
    ) : Drawable() {

        private val density = targetView.resources.displayMetrics.density
        private val rectF = RectF()
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val targetLoc = IntArray(2)
        private val rootLoc = IntArray(2)

        private var backdropNode: RenderNode? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) RenderNode("EscarealChatGlassBackdrop") else null
        private var runtimeShader: RuntimeShader? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching { RuntimeShader(IOS26_LIQUID_GLASS_OPTICS_SHADER) }.getOrNull()
            } else null

        private var cachedWidth = -1
        private var cachedHeight = -1
        private var cachedRadiusPx = -1f
        private var cachedOffsetX = Float.NaN
        private var cachedOffsetY = Float.NaN
        private var effectApplied = false
        private var backdropDirty = true
        private var attached = false

        private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
            val root = findBackdropRoot(targetView)
            if (root != null && root.isDirty && isCapturingBackdrop.get() != true) {
                backdropDirty = true
                targetView.invalidate()
            }
            true
        }

        private val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                registerPreDraw()
                backdropDirty = true
            }

            override fun onViewDetachedFromWindow(v: View) {
                unregisterPreDraw()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    backdropNode?.discardDisplayList()
                }
            }
        }

        fun attach() {
            if (attached) return
            attached = true
            targetView.addOnAttachStateChangeListener(attachListener)
            if (targetView.isAttachedToWindow) {
                registerPreDraw()
            }
        }

        fun detach() {
            if (!attached) return
            attached = false
            targetView.removeOnAttachStateChangeListener(attachListener)
            unregisterPreDraw()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                backdropNode?.discardDisplayList()
            }
        }

        private fun registerPreDraw() {
            val vto = targetView.viewTreeObserver
            if (vto.isAlive) {
                vto.removeOnPreDrawListener(preDrawListener)
                vto.addOnPreDrawListener(preDrawListener)
            }
        }

        private fun unregisterPreDraw() {
            val vto = targetView.viewTreeObserver
            if (vto.isAlive) {
                vto.removeOnPreDrawListener(preDrawListener)
            }
        }

        override fun draw(canvas: Canvas) {
            // Never recursively capture ourselves when recording the underlying chat backdrop.
            if (isCapturingBackdrop.get() == true) return

            val w = bounds.width()
            val rawH = bounds.height()
            if (w <= 0 || rawH <= 0) return

            val h = visibleHeightProvider?.invoke(targetView)?.coerceIn(1, rawH) ?: rawH
            val radiusPx = (cornerRadiusDp * density).coerceAtMost(min(w, h) / 2f)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                canvas.isHardwareAccelerated &&
                drawHardwareLiveBackdrop(canvas, w, h, radiusPx)
            ) {
                return
            }

            drawCrystalFallback(canvas, w, h, radiusPx)
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private fun drawHardwareLiveBackdrop(canvas: Canvas, w: Int, h: Int, radiusPx: Float): Boolean {
            val node = backdropNode ?: return false
            val root = findBackdropRoot(targetView) ?: return false

            val padPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader != null) {
                (DOCK_REFRACTION_AMOUNT_DP * density).roundToInt().coerceIn(8, 96)
            } else {
                (DOCK_BLUR_RADIUS_DP * density * 2f).roundToInt().coerceIn(8, 48)
            }
            val nodeW = w + padPx * 2
            val nodeH = h + padPx * 2

            targetView.getLocationInWindow(targetLoc)
            root.getLocationInWindow(rootLoc)
            val offsetX = (targetLoc[0] - rootLoc[0]).toFloat()
            val offsetY = (targetLoc[1] - rootLoc[1]).toFloat()

            val geometryChanged = cachedWidth != w || cachedHeight != h || cachedRadiusPx != radiusPx
            val positionChanged = offsetX != cachedOffsetX || offsetY != cachedOffsetY
            if (geometryChanged || positionChanged || backdropDirty || !node.hasDisplayList()) {
                node.setPosition(0, 0, nodeW, nodeH)
                val rec = node.beginRecording(nodeW, nodeH)
                isCapturingBackdrop.set(true)
                try {
                    // Fill solid base matching WeChat theme so transparent regions behind the root
                    // never bleed black holes through the refracting bevel.
                    rec.drawColor(if (dark) 0xFF111111.toInt() else 0xFFEDEDED.toInt())
                    rec.save()
                    rec.translate(padPx - offsetX, padPx - offsetY)
                    drawBackdropExcluding(root, targetView, rec)
                    rec.restore()
                } catch (_: Throwable) {
                    node.endRecording()
                    return false
                } finally {
                    isCapturingBackdrop.set(false)
                }
                node.endRecording()

                if (geometryChanged || !effectApplied) {
                    applyDockRenderEffect(node, w, h, padPx, radiusPx)
                    effectApplied = true
                }
                cachedWidth = w
                cachedHeight = h
                cachedRadiusPx = radiusPx
                cachedOffsetX = offsetX
                cachedOffsetY = offsetY
                backdropDirty = false
            }

            canvas.save()
            canvas.translate(-padPx.toFloat(), -padPx.toFloat())
            canvas.drawRenderNode(node)
            canvas.restore()

            // On API 31–32 without AGSL RuntimeShader, add translucent dock tint + dual-arc rim.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || runtimeShader == null) {
                drawApi31Overlay(canvas, w, h, radiusPx)
            }
            return true
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private fun applyDockRenderEffect(
            node: RenderNode,
            w: Int,
            h: Int,
            padPx: Int,
            radiusPx: Float,
        ) {
            val blurPx = (DOCK_BLUR_RADIUS_DP * density).coerceAtLeast(1f)
            val vibrancyMatrix = ColorMatrix().apply { setSaturation(1.5f) }
            val vibrancyEffect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(vibrancyMatrix))
            val blurEffect = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            val blurredBackdrop = RenderEffect.createChainEffect(blurEffect, vibrancyEffect)

            val shader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runtimeShader else null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                val maxRefractH = (min(w, h) * 0.48f).coerceAtLeast(1f)
                val refractH = (DOCK_REFRACTION_HEIGHT_DP * density).coerceAtMost(maxRefractH)
                val refractAmt = (DOCK_REFRACTION_AMOUNT_DP * density).coerceAtMost(padPx.toFloat())
                val rimW = (DOCK_RIM_WIDTH_DP * density).coerceAtLeast(1f)

                val tintR = if (dark) 0x1C / 255f else 1f
                val tintG = if (dark) 0x1C / 255f else 1f
                val tintB = if (dark) 0x1E / 255f else 1f
                val tintA = if (dark) DOCK_DARK_TINT_ALPHA else DOCK_LIGHT_TINT_ALPHA

                shader.setFloatUniform("size", w.toFloat(), h.toFloat())
                shader.setFloatUniform("offset", -padPx.toFloat(), -padPx.toFloat())
                shader.setFloatUniform("cornerRadii", floatArrayOf(radiusPx, radiusPx, radiusPx, radiusPx))
                shader.setFloatUniform("refractionHeight", refractH)
                shader.setFloatUniform("refractionAmount", -refractAmt)
                shader.setFloatUniform("chromaticAberration", DOCK_CHROMATIC_ABERRATION)
                shader.setFloatUniform("rimWidth", rimW)
                shader.setFloatUniform("lightDir", -0.62f, -0.78f)
                shader.setFloatUniform("specularStrength", if (dark) DOCK_DARK_SPECULAR else DOCK_LIGHT_SPECULAR)
                shader.setFloatUniform("innerShadowStrength", DOCK_INNER_SHADOW)
                shader.setFloatUniform("tintColor", tintR, tintG, tintB, tintA)
                shader.setFloatUniform("isDark", if (dark) 1f else 0f)
                shader.setFloatUniform("magnifyStrength", DOCK_MAGNIFY_STRENGTH)

                val lensEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
                node.setRenderEffect(RenderEffect.createChainEffect(lensEffect, blurredBackdrop))
            } else {
                node.setRenderEffect(blurredBackdrop)
            }
        }

        private fun drawApi31Overlay(canvas: Canvas, w: Int, h: Int, radiusPx: Float) {
            rectF.set(0f, 0f, w.toFloat(), h.toFloat())
            fillPaint.shader = null
            fillPaint.color = if (dark) 0x521C1C1E else 0x52FFFFFF
            canvas.drawRoundRect(rectF, radiusPx, radiusPx, fillPaint)
            drawCrystalRim(canvas, w, h, radiusPx)
        }

        private fun drawCrystalFallback(canvas: Canvas, w: Int, h: Int, radiusPx: Float) {
            rectF.set(0f, 0f, w.toFloat(), h.toFloat())
            fillPaint.shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                if (dark) FALLBACK_DARK_TOP else FALLBACK_LIGHT_TOP,
                if (dark) FALLBACK_DARK_BOTTOM else FALLBACK_LIGHT_BOTTOM,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(rectF, radiusPx, radiusPx, fillPaint)
            drawCrystalRim(canvas, w, h, radiusPx)
        }

        private fun drawCrystalRim(canvas: Canvas, w: Int, h: Int, radiusPx: Float) {
            val strokePx = (1.0f * density).coerceAtLeast(1f)
            val half = strokePx * 0.5f
            rectF.set(half, half, w - half, h - half)
            rimPaint.strokeWidth = strokePx
            rimPaint.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    if (dark) 0x58FFFFFF else 0xE2FFFFFF.toInt(),
                    if (dark) 0x16FFFFFF else 0x42FFFFFF,
                    if (dark) 0x34FFFFFF else 0x9EFFFFFF.toInt(),
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(rectF, (radiusPx - half).coerceAtLeast(0f), (radiusPx - half).coerceAtLeast(0f), rimPaint)
        }

        private fun findBackdropRoot(view: View): ViewGroup? {
            var current: View? = view.parent as? ViewGroup
            var best: ViewGroup? = current as? ViewGroup
            var hops = 0
            while (current is ViewGroup && hops < 6) {
                best = current
                val name = current.javaClass.name
                if (name.contains("ChattingUILayout") || current.id == android.R.id.content) {
                    // Prefer one level above ChattingUILayout if it's a RelativeLayout/FrameLayout
                    // holding both reparented FloatingChatHeader and ChattingUILayout.
                    val parent = current.parent as? ViewGroup
                    if (name.contains("ChattingUILayout") && parent != null) {
                        return parent
                    }
                    return current
                }
                current = current.parent as? ViewGroup
                hops++
            }
            return best
        }

        private fun isAncestorOrSelf(candidate: View, target: View): Boolean {
            var cur: View? = target
            while (cur != null) {
                if (cur === candidate) return true
                cur = cur.parent as? View
            }
            return false
        }

        private fun drawBackdropExcluding(container: ViewGroup, excludeTarget: View, canvas: Canvas) {
            container.background?.let { bg ->
                canvas.save()
                canvas.translate(container.scrollX.toFloat(), container.scrollY.toFloat())
                bg.draw(canvas)
                canvas.restore()
            }
            for (i in 0 until container.childCount) {
                val child = container.getChildAt(i)
                if (child.visibility != View.VISIBLE || child.alpha <= 0.01f) continue
                if (child === excludeTarget) continue
                if (child.getTag(TAG_FLOATING_GLASS_BAR) == true) continue

                canvas.save()
                canvas.translate(
                    child.left + child.translationX - container.scrollX,
                    child.top + child.translationY - container.scrollY,
                )
                if (child is ViewGroup && isAncestorOrSelf(child, excludeTarget)) {
                    drawBackdropExcluding(child, excludeTarget, canvas)
                } else {
                    child.draw(canvas)
                }
                canvas.restore()
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            rimPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            rimPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
