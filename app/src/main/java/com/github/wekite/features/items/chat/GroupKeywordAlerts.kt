package com.github.wekite.features.items.chat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.content.ContentValues
import android.content.Context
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
import com.github.wekite.features.api.core.WeApi
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.formatEpoch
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

    data class Rule(val text: String, val mode: String, val important: Boolean, val expression: Regex?)

    fun parse(lines: Set<String>): Map<String, List<Rule>> =
        lines.asSequence().take(MAX_RULES).mapNotNull { line ->
            val parts = line.split('\t', limit = 3)
            if (parts.size != 3 || !validRoom(parts[0]) || parts[2].length !in 1..64 ||
                parts[2].any(Char::isISOControl)) return@mapNotNull null
            val important = parts[1].startsWith("重要")
            val mode = parts[1].removePrefix("重要")
            if (mode !in setOf("包含", "完全", "正则")) return@mapNotNull null
            val expression = if (mode == "正则") safeExpression(parts[2]) ?: return@mapNotNull null else null
            parts[0] to Rule(parts[2], mode, important, expression)
        }.groupBy({ it.first }, { it.second })

    private fun safeExpression(value: String): Regex? {
        // This subset has no groups, alternation, escapes or nested repeats.
        if (value.any { it in "(){}|\\&" } || value.count { it in "*+?" } > 1) return null
        return runCatching { Regex(value, RegexOption.IGNORE_CASE) }.getOrNull()
    }

    fun matches(rules: List<Rule>, raw: String, onlyImportant: Boolean = false): Boolean {
        val text = raw.substringAfter(":\n").take(4096).trim()
        return rules.any { rule ->
            if (onlyImportant && !rule.important) return@any false
            when (rule.mode) {
                "完全" -> text.equals(rule.text, ignoreCase = true)
                "正则" -> text.length <= 1024 && rule.expression?.matches(text) == true
                else -> text.contains(rule.text, ignoreCase = true)
            }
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
    private var globalMute by prefOption("group_keyword_global_mute", false)
    private var mutedRooms by prefOption("group_keyword_muted_rooms", emptySet<String>())
    @Volatile private var rules = emptyMap<String, List<GroupKeywordRules.Rule>>()
    @Volatile private var quiet = false
    @Volatile private var quietRooms = emptySet<String>()
    private var keepHistory by prefOption("group_keyword_keep_history", false)
    private var systemNotification by prefOption("group_keyword_system_notification", false)
    @Volatile private var recordMatches = false
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val recentlySeen = LinkedHashSet<Pair<String, Long>>()
    private var lastAlert = -3_000L

    override fun onEnable() {
        rules = GroupKeywordRules.parse(storedRules)
        recordMatches = keepHistory
        quiet = globalMute
        quietRooms = mutedRooms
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
        if (!GroupKeywordRules.matches(roomRules, text, onlyImportant = quiet || room in quietRooms)) return

        val notify = synchronized(recentlySeen) {
            if (!recentlySeen.add(room to messageId)) return
            if (recentlySeen.size > 256) recentlySeen.remove(recentlySeen.first())
            val now = SystemClock.elapsedRealtime()
            if (now - lastAlert < 3_000L) false else {
                lastAlert = now
                true
            }
        }
        if (notify || recordMatches) handler.post {
            if (!isEnabled) return@post
            if (recordMatches) saveMatch(room)
            if (notify) {
                showToast("群聊命中关键词")
                if (systemNotification) runCatching { notifySystem(room) }
            }
        }
    }

    private fun notifySystem(room: String) {
        val context = HostInfo.application
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val channelId = "escareal_keyword_matches"
        if (manager.getNotificationChannel(channelId) == null) {
            manager.createNotificationChannel(NotificationChannel(channelId, "Escareal 群聊关键词", NotificationManager.IMPORTANCE_LOW))
        }
        val target = Intent().setClassName(context.packageName, "${context.packageName}.ui.chatting.ChattingUI")
            .putExtra("Chat_User", room)
        val action = PendingIntent.getActivity(context, 0, target, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify("escareal.keyword", 1, Notification.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("群聊命中关键词")
            .setContentText("点击打开对应会话")
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setContentIntent(action)
            .setAutoCancel(true)
            .build())
    }

    private fun historyStore() =
        HostInfo.application.getSharedPreferences("escareal_group_keyword_history", Context.MODE_PRIVATE)

    private fun matchHistory(): List<Pair<String, Long>> {
        val newest = System.currentTimeMillis()
        val oldest = newest - 7 * 24 * 60 * 60 * 1000L
        return historyStore().getString("matches", null).orEmpty().lineSequence().mapNotNull { entry ->
            val room = entry.substringBefore('\t')
            val time = entry.substringAfter('\t', "").toLongOrNull() ?: return@mapNotNull null
            if (time in oldest..newest && GroupKeywordRules.validRoom(room)) room to time else null
        }.take(100).toList()
    }

    private fun saveMatch(room: String) {
        val now = System.currentTimeMillis()
        val history = matchHistory()
        if (history.any { (oldRoom, time) -> oldRoom == room && now - time < 3_000 }) return
        val records = listOf(room to now) + history.take(99)
        historyStore().edit().putString("matches", records.joinToString("\n") { (id, time) -> "$id\t$time" }).apply()
    }

    override fun onClick(context: ComponentActivity) {
        showComposeDialog(context) {
            var input by remember { mutableStateOf(storedRules.sorted().joinToString("\n") { it.replace('\t', '｜') }) }
            var muteAll by remember { mutableStateOf(globalMute) }
            var saveHistory by remember { mutableStateOf(keepHistory) }
            var notifySystemInput by remember { mutableStateOf(systemNotification) }
            var history by remember { mutableStateOf(matchHistory()) }
            var showHistory by remember { mutableStateOf(false) }
            var roomMuteInput by remember { mutableStateOf(mutedRooms.sorted().joinToString("\n")) }
            var error by remember { mutableStateOf(false) }
            val room = WeCurrentConversationApi.value.takeIf(GroupKeywordRules::validRoom)
            AlertDialogContent(
                title = { Text("群聊关键词规则") },
                text = {
                    DefaultColumn {
                        Text("规则每行一条：群聊 ID｜包含、完全或正则｜关键词。在模式前加「重要」可穿透免打扰。")
                        Text("正则匹配整条消息，支持字符类及单个量词。")
                        TextButton({ muteAll = !muteAll }) { Text(if (muteAll) "全局免打扰：已启用" else "全局免打扰：已关闭") }
                        TextField(
                            value = roomMuteInput,
                            onValueChange = { if (it.length <= 7_000) { roomMuteInput = it; error = false } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("免打扰群聊 ID，每行一个") },
                        )
                        TextButton({ notifySystemInput = !notifySystemInput }) { Text(if (notifySystemInput) "系统通知：开" else "系统通知：关") }
                        Text("系统通知需要微信已获通知权限。通知不显示关键词或群名。")
                        TextButton({ saveHistory = !saveHistory }) { Text(if (saveHistory) "保存命中记录：开" else "保存命中记录：关") }
                        TextButton({ history = matchHistory(); showHistory = !showHistory }) {
                            Text(if (showHistory) "收起命中记录" else "查看最近七天命中记录")
                        }
                        if (showHistory) {
                            if (history.isEmpty()) Text("没有命中记录")
                            history.take(12).forEach { (roomId, time) ->
                                TextButton({
                                    runCatching { WeApi.openContact(context, roomId, WeApi.OpenContactDestination.CONVERSATION) }
                                    onDismiss()
                                }) { Text("${formatEpoch(time, true)} · $roomId") }
                            }
                            if (history.isNotEmpty()) TextButton({
                                historyStore().edit().remove("matches").apply()
                                history = emptyList()
                            }) { Text("清空命中记录") }
                        }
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
                        if (error) Text("规则或免打扰群聊格式有误，各最多 64 条，关键词最多 64 字符。")
                    }
                },
                dismissButton = { TextButton(onDismiss) { Text("取消") } },
                confirmButton = {
                    Button({
                        val lines = input.lineSequence().map(String::trim).filter(String::isNotEmpty)
                            .map { it.replace('｜', '\t') }.toSet()
                        val parsed = GroupKeywordRules.parse(lines)
                        val mutes = roomMuteInput.lineSequence().map(String::trim).filter(String::isNotEmpty).toSet()
                        error = lines.size != parsed.values.sumOf { it.size } ||
                            mutes.size > GroupKeywordRules.MAX_RULES || mutes.any { !GroupKeywordRules.validRoom(it) }
                        if (!error) {
                            storedRules = lines
                            rules = parsed
                            globalMute = muteAll
                            keepHistory = saveHistory
                            systemNotification = notifySystemInput
                            recordMatches = saveHistory
                            mutedRooms = mutes
                            quiet = muteAll
                            quietRooms = mutes
                            onDismiss()
                        }
                    }) { Text("保存") }
                },
            )
        }
    }
}
