package com.github.wekite.features.items.chat

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import com.github.wekite.utils.android.isDarkMode
import java.util.WeakHashMap
import kotlin.math.roundToInt

/**
 * Shared crystal-clear iOS 26 Liquid Glass visual treatment for floating WeChat chat chrome
 * ([FloatingChatHeader] and [FloatingChatFooter]) in BOTH Light and Dark modes.
 *
 * Clears opaque solid-color backgrounds on immediate non-editable wrapper ViewGroups inside
 * WeChat's header/footer so the translucent Liquid Glass backdrop and specular rim are genuinely
 * visible without covering input fields or action buttons.
 */
internal object FloatingChatCardVisuals {

    // Authentic Apple iOS 26 RegularSmall neutral glass tone (315 deg top-left specular sheen,
    // delicate optical rim without harsh white plastic outline, soft ambient drop shadow).
    private const val LIGHT_TOP_COLOR = 0xBAFAFAFC.toInt()
    private const val LIGHT_BOTTOM_COLOR = 0x98F2F4F8.toInt()
    private const val LIGHT_STROKE_COLOR = 0x80FFFFFF.toInt()
    private const val LIGHT_SHEEN_TOP = 0x48FFFFFF
    private const val LIGHT_SHEEN_BOTTOM = 0x10FFFFFF
    private const val LIGHT_SHADOW_TINT = 0x1F000000

    private const val DARK_TOP_COLOR = 0x94222226.toInt()
    private const val DARK_BOTTOM_COLOR = 0x7A16161A
    private const val DARK_STROKE_COLOR = 0x2EFFFFFF
    private const val DARK_SHEEN_TOP = 0x1FFFFFFF
    private const val DARK_SHEEN_BOTTOM = 0x06FFFFFF
    private const val DARK_SHADOW_TINT = 0x7A000000.toInt()

    private const val STROKE_WIDTH_DP = 0.75f

    private data class AppliedStyle(
        val dark: Boolean,
        val cornerRadiusDp: Int,
        val strokeWidthPx: Int,
    )

    private val originalBackgrounds = WeakHashMap<View, Drawable?>()
    private val clearedChildBackgrounds = WeakHashMap<View, Drawable?>()
    private val appliedBackgrounds = WeakHashMap<View, Drawable>()
    private val appliedStyles = WeakHashMap<View, AppliedStyle>()

    fun applyDarkSurface(view: View, cornerRadiusDp: Int) {
        applyLiquidGlassSurface(view, cornerRadiusDp)
    }

    fun applyLiquidGlassSurface(view: View, cornerRadiusDp: Int) {
        val dark = view.context.isDarkMode
        if (!originalBackgrounds.containsKey(view)) {
            originalBackgrounds[view] = view.background
        }

        // Clear opaque solid ColorDrawables on immediate non-editable wrapper containers so WeChat's
        // native solid grey/black bar backgrounds do not cover the translucent Liquid Glass surface.
        if (view is ViewGroup) {
            clearOpaqueWrapperBackgrounds(view, depth = 0)
        }

        val density = view.resources.displayMetrics.density
        val strokeWidthPx = (STROKE_WIDTH_DP * density).roundToInt().coerceAtLeast(1)
        val style = AppliedStyle(dark, cornerRadiusDp, strokeWidthPx)
        val appliedBackground = appliedBackgrounds[view]
        if (appliedStyles[view] == style && view.background === appliedBackground) return

        val radiusPx = cornerRadiusDp * density
        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (dark) intArrayOf(DARK_TOP_COLOR, DARK_BOTTOM_COLOR)
            else intArrayOf(LIGHT_TOP_COLOR, LIGHT_BOTTOM_COLOR),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setStroke(strokeWidthPx, if (dark) DARK_STROKE_COLOR else LIGHT_STROKE_COLOR)
        }

        val upperSheen = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                if (dark) DARK_SHEEN_TOP else LIGHT_SHEEN_TOP,
                Color.TRANSPARENT,
                if (dark) DARK_SHEEN_BOTTOM else LIGHT_SHEEN_BOTTOM,
            ),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
        }

        val layered = LayerDrawable(arrayOf(body, upperSheen)).apply {
            setLayerInset(1, strokeWidthPx, strokeWidthPx, strokeWidthPx, strokeWidthPx)
        }

        view.background = layered
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val shadowColor = if (dark) DARK_SHADOW_TINT else LIGHT_SHADOW_TINT
            view.outlineAmbientShadowColor = shadowColor
            view.outlineSpotShadowColor = shadowColor
        }
        appliedBackgrounds[view] = layered
        appliedStyles[view] = style
    }

    private fun clearOpaqueWrapperBackgrounds(group: ViewGroup, depth: Int) {
        if (depth > 2) return
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is EditText || child is Button || child is ImageView) continue
            if (child is ViewGroup) {
                val bg = child.background
                if (bg is ColorDrawable && Color.alpha(bg.color) >= 0xC0) {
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
        if (view is ViewGroup) {
            restoreClearedChildren(view, depth = 0)
        }
        if (!originalBackgrounds.containsKey(view)) return
        val appliedBackground = appliedBackgrounds[view]
        if (view.background === appliedBackground) {
            view.background = originalBackgrounds[view]
        }
        originalBackgrounds.remove(view)
        appliedBackgrounds.remove(view)
        appliedStyles.remove(view)
    }

    private fun restoreClearedChildren(group: ViewGroup, depth: Int) {
        if (depth > 2) return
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
}
