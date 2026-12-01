package com.github.wekite.constants

import com.github.wekite.preferences.WePrefs.Companion.prefOption

object Preferences {

    const val VERBOSE_LOG = "verbose_log"
    const val NO_DEX_RESOLVE = "no_dex_resolve"
    const val SHOW_STARTUP_TOAST = "toast_startup"

    /**
     * Explicit, per-user authorization for direct WeChat chat/contact database
     * reads and writes. Default false; features that need this API stay inert
     * until the user enables it in the in-WeChat settings.
     */
    const val ALLOW_WECHAT_DB_ACCESS = "allow_wechat_db_access"

    /**
     * Narrow read-only authorization used by anti-recall, media cache and
     * auto-DND. It is separate from [ALLOW_WECHAT_DB_ACCESS] so disabling the
     * broad database permission does not silently disable these existing
     * features, while still allowing the user to opt out explicitly.
     */
    const val ALLOW_CORE_MESSAGE_ACCESS = "allow_core_message_access"

    // 已移除的两个设置项 (设置界面入口已删除, 行为固化为原默认值):
    //   "reset_dex_on_hot_upd"  → 恒为 false (宿主热更新时不重置 DEX 缓存), 见 WeLauncher.init
    //   "match_generic_wxid"    → 恒为 true  (允许非标准微信 ID), 见 MessageTextUtils.stripWxId
    // 旧 MMKV 里残留的键值不再被读取, 无害。

    // Settings UI theming
    const val THEME_MODE = "settings_theme_mode"
    const val THEME_CUSTOM_COLOR = "settings_theme_custom_color"
    const val THEME_DYNAMIC_WALLPAPER = "settings_theme_dynamic_wallpaper"
    const val THEME_PALETTE_STYLE = "settings_theme_palette_style"
    const val THEME_COLOR_SPEC = "settings_theme_color_spec"
    const val THEME_SEED_COLOR = "settings_theme_seed_color"
    const val THEME_APPLY_TO_WECHAT = "settings_theme_apply_to_wechat"

    var verboseLog by prefOption(VERBOSE_LOG, false)
    var noDexResolve by prefOption(NO_DEX_RESOLVE, false)
    var showStartupToast by prefOption(SHOW_STARTUP_TOAST, false)
    var allowWechatDbAccess by prefOption(ALLOW_WECHAT_DB_ACCESS, false)
    var allowCoreMessageAccess by prefOption(ALLOW_CORE_MESSAGE_ACCESS, true)

    // use this when Google fucked up itself again
//    var useActivityInsteadOfDialog: Boolean
//        get() = false
//        set(value) { WePrefs.putBool(USE_ACTIVITY_INSTEAD_OF_DIALOG, value) }
}
