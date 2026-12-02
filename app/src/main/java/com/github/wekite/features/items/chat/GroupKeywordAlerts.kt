package com.github.wekite.features.items.chat

import android.content.ContentValues
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.github.wekite.features.api.core.WeDatabaseListenerApi
import com.github.wekite.features.api.ui.WeCurrentConversationApi
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.Feature
import com.github.wekite.preferences.WePrefs.Companion.prefOption
import com.github.wekite.ui.content.AlertDialogContent
import com.github.wekite.ui.content.Button
import com.github.wekite.ui.content.DefaultColumn
import com.github.wekite.ui.content.TextButton
import com.github.wekite.ui.utils.showComposeDialog
import com.github.wekite.utils.android.showToast

internal object GroupKeywordRules {
    private val roomId = Regex("[A-Za-z0-9_-]{1,96}@chatroom")
    const val MAX_RULES = 64
    fun validRoom(value: String): Boolean = roomId.matches(value)

    fun parse(lines: Set<String>): Map<String, List<Pair<Boolean, String>>> =
        lines.asSequence().take(MAX_RULES).mapNotNull { line ->
            val parts = line.split('\t', limit = 3)
            if (parts.size != 3 || !validRoom(parts[0]) ||
                parts[1] !in setOf("包含", "完全") || parts[2].length !in 1..64 ||
                parts[2].any(Char::isISOControl)) return@mapNotNull null
            parts[0] to ((parts[1] == "完全") to parts[2])
        }.groupBy({ it.first }, { it.second })

    fun matches(rules: List<Pair<Boolean, String>>, raw: String): Boolean {
        val text = raw.substringAfter(":\n").take(4096).trim()
        return rules.any { (exact, keyword) ->
            if (exact) text.equals(keyword, ignoreCase = true)
            else text.contains(keyword, ignoreCase = true)
        }
    }
}

@Feature(
    name = "群聊关键词",
    categories = ["聊天"],
    description = "仅匹配已在本机收到的群聊文字。提醒不显示消息正文，不上传或保存聊天。",
)
object GroupKeywordAlerts : ClickableFeature(), WeDatabaseListenerApi.IInsertListener {
    private var storedRules by prefOption("group_keyword_alert_rules_v1", emptySet<String>())
    @Volatile private var rules = emptyMap<String, List<Pair<Boolean, String>>>()
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val recentlySeen = LinkedHashSet<Pair<String, Long>>()
    private var lastAlert = -3_000L

    override fun onEnable() {
        rules = GroupKeywordRules.parse(storedRules)
        WeDatabaseListenerApi.removeListener(this)
        WeDatabaseListenerApi.addListener(this)
    }

    override fun onDisable() {
        WeDatabaseListenerApi.removeListener(this)
        synchronized(recentlySeen) {
            recentlySeen.clear()
            lastAlert = -3_000L
        }
    }

    override fun onInsert(table: String, values: ContentValues) {
        if (!isEnabled || table != "message" || values.getAsInteger("type") != 1 ||
            values.getAsInteger("isSend") != 0) return
        val room = values.getAsString("talker") ?: return
        val roomRules = rules[room] ?: return
        val messageId = values.getAsLong("msgSvrId")?.takeIf { it > 0 }
            ?: values.getAsLong("msgId")?.takeIf { it > 0 } ?: return
        val text = values.getAsString("content") ?: return
        if (!GroupKeywordRules.matches(roomRules, text)) return

        synchronized(recentlySeen) {
            if (!recentlySeen.add(room to messageId)) return
            if (recentlySeen.size > 256) recentlySeen.remove(recentlySeen.first())
            val now = SystemClock.elapsedRealtime()
            if (now - lastAlert < 3_000L) return
            lastAlert = now
        }
        handler.post { if (isEnabled) showToast("群聊命中关键词") }
    }

    override fun onClick(context: ComponentActivity) {
        showComposeDialog(context) {
            var input by remember { mutableStateOf(storedRules.sorted().joinToString("\n") { it.replace('\t', '｜') }) }
            var error by remember { mutableStateOf(false) }
            val room = WeCurrentConversationApi.value.takeIf(GroupKeywordRules::validRoom)
            AlertDialogContent(
                title = { Text("群聊关键词规则") },
                text = {
                    DefaultColumn {
                        Text("每行一条：群聊 ID｜包含｜关键词，或群聊 ID｜完全｜关键词。当前版本仅提供本机简短提醒。")
                        if (room != null) TextButton({
                            input = input.trimEnd().let { if (it.isEmpty()) "" else "$it\n" } + "$room｜包含｜"
                        }) { Text("添加当前群聊") }
                        TextField(
                            value = input,
                            onValueChange = { if (it.length <= 12_000) { input = it; error = false } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("群聊规则") },
                            isError = error,
                        )
                        if (error) Text("规则格式有误，最多 64 条，每个关键词最多 64 字符。")
                    }
                },
                dismissButton = { TextButton(onDismiss) { Text("取消") } },
                confirmButton = {
                    Button({
                        val lines = input.lineSequence().map(String::trim).filter(String::isNotEmpty)
                            .map { it.replace('｜', '\t') }.toSet()
                        val parsed = GroupKeywordRules.parse(lines)
                        error = lines.size != parsed.values.sumOf { it.size }
                        if (!error) {
                            storedRules = lines
                            rules = parsed
                            onDismiss()
                        }
                    }) { Text("保存") }
                },
            )
        }
    }
}
