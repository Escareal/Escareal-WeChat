package com.github.wekite.activity.settings

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.wekite.constants.PackageNames
import com.github.wekite.features.api.core.WeChatDatabaseGate
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.utils.RuntimeConfig
import com.github.wekite.utils.formatEpoch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private val contactIdPattern = Regex("[A-Za-z0-9_-]{1,64}")

@Composable
internal fun FriendStatusCard(context: Context) {
    LiquidGlassCard {
        Column(Modifier.padding(16.dp)) {
            val account = if (context.packageName == PackageNames.WECHAT) {
                runCatching { RuntimeConfig.loggedInWxId }.getOrNull().orEmpty()
            } else ""
            if (account.isEmpty()) {
                Text("请在对应的已登录微信内打开好友管理。")
                return@Column
            }
            val scope = rememberCoroutineScope()
            val historyKey = "friend_status_" + idDigest(account)
            val preferences = remember(account) { context.getSharedPreferences(historyKey, Context.MODE_PRIVATE) }
            var input by remember(account) { mutableStateOf("") }
            var busy by remember(account) { mutableStateOf(false) }
            var notice by remember(account) { mutableStateOf<String?>(null) }
            var revision by remember(account) { mutableStateOf(0) }
            val id = input.trim()
            val validId = contactIdPattern.matches(id) && id != account
            val contactKey = remember(id, validId) { if (validId) idDigest(id) else "" }
            val history = remember(preferences, contactKey, revision) {
                if (validId) preferences.getString("history_" + contactKey, null)?.lines().orEmpty()
                else emptyList()
            }
            val marked = remember(preferences, contactKey, revision) {
                validId && preferences.getBoolean("marked_" + contactKey, false)
            }

            Text("核对本机通讯录记录。结果无法证明对方是否删除、拉黑或仍将你列为好友。")
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it.take(64)
                    notice = null
                },
                label = { Text("微信号") },
                singleLine = true,
                enabled = !busy,
            )
            TextButton(
                enabled = validId && !busy,
                onClick = {
                    if (!WeChatDatabaseGate.isAllowed) {
                        notice = "请先在隐私与性能中授权当前微信读取本地数据库。"
                        return@TextButton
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
                                preferences.edit().putString("history_" + contactKey, (listOf(entry) + history.take(9)).joinToString("\n")).apply()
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
            ) { Text(if (busy) "正在核对…" else "核对本机记录") }
            TextButton(
                enabled = validId && !busy && (marked || preferences.all.size < 200),
                onClick = {
                    val editor = preferences.edit()
                    if (marked) editor.remove("marked_" + contactKey)
                    else editor.putBoolean("marked_" + contactKey, true)
                    editor.apply()
                    revision++
                },
            ) { Text(if (marked) "取消手动标记" else "手动标记待核实") }
            notice?.let { Text(it) }
            history.forEach { Text(it) }
            if (history.isNotEmpty()) {
                TextButton(enabled = !busy, onClick = {
                    preferences.edit().remove("history_" + contactKey).apply()
                    revision++
                }) { Text("清除这位联系人的本机记录") }
            }
        }
    }
}

private fun idDigest(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
