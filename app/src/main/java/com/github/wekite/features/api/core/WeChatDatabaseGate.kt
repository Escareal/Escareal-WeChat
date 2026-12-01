package com.github.wekite.features.api.core

import com.github.wekite.constants.Preferences
import com.github.wekite.utils.WeLogger

/**
 * Single gate for direct WeChat database access.
 *
 * The preference is per-user MMKV, so main WeChat and the ColorOS clone each
 * authorize independently. It defaults to false and is only enabled by an
 * explicit user action in the in-WeChat settings.
 */
object WeChatDatabaseGate {

    private const val TAG = "WeChatDatabaseGate"

    val isAllowed: Boolean get() = Preferences.allowWechatDbAccess
    val isCoreMessageReadAllowed: Boolean get() = Preferences.allowCoreMessageAccess

    /** Returns true when the operation must be skipped. */
    fun denied(operation: String, coreMessageRead: Boolean = false): Boolean {
        if (isAllowed) return false
        if (coreMessageRead && isCoreMessageReadAllowed) return false
        WeLogger.w(TAG, "direct database access denied: $operation")
        return true
    }

    fun <T> call(operation: String, fallback: T, coreMessageRead: Boolean = false, block: () -> T): T {
        if (denied(operation, coreMessageRead)) return fallback
        return block()
    }
}
