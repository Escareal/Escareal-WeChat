package com.github.wekite.features.items.chat

import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.View
import com.github.wekite.utils.android.isDarkMode
import java.util.WeakHashMap
import kotlin.math.roundToInt

/**
 * Shared iOS 26 Liquid Glass visual treatment for floating WeChat chat cards
 * ([FloatingChatHeader] and [FloatingChatFooter]) in BOTH Light and Dark modes.
 *
 * Uses native Android layered optical gradients + Fresnel specular rim +
 * colored depth shadows so floating chat chrome matches Escareal's unified
 * Liquid Glass aesthetic without expensive per-frame software bitmaps.
 */
internal object FloatingChatCardVisuals {

    private const val LIGHT_TOP_COLOR = 0xE0F9FCFF.toInt()
    private const val LIGHT_BOTTOM_COLOR = 0xCCEAF3FD.toInt()
    private const val LIGHT_STROKE_COLOR = 0xE6FFFFFF.toInt()
    private const val LIGHT_SHEEN_TOP = 0x66FFFFFF
    private const val LIGHT_SHADOW_TINT = 0x38102A43

    private const val DARK_TOP_COLOR = 0xDA162234.toInt()
    private const val DARK_BOTTOM_COLOR = 0xCC0D1522.toInt()
    private const val DARK_STROKE_COLOR = 0x4AD4EBFF
    private const val DARK_SHEEN_TOP = 0x24FFFFFF
    private const val DARK_SHADOW_TINT = 0x99000000.toInt()

    private const val STROKE_WIDTH_DP = 1.1f

    private data class AppliedStyle(
        val dark: Boolean,
        val cornerRadiusDp: Int,
        val strokeWidthPx: Int,
    )

    private val originalBackgrounds = WeakHashMap<View, Drawable?>()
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
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(if (dark) DARK_SHEEN_TOP else LIGHT_SHEEN_TOP, Color.TRANSPARENT),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
        }

        val layered = LayerDrawable(arrayOf(body, upperSheen)).apply {
            setLayerInset(1, strokeWidthPx, strokeWidthPx, strokeWidthPx, (radiusPx * 0.6f).roundToInt())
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

    fun restoreOriginalBackground(view: View) {
        if (!originalBackgrounds.containsKey(view)) return
        val appliedBackground = appliedBackgrounds[view]
        if (view.background === appliedBackground) {
            view.background = originalBackgrounds[view]
        }
        originalBackgrounds.remove(view)
        appliedBackgrounds.remove(view)
        appliedStyles.remove(view)
    }
}
