package com.github.wekite.features.items.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.github.wekite.features.api.core.WeDatabaseApi
import com.github.wekite.features.api.core.WeMessageApi
import com.github.wekite.features.api.core.WeXmlParserApi
import com.github.wekite.features.api.core.models.MessageInfo
import com.github.wekite.features.api.core.models.MessageType
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.Feature
import com.github.wekite.preferences.WePrefs.Companion.prefOption
import com.github.wekite.ui.content.AlertDialogContent
import com.github.wekite.ui.content.Button
import com.github.wekite.ui.content.DefaultColumn
import com.github.wekite.ui.content.TextButton
import com.github.wekite.ui.content.dialogSwitchColors
import com.github.wekite.ui.content.dialogListItemColors
import com.github.wekite.ui.utils.showComposeDialog
import com.github.wekite.utils.HookParam
import com.github.wekite.utils.WeLogger
import com.github.wekite.utils.formatEpoch
import com.github.wekite.utils.android.showToast
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.github.wekite.features.api.ui.WeChatMessageViewApi
import com.github.wekite.utils.android.isDarkMode

internal object AntiRecallNoticeFormatter {
    const val DEFAULT_PATTERN = $$"「$sender」尝试撤回上一条消息 (已阻止)"
    private val NOTICE_PLACEHOLDER = Regex("""\$(?:\{(sender|sendTime|recallTime|content)\}|(sender|sendTime|recallTime|content)(?![A-Za-z0-9_]))""")

    fun isValidPattern(value: String): Boolean = value.isNotBlank()

    fun format(
        pattern: String,
        markerMode: Int,
        sender: String,
        sendTimeText: String,
        recallTimeText: String,
        content: String,
    ): String {
        val effectivePattern = pattern.takeIf(::isValidPattern) ?: DEFAULT_PATTERN
        val rendered = NOTICE_PLACEHOLDER.replace(effectivePattern) { match ->
            val key = match.groupValues[1].ifEmpty { match.groupValues[2] }
            when (key) {
                "sender" -> sender
                "sendTime" -> sendTimeText
                "recallTime" -> recallTimeText
                "content" -> content
                else -> match.value
            }
        }
        return when (markerMode) {
            1 -> "↶ $rendered"
            2 -> "〔撤回〕 $rendered"
            else -> rendered
        }
    }
}

internal class RecallDeduplicator(private val maxEntries: Int = 256) {
    enum class Outcome {
        INSERTED_FIRST,
        ALREADY_COMPLETED,
    }

    private class KeySlot(var completed: Boolean = false, var refCount: Int = 0)

    private val completed = LinkedHashSet<Pair<String, Long>>()
    private val activeSlots = HashMap<Pair<String, Long>, KeySlot>()

    /**
     * Serializes concurrent callbacks for the exact same (session, serverId) key without blocking
     * unrelated recalls:
     * - Active waiters share one [KeySlot] whose [KeySlot.completed] flag survives [completed] cache
     *   eviction while any callback for that key is still in flight.
     * - If [insertNotice] throws, neither the slot nor [completed] is marked, and the exception
     *   propagates so the caller does not intercept the native recall.
     */
    fun runForKey(key: Pair<String, Long>, insertNotice: () -> Unit): Outcome {
        val slot = acquireSlot(key)
        try {
            synchronized(slot) {
                if (slot.completed || isInCompletedCache(key)) {
                    slot.completed = true
                    return Outcome.ALREADY_COMPLETED
                }
                insertNotice()
                slot.completed = true
                recordCompleted(key)
                return Outcome.INSERTED_FIRST
            }
        } finally {
            releaseSlot(key, slot)
        }
    }

    fun clear() {
        synchronized(completed) { completed.clear() }
    }

    private fun isInCompletedCache(key: Pair<String, Long>): Boolean =
        synchronized(completed) { key in completed }

    private fun recordCompleted(key: Pair<String, Long>) = synchronized(completed) {
        completed.add(key)
        while (completed.size > maxEntries) {
            completed.remove(completed.first())
        }
    }

    private fun acquireSlot(key: Pair<String, Long>): KeySlot = synchronized(activeSlots) {
        val slot = activeSlots.getOrPut(key) { KeySlot() }
        slot.refCount++
        slot
    }

    private fun releaseSlot(key: Pair<String, Long>, slot: KeySlot) = synchronized(activeSlots) {
        slot.refCount--
        if (slot.refCount <= 0) {
            activeSlots.remove(key)
        }
    }
}

@Feature(name = "防撤回", categories = ["聊天"], description = "阻止撤回消息，并以液态玻璃胶囊样式提示")
object AntiMessageRecall : ClickableFeature(), WeXmlParserApi.IAfterParseListener, WeChatMessageViewApi.ICreateViewListener {

    private const val TAG = "AntiMessageRecall"
    private const val DEFAULT_TIME_FORMAT = "yyyy/MM/dd HH:mm:ss"
    private const val GLASS_CAPSULE_TAG_KEY = 0x574B5243 // 'WKRC'
    private val recallDeduplicator = RecallDeduplicator()

    private var recallOutgoing by prefOption("recall_outgoing", false)
    private var extraNotice by prefOption("recall_extra_notice", false)
    private var glassCapsule by prefOption("recall_glass_capsule", true)
    private var markerMode by prefOption("recall_notice_marker", 0)
    private val noticeHandler by lazy { Handler(Looper.getMainLooper()) }
    private var pattern by prefOption("recall_pattern", AntiRecallNoticeFormatter.DEFAULT_PATTERN)
    private var timeFormat by prefOption("recall_time_format", DEFAULT_TIME_FORMAT)

    private val NAME_REGEX = Regex("([\"「])(.*?)([」\"])")

    override fun onEnable() {
        WeXmlParserApi.addListener(this)
        WeChatMessageViewApi.addListener(this)
    }

    override fun onDisable() {
        WeXmlParserApi.removeListener(this)
        WeChatMessageViewApi.removeListener(this)
        recallDeduplicator.clear()
    }

    private fun isAntiRecallNoticeText(text: CharSequence?): Boolean {
        if (text.isNullOrBlank()) return false
        val s = text.toString()
        return s.contains("已阻止") ||
            s.contains("〔撤回〕") ||
            s.startsWith("↶ ") ||
            s.contains("尝试撤回") ||
            s.contains("撤回了一条消息")
    }

    private fun readNoticeText(view: View): CharSequence? {
        if (view is TextView) return view.text
        // WeChat 8.0.80 system notices often use MMNeat7extView (not a TextView subclass).
        val clsName = view.javaClass.name
        if (clsName.contains("Neat", ignoreCase = true) || clsName.contains("Text", ignoreCase = true)) {
            runCatching {
                val m = view.javaClass.getMethod("getText")
                (m.invoke(view) as? CharSequence)?.let { return it }
            }
            runCatching {
                val m = view.javaClass.getMethod("a")
                (m.invoke(view) as? CharSequence)?.let { return it }
            }
        }
        return null
    }

    private fun findSystemNoticeView(view: View, allowFallback: Boolean): View? {
        val ownText = readNoticeText(view)
        if (isAntiRecallNoticeText(ownText)) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findSystemNoticeView(view.getChildAt(i), allowFallback = false)
                if (found != null) return found
            }
            if (allowFallback) {
                // Fallback when WeChat binds text asynchronously: pick the first non-empty TextView / NeatTextView.
                for (i in 0 until view.childCount) {
                    val child = view.getChildAt(i)
                    val candidate = findFirstTextLikeView(child)
                    if (candidate != null) return candidate
                }
            }
        }
        return null
    }

    private fun findFirstTextLikeView(view: View): View? {
        if (view is TextView && view.visibility == View.VISIBLE) return view
        if (view.javaClass.name.contains("Neat", ignoreCase = true) && view.visibility == View.VISIBLE) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findFirstTextLikeView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private data class SavedNoticeStyle(
        val background: android.graphics.drawable.Drawable?,
        val padLeft: Int,
        val padTop: Int,
        val padRight: Int,
        val padBottom: Int,
        val gravity: Int,
        val textColors: android.content.res.ColorStateList?,
        val elevation: Float,
    )

    private fun clearCapsuleIfTagged(view: View) {
        val saved = view.getTag(GLASS_CAPSULE_TAG_KEY) as? SavedNoticeStyle
        if (saved != null) {
            view.background = saved.background
            view.setPadding(saved.padLeft, saved.padTop, saved.padRight, saved.padBottom)
            if (view is TextView) {
                view.gravity = saved.gravity
                saved.textColors?.let { view.setTextColor(it) }
            }
            view.elevation = saved.elevation
            view.setTag(GLASS_CAPSULE_TAG_KEY, null)
            return
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                clearCapsuleIfTagged(view.getChildAt(i))
            }
        }
    }

    private fun applyRecallCapsuleToView(root: View, contentMatched: Boolean) {
        val target = findSystemNoticeView(root, allowFallback = contentMatched)
        if (target == null) {
            clearCapsuleIfTagged(root)
            return
        }
        if (target.getTag(GLASS_CAPSULE_TAG_KEY) !is SavedNoticeStyle) {
            target.setTag(
                GLASS_CAPSULE_TAG_KEY,
                SavedNoticeStyle(
                    background = target.background,
                    padLeft = target.paddingLeft,
                    padTop = target.paddingTop,
                    padRight = target.paddingRight,
                    padBottom = target.paddingBottom,
                    gravity = (target as? TextView)?.gravity ?: Gravity.CENTER,
                    textColors = (target as? TextView)?.textColors,
                    elevation = target.elevation,
                ),
            )
        }
        val context = target.context
        val dm = context.resources.displayMetrics
        val dark = context.isDarkMode
        val strokePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 0.75f, dm).toInt().coerceAtLeast(1)
        val padH = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 14f, dm).toInt()
        val padV = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6f, dm).toInt()
        val radiusPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 999f, dm)

        val glassBody = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (dark) {
                intArrayOf(
                    AndroidColor.argb(148, 34, 34, 38),
                    AndroidColor.argb(118, 22, 22, 26),
                )
            } else {
                intArrayOf(
                    AndroidColor.argb(182, 250, 250, 252),
                    AndroidColor.argb(150, 242, 244, 248),
                )
            },
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setStroke(
                strokePx,
                if (dark) AndroidColor.argb(46, 255, 255, 255) else AndroidColor.argb(128, 255, 255, 255),
            )
        }
        val topSheen = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                if (dark) AndroidColor.argb(30, 255, 255, 255) else AndroidColor.argb(72, 255, 255, 255),
                AndroidColor.TRANSPARENT,
                if (dark) AndroidColor.argb(10, 255, 255, 255) else AndroidColor.argb(20, 255, 255, 255),
            ),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
        }
        val layered = android.graphics.drawable.LayerDrawable(arrayOf(glassBody, topSheen)).apply {
            setLayerInset(1, strokePx, strokePx, strokePx, strokePx)
        }

        target.background = layered
        target.setPadding(padH, padV, padH, padV)
        if (target is TextView) {
            target.gravity = Gravity.CENTER
            target.setTextColor(if (dark) AndroidColor.rgb(245, 245, 247) else AndroidColor.rgb(0, 0, 0))
        }
        target.elevation = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 4f, dm)
    }

    override fun onCreateView(param: HookParam, view: View) {
        if (!glassCapsule) {
            clearCapsuleIfTagged(view)
            return
        }
        val msgInfo = WeChatMessageViewApi.getMsgInfoFromParam(param)
        if (msgInfo.typeCode != MessageType.SYSTEM.code) {
            clearCapsuleIfTagged(view)
            return
        }
        val contentMatched = isAntiRecallNoticeText(msgInfo.content)
        val boundKey = "${msgInfo.createTime}:${msgInfo.content.hashCode()}"
        view.setTag(GLASS_CAPSULE_TAG_KEY + 1, boundKey)
        applyRecallCapsuleToView(view, contentMatched)
        // Re-apply after WeChat finishes async bindView/filling, only if view was not recycled.
        view.post {
            if (glassCapsule && view.getTag(GLASS_CAPSULE_TAG_KEY + 1) == boundKey) {
                applyRecallCapsuleToView(view, contentMatched)
            }
        }
    }

    private const val TYPE_KEY = $$".sysmsg.$type"

    override fun onParse(param: HookParam, result: MutableMap<String, Any?>) {
        val xmlContent = param.args[0] as? String ?: return
        val rootTag = param.args[1] as? String ?: return
        if (rootTag != "sysmsg" || !xmlContent.contains("revokemsg") || result[TYPE_KEY] != "revokemsg") return

        val serverId = (result[".sysmsg.revokemsg.newmsgid"] as? String)?.toLongOrNull()
            ?.takeIf { it != 0L } ?: return
        val session = (result[".sysmsg.revokemsg.session"] as? String)?.takeIf { it.isNotBlank() } ?: return
        val recall = session to serverId

        try {
            WeDatabaseApi.rawQuery(
                "SELECT type,content,talker,createTime,lvbuffer,msgId,msgSvrId,isSend FROM message " +
                    "WHERE msgSvrId = ? AND talker = ? LIMIT 1",
                arrayOf(serverId.toString(), session),
                coreMessageRead = true,
            ).use { cursor ->
                if (!cursor.moveToFirst()) return
                val msgId = cursor.getLong(cursor.getColumnIndexOrThrow("msgId"))
                val msgInfo = MessageInfo(WeMessageApi.convertMsgInfoInstanceFromCursor(cursor))
                if (msgInfo.isSelfSender && !recallOutgoing) return

                val senderName = (result[".sysmsg.revokemsg.replacemsg"] as? String)
                    ?.let { NAME_REGEX.find(it)?.groupValues?.getOrNull(2) }
                    ?: if (msgInfo.isSelfSender) "自己" else "对方"
                val createTime = msgInfo.createTime
                val displayTimeFormat = timeFormat.takeIf(::isValidTimeFormat) ?: DEFAULT_TIME_FORMAT
                val markedNotice = AntiRecallNoticeFormatter.format(
                    pattern = pattern,
                    markerMode = markerMode,
                    sender = senderName,
                    sendTimeText = formatEpoch(createTime, displayTimeFormat),
                    recallTimeText = formatEpoch(System.currentTimeMillis(), displayTimeFormat),
                    content = msgInfo.humanReadableRepr,
                )
                val outcome = recallDeduplicator.runForKey(recall) {
                    WeMessageApi.createSimpleMsgInfoAndInsert(
                        MessageType.SYSTEM.code, session, markedNotice, createTime + 1, afterMsgId = msgId,
                    )
                }
                result[TYPE_KEY] = null
                if (outcome == RecallDeduplicator.Outcome.INSERTED_FIRST && extraNotice) {
                    noticeHandler.post { if (isEnabled) showToast("已保留一条撤回消息") }
                }
            }
        } catch (_: Exception) {
            WeLogger.w(TAG, "Unable to preserve a recalled message")
        }
    }

    private fun isValidTimeFormat(value: String): Boolean =
        value.isNotBlank() && runCatching { formatEpoch(0L, value) }.isSuccess

    override fun onClick(context: ComponentActivity) {
        showComposeDialog(context) {
            var recallOutgoingInput by remember { mutableStateOf(recallOutgoing) }
            var extraNoticeInput by remember { mutableStateOf(extraNotice) }
            var glassCapsuleInput by remember { mutableStateOf(glassCapsule) }
            var markerInput by remember { mutableStateOf(markerMode.coerceIn(0, 2)) }
            var patternInput by remember { mutableStateOf(pattern) }
            var timeFormatInput by remember { mutableStateOf(timeFormat) }
            AlertDialogContent(
                title = { Text("防撤回") },
                text = {
                    DefaultColumn {
                        ListItem(
                            colors = dialogListItemColors(),
                            modifier = Modifier.clickable { glassCapsuleInput = !glassCapsuleInput },
                            trailingContent = {
                                Switch(checked = glassCapsuleInput, onCheckedChange = null, colors = dialogSwitchColors())
                            },
                            headlineContent = { Text("液态玻璃胶囊样式") },
                            supportingContent = { Text("以半透明胶囊玻璃气泡显示防撤回提示") },
                        )

                        ListItem(
                            colors = dialogListItemColors(),
                            modifier = Modifier.clickable { recallOutgoingInput = !recallOutgoingInput },
                            trailingContent = {
                                Switch(checked = recallOutgoingInput, onCheckedChange = null, colors = dialogSwitchColors())
                            },
                            supportingContent = { Text("实验选项。只处理本机解析到的撤回事件，其他设备的行为取决于微信。") },
                            headlineContent = { Text("防撤回自己的消息") },
                        )

                        ListItem(
                            colors = dialogListItemColors(),
                            modifier = Modifier.clickable { extraNoticeInput = !extraNoticeInput },
                            trailingContent = {
                                Switch(checked = extraNoticeInput, onCheckedChange = null, colors = dialogSwitchColors())
                            },
                            headlineContent = { Text("额外提醒") },
                            supportingContent = { Text("提示仅显示保留了一条消息，不带正文") },
                        )

                        TextButton({ markerInput = (markerInput + 1) % 3 }) {
                            Text("撤回标记：" + listOf("文字", "箭头", "括号标签")[markerInput])
                        }

                        TextField(
                            label = { Text("提示格式") },
                            isError = !AntiRecallNoticeFormatter.isValidPattern(patternInput),
                            supportingText = {
                                Text(
                                    if (AntiRecallNoticeFormatter.isValidPattern(patternInput)) {
                                        $$"可使用占位符 $sender, $sendTime, $recallTime, $content"
                                    } else {
                                        "提示格式不能为空"
                                    },
                                )
                            },
                            value = patternInput,
                            onValueChange = { patternInput = it.take(512) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        TextField(
                            value = timeFormatInput,
                            onValueChange = { timeFormatInput = it.take(80) },
                            isError = !isValidTimeFormat(timeFormatInput),
                            supportingText = { if (!isValidTimeFormat(timeFormatInput)) Text("请输入有效的时间格式") },
                            label = { Text("时间格式") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        val previewTime = if (isValidTimeFormat(timeFormatInput)) {
                            formatEpoch(System.currentTimeMillis(), timeFormatInput)
                        } else {
                            formatEpoch(System.currentTimeMillis(), DEFAULT_TIME_FORMAT)
                        }
                        val previewNotice = AntiRecallNoticeFormatter.format(
                            pattern = patternInput,
                            markerMode = markerInput,
                            sender = "联系人",
                            sendTimeText = previewTime,
                            recallTimeText = previewTime,
                            content = "示例消息",
                        )
                        Text("效果预览：$previewNotice")
                        TextButton({
                            markerInput = 0
                            patternInput = AntiRecallNoticeFormatter.DEFAULT_PATTERN
                            timeFormatInput = DEFAULT_TIME_FORMAT
                        }) { Text("恢复默认提示格式") }
                    }
                },
                dismissButton = { TextButton(onDismiss) { Text("取消") } },
                confirmButton = {
                    Button({
                        if (!AntiRecallNoticeFormatter.isValidPattern(patternInput) || !isValidTimeFormat(timeFormatInput)) {
                            return@Button
                        }
                        recallOutgoing = recallOutgoingInput
                        extraNotice = extraNoticeInput
                        glassCapsule = glassCapsuleInput
                        markerMode = markerInput
                        pattern = patternInput
                        timeFormat = timeFormatInput
                        onDismiss()
                    }) { Text("保存") }
                })
        }
    }
}
