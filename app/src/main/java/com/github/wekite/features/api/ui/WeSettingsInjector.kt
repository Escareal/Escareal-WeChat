package com.github.wekite.features.api.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.github.wekite.R
import com.github.wekite.BuildConfig
import com.github.wekite.activity.settings.SettingsActivity
import com.github.wekite.features.core.ApiFeature
import com.github.wekite.features.core.Feature
import com.github.wekite.loader.utils.ResourcesInjector
import com.github.wekite.utils.HookParam
import com.github.wekite.utils.HostInfo

/** The homepage + popup is the only settings entry. No chat commands or Settings injection. */
@Feature(name = "设置模块入口", categories = ["API"])
object WeSettingsInjector : ApiFeature() {
    private object HomeMenuProvider : WeHomeScreenPopupMenuApi.IMenuItemsProvider {
        override fun getMenuItems(param: HookParam): List<WeHomeScreenPopupMenuApi.MenuItem> {
            val context = HostInfo.application
            ResourcesInjector.injectModuleRes(context.resources)
            val icon = context.getDrawable(R.drawable.escareal_glass_mark) ?: return emptyList()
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
