package com.github.wekite.features.items.chat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import com.github.wekite.features.api.core.WeApi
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
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.formatEpoch
import java.util.Calendar

internal object GroupKeywordRules {
    private val roomId = Regex("[A-Za-z0-9_-]{1,96}@chatroom")
    private val quoteTypeTag = Regex("<type>\\s*57\\s*</type>")
    private val xmlTitleTag = Regex("<title>([\\s\\S]{1,4096}?)</title>")
    private val referMsgBlock = Regex("<refermsg>[\\s\\S]*?</refermsg>")
    private val cdataBlock = Regex("^\\s*<!\\[CDATA\\[([\\s\\S]*?)]]>\\s*$")
    private val quietHoursPattern = Regex("^([0-9]{1,2})\\s*[-~～]\\s*([0-9]{1,2})$")
    const val MAX_RULES = 64
    const val MAX_RAW_CONTENT_LENGTH = 32_768
    const val MSG_TYPE_TEXT = 1
    const val MSG_TYPE_APP = 49

    fun validRoom(value: String): Boolean = roomId.matches(value)

    data class Rule(val text: String, val mode: String, val important: Boolean, val expression: Regex?)
    data class QuietHours(val startHour: Int, val endHour: Int)

    fun parseQuietHours(raw: String): QuietHours? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val match = quietHoursPattern.matchEntire(trimmed) ?: return null
        val start = match.groupValues[1].toIntOrNull() ?: return null
        val end = match.groupValues[2].toIntOrNull() ?: return null
        if (start !in 0..23 || end !in 0..23 || start == end) return null
        return QuietHours(start, end)
    }

    fun isInQuietHours(hourOfDay: Int, quietHours: QuietHours?): Boolean {
        if (quietHours == null || hourOfDay !in 0..23) return false
        return if (quietHours.startHour < quietHours.endHour) {
            hourOfDay in quietHours.startHour until quietHours.endHour
        } else {
            hourOfDay >= quietHours.startHour || hourOfDay < quietHours.endHour
        }
    }

    fun extractMatchableText(msgType: Int, raw: String, includeQuote: Boolean): String? {
        if (raw.length > MAX_RAW_CONTENT_LENGTH) return null
        val body = raw.substringAfter(":\n")
        return when (msgType) {
            MSG_TYPE_TEXT -> body.take(4096).trim().takeIf { it.isNotEmpty() }
            MSG_TYPE_APP -> {
                if (!includeQuote) return null
                val appMsgStart = body.indexOf("<appmsg")
                if (appMsgStart < 0) return null
                val appMsgOpenEnd = body.indexOf('>', appMsgStart)
                val appMsgClose = body.lastIndexOf("</appmsg>")
                if (appMsgOpenEnd < 0 || appMsgClose <= appMsgOpenEnd) return null
                val topLevelAppMsg = referMsgBlock.replace(body.substring(appMsgOpenEnd + 1, appMsgClose), "")
                if (!quoteTypeTag.containsMatchIn(topLevelAppMsg)) return null
                val rawTitle = xmlTitleTag.find(topLevelAppMsg)?.groupValues?.getOrNull(1) ?: return null
                val cdataMatch = cdataBlock.matchEntire(rawTitle)
                val decoded = if (cdataMatch != null) {
                    cdataMatch.groupValues[1]
                } else {
                    unescapeBasicXml(rawTitle)
                }
                decoded.take(4096).trim().takeIf { it.isNotEmpty() }
            }
            else -> null
        }
    }

    private fun unescapeBasicXml(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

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
        return matchesExtractedText(rules, text, onlyImportant)
    }

    fun matchesExtractedText(rules: List<Rule>, text: String, onlyImportant: Boolean = false): Boolean {
        if (text.isEmpty()) return false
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
    description = "仅匹配已在本机收到的群聊文字与可选引用回复。提醒不显示消息正文，不上传或保存聊天。",
)
object GroupKeywordAlerts : ClickableFeature(), WeDatabaseListenerApi.IInsertListener {
    private data class RuntimeSnapshot(
        val rules: Map<String, List<GroupKeywordRules.Rule>> = emptyMap(),
        val quiet: Boolean = false,
        val quietRooms: Set<String> = emptySet(),
        val quietHours: GroupKeywordRules.QuietHours? = null,
        val includeQuotes: Boolean = false,
        val recordMatches: Boolean = false,
        val notifySystem: Boolean = false,
        val version: Long = 0L,
    )

    private var storedRules by prefOption("group_keyword_alert_rules_v1", emptySet<String>())
    private var globalMute by prefOption("group_keyword_global_mute", false)
    private var mutedRooms by prefOption("group_keyword_muted_rooms", emptySet<String>())
    private var quietHoursSpec by prefOption("group_keyword_quiet_hours", "")
    private var matchQuotedMessages by prefOption("group_keyword_match_quote", false)
    private var keepHistory by prefOption("group_keyword_keep_history", false)
    private var systemNotification by prefOption("group_keyword_system_notification", false)
    @Volatile private var snapshot = RuntimeSnapshot()
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val recentlySeen = LinkedHashSet<Pair<String, Long>>()
    private var lastAlert = -3_000L

    private fun buildSnapshot(
        rules: Map<String, List<GroupKeywordRules.Rule>>,
        quiet: Boolean,
        quietRooms: Set<String>,
        quietHours: GroupKeywordRules.QuietHours?,
        includeQuotes: Boolean,
        recordMatches: Boolean,
        notifySystem: Boolean,
    ): RuntimeSnapshot = RuntimeSnapshot(
        rules = rules,
        quiet = quiet,
        quietRooms = quietRooms,
        quietHours = quietHours,
        includeQuotes = includeQuotes,
        recordMatches = recordMatches,
        notifySystem = notifySystem,
        version = snapshot.version + 1L,
    )

    override fun onEnable() {
        snapshot = buildSnapshot(
            rules = GroupKeywordRules.parse(storedRules),
            quiet = globalMute,
            quietRooms = mutedRooms,
            quietHours = GroupKeywordRules.parseQuietHours(quietHoursSpec),
            includeQuotes = matchQuotedMessages,
            recordMatches = keepHistory,
            notifySystem = systemNotification,
        )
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
        if (!isEnabled || table != "message" || values.getAsInteger("isSend") != 0) return
        val active = snapshot
        val msgType = values.getAsInteger("type") ?: return
        if (msgType != GroupKeywordRules.MSG_TYPE_TEXT &&
            !(active.includeQuotes && msgType == GroupKeywordRules.MSG_TYPE_APP)) return
        val room = values.getAsString("talker") ?: return
        val roomRules = active.rules[room] ?: return
        val messageId = values.getAsLong("msgSvrId")?.takeIf { it > 0 }
            ?: values.getAsLong("msgId")?.takeIf { it > 0 } ?: return
        val rawContent = values.getAsString("content") ?: return
        val extracted = GroupKeywordRules.extractMatchableText(msgType, rawContent, active.includeQuotes) ?: return
        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val inQuietPeriod = GroupKeywordRules.isInQuietHours(currentHour, active.quietHours)
        if (!GroupKeywordRules.matchesExtractedText(
                roomRules,
                extracted,
                onlyImportant = active.quiet || room in active.quietRooms || inQuietPeriod,
            )) return

        val notify = synchronized(recentlySeen) {
            if (!recentlySeen.add(room to messageId)) return
            if (recentlySeen.size > 256) recentlySeen.remove(recentlySeen.first())
            val now = SystemClock.elapsedRealtime()
            if (now - lastAlert < 3_000L) false else {
                lastAlert = now
                true
            }
        }
        val expectedVersion = active.version
        if (notify || active.recordMatches) handler.post {
            val latest = snapshot
            if (!isEnabled || latest.version != expectedVersion) return@post
            if (latest.recordMatches) saveMatch(room)
            if (notify) {
                showToast("群聊命中关键词")
                if (latest.notifySystem) runCatching { notifySystem(room) }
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
        val target = Intent()
            .setClassName(context.packageName, "${context.packageName}.ui.chatting.ChattingUI")
            .setData(Uri.parse("escareal://keyword/$room"))
            .putExtra("Chat_User", room)
        val action = PendingIntent.getActivity(
            context,
            0,
            target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify("escareal.keyword.$room", 1, Notification.Builder(context, channelId)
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
            var quietHoursInput by remember { mutableStateOf(quietHoursSpec) }
            var quoteInput by remember { mutableStateOf(matchQuotedMessages) }
            var saveHistory by remember { mutableStateOf(keepHistory) }
            var notifySystemInput by remember { mutableStateOf(systemNotification) }
            var history by remember { mutableStateOf(matchHistory()) }
            var showHistory by remember { mutableStateOf(false) }
            var roomMuteInput by remember { mutableStateOf(mutedRooms.sorted().joinToString("\n")) }
            var errorMessage by remember { mutableStateOf<String?>(null) }
            val room = WeCurrentConversationApi.value.takeIf(GroupKeywordRules::validRoom)
            AlertDialogContent(
                title = { Text("群聊关键词规则") },
                text = {
                    DefaultColumn {
                        Text("规则每行一条：群聊 ID｜包含、完全或正则｜关键词。在模式前加「重要」可穿透免打扰。")
                        Text("正则匹配整条消息，支持字符类及单个量词。")
                        TextButton({ muteAll = !muteAll }) { Text(if (muteAll) "全局免打扰：已启用" else "全局免打扰：已关闭") }
                        TextButton({ quoteInput = !quoteInput }) { Text(if (quoteInput) "匹配引用回复正文：已启用" else "匹配引用回复正文：已关闭") }
                        TextField(
                            value = quietHoursInput,
                            onValueChange = { if (it.length <= 16) { quietHoursInput = it; errorMessage = null } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("免打扰时段（选填，例如 23-8）") },
                            singleLine = true,
                        )
                        TextField(
                            value = roomMuteInput,
                            onValueChange = { if (it.length <= 7_000) { roomMuteInput = it; errorMessage = null } },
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
                            onValueChange = { if (it.length <= 12_000) { input = it; errorMessage = null } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("群聊规则") },
                            isError = errorMessage != null,
                        )
                        errorMessage?.let { Text(it) }
                    }
                },
                dismissButton = { TextButton(onDismiss) { Text("取消") } },
                confirmButton = {
                    Button({
                        val lines = input.lineSequence().map(String::trim).filter(String::isNotEmpty)
                            .map { it.replace('｜', '\t') }.toSet()
                        val parsed = GroupKeywordRules.parse(lines)
                        val mutes = roomMuteInput.lineSequence().map(String::trim).filter(String::isNotEmpty).toSet()
                        val quietTrimmed = quietHoursInput.trim()
                        val parsedQuietHours = GroupKeywordRules.parseQuietHours(quietTrimmed)
                        errorMessage = when {
                            quietTrimmed.isNotEmpty() && parsedQuietHours == null ->
                                "免打扰时段格式有误，请输入 0–23 的起止整点（例如 23-8），且起止不能相同。"
                            lines.size != parsed.values.sumOf { it.size } ->
                                "群聊规则格式有误，最多 64 条，关键词 1–64 字符且不支持嵌套量词正则。"
                            mutes.size > GroupKeywordRules.MAX_RULES || mutes.any { !GroupKeywordRules.validRoom(it) } ->
                                "免打扰群聊 ID 格式有误或超过 64 条。"
                            else -> null
                        }
                        if (errorMessage == null) {
                            storedRules = lines
                            globalMute = muteAll
                            quietHoursSpec = quietTrimmed
                            matchQuotedMessages = quoteInput
                            keepHistory = saveHistory
                            systemNotification = notifySystemInput
                            mutedRooms = mutes
                            snapshot = buildSnapshot(
                                rules = parsed,
                                quiet = muteAll,
                                quietRooms = mutes,
                                quietHours = parsedQuietHours,
                                includeQuotes = quoteInput,
                                recordMatches = saveHistory,
                                notifySystem = notifySystemInput,
                            )
                            onDismiss()
                        }
                    }) { Text("保存") }
                },
            )
        }
    }
}
