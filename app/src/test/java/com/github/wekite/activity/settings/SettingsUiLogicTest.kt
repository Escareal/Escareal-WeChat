package com.github.wekite.activity.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SettingsUiLogicTest {

    @Test
    fun welcomeDialogRespectsPersistedAndSessionState() {
        assertTrue(SettingsUiLogic.shouldShowWelcomeDialog(acknowledged = false, dismissedForSession = false))
        assertFalse(SettingsUiLogic.shouldShowWelcomeDialog(acknowledged = false, dismissedForSession = true))
        assertFalse(SettingsUiLogic.shouldShowWelcomeDialog(acknowledged = true, dismissedForSession = false))
        assertFalse(SettingsUiLogic.shouldShowWelcomeDialog(acknowledged = true, dismissedForSession = true))
    }

    @Test
    fun blurBackdropAndLensRefractionRespectDistinctApiThresholdsAndPowerSave() {
        // API 28 & 30: neither blur backdrop nor AGSL lens refraction
        assertFalse(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 28, isPowerSaveMode = false))
        assertFalse(SettingsUiLogic.shouldEnableLensRefraction(sdkInt = 28, isPowerSaveMode = false))
        assertFalse(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 30, isPowerSaveMode = false))
        assertFalse(SettingsUiLogic.shouldEnableLensRefraction(sdkInt = 30, isPowerSaveMode = false))

        // API 31 & 32: RenderEffect blur backdrop enabled, RuntimeShader lens stays off
        assertTrue(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 31, isPowerSaveMode = false))
        assertFalse(SettingsUiLogic.shouldEnableLensRefraction(sdkInt = 31, isPowerSaveMode = false))
        assertTrue(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 32, isPowerSaveMode = false))
        assertFalse(SettingsUiLogic.shouldEnableLensRefraction(sdkInt = 32, isPowerSaveMode = false))

        // API 33+: both enabled when not in power-save
        assertTrue(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 33, isPowerSaveMode = false))
        assertTrue(SettingsUiLogic.shouldEnableLensRefraction(sdkInt = 33, isPowerSaveMode = false))

        // Power-save disables both at any API level
        assertFalse(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 31, isPowerSaveMode = true))
        assertFalse(SettingsUiLogic.shouldEnableBlurBackdrop(sdkInt = 33, isPowerSaveMode = true))
        assertFalse(SettingsUiLogic.shouldEnableLensRefraction(sdkInt = 33, isPowerSaveMode = true))
    }

    @Test
    fun reducedMotionHonorsOsAnimatorDurationScale() {
        assertTrue(SettingsUiLogic.shouldReduceMotion(0f))
        assertTrue(SettingsUiLogic.shouldReduceMotion(-0.5f))
        assertFalse(SettingsUiLogic.shouldReduceMotion(0.5f))
        assertFalse(SettingsUiLogic.shouldReduceMotion(1f))
    }

    @Test
    fun friendContactValidationCoversAllStatesAndHelperCopy() {
        val empty = SettingsUiLogic.validateFriendContactInput("   ", "wxid_me")
        assertEquals(SettingsUiLogic.FriendInputValidation.EMPTY, empty)
        assertTrue(SettingsUiLogic.friendInputHelperText(empty).contains("1–64"))

        val self = SettingsUiLogic.validateFriendContactInput(" wxid_me ", "wxid_me")
        assertEquals(SettingsUiLogic.FriendInputValidation.SELF_ACCOUNT, self)
        assertTrue(SettingsUiLogic.friendInputHelperText(self).contains("当前登录账号"))

        val invalid = SettingsUiLogic.validateFriendContactInput("bad id!", "wxid_me")
        assertEquals(SettingsUiLogic.FriendInputValidation.INVALID_FORMAT, invalid)
        assertTrue(SettingsUiLogic.friendInputHelperText(invalid).contains("格式无效"))

        val valid = SettingsUiLogic.validateFriendContactInput("alice_01-ok", "wxid_me")
        assertEquals(SettingsUiLogic.FriendInputValidation.VALID, valid)
        assertTrue(SettingsUiLogic.friendInputHelperText(valid).contains("格式有效"))
    }

    @Test
    fun pressFeedbackOnlyAppliesToClickableCards() {
        assertTrue(SettingsUiLogic.shouldEnablePressFeedback(clickable = true))
        assertFalse(SettingsUiLogic.shouldEnablePressFeedback(clickable = false))
    }

    @Test
    fun adaptiveLayoutRespondsToLargeFontScaleAndCompactWidth() {
        assertEquals(2, SettingsUiLogic.categoryColumnCount(fontScale = 1.0f, compactWidth = false))
        assertEquals(2, SettingsUiLogic.categoryColumnCount(fontScale = 1.34f, compactWidth = false))
        assertEquals(1, SettingsUiLogic.categoryColumnCount(fontScale = 1.35f, compactWidth = false))
        assertEquals(1, SettingsUiLogic.categoryColumnCount(fontScale = 1.0f, compactWidth = true))

        assertFalse(SettingsUiLogic.shouldStackDialogButtons(fontScale = 1.34f))
        assertTrue(SettingsUiLogic.shouldStackDialogButtons(fontScale = 1.35f))
    }

    @Test
    fun bottomInsetTracksSystemNavBarAndFloatingBar() {
        assertEquals(92f, SettingsUiLogic.computeBottomInsetDp(0f, hasFloatingBar = true))
        assertEquals(116f, SettingsUiLogic.computeBottomInsetDp(24f, hasFloatingBar = true))
        assertEquals(48f, SettingsUiLogic.computeBottomInsetDp(24f, hasFloatingBar = false))
        assertEquals(24f, SettingsUiLogic.computeBottomInsetDp(-10f, hasFloatingBar = false))
    }

    @Test
    fun accountHandleNeverMasqueradesInternalIdAsCustomAlias() {
        assertEquals("等待微信账号接口就绪", SettingsUiLogic.formatAccountHandle("", hasActiveAccount = false))
        assertEquals("等待微信账号接口就绪", SettingsUiLogic.formatAccountHandle("alice", hasActiveAccount = false))
        assertEquals("微信号暂不可用", SettingsUiLogic.formatAccountHandle("", hasActiveAccount = true))
        assertEquals("微信号暂不可用", SettingsUiLogic.formatAccountHandle("   ", hasActiveAccount = true))
        assertEquals("微信号：alice_01", SettingsUiLogic.formatAccountHandle(" alice_01 ", hasActiveAccount = true))
    }

    @Test
    fun syncCurrentUserEntryUpdatesMatchingUserOnly() {
        data class DummyInstance(val userId: Int, val enabled: Boolean)

        val initial = listOf(DummyInstance(0, true), DummyInstance(999, true))
        val updated = SettingsUiLogic.syncCurrentUserEntry(
            entries = initial,
            currentUserId = 999,
            userIdOf = { it.userId },
            update = { it.copy(enabled = false) },
        )
        assertEquals(listOf(DummyInstance(0, true), DummyInstance(999, false)), updated)

        val unchanged = SettingsUiLogic.syncCurrentUserEntry(
            entries = initial,
            currentUserId = 10,
            userIdOf = { it.userId },
            update = { it.copy(enabled = false) },
        )
        assertEquals(initial, unchanged)

        val empty = SettingsUiLogic.syncCurrentUserEntry(
            entries = emptyList<DummyInstance>(),
            currentUserId = 0,
            userIdOf = { it.userId },
            update = { it.copy(enabled = false) },
        )
        assertTrue(empty.isEmpty())
    }

    @Test
    fun syncCurrentUserEntryReconcilesFailureWhenLocalTruthChanged() {
        data class DummyInstance(val userId: Int, val enabled: Boolean, val loaded: Boolean)

        // Simulates a helper failure/timeout after the current user's local marker was actually flipped off.
        val staleList = listOf(
            DummyInstance(userId = 0, enabled = true, loaded = true),
            DummyInstance(userId = 999, enabled = true, loaded = false),
        )
        val localActualEnabled = false
        val reconciled = SettingsUiLogic.syncCurrentUserEntry(
            entries = staleList,
            currentUserId = 0,
            userIdOf = { it.userId },
            update = { it.copy(enabled = localActualEnabled) },
        )
        assertEquals(
            listOf(
                DummyInstance(userId = 0, enabled = false, loaded = true),
                DummyInstance(userId = 999, enabled = true, loaded = false),
            ),
            reconciled,
        )
    }

    @Test
    fun categoryMetricsClampsAndFormatsAllEdgeCases() {
        val empty = SettingsUiLogic.summarizeCategory(totalCount = 0, enabledCount = 0)
        assertEquals(0, empty.totalCount)
        assertEquals(0, empty.enabledCount)
        assertEquals("暂无功能", empty.subtitle)
        assertFalse(empty.hasEnabled)

        val negativeTotal = SettingsUiLogic.summarizeCategory(totalCount = -3, enabledCount = 2)
        assertEquals(0, negativeTotal.totalCount)
        assertEquals(0, negativeTotal.enabledCount)
        assertEquals("暂无功能", negativeTotal.subtitle)

        val zeroTotalPositiveEnabled = SettingsUiLogic.summarizeCategory(totalCount = 0, enabledCount = 4)
        assertEquals(0, zeroTotalPositiveEnabled.totalCount)
        assertEquals(0, zeroTotalPositiveEnabled.enabledCount)
        assertEquals("暂无功能", zeroTotalPositiveEnabled.subtitle)

        val negativeEnabled = SettingsUiLogic.summarizeCategory(totalCount = 8, enabledCount = -2)
        assertEquals(8, negativeEnabled.totalCount)
        assertEquals(0, negativeEnabled.enabledCount)
        assertEquals("共 8 项功能", negativeEnabled.subtitle)
        assertFalse(negativeEnabled.hasEnabled)

        val active = SettingsUiLogic.summarizeCategory(totalCount = 12, enabledCount = 3)
        assertEquals(12, active.totalCount)
        assertEquals(3, active.enabledCount)
        assertEquals("已启用 3 / 12 项", active.subtitle)
        assertTrue(active.hasEnabled)

        val clamped = SettingsUiLogic.summarizeCategory(totalCount = 5, enabledCount = 9)
        assertEquals(5, clamped.totalCount)
        assertEquals(5, clamped.enabledCount)
        assertEquals("已启用 5 / 5 项", clamped.subtitle)
    }

    @Test
    fun enabledOverviewSubtitleHandlesZeroNegativeAndOverflowCounts() {
        assertEquals("当前未启用", SettingsUiLogic.formatEnabledOverviewSubtitle(0, 40))
        assertEquals("当前未启用", SettingsUiLogic.formatEnabledOverviewSubtitle(-2, 10))
        assertEquals("当前未启用", SettingsUiLogic.formatEnabledOverviewSubtitle(3, 0))
        assertEquals("当前未启用", SettingsUiLogic.formatEnabledOverviewSubtitle(3, -5))
        assertEquals("已启用 4 / 40 项", SettingsUiLogic.formatEnabledOverviewSubtitle(4, 40))
        assertEquals("已启用 10 / 10 项", SettingsUiLogic.formatEnabledOverviewSubtitle(15, 10))
    }

    @Test
    fun updateCheckButtonCoversAllUpdatePhases() {
        val idle = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.IDLE)
        assertTrue(idle.visible && idle.enabled)
        assertEquals("检查更新", idle.label)

        val checking = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.CHECKING)
        assertTrue(checking.visible)
        assertFalse(checking.enabled)
        assertEquals("正在检查…", checking.label)

        val noUpdate = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.NO_UPDATE)
        assertTrue(noUpdate.visible && noUpdate.enabled)
        assertEquals("重新检查更新", noUpdate.label)

        val available = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.AVAILABLE)
        assertTrue(available.visible && available.enabled)
        assertEquals("重新检查", available.label)

        val downloading = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.DOWNLOADING)
        assertFalse(downloading.visible)
        assertFalse(downloading.enabled)

        val ready = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.READY)
        assertTrue(ready.visible && ready.enabled)
        assertEquals("重新检查", ready.label)

        val error = SettingsUiLogic.updateCheckButtonSpec(SettingsUiLogic.UpdatePhase.ERROR)
        assertFalse(error.visible)
        assertFalse(error.enabled)
    }
}
