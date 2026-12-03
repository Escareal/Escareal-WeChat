package com.github.wekite.activity.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.wekite.constants.PackageNames
import com.github.wekite.features.api.core.WeChatDatabaseGate
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.RuntimeConfig
import com.github.wekite.utils.formatEpoch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.security.MessageDigest

@Composable
internal fun FriendStatusCard(context: Context) {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme

    LiquidGlassCard(Modifier.padding(top = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val account = if (context.packageName == PackageNames.WECHAT) {
                runCatching { RuntimeConfig.loggedInWxId }.getOrNull().orEmpty()
            } else ""
            if (account.isEmpty()) {
                Text(
                    text = "请在对应的已登录微信内打开好友管理。",
                    fontSize = 14.sp,
                    color = scheme.onSurfaceVariantSummary,
                )
                return@Column
            }
            val scope = rememberCoroutineScope()
            val historyKey = "friend_status_" + idDigest(account)
            val preferences = remember(account) { context.getSharedPreferences(historyKey, Context.MODE_PRIVATE) }
            var input by remember(account) { mutableStateOf("") }
            var busy by remember(account) { mutableStateOf(false) }
            var notice by remember(account) { mutableStateOf<String?>(null) }
            var revision by remember(account) { mutableIntStateOf(0) }
            val id = input.trim()
            val validation = SettingsUiLogic.validateFriendContactInput(input, account)
            val validId = validation == SettingsUiLogic.FriendInputValidation.VALID
            val showInputError = validation == SettingsUiLogic.FriendInputValidation.SELF_ACCOUNT ||
                validation == SettingsUiLogic.FriendInputValidation.INVALID_FORMAT
            val contactKey = remember(id, validId) { if (validId) idDigest(id) else "" }
            val history = remember(preferences, contactKey, revision) {
                if (validId) preferences.getString("history_" + contactKey, null)?.lines().orEmpty()
                else emptyList()
            }
            val marked = remember(preferences, contactKey, revision) {
                validId && preferences.getBoolean("marked_" + contactKey, false)
            }

            Text(
                text = "核对本机通讯录记录。结果无法证明对方是否删除、拉黑或仍将你列为好友。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = scheme.onSurfaceVariantSummary,
            )
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it.take(64)
                    notice = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("微信号") },
                placeholder = { Text("例如：wxid_example") },
                isError = showInputError,
                supportingText = {
                    Text(
                        text = SettingsUiLogic.friendInputHelperText(validation),
                        fontSize = 12.sp,
                    )
                },
                singleLine = true,
                enabled = !busy,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiuixTextButton(
                    text = if (busy) "正在核对…" else "核对本机记录",
                    enabled = validId && !busy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        if (!WeChatDatabaseGate.isAllowed) {
                            notice = "请先在数据访问保护中授权当前微信读取本地数据库。"
                            return@MiuixTextButton
                        }
                        scope.launch {
                            busy = true
                            try {
                                val local = withContext(Dispatchers.IO) {
                                    val query = """
                                        SELECT 1 FROM rcontact
                                        WHERE (username = ? OR alias = ?)
                                        AND encryptUsername != '' AND verifyFlag = 0
                                        AND (type & 1) != 0 AND (type & 8) = 0 AND (type & 32) = 0
                                        AND username NOT LIKE '%@chatroom' LIMIT 1
                                    """.trimIndent()
                                    WeDatabaseApi.rawQuery(query, arrayOf(id, id)).use { cursor ->
                                        check(cursor.columnCount == 1) { "Local query not available" }
                                        cursor.moveToFirst()
                                    }
                                }
                                if (RuntimeConfig.loggedInWxId != account) return@launch
                                val label = if (local) "本机通讯录有记录" else "本机通讯录未找到符合条件的记录"
                                val entry = formatEpoch(System.currentTimeMillis(), true) + " · " + label
                                if (history.isNotEmpty() || preferences.all.size < 200) {
                                    preferences.edit()
                                        .putString("history_" + contactKey, (listOf(entry) + history.take(9)).joinToString("\n"))
                                        .apply()
                                    revision++
                                }
                                notice = label
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                notice = "暂时无法读取本机通讯录，请稍后再试。"
                            } finally {
                                busy = false
                            }
                        }
                    },
                )
                MiuixTextButton(
                    text = if (marked) "取消标记" else "标记待核实",
                    enabled = validId && !busy && (marked || preferences.all.size < 200),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val editor = preferences.edit()
                        if (marked) editor.remove("marked_" + contactKey)
                        else editor.putBoolean("marked_" + contactKey, true)
                        editor.apply()
                        revision++
                    },
                )
            }
            notice?.let { tip ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFF0E2A47).copy(alpha = 0.05f),
                        )
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = tip,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onBackground,
                    )
                }
            }
            if (history.isNotEmpty()) {
                GlassDivider(horizontalPadding = 0.dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "最近核对记录",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    history.forEach { record ->
                        Text(
                            text = record,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        preferences.edit().remove("history_" + contactKey).apply()
                        revision++
                    },
                ) { Text("清除这位联系人的本机记录") }
            }
        }
    }
}

private fun idDigest(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
