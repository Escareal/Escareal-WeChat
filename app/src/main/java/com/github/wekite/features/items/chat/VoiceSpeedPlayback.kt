package com.github.wekite.features.items.chat

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.widget.Toast
import android.view.Gravity
import com.github.wekite.features.api.core.WeApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import com.github.wekite.features.api.core.WeMessageApi
import com.github.wekite.features.api.core.models.MessageType
import com.github.wekite.features.api.ui.WeChatMessageContextMenuApi
import com.github.wekite.features.core.Feature
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.ui.content.AlertDialogContent
import com.github.wekite.ui.content.Button
import com.github.wekite.ui.content.DefaultColumn
import com.github.wekite.ui.content.TextButton
import com.github.wekite.ui.utils.showComposeDialog
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.WeLogger
import com.github.wekite.preferences.WePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Play a voice message in a local dialog with speed and seek controls.
 *
 * The host process owns the decoded file, so this does not require public
 * storage or a cross-process file handoff. The normal WeChat voice bubble is
 * not replaced; this is an explicit long-press action.
 */
@Feature(
    name = "语音倍速播放",
    categories = ["聊天"],
    description = "长按语音消息，以 0.5x–2x 播放并拖动进度",
)
object VoiceSpeedPlayback : SwitchFeature(), WeChatMessageContextMenuApi.IMenuItemsProvider {

    private const val TAG = "VoiceSpeedPlayback"
    private const val MENU_ID = 0x45535650
    private val decoding = AtomicBoolean(false)

    private val emptyIcon: ImageVector by lazy {
        ImageVector.Builder("voice-speed", 24.dp, 24.dp, 24f, 24f).build()
    }

    override fun onEnable() {
        WeChatMessageContextMenuApi.addProvider(this)
    }

    override fun onDisable() {
        WeChatMessageContextMenuApi.removeProvider(this)
    }

    override fun getMenuItems(): List<WeChatMessageContextMenuApi.MenuItem> {
        val drawable = runCatching {
            HostInfo.application.getDrawable(android.R.drawable.ic_media_play)
        }.getOrNull() ?: return emptyList()
        return listOf(
            WeChatMessageContextMenuApi.MenuItem(
                id = MENU_ID,
                text = "倍速播放语音",
                drawable = drawable,
                imageVector = emptyIcon,
                isSupported = { it.typeCode == MessageType.VOICE.code },
                multiSelect = WeChatMessageContextMenuApi.MultiSelectSupport.Unsupported,
                onClick = { _, context, msg ->
                    val activity = context.activity
                    if (!decoding.compareAndSet(false, true)) return@MenuItem
                    thread(name = "voice-speed-decode") {
                        val path = runCatching {
                            WeMessageApi.cacheVoiceForPlayback(msg.serverId)
                        }.onFailure {
                            WeLogger.e(TAG, "voice decode failed", it)
                        }.getOrNull()
                        activity.runOnUiThread {
                            decoding.set(false)
                            if (activity.isDestroyed || activity.isFinishing || !isEnabled) {
                                path?.let { File(it).delete() }
                            } else if (path == null) {
                                Toast.makeText(activity, "语音解码失败", Toast.LENGTH_SHORT).show()
                            } else {
                                showComposeDialog(activity) {
                                    VoicePlayerDialog(
                                        initialPath = path,
                                        talker = msg.talker,
                                        initialCreateTime = msg.createTime,
                                        initialMessageId = msg.id,
                                        onDockChanged = { bottom -> window.setGravity(if (bottom) Gravity.BOTTOM else Gravity.CENTER) },
                                        onDismiss = onDismiss,
                                    )
                                }
                            }
                        }
                    }
                },
            ),
        )
    }
}

@Composable
private fun VoicePlayerDialog(
    initialPath: String,
    talker: String,
    initialCreateTime: Long,
    initialMessageId: Long,
    onDockChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentPath by remember { mutableStateOf(initialPath) }
    var currentCreateTime by remember { mutableLongStateOf(initialCreateTime) }
    var currentMessageId by remember { mutableLongStateOf(initialMessageId) }
    val account = remember { runCatching { WeApi.selfWxId }.getOrNull().orEmpty() }
    val history = remember(account) {
        HostInfo.application.getSharedPreferences("escareal_voice_playback", Context.MODE_PRIVATE)
    }
    val historyKey = remember(account, talker) {
        java.security.MessageDigest.getInstance("SHA-256").digest("$account\n$talker".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
    var playedIds by remember(historyKey) { mutableStateOf(history.getString(historyKey, null).orEmpty().split(',').mapNotNull(String::toLongOrNull)) }
    var skipPlayed by remember { mutableStateOf(WePrefs.getBoolOrDef("voice_playback_skip_completed", false)) }
    var bottomDock by remember { mutableStateOf(WePrefs.getBoolOrDef("voice_playback_dock_bottom", false)) }
    LaunchedEffect(bottomDock) { onDockChanged(bottomDock) }
    var continuous by remember { mutableStateOf(WePrefs.getBoolOrDef("voice_playback_continuous", true)) }
    var resumeAfterInterruption by remember { mutableStateOf(WePrefs.getBoolOrDef("voice_playback_resume", true)) }
    val player = remember(currentPath) { MediaPlayer() }
    var playing by remember(player) { mutableStateOf(false) }
    var ready by remember(player) { mutableStateOf(false) }
    var failed by remember(player) { mutableStateOf(false) }
    var speed by remember {
        mutableFloatStateOf(WePrefs.getFloatOrDef("voice_playback_speed", 1f).let {
            if (it in 0.5f..2f) it else 1f
        })
    }
    var duration by remember(player) { mutableIntStateOf(0) }
    var position by remember(player) { mutableIntStateOf(0) }
    var pausedByFocus by remember(player) { mutableStateOf(false) }

    val audioManager = context.getSystemService<AudioManager>()
    val attributes = remember {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    fun startPlayback(): Boolean = runCatching {
        player.playbackParams = PlaybackParams().setSpeed(speed)
        player.start()
        true
    }.onFailure { WeLogger.w("VoiceSpeedPlayback", "failed to start audio", it) }.getOrDefault(false)

    val focusRequest = remember(player) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (ready && !failed) {
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            pausedByFocus = resumeAfterInterruption && change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT && playing
                            if (playing) runCatching { player.pause() }
                            playing = false
                        }
                        AudioManager.AUDIOFOCUS_GAIN -> if (pausedByFocus) {
                            pausedByFocus = false
                            playing = startPlayback()
                        }
                    }
                }
            }
            .build()
    }

    DisposableEffect(player) {
        val playbackFile = File(currentPath)
        var nextLookup: Job? = null
        player.setOnPreparedListener {
            ready = true
            duration = player.duration.coerceAtLeast(0)
            if (audioManager?.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                playing = startPlayback()
            }
        }
        player.setOnErrorListener { _, _, _ ->
            ready = false
            playing = false
            failed = true
            audioManager?.abandonAudioFocusRequest(focusRequest)
            true
        }
        player.setOnCompletionListener {
            playing = false
            position = duration
            playedIds = (listOf(currentMessageId) + playedIds.filterNot { it == currentMessageId }).take(128)
            if (account.isNotEmpty() && (history.contains(historyKey) || history.all.size < 128)) {
                history.edit().putString(historyKey, playedIds.joinToString(",")).apply()
            }
            val skipIds = if (skipPlayed) playedIds.toSet() else emptySet()
            nextLookup?.cancel()
            audioManager?.abandonAudioFocusRequest(focusRequest)
            if (!continuous) return@setOnCompletionListener
            nextLookup = scope.launch {
                var decoded: String? = null
                try {
                    val next = withContext(Dispatchers.IO) {
                        WeMessageApi.nextVoicePlayback(talker, currentCreateTime, currentMessageId, skipIds::contains)?.also { decoded = it.path }
                    }
                    if (next != null && continuous) {
                        currentCreateTime = next.createTime
                        currentMessageId = next.messageId
                        currentPath = next.path
                        decoded = null
                    }
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (_: Exception) {
                    WeLogger.w("VoiceSpeedPlayback", "Next voice lookup failed")
                } finally {
                    decoded?.let { File(it).delete() }
                }
            }
        }
        runCatching {
            player.setAudioAttributes(attributes)
            player.setDataSource(currentPath)
            player.prepareAsync()
        }.onFailure {
            failed = true
            WeLogger.w("VoiceSpeedPlayback", "failed to prepare audio", it)
        }
        onDispose {
            nextLookup?.cancel()
            audioManager?.abandonAudioFocusRequest(focusRequest)
            player.setOnPreparedListener(null)
            player.setOnErrorListener(null)
            player.setOnCompletionListener(null)
            player.release()
            playbackFile.delete()
        }
    }

    LaunchedEffect(player, playing) {
        while (playing) {
            position = runCatching { player.currentPosition }.getOrDefault(position)
            delay(200)
        }
    }

    fun applySpeed(next: Float) {
        speed = next
        WePrefs.putFloat("voice_playback_speed", next)
        if (playing) runCatching { player.playbackParams = PlaybackParams().setSpeed(next) }
            .onFailure { WeLogger.w("VoiceSpeedPlayback", "failed to set speed", it) }
    }

    AlertDialogContent(
        title = { Text("语音播放 ${"%.1f".format(speed)}×") },
        text = {
            DefaultColumn {
                if (!ready) Text(if (failed) "无法播放此语音" else "正在加载语音…")
                Slider(
                    enabled = ready,
                    value = position.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
                    onValueChange = { position = it.toInt() },
                    onValueChangeFinished = {
                        runCatching { player.seekTo(position) }
                    },
                    valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${formatTime(position)} / ${formatTime(duration)}")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    listOf(0.5f, 1f, 1.5f, 2f).forEach { value ->
                        TextButton(onClick = { applySpeed(value) }) {
                            Text("${"%.1f".format(value)}×")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = continuous, onCheckedChange = {
                        continuous = it
                        WePrefs.putBool("voice_playback_continuous", it)
                    })
                    Text("同一会话连续播放")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = resumeAfterInterruption, onCheckedChange = {
                        resumeAfterInterruption = it
                        if (!it) pausedByFocus = false
                        WePrefs.putBool("voice_playback_resume", it)
                    })
                    Text("短暂中断后自动恢复")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = skipPlayed, onCheckedChange = {
                        skipPlayed = it
                        WePrefs.putBool("voice_playback_skip_completed", it)
                    })
                    Text("续播时跳过本播放器已听完的语音")
                }
                TextButton(onClick = {
                    bottomDock = !bottomDock
                    WePrefs.putBool("voice_playback_dock_bottom", bottomDock)
                }) { Text(if (bottomDock) "移到屏幕中部" else "移到屏幕底部") }
                Button(enabled = ready, onClick = {
                    pausedByFocus = false
                    if (playing) {
                        runCatching { player.pause() }
                        playing = false
                    } else {
                        if (position >= duration) runCatching { player.seekTo(0) }
                        if (audioManager?.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                            playing = startPlayback()
                        }
                    }
                }) {
                    Text(if (playing) "暂停" else "继续")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onDismiss()
            }) { Text("关闭") }
        },
    )
}

private fun formatTime(ms: Int): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    return "%d:%02d".format(total / 60, total % 60)
}
