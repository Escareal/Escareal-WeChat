package com.github.wekite.activity.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.github.wekite.R
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.ThemeSettings
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * First-entry welcome dialog.
 * No invented contact identity and no restored upstream promotion.
 */
@Composable
internal fun ProjectWelcomeDialog(
    dismissedForSession: Boolean,
    onDismissForSession: () -> Unit,
) {
    var acknowledged by rememberSaveable {
        mutableStateOf(WePrefs.getBoolOrFalse(SettingsUiLogic.WELCOME_ACK_PREF_KEY))
    }

    if (!SettingsUiLogic.shouldShowWelcomeDialog(acknowledged, dismissedForSession)) return

    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val stackButtons = SettingsUiLogic.shouldStackDialogButtons(LocalDensity.current.fontScale)

    Dialog(onDismissRequest = onDismissForSession) {
        LiquidGlassCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = if (dark) 0.22f else 0.72f),
                                    shape = RoundedCornerShape(16.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.escareal_glass_mark),
                                contentDescription = "Escareal WeChat 标志",
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Escareal WeChat",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onBackground,
                            )
                            Text(
                                text = "开源免费 · 本地配置 · 液态玻璃",
                                fontSize = 12.sp,
                                color = scheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    Text(
                        text = "在「功能」页按分类管理开关，点击每个功能旁的「?」可查看重点说明；在「设置」页可调整外观、版本更新与微信实例配置。",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = scheme.onBackground,
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFF0E2A47).copy(alpha = 0.05f),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "官方交流 QQ 群：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}（可在「设置 → 关于」一键复制群号）",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (stackButtons) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            text = "开始使用",
                            onClick = {
                                WePrefs.putBool(SettingsUiLogic.WELCOME_ACK_PREF_KEY, true)
                                acknowledged = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = "稍后再说",
                            onClick = onDismissForSession,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = "稍后再说",
                            onClick = onDismissForSession,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "开始使用",
                            onClick = {
                                WePrefs.putBool(SettingsUiLogic.WELCOME_ACK_PREF_KEY, true)
                                acknowledged = true
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
    }
}
