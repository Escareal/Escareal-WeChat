package com.github.wekite.activity.settings

import android.graphics.Bitmap
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Account_circle
import com.composables.icons.materialsymbols.outlined.Power_settings_new
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.features.items.notifications.NotificationsEvolved
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.ui.ios26.Ios26GroupedCard
import com.github.wekite.ui.ios26.Ios26HairlineDivider
import com.github.wekite.ui.ios26.Ios26SwitchRow
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Palette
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

/**
 * Apple iOS 26 Settings Profile / Active WeChat Instance InsetGrouped Card.
 * Mirrors the top Apple Account card in iOS 26 Settings: circular 58dp avatar,
 * crisp 20sp SemiBold display name, footnote handle + live injection status,
 * and a native iOS 26 master instance switch row.
 */
@Composable
internal fun AccountGlassCard(
    showInstanceToggle: Boolean = true,
) {
    val activity = LocalComponentActivity.current
    val instanceState = LocalInstanceEnabledState.current
    val currentEnabled = instanceState.enabled
    val iosPalette = LocalIos26Palette.current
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

    val userLabel = remember { WeChatTargets.labelFor(Process.myUid() / 100000) }
    val handleText = SettingsUiLogic.formatAccountHandle(
        customAlias = snapshot.customAlias,
        hasActiveAccount = snapshot.hasActiveAccount,
    )
    val injected = remember(generation) { InstanceRuntime.isCurrentProcessInjected() }
    val loaderName = remember(generation) { InstanceRuntime.currentLoaderName() }
    val statusLine = buildString {
        append(userLabel)
        append(" · ")
        append(
            if (injected) {
                if (loaderName.isNotBlank() && loaderName != "unknown") "已注入 ($loaderName)" else "已注入"
            } else {
                "未检测到注入"
            },
        )
    }

    Ios26GroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(iosPalette.fillTertiary),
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
                        modifier = Modifier.size(34.dp),
                        tint = iosPalette.accent,
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = snapshot.nickname.ifBlank { "当前微信实例" },
                    style = Ios26Typography.title3Emphasized,
                    color = iosPalette.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = handleText,
                    style = Ios26Typography.footnote,
                    color = iosPalette.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusLine,
                    style = Ios26Typography.footnote,
                    color = if (injected) iosPalette.green else iosPalette.orange,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (showInstanceToggle) {
            Ios26HairlineDivider(startInset = 16.dp)
            Ios26SwitchRow(
                title = "当前实例总开关",
                subtitle = if (currentEnabled) "功能已启用 · 改动后重启微信生效" else "功能已停用 · 仅保留设置入口",
                icon = MaterialSymbols.Outlined.Power_settings_new,
                iconBg = if (currentEnabled) iosPalette.green else iosPalette.orange,
                checked = currentEnabled,
                onCheckedChange = { value ->
                    runCatching { InstanceRuntime.setEnabled(value) }
                        .onSuccess {
                            instanceState.setLocal(value)
                            showToast(
                                activity,
                                if (value) "已启用当前微信实例，重启微信生效" else "已停用当前微信实例，重启微信生效",
                            )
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
