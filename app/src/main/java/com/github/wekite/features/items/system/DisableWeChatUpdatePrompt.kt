package com.github.wekite.features.items.system

import android.app.Dialog
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.github.wekite.dexkit.abc.IResolveDex
import com.github.wekite.dexkit.dsl.dexMethod
import com.github.wekite.features.core.Feature
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.utils.WeLogger

/**
 * Blocks WeChat's built-in app update checks and upgrade prompt dialogs while leaving
 * Escareal's own settings/update UI untouched.
 */
@Feature(
    name = "禁止微信更新提示",
    categories = ["系统与隐私"],
    description = "屏蔽微信版本更新检测与升级弹窗提示，避免频繁弹出更新引导",
)
object DisableWeChatUpdatePrompt : SwitchFeature(), IResolveDex {

    private const val TAG = "DisableWeChatUpdatePrompt"

    private val UPDATE_KEYWORDS = listOf(
        "发现新版本",
        "微信新版本",
        "立即更新",
        "更新微信",
        "前往更新",
        "下载新版本",
        "New Version Available",
        "Update WeChat",
    )

    private val methodCheckUpdater by dexMethod(allowFailure = true) {
        searchPackages("com.tencent.mm.plugin.hp", "com.tencent.mm.sandbox.updater")
        matcher {
            usingEqStrings("MicroMsg.Updater", "update")
        }
    }

    private val methodTinkerUpdateDialog by dexMethod(allowFailure = true) {
        searchPackages("com.tencent.mm.plugin.hp", "com.tencent.mm.sandbox.updater")
        matcher {
            usingEqStrings("MicroMsg.Tinker.TinkerPatchManager", "showDialog")
        }
    }

    override fun onEnable() {
        if (!methodCheckUpdater.isPlaceholder) {
            methodCheckUpdater.hookBefore {
                WeLogger.d(TAG, "Blocked WeChat updater check")
                result = null
            }
        }
        if (!methodTinkerUpdateDialog.isPlaceholder) {
            methodTinkerUpdateDialog.hookBefore {
                WeLogger.d(TAG, "Blocked WeChat Tinker update dialog")
                result = null
            }
        }

        Dialog::class.java.getDeclaredMethod("show").hookBefore {
            val dialog = thisObject as? Dialog ?: return@hookBefore
            val clsName = dialog.javaClass.name
            if (clsName.startsWith("com.github.wekite.") || clsName.startsWith("androidx.compose.")) {
                return@hookBefore
            }
            val decor = dialog.window?.decorView ?: return@hookBefore
            if (containsUpdatePrompt(decor)) {
                WeLogger.i(TAG, "Suppressed WeChat update dialog: $clsName")
                dialog.dismiss()
                result = null
            }
        }
    }

    private fun containsUpdatePrompt(view: View): Boolean {
        if (view is TextView) {
            val txt = view.text?.toString().orEmpty()
            if (txt.isNotEmpty() && UPDATE_KEYWORDS.any { txt.contains(it, ignoreCase = true) }) {
                return true
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                if (containsUpdatePrompt(view.getChildAt(i))) return true
            }
        }
        return false
    }
}
