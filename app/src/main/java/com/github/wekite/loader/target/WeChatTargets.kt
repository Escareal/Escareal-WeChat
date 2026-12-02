package com.github.wekite.loader.target

object WeChatTargets {
    fun labelFor(userId: Int): String = if (userId == 0) "主微信" else "分身 / 多用户微信（用户 $userId）"
}
