package com.github.wekite.activity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import com.github.wekite.BuildConfig
import com.github.wekite.activity.settings.AppShellMode
import com.github.wekite.activity.settings.EscarealLiquidApp
import com.github.wekite.activity.settings.LocalComponentActivity
import com.github.wekite.ui.content.DexRecentEntry
import com.github.wekite.ui.content.DexResolverGlassCard
import com.github.wekite.ui.content.DexResolverPhase
import com.github.wekite.ui.content.DexScanFailure
import com.github.wekite.ui.utils.theme.ModuleTheme
import com.github.wekite.ui.utils.theme.ThemeSettings

/**
 * External standalone Escareal WeChat Launcher Hub Activity.
 * Renders the EXACT same unified Apple iOS 26 Liquid Glass shell as the in-WeChat settings UI.
 */
class EscarealHubActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PREVIEW_DARK = "escareal.preview.DARK"
        const val EXTRA_PREVIEW_TAB = "escareal.preview.TAB"
        const val EXTRA_PREVIEW_SKIP_WELCOME = "escareal.preview.SKIP_WELCOME"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val allowPreviewExtras = BuildConfig.DEBUG
        val hasDarkOverride = allowPreviewExtras && intent?.hasExtra(EXTRA_PREVIEW_DARK) == true
        val darkOverride = if (hasDarkOverride) intent.getBooleanExtra(EXTRA_PREVIEW_DARK, false) else null
        val initialTab = if (allowPreviewExtras) (intent?.getIntExtra(EXTRA_PREVIEW_TAB, 0) ?: 0) else 0
        val skipWelcome = if (allowPreviewExtras) (intent?.getBooleanExtra(EXTRA_PREVIEW_SKIP_WELCOME, false) ?: false) else false
        val previewInWeChat = allowPreviewExtras && (intent?.getBooleanExtra("escareal.preview.IN_WECHAT", false) == true)
        val previewDexPhase = if (allowPreviewExtras) intent?.getStringExtra("escareal.preview.DEX_DIALOG") else null

        setContent {
            CompositionLocalProvider(LocalComponentActivity provides this) {
                val dark = darkOverride ?: ThemeSettings.themeMode.resolve()
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                ModuleTheme(darkTheme = dark) {
                    Box(Modifier.fillMaxSize()) {
                        EscarealLiquidApp(
                            shellMode = if (previewInWeChat) AppShellMode.IN_WECHAT else AppShellMode.EXTERNAL_HUB,
                            onFinish = { finish() },
                            darkOverride = darkOverride,
                            initialTab = initialTab,
                            skipWelcome = skipWelcome || previewDexPhase != null,
                        )
                        if (previewDexPhase != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(if (dark) Color(0x8F000000) else Color(0x3B29293A)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val phase = when (previewDexPhase) {
                                    "scanning" -> DexResolverPhase.Scanning
                                    "done" -> DexResolverPhase.Done(total = 12, elapsedMs = 2400L, failed = emptyList())
                                    "failed" -> DexResolverPhase.Done(
                                        total = 12,
                                        elapsedMs = 3100L,
                                        failed = listOf(
                                            DexScanFailure.Preview("消息防撤回", "No matching method descriptor for revokeMsg"),
                                            DexScanFailure.Preview("隐藏对话列表分割线", "Class signature changed in host build"),
                                        ),
                                    )
                                    else -> DexResolverPhase.Idle
                                }
                                DexResolverGlassCard(
                                    dark = dark,
                                    phase = phase,
                                    totalCount = 12,
                                    completedCount = if (previewDexPhase == "scanning") 8 else 12,
                                    activeItemName = "美化首页底部导航栏",
                                    pendingNames = listOf("美化首页底部导航栏", "悬浮标题栏", "悬浮输入框", "消息防撤回", "禁止微信更新提示", "聊天界面沉浸", "朋友圈防撤回"),
                                    recentEntries = listOf(
                                        DexRecentEntry("消息防撤回", true),
                                        DexRecentEntry("悬浮标题栏", true),
                                        DexRecentEntry("悬浮输入框", true),
                                    ),
                                    onStart = {},
                                    onDismiss = { finish() },
                                    onRestart = { finish() },
                                    onCopyReport = {},
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
