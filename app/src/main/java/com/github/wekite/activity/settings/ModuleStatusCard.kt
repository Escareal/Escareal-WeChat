package com.github.wekite.activity.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.wekite.BuildConfig
import com.github.wekite.constants.PackageNames
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.features.api.update.UpdateChannel
import com.github.wekite.preferences.WePrefs
import com.github.wekite.utils.HostInfo
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.utils.formatEpoch
import com.github.wekite.utils.hook_status.HookStatus
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Read-only runtime summary for the in-WeChat settings page. It deliberately
 * avoids Root queries and never reads the chat database.
 */
@Composable
fun ModuleStatusCard() {
    val service by HookStatus.xposedService.collectAsState()
    val xposedActive = service?.scope?.contains(PackageNames.WECHAT) == true
    val channel = remember {
        UpdateChannel.fromWire(WePrefs.getStringOrDef("update_channel", "stable"))
    }
    val wxId = remember {
        runCatching { WeApi.selfWxId }.getOrDefault("")
    }

    LiquidGlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "运行状态",
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.Medium,
            )
            StatusRow(
                "版本",
                "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            )
            StatusRow(
                "注入框架",
                if (xposedActive) {
                    "${service?.frameworkName ?: "Xposed"} · API ${service?.apiVersion ?: "?"}"
                } else {
                    "未检测到微信作用域（请检查 Vector 启用状态）"
                },
            )
            StatusRow(
                "当前微信",
                wxId.ifBlank { "未登录或数据库未就绪" },
            )
            StatusRow(
                "宿主版本",
                HostInfo.versionName.ifBlank { "未知" },
            )
            StatusRow(
                "更新渠道",
                channel.displayName,
            )
            StatusRow(
                "构建时间",
                formatEpoch(BuildConfig.BUILD_TIMESTAMP, true),
            )
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MiuixTheme.textStyles.body2)
        Text(
            value,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
