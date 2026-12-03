package com.github.wekite.loader.target

object WeChatTargets {
    const val MAIN_USER_ID = 0
    const val COLOROS_CLONE_USER_ID = 999

    fun isColorOsCloneUser(userId: Int): Boolean = userId == COLOROS_CLONE_USER_ID

    fun isSecondaryUser(userId: Int): Boolean = userId != MAIN_USER_ID

    fun labelFor(userId: Int): String = when (userId) {
        MAIN_USER_ID -> "主微信（User 0）"
        COLOROS_CLONE_USER_ID -> "ColorOS 微信分身（User 999）"
        else -> "多用户微信（User $userId）"
    }
}
