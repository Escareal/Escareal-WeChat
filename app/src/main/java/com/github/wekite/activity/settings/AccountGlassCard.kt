package com.github.wekite.activity.settings

import android.app.Activity
import android.content.Intent
import android.os.Process
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.wekite.BuildConfig
import com.github.wekite.activity.MainActivity
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.features.items.notifications.NotificationsEvolved
import com.github.wekite.loader.target.InstanceControl
import com.github.wekite.loader.target.WeChatTargets
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AccountGlassCard() {
    val activity = LocalComponentActivity.current
    var generation by remember { mutableIntStateOf(0) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) generation++
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    var nickname by remember { mutableStateOf("") }
    var wxid by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(generation) {
        // Clear first: account switches must never display the previous account's cached data.
        nickname = ""; wxid = ""; avatar = null
        val profile = withContext(Dispatchers.IO) {
            val id = runCatching { WeApi.selfWxId }.getOrDefault("")
            if (id.isBlank()) Triple("", "", null) else {
                val values = runCatching { WeDatabaseApi.getSettingsSelfProfile() }.getOrDefault("" to "")
                Triple(values.first, values.second.ifBlank { id }, NotificationsEvolved.loadSettingsSelfAvatar())
            }
        }
        nickname = profile.first; wxid = profile.second; avatar = profile.third
    }
    LiquidGlassCard(Modifier.padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(62.dp).clip(RoundedCornerShape(21.dp))
                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                val image = avatar
                if (image != null && !image.isRecycled) Image(image.asImageBitmap(), "当前微信头像", Modifier.fillMaxSize())
                else Text("头像暂不可用", fontSize = 10.sp)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(nickname.ifBlank { "当前账号信息暂不可用" }, fontSize = 19.sp)
                Text(if (wxid.isBlank()) "等待微信账号接口就绪" else "微信号：$wxid", fontSize = 12.sp)
                Text(WeChatTargets.labelFor(Process.myUid() / 100000), fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        }
    }
}

@Composable
internal fun InstanceSelectionCard() {
    val activity = LocalComponentActivity.current
    var instances by remember { mutableStateOf(emptyList<InstanceControl.Instance>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("按 Android 用户隔离配置；选择后需自行重启对应微信。") }
    var currentEnabled by remember { mutableStateOf(com.github.wekite.loader.target.InstanceRuntime.enabled()) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) currentEnabled = com.github.wekite.loader.target.InstanceRuntime.enabled()
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }
    val result = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        busy = false
        if (it.resultCode == Activity.RESULT_OK) {
            instances = InstanceControl.parse(it.data?.getStringArrayListExtra(InstanceControl.RESULT).orEmpty())
            currentEnabled = com.github.wekite.loader.target.InstanceRuntime.enabled()
            message = if (instances.isEmpty()) "尚未发现微信实例。" else "安装确认与加载记录分别核对；更改后需自行重启对应微信。"
        } else message = "实例操作失败或超时，请刷新确认实际配置。需为模块应用授权 Root；分身用户下未安装设置 APK 时无法打开助手。"
    }
    fun request(user: Int? = null, enabled: Boolean = true) {
        if (busy) return
        busy = true
        val intent = Intent().setClassName(BuildConfig.APPLICATION_ID, MainActivity::class.java.name)
            .putExtra(InstanceControl.ACTION, if (user == null) "scan" else "set")
        if (user != null) intent.putExtra(InstanceControl.USER, user).putExtra(InstanceControl.ENABLED, enabled)
        try { result.launch(intent) } catch (_: Exception) {
            busy = false; message = "当前 Android 用户下无法打开模块助手；请核对分身用户安装范围。"
        }
    }
    LiquidGlassCard(Modifier.padding(top = 12.dp)) {
        SwitchPreference(title = "当前实例功能开关",
            summary = "仅当前 Android 用户；保留 + 菜单用于恢复，更改后需自行重启微信。",
            checked = currentEnabled, onCheckedChange = { value ->
                runCatching { com.github.wekite.loader.target.InstanceRuntime.setEnabled(value) }
                    .onSuccess { currentEnabled = value }
                    .onFailure { message = "当前实例配置写入失败；未更改功能开关。" }
            })
        Text("微信实例", Modifier.padding(start = 18.dp, top = 16.dp), fontSize = 16.sp)
        Text(message, Modifier.padding(horizontal = 18.dp, vertical = 10.dp), fontSize = 12.sp)
        for (instance in instances) {
            SwitchPreference(title = WeChatTargets.labelFor(instance.userId),
                summary = (if (instance.installedConfirmed) "系统已确认安装" else "仅发现用户数据，安装待确认") +
                    (if (instance.loaded) " · 已核对当前进程的菜单初始化记录" else " · 当前加载未确认"),
                checked = instance.enabled, enabled = !busy,
                onCheckedChange = { request(instance.userId, it) })
        }
        TextButton(text = if (busy) "处理中…" else "检测主微信与分身", onClick = { request() })
    }
}
