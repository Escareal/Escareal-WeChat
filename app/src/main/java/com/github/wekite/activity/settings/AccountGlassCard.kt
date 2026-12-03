package com.github.wekite.activity.settings

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Process
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Account_circle
import com.composables.icons.materialsymbols.outlined.Devices
import com.github.wekite.BuildConfig
import com.github.wekite.activity.MainActivity
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.features.items.notifications.NotificationsEvolved
import com.github.wekite.loader.target.InstanceControl
import com.github.wekite.loader.target.InstanceRuntime
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.ThemeSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class LocalAccountSnapshot(
    val hasActiveAccount: Boolean = false,
    val nickname: String = "",
    val customAlias: String = "",
    val avatar: Bitmap? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountGlassCard() {
    val activity = LocalComponentActivity.current
    val instanceState = LocalInstanceEnabledState.current
    val currentEnabled = instanceState.enabled
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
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
        // Clear first: account switches must never display the previous account's cached data.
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
                // Re-verify active account identity before committing snapshot to prevent mixed data.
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

    val avatarShape = RoundedCornerShape(18.dp)
    val userLabel = remember { WeChatTargets.labelFor(Process.myUid() / 100000) }
    val handleText = SettingsUiLogic.formatAccountHandle(
        customAlias = snapshot.customAlias,
        hasActiveAccount = snapshot.hasActiveAccount,
    )

    LiquidGlassCard(Modifier.padding(top = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(avatarShape)
                    .background(scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f))
                    .border(
                        width = 1.dp,
                        color = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f),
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
                        modifier = Modifier.size(32.dp),
                        tint = scheme.primary.copy(alpha = 0.85f),
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = snapshot.nickname.ifBlank { "当前账号信息暂不可用" },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = handleText,
                    fontSize = 13.sp,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StatusPillBadge(
                        text = userLabel,
                        accent = scheme.primary,
                        dark = dark,
                    )
                    StatusPillBadge(
                        text = if (currentEnabled) "模块开关：已启用" else "模块开关：已停用",
                        accent = if (currentEnabled) scheme.primary else scheme.onSurfaceVariantSummary,
                        dark = dark,
                        showDot = true,
                    )
                    StatusPillBadge(
                        text = if (InstanceRuntime.isCurrentProcessInjected()) {
                            val loader = InstanceRuntime.currentLoaderName()
                            if (loader.isNotBlank() && loader != "unknown") "当前进程已注入 · $loader" else "当前进程已注入"
                        } else {
                            "当前进程未检测到注入"
                        },
                        accent = if (InstanceRuntime.isCurrentProcessInjected()) {
                            if (dark) Color(0xFF4ADE80) else Color(0xFF15803D)
                        } else {
                            if (dark) Color(0xFFFFB74D) else Color(0xFFB45309)
                        },
                        dark = dark,
                        showDot = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPillBadge(
    text: String,
    accent: Color,
    dark: Boolean,
    showDot: Boolean = false,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = if (dark) 0.20f else 0.12f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun InstanceSelectionCard() {
    val instanceState = LocalInstanceEnabledState.current
    val currentEnabled = instanceState.enabled
    val currentUserId = remember { Process.myUid() / 100000 }
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    var instances by remember { mutableStateOf(emptyList<InstanceControl.Instance>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("按 Android 用户隔离配置；选择后需自行重启对应微信。") }

    fun reconcileLocalTruth(source: List<InstanceControl.Instance> = instances) {
        val actualEnabled = instanceState.refresh()
        instances = SettingsUiLogic.syncCurrentUserEntry(
            entries = source,
            currentUserId = currentUserId,
            userIdOf = { it.userId },
            update = { it.copy(enabled = actualEnabled) },
        )
    }

    val result = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        busy = false
        if (it.resultCode == Activity.RESULT_OK) {
            val parsed = InstanceControl.parse(it.data?.getStringArrayListExtra(InstanceControl.RESULT).orEmpty())
            reconcileLocalTruth(parsed)
            message = if (parsed.isEmpty()) "尚未发现微信实例。" else "安装确认与加载记录分别核对；更改后需自行重启对应微信。"
        } else {
            reconcileLocalTruth()
            message = "实例操作失败或超时，已刷新当前实例状态，请再次检测确认。需为模块应用授权 Root；分身用户下未安装设置 APK 时无法打开助手。"
        }
    }

    fun request(user: Int? = null, enabled: Boolean = true) {
        if (busy) return
        busy = true
        val intent = Intent().setClassName(BuildConfig.APPLICATION_ID, MainActivity::class.java.name)
            .putExtra(InstanceControl.ACTION, if (user == null) "scan" else "set")
        if (user != null) intent.putExtra(InstanceControl.USER, user).putExtra(InstanceControl.ENABLED, enabled)
        try {
            result.launch(intent)
        } catch (_: Exception) {
            busy = false
            reconcileLocalTruth()
            message = "当前 Android 用户下无法打开模块助手；请核对分身用户安装范围。"
        }
    }

    LiquidGlassCard(Modifier.padding(top = 12.dp)) {
        SwitchPreference(
            title = "当前实例功能开关",
            summary = "仅作用于当前 Android 用户；保留 + 菜单用于恢复，更改后需自行重启微信。",
            checked = currentEnabled,
            onCheckedChange = { value ->
                runCatching { InstanceRuntime.setEnabled(value) }
                    .onSuccess {
                        instanceState.setLocal(value)
                        instances = SettingsUiLogic.syncCurrentUserEntry(
                            entries = instances,
                            currentUserId = currentUserId,
                            userIdOf = { it.userId },
                            update = { it.copy(enabled = value) },
                        )
                    }
                    .onFailure {
                        reconcileLocalTruth()
                        message = "当前实例配置写入失败，已重新读取实际状态。"
                    }
            },
        )

        GlassDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = MaterialSymbols.Outlined.Devices,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = scheme.primary,
            )
            Text(
                text = "跨用户微信实例",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onBackground,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFF0E2A47).copy(alpha = 0.04f),
                )
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = message,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = scheme.onSurfaceVariantSummary,
            )
        }

        if (instances.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            instances.forEachIndexed { index, instance ->
                val installStatus = if (instance.installedConfirmed) {
                    "已安装（User ${instance.userId}）"
                } else {
                    "仅发现数据目录，安装待确认（User ${instance.userId}）"
                }
                val enableStatus = if (instance.enabled) "已启用（独立配置）" else "已停用（独立配置）"
                val injectStatus = when {
                    instance.loaded && instance.menuReady -> {
                        val suffix = instance.loaderName.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        "已实际注入（入口就绪$suffix）"
                    }
                    instance.loaded -> {
                        val suffix = instance.loaderName.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        "已检测到注入，入口尚未就绪$suffix"
                    }
                    instance.running -> "运行中，注入状态未确认（可能未在框架作用域勾选该用户）"
                    else -> "进程未运行（请先打开该微信后再检测）"
                }

                SwitchPreference(
                    title = WeChatTargets.labelFor(instance.userId),
                    summary = "安装状态：$installStatus\n模块开关：$enableStatus\n实际注入：$injectStatus",
                    checked = instance.enabled,
                    enabled = !busy,
                    onCheckedChange = { request(instance.userId, it) },
                )
                if (index < instances.lastIndex) {
                    GlassDivider()
                }
            }

            val uninjectedSecondary = instances.firstOrNull {
                WeChatTargets.isSecondaryUser(it.userId) && it.installedConfirmed && !it.loaded
            }
            if (uninjectedSecondary != null) {
                val targetTitle = if (WeChatTargets.isColorOsCloneUser(uninjectedSecondary.userId)) {
                    "ColorOS 分身微信（User ${uninjectedSecondary.userId}）"
                } else {
                    "多用户微信（User ${uninjectedSecondary.userId}）"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (dark) Color(0xFFFFB74D).copy(alpha = 0.12f)
                            else Color(0xFFB45309).copy(alpha = 0.08f),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = buildString {
                            append("${targetTitle}尚未确认实际注入：\n")
                            if (!uninjectedSecondary.running) {
                                append("1. 先打开一次该微信并保持运行，再点击下方「检测主微信与分身」。\n")
                            }
                            append("2. 若运行中仍显示注入状态未确认，请打开 LSPosed / Vector 管理器 → 模块 → Escareal WeChat：\n")
                            append("   • 点击右上角「⋮」或用户筛选图标，开启「显示分身 / 多用户应用」（部分版本在管理器「设置」中开启多用户支持）。\n")
                            append("   • 在作用域列表中同时勾选主微信（User 0）与该用户微信（User ${uninjectedSecondary.userId}）。\n")
                            append("3. 强行停止并重启该微信后再次检测（本页仅展示真实进程核对结果，不会伪造注入状态）。")
                        },
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = if (dark) Color(0xFFFFD180) else Color(0xFF92400E),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            TextButton(
                text = if (busy) "正在检测实例…" else "检测主微信与分身",
                enabled = !busy,
                onClick = { request() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}
