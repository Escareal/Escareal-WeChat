package com.github.wekite.activity.settings

import android.graphics.Bitmap
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Account_circle
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.features.items.notifications.NotificationsEvolved
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.GlassTier
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.LiquidGlassSwitch
import com.github.wekite.ui.content.liquid.LiquidType
import com.github.wekite.ui.content.liquid.LocalLiquidPalette
import com.github.wekite.utils.android.showToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LocalAccountSnapshot(
    val hasActiveAccount: Boolean = false,
    val nickname: String = "",
    val customAlias: String = "",
    val avatar: Bitmap? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountGlassCard(
    showInstanceToggle: Boolean = true,
) {
    val activity = LocalComponentActivity.current
    val instanceState = LocalInstanceEnabledState.current
    val currentEnabled = instanceState.enabled
    val palette = LocalLiquidPalette.current
    var generation by remember { mutableIntStateOf(0) }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) generation++
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    var snapshot by remember { mutableStateOf(LocalAccountSnapshot()) }

    LaunchedEffect(generation) {
        snapshot = LocalAccountSnapshot()
        val loaded = withContext(Dispatchers.IO) {
            val capturedId = runCatching { WeApi.selfWxId }.getOrDefault("")
            if (capturedId.isBlank()) {
                LocalAccountSnapshot()
            } else {
                val values = runCatching { WeDatabaseApi.getSettingsSelfProfile() }.getOrDefault("" to "")
                val loadedAvatar = try {
                    NotificationsEvolved.loadSettingsSelfAvatar(expectedWxId = capturedId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                val currentId = runCatching { WeApi.selfWxId }.getOrDefault("")
                if (currentId != capturedId) {
                    LocalAccountSnapshot()
                } else {
                    LocalAccountSnapshot(
                        hasActiveAccount = true,
                        nickname = values.first,
                        customAlias = values.second,
                        avatar = loadedAvatar,
                    )
                }
            }
        }
        snapshot = loaded
    }

    val avatarShape = RoundedCornerShape(16.dp)
    val userLabel = remember { WeChatTargets.labelFor(Process.myUid() / 100000) }
    val handleText = SettingsUiLogic.formatAccountHandle(
        customAlias = snapshot.customAlias,
        hasActiveAccount = snapshot.hasActiveAccount,
    )
    val injected = remember(generation) { InstanceRuntime.isCurrentProcessInjected() }
    val loaderName = remember(generation) { InstanceRuntime.currentLoaderName() }

    LiquidGlassCard(tier = GlassTier.SHEET) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Pure black/white 1dp outline per better-ui image outline discipline
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(avatarShape)
                    .background(palette.accentSoft)
                    .border(
                        width = 1.dp,
                        color = if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                        shape = avatarShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val image = snapshot.avatar
                if (image != null && !image.isRecycled) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = "当前微信头像",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Account_circle,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = palette.accent,
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = snapshot.nickname.ifBlank { "当前微信实例" },
                    style = LiquidType.cardTitle,
                    fontSize = 18.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = handleText,
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LiquidGlassBadge(
                        text = userLabel,
                        accent = palette.accent,
                        dark = palette.isDark,
                    )
                    LiquidGlassBadge(
                        text = if (injected) {
                            if (loaderName.isNotBlank() && loaderName != "unknown") "已注入 · $loaderName" else "已注入"
                        } else {
                            "未检测到注入"
                        },
                        accent = if (injected) palette.success else palette.warning,
                        dark = palette.isDark,
                        showDot = true,
                    )
                }
            }
        }

        if (showInstanceToggle) {
            GlassDivider(horizontalPadding = 16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "当前实例总开关",
                        style = LiquidType.rowTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = if (currentEnabled) "功能已启用 · 改动后重启微信生效" else "功能已停用 · 仅保留设置入口",
                        style = LiquidType.caption,
                        color = palette.textSecondary,
                    )
                }
                LiquidGlassSwitch(
                    checked = currentEnabled,
                    contentDescription = "当前实例总开关",
                    onCheckedChange = { value ->
                        runCatching { InstanceRuntime.setEnabled(value) }
                            .onSuccess {
                                instanceState.setLocal(value)
                                showToast(activity, if (value) "已启用当前微信实例，重启微信生效" else "已停用当前微信实例，重启微信生效")
                            }
                            .onFailure {
                                instanceState.refresh()
                                showToast(activity, "实例状态写入失败，已刷新真实状态")
                            }
                    },
                )
            }
        }
    }
}
