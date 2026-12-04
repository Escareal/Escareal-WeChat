package com.github.wekite.activity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import com.github.wekite.BuildConfig
import com.github.wekite.activity.settings.AppShellMode
import com.github.wekite.activity.settings.EscarealLiquidApp
import com.github.wekite.activity.settings.LocalComponentActivity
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
                    EscarealLiquidApp(
                        shellMode = if (previewInWeChat) AppShellMode.IN_WECHAT else AppShellMode.EXTERNAL_HUB,
                        onFinish = { finish() },
                        darkOverride = darkOverride,
                        initialTab = initialTab,
                        skipWelcome = skipWelcome,
                    )
                }
            }
        }
    }
}
