package com.github.wekite.activity.settings

/**
 * Pure UI state & presentation rules for the native Liquid Glass settings screens.
 * Kept Android/Compose-free so every branch can be verified directly by JVM unit tests.
 */
internal object SettingsUiLogic {

    const val WELCOME_ACK_PREF_KEY = "escareal_welcome_acknowledged_v1"

    private const val FLOATING_BAR_CLEARANCE_DP = 92f
    private const val DETAIL_BOTTOM_CLEARANCE_DP = 24f
    private const val LARGE_FONT_SCALE_THRESHOLD = 1.35f

    /**
     * Welcome dialog visibility decision:
     * - Shown on first launch before the user confirms.
     * - "稍后再说" dismisses for the current settings session without persisting acknowledgement.
     * - "开始使用" persists acknowledgement so subsequent entries stay clean.
     */
    fun shouldShowWelcomeDialog(acknowledged: Boolean, dismissedForSession: Boolean): Boolean =
        !acknowledged && !dismissedForSession

    /**
     * Backdrop blur capability threshold (Android 12 / API 31+ RenderEffect, disabled in power-save).
     */
    fun shouldEnableBlurBackdrop(sdkInt: Int, isPowerSaveMode: Boolean): Boolean =
        sdkInt >= 31 && !isPowerSaveMode

    /**
     * AGSL RuntimeShader refraction threshold (Android 13 / API 33+, disabled in power-save).
     */
    fun shouldEnableLensRefraction(sdkInt: Int, isPowerSaveMode: Boolean): Boolean =
        sdkInt >= 33 && !isPowerSaveMode

    /**
     * Honors Android's system-wide reduced-motion setting (`Settings.Global.ANIMATOR_DURATION_SCALE`).
     * A scale <= 0 indicates animations are turned off at the OS level.
     */
    fun shouldReduceMotion(animatorDurationScale: Float): Boolean =
        animatorDurationScale <= 0f

    /**
     * Structured validation for local friend contact ID lookup so users always see
     * why an input cannot be checked instead of facing a silently disabled button.
     */
    enum class FriendInputValidation {
        EMPTY,
        SELF_ACCOUNT,
        INVALID_FORMAT,
        VALID,
    }

    private val friendContactIdPattern = Regex("[A-Za-z0-9_-]{1,64}")

    fun validateFriendContactInput(rawInput: String, selfAccount: String): FriendInputValidation {
        val id = rawInput.trim()
        return when {
            id.isEmpty() -> FriendInputValidation.EMPTY
            id == selfAccount.trim() && selfAccount.isNotBlank() -> FriendInputValidation.SELF_ACCOUNT
            !friendContactIdPattern.matches(id) -> FriendInputValidation.INVALID_FORMAT
            else -> FriendInputValidation.VALID
        }
    }

    fun friendInputHelperText(validation: FriendInputValidation): String = when (validation) {
        FriendInputValidation.EMPTY -> "请输入对方微信号（1–64 位字母、数字、下划线或短横线）"
        FriendInputValidation.SELF_ACCOUNT -> "不能核对当前登录账号本身，请输入其他联系人微信号"
        FriendInputValidation.INVALID_FORMAT -> "格式无效：仅支持 1–64 位字母、数字、下划线（_）或短横线（-）"
        FriendInputValidation.VALID -> "格式有效，可核对本机通讯录记录"
    }

    /**
     * Only interactive cards with an explicit click target should scale/highlight on press.
     * Static container cards inside scrollable lists must stay visually grounded during scroll.
     */
    fun shouldEnablePressFeedback(clickable: Boolean): Boolean = clickable

    /**
     * Switches the two-column category grid to a single column when accessibility font scaling
     * or compact split-screen width would otherwise crowd category titles.
     */
    fun categoryColumnCount(fontScale: Float, compactWidth: Boolean = false): Int =
        if (compactWidth || fontScale >= LARGE_FONT_SCALE_THRESHOLD) 1 else 2

    /** Stacks dialog action buttons vertically under large accessibility font scales. */
    fun shouldStackDialogButtons(fontScale: Float): Boolean =
        fontScale >= LARGE_FONT_SCALE_THRESHOLD

    /**
     * Computes bottom scrollable content clearance above the system navigation bar and
     * (on root pager screens) the floating bottom navigation capsule.
     */
    fun computeBottomInsetDp(navigationBarBottomDp: Float, hasFloatingBar: Boolean): Float {
        val safeNavBottom = navigationBarBottomDp.coerceAtLeast(0f)
        val base = if (hasFloatingBar) FLOATING_BAR_CLEARANCE_DP else DETAIL_BOTTOM_CLEARANCE_DP
        return base + safeNavBottom
    }

    /**
     * Formats the local self account handle strictly without presenting an internal wxid as a
     * custom WeChat ID.
     */
    fun formatAccountHandle(customAlias: String, hasActiveAccount: Boolean): String {
        val alias = customAlias.trim()
        return when {
            !hasActiveAccount -> "等待微信账号接口就绪"
            alias.isNotEmpty() -> "微信号：$alias"
            else -> "微信号暂不可用"
        }
    }

    /**
     * Synchronizes a cached cross-user scan list entry matching [currentUserId] after a local toggle.
     */
    fun <T> syncCurrentUserEntry(
        entries: List<T>,
        currentUserId: Int,
        userIdOf: (T) -> Int,
        update: (T) -> T,
    ): List<T> = entries.map { entry ->
        if (userIdOf(entry) == currentUserId) update(entry) else entry
    }

    /**
     * Compact summary metrics for a feature category tile.
     */
    data class CategoryMetrics(
        val totalCount: Int,
        val enabledCount: Int,
    ) {
        val subtitle: String
            get() = when {
                totalCount <= 0 -> "暂无功能"
                enabledCount > 0 -> "已启用 $enabledCount / $totalCount 项"
                else -> "共 $totalCount 项功能"
            }

        val hasEnabled: Boolean
            get() = enabledCount > 0
    }

    fun summarizeCategory(totalCount: Int, enabledCount: Int): CategoryMetrics {
        val safeTotal = totalCount.coerceAtLeast(0)
        val safeEnabled = enabledCount.coerceIn(0, safeTotal)
        return CategoryMetrics(totalCount = safeTotal, enabledCount = safeEnabled)
    }

    fun formatEnabledOverviewSubtitle(enabledCount: Int, totalCount: Int): String {
        val safeTotal = totalCount.coerceAtLeast(0)
        val safeEnabled = enabledCount.coerceIn(0, safeTotal)
        return if (safeEnabled <= 0) "当前未启用" else "已启用 $safeEnabled / $safeTotal 项"
    }

    /**
     * Controls visibility and enabled state of the bottom "检查更新" action button in UpdateSection
     * so it never collides with in-progress download/error actions.
     */
    enum class UpdatePhase {
        IDLE,
        CHECKING,
        NO_UPDATE,
        AVAILABLE,
        DOWNLOADING,
        READY,
        ERROR,
    }

    data class UpdateCheckButtonSpec(
        val visible: Boolean,
        val enabled: Boolean,
        val label: String,
    )

    fun updateCheckButtonSpec(phase: UpdatePhase): UpdateCheckButtonSpec = when (phase) {
        UpdatePhase.IDLE -> UpdateCheckButtonSpec(visible = true, enabled = true, label = "检查更新")
        UpdatePhase.CHECKING -> UpdateCheckButtonSpec(visible = true, enabled = false, label = "正在检查…")
        UpdatePhase.NO_UPDATE -> UpdateCheckButtonSpec(visible = true, enabled = true, label = "重新检查更新")
        UpdatePhase.AVAILABLE -> UpdateCheckButtonSpec(visible = true, enabled = true, label = "重新检查")
        UpdatePhase.DOWNLOADING -> UpdateCheckButtonSpec(visible = false, enabled = false, label = "检查更新")
        UpdatePhase.READY -> UpdateCheckButtonSpec(visible = true, enabled = true, label = "重新检查")
        UpdatePhase.ERROR -> UpdateCheckButtonSpec(visible = false, enabled = false, label = "检查更新")
    }
}
