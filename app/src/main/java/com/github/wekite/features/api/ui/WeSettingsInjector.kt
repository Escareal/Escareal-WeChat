package com.github.wekite.features.api.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.activity.settings.SettingsActivity
import com.github.wekite.features.core.ApiFeature
import com.github.wekite.features.core.Feature
import com.github.wekite.loader.utils.ResourcesInjector
import com.github.wekite.utils.HookParam
import com.github.wekite.utils.HostInfo
import kotlin.math.roundToInt

/** The homepage + popup is the only settings entry. No chat commands or Settings injection. */
@Feature(name = "设置模块入口", categories = ["API"])
object WeSettingsInjector : ApiFeature() {
    @Volatile
    private var cachedAppIcon: Bitmap? = null

    private fun buildAppIconDrawable(context: Context): Drawable? {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val sizePx = (24f * density).roundToInt().coerceIn(48, 128)
        val bitmap = cachedAppIcon ?: runCatching {
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val clipPath = Path().apply {
                val r = sizePx * 0.24f
                addRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), r, r, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            val bg = runCatching { context.getDrawable(R.drawable.escareal_icon_bg) }.getOrNull()
            val fg = runCatching { context.getDrawable(R.drawable.escareal_icon_fg) }.getOrNull()
            if (bg != null && fg != null) {
                bg.setBounds(0, 0, sizePx, sizePx)
                bg.draw(canvas)
                // Inset foreground slightly less than full adaptive safe-zone so the crystal mark reads crisply at 24dp.
                val pad = (-sizePx * 0.14f).roundToInt()
                fg.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                fg.draw(canvas)
            } else {
                val fallback = runCatching { context.getDrawable(R.mipmap.escareal_app) }.getOrNull()
                    ?: context.getDrawable(R.drawable.escareal_glass_mark)
                fallback?.setBounds(0, 0, sizePx, sizePx)
                fallback?.draw(canvas)
            }
            canvas.restore()
            cachedAppIcon = bmp
            bmp
        }.getOrNull()
        return if (bitmap != null) {
            BitmapDrawable(context.resources, bitmap).apply {
                setBounds(0, 0, sizePx, sizePx)
            }
        } else {
            context.getDrawable(R.drawable.escareal_glass_mark)
        }
    }

    private object HomeMenuProvider : WeHomeScreenPopupMenuApi.IMenuItemsProvider {
        override fun getMenuItems(param: HookParam): List<WeHomeScreenPopupMenuApi.MenuItem> {
            val context = HostInfo.application
            ResourcesInjector.injectModuleRes(context.resources)
            val icon = buildAppIconDrawable(context) ?: return emptyList()
            return listOf(WeHomeScreenPopupMenuApi.MenuItem(
                id = 0x45534301, text = "${BuildConfig.TAG} 设置", drawable = icon,
                onClick = { openSettingsDialog(context) },
            ))
        }
    }
    override fun onEnable() { WeHomeScreenPopupMenuApi.addProvider(HomeMenuProvider) }
    override fun onDisable() { WeHomeScreenPopupMenuApi.removeProvider(HomeMenuProvider) }
    private fun openSettingsDialog(context: Context) {
        val intent = Intent(context, SettingsActivity::class.java)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
