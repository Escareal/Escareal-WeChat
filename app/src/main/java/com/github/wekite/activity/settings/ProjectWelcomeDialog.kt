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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Check
import com.github.wekite.BuildConfig
import com.github.wekite.R
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.LiquidButtonStyle
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassButton
import com.github.wekite.ui.content.liquid.LiquidGlassModal
import com.github.wekite.ui.content.liquid.LiquidType
import com.github.wekite.ui.content.liquid.LocalLiquidPalette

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

private const val WELCOME_READ_COUNTDOWN_SECONDS = 10

/**
 * First-entry open-source authorization & announcement modal built on LiquidGlassModal.
 * Enforces a 10-second reading countdown and exits the screen if declined.
 */
@Composable
internal fun ProjectWelcomeDialog(
    onDecline: () -> Unit,
) {
    var acknowledged by rememberSaveable {
        mutableStateOf(WePrefs.getBoolOrFalse(SettingsUiLogic.WELCOME_ACK_PREF_KEY))
    }

    if (!SettingsUiLogic.shouldShowWelcomeDialog(acknowledged, dismissedForSession = false)) return

    val context = LocalContext.current
    val palette = LocalLiquidPalette.current
    val stackButtons = SettingsUiLogic.shouldStackDialogButtons(LocalDensity.current.fontScale)
    var copiedGroup by remember { mutableStateOf(false) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var remainingSeconds by rememberSaveable { mutableIntStateOf(WELCOME_READ_COUNTDOWN_SECONDS) }

    LaunchedEffect(Unit) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
        }
    }

    val canAuthorize = remainingSeconds == 0 && agreed

    LiquidGlassModal(
        show = true,
        title = "Escareal WeChat",
        subtitle = if (remainingSeconds > 0) {
            "请先完整阅读开源公告（剩余 ${remainingSeconds}s）并确认授权"
        } else {
            "请确认勾选授权协议后再继续使用"
        },
        dismissOnClickOutside = false,
        dismissOnBackPress = false,
        onDismissRequest = {},
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LiquidGlassBadge(
                    text = "使用授权 · 公告",
                    accent = palette.accent,
                    dark = palette.isDark,
                    showDot = true,
                )
                LiquidGlassBadge(
                    text = "v${BuildConfig.VERSION_NAME}",
                    accent = palette.textSecondary,
                    dark = palette.isDark,
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accentSoft)
                    .border(0.9.dp, palette.recessedBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.escareal_glass_mark),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ANNOUNCEMENT_ITEMS.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.recessedWell)
                        .border(0.7.dp, palette.recessedBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = item.index,
                        style = LiquidType.caption,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = LiquidType.rowTitle,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                        )
                        Text(
                            text = item.body,
                            style = LiquidType.rowBody,
                            fontSize = 12.sp,
                            lineHeight = 17.5.sp,
                            color = palette.textSecondary,
                        )
                    }
                }
            }

            // QQ Group copy bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accentSoft)
                    .border(0.9.dp, palette.accent.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) {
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
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "官方交流 QQ 群",
                        style = LiquidType.caption,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = FeatureUiMetadata.OFFICIAL_QQ_GROUP,
                        style = LiquidType.rowTitle.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                    )
                }
                LiquidGlassBadge(
                    text = if (copiedGroup) "已复制" else "点击复制",
                    accent = palette.accent,
                    dark = palette.isDark,
                )
            }
        }

        // Consent checkbox
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (agreed) palette.accentSoft else palette.recessedWell)
                .border(
                    width = 1.dp,
                    color = if (agreed) palette.accent.copy(alpha = 0.50f) else palette.recessedBorder,
                    shape = RoundedCornerShape(14.dp),
                )
                .toggleable(
                    value = agreed,
                    role = Role.Checkbox,
                    onValueChange = { agreed = it },
                )
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clearAndSetSemantics {}
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (agreed) palette.accentSolid else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (agreed) palette.accentSolid else palette.textTertiary,
                        shape = RoundedCornerShape(6.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (agreed) {
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = palette.onAccent,
                    )
                }
            }
            Text(
                text = "我已阅读并同意以上开源协议、隐私说明与免责声明",
                style = LiquidType.caption,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        val onAuthorize: () -> Unit = {
            when {
                remainingSeconds > 0 -> {
                    Toast.makeText(context, "请先阅读公告，剩余 ${remainingSeconds} 秒", Toast.LENGTH_SHORT).show()
                }
                !agreed -> {
                    Toast.makeText(context, "请先勾选同意以上开源协议与免责声明", Toast.LENGTH_SHORT).show()
                }
                else -> {
                    WePrefs.putBool(SettingsUiLogic.WELCOME_ACK_PREF_KEY, true)
                    acknowledged = true
                }
            }
        }

        val handleDecline: () -> Unit = {
            Toast.makeText(context, "未同意使用协议，已退出设置", Toast.LENGTH_SHORT).show()
            onDecline()
        }

        val agreeLabel = if (remainingSeconds > 0) {
            if (stackButtons) "同意并授权使用 (${remainingSeconds}s)" else "同意 (${remainingSeconds}s)"
        } else {
            if (stackButtons) "同意并授权使用" else "同意并继续"
        }

        if (stackButtons) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassButton(
                    text = agreeLabel,
                    onClick = onAuthorize,
                    enabled = canAuthorize,
                    style = LiquidButtonStyle.PRIMARY,
                    modifier = Modifier.fillMaxWidth(),
                )
                LiquidGlassButton(
                    text = "暂不同意并退出",
                    onClick = handleDecline,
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
                    onClick = handleDecline,
                    style = LiquidButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassButton(
                    text = agreeLabel,
                    onClick = onAuthorize,
                    enabled = canAuthorize,
                    style = LiquidButtonStyle.PRIMARY,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
