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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.LiquidButtonStyle
import com.github.wekite.ui.content.liquid.LiquidGlassButton
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.contrastForegroundFor
import com.github.wekite.ui.utils.theme.ThemeSettings
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class AnnouncementItem(
    val index: String,
    val title: String,
    val body: String,
)

private val ANNOUNCEMENT_ITEMS = listOf(
    AnnouncementItem(
        index = "01",
        title = "开源免费与协议说明",
        body = "本项目采用 GPL-3.0 协议在 GitHub（Escareal/Escareal-WeChat）开源，官方版本免费下载，再分发须遵守 GPL-3.0 协议。",
    ),
    AnnouncementItem(
        index = "02",
        title = "隐私与本地数据授权",
        body = "所有开关与媒体配置仅保存在本机，不上传任何账号或聊天记录；仅在你主动检查更新时只读访问 GitHub Releases。",
    ),
    AnnouncementItem(
        index = "03",
        title = "风险提示与免责声明",
        body = "部分增强、去广告或反检测功能可能触发平台风控，请按需谨慎开启，一切使用后果由使用者自行承担。",
    ),
    AnnouncementItem(
        index = "04",
        title = "功能说明与分身支持",
        body = "点击功能旁「?」可查看重点说明；支持主微信与多用户/分身独立管理，新加分身作用域后需重启设备生效。",
    ),
)

/**
 * First-entry open-source authorization & announcement dialog.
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
    var agreed by rememberSaveable { mutableStateOf(false) }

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

    Dialog(
        onDismissRequest = onDismissForSession,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
        ),
    ) {
        LiquidGlassCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                // Announcement & authorization banner header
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
                                        text = "使用授权 · 公告",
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
                                text = "Escareal WeChat",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onBackground,
                            )
                            Text(
                                text = "请先阅读公告并确认授权后再使用",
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
                                contentDescription = null,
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

                // Authorization & announcement clauses
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                if (clipboard != null) {
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("QQ 群号", FeatureUiMetadata.OFFICIAL_QQ_GROUP),
                                    )
                                    copiedGroup = true
                                    Toast.makeText(
                                        context,
                                        "已复制官方 QQ 群号：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "剪贴板暂不可用，请手动输入：${FeatureUiMetadata.OFFICIAL_QQ_GROUP}",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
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

                // Explicit authorization consent checkbox + action buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (agreed) scheme.primary.copy(alpha = if (dark) 0.16f else 0.10f)
                                else itemBg,
                            )
                            .border(
                                width = 1.dp,
                                color = if (agreed) scheme.primary.copy(alpha = 0.45f) else dividerColor,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .toggleable(
                                value = agreed,
                                role = Role.Checkbox,
                                onValueChange = { agreed = it },
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clearAndSetSemantics {}
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (agreed) scheme.primary else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (agreed) scheme.primary else scheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(5.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (agreed) {
                                Text(
                                    text = "✓",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                        Text(
                            text = "我已阅读并同意以上开源协议、隐私说明与免责声明",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val onAuthorize: () -> Unit = {
                        if (!agreed) {
                            Toast.makeText(
                                context,
                                "请先勾选同意以上开源协议与免责声明",
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            WePrefs.putBool(SettingsUiLogic.WELCOME_ACK_PREF_KEY, true)
                            acknowledged = true
                        }
                    }

                    if (stackButtons) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassButton(
                                text = "同意并授权使用",
                                onClick = onAuthorize,
                                enabled = agreed,
                                style = LiquidButtonStyle.PRIMARY,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            LiquidGlassButton(
                                text = "暂不同意",
                                onClick = onDismissForSession,
                                style = LiquidButtonStyle.SECONDARY,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassButton(
                                text = "暂不同意",
                                onClick = onDismissForSession,
                                style = LiquidButtonStyle.SECONDARY,
                                modifier = Modifier.weight(1f),
                            )
                            LiquidGlassButton(
                                text = "同意并继续",
                                onClick = onAuthorize,
                                enabled = agreed,
                                style = LiquidButtonStyle.PRIMARY,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
