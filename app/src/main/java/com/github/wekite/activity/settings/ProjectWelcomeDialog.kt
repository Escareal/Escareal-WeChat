package com.github.wekite.activity.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.ThemeSettings
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class AnnouncementItem(
    val index: String,
    val title: String,
    val body: String,
)

private val ANNOUNCEMENT_ITEMS = listOf(
    AnnouncementItem(
        index = "01",
        title = "开源免费 · 严禁倒卖",
        body = "本项目完全免费开源，所有配置仅存储在本地，不会上传或收集任何账号与聊天数据。",
    ),
    AnnouncementItem(
        index = "02",
        title = "功能说明与风控提示",
        body = "点击任意功能旁的「?」可查看重点说明；带风险提醒的功能请按需开启，需重启生效的项会在切换后提示。",
    ),
    AnnouncementItem(
        index = "03",
        title = "双开与多用户分身",
        body = "支持主微信与分身微信独立开关和独立配置；如在 Vector / LSPosed 中新增分身作用域，请重启设备后生效。",
    ),
    AnnouncementItem(
        index = "04",
        title = "问题反馈与版本更新",
        body = "可在「设置 → 版本与检查更新」直接查看最新发行版，或加入官方 QQ 群反馈问题。",
    ),
)

/**
 * First-entry announcement dialog.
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

    val context = LocalContext.current
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val stackButtons = SettingsUiLogic.shouldStackDialogButtons(LocalDensity.current.fontScale)
    var copiedGroup by remember { mutableStateOf(false) }

    val headerGradient = if (dark) {
        Brush.linearGradient(
            listOf(
                scheme.primary.copy(alpha = 0.24f),
                scheme.primary.copy(alpha = 0.08f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                scheme.primary.copy(alpha = 0.14f),
                scheme.primary.copy(alpha = 0.04f),
            ),
        )
    }
    val dividerColor = if (dark) Color.White.copy(alpha = 0.10f) else Color(0xFF0E2A47).copy(alpha = 0.08f)
    val itemBg = if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFF0E2A47).copy(alpha = 0.04f)

    Dialog(onDismissRequest = onDismissForSession) {
        LiquidGlassCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Announcement banner header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerGradient)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(scheme.primary)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "系统公告",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(scheme.primary.copy(alpha = if (dark) 0.22f else 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = "Escareal WeChat 公告",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onBackground,
                            )
                            Text(
                                text = "请花 10 秒了解以下重要使用说明",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(scheme.primary.copy(alpha = if (dark) 0.20f else 0.12f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = if (dark) 0.22f else 0.72f),
                                    shape = RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.escareal_glass_mark),
                                contentDescription = "Escareal WeChat 标志",
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor),
                )

                // Scrollable announcement list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ANNOUNCEMENT_ITEMS.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(itemBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = item.index,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onBackground,
                                )
                                Text(
                                    text = item.body,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    // Interactive QQ group copy strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.primary.copy(alpha = if (dark) 0.14f else 0.08f))
                            .border(
                                width = 1.dp,
                                color = scheme.primary.copy(alpha = if (dark) 0.28f else 0.18f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("QQ 群号", FeatureUiMetadata.OFFICIAL_QQ_GROUP),
                                )
                                copiedGroup = true
                                Toast.makeText(
                                    context,
                                    "已复制官方 QQ 群号：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "官方交流 QQ 群",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onBackground,
                            )
                            Text(
                                text = FeatureUiMetadata.OFFICIAL_QQ_GROUP,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (copiedGroup) "已复制" else "点击复制",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.primary,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor),
                )

                // Footer actions
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    if (stackButtons) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                text = "我已知晓，不再提示",
                                onClick = {
                                    WePrefs.putBool(SettingsUiLogic.WELCOME_ACK_PREF_KEY, true)
                                    acknowledged = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                            TextButton(
                                text = "本次关闭",
                                onClick = onDismissForSession,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                text = "本次关闭",
                                onClick = onDismissForSession,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                text = "不再提示",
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
}
