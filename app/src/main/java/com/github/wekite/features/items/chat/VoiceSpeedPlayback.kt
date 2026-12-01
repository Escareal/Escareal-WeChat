package com.github.wekite.features.items.chat

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
                    thread(name = "voice-speed-decode") {
                        val path = runCatching {
                            WeMessageApi.cacheVoiceForPlayback(msg.serverId)
                        }.onFailure {
                            WeLogger.e(TAG, "voice decode failed", it)
                        }.getOrNull()
                        activity.runOnUiThread {
                            if (path == null) {
                                Toast.makeText(activity, "语音解码失败", Toast.LENGTH_SHORT).show()
                            } else {
                                showComposeDialog(activity) {
                                    VoicePlayerDialog(
                                        initialPath = path,
                                        talker = msg.talker,
                                        initialCreateTime = msg.createTime,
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
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentPath by remember { mutableStateOf(initialPath) }
    var currentCreateTime by remember { mutableLongStateOf(initialCreateTime) }
    val player = remember(currentPath) {
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            setDataSource(currentPath)
            prepare()
            start()
        }
    }
    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1f) }
    var duration by remember { mutableIntStateOf(player.duration.coerceAtLeast(0)) }
    var position by remember { mutableIntStateOf(0) }
    var pausedByFocus by remember { mutableStateOf(false) }

    val audioManager = context.getSystemService<AudioManager>()
    val focusRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setOnAudioFocusChangeListener { change ->
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS,
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            if (player.isPlaying) {
                                pausedByFocus = true
                                player.pause()
                                playing = false
                            }
                        }

                        AudioManager.AUDIOFOCUS_GAIN -> {
                            if (pausedByFocus) {
                                pausedByFocus = false
                                player.start()
                                playing = true
                            }
                        }
                    }
                }
                .build()
        } else null
    }

    DisposableEffect(player) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager?.requestAudioFocus(focusRequest)
        }
        player.setOnCompletionListener {
            scope.launch {
                val next = withContext(Dispatchers.IO) {
                    runCatching {
                        WeMessageApi.nextVoicePlayback(talker, currentCreateTime)
                    }.onFailure {
                        WeLogger.w("VoiceSpeedPlayback", "next voice lookup failed", it)
                    }.getOrNull()
                }
                if (next != null) {
                    currentPath = next.path
                    currentCreateTime = next.createTime
                    playing = true
                } else {
                    playing = false
                    position = duration
                }
            }
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                audioManager?.abandonAudioFocusRequest(focusRequest)
            }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(playing) {
        while (playing) {
            position = runCatching { player.currentPosition }.getOrDefault(position)
            duration = runCatching { player.duration }.getOrDefault(duration)
            delay(200)
        }
    }

    fun applySpeed(next: Float) {
        speed = next
        runCatching {
            player.playbackParams = PlaybackParams().setSpeed(next)
        }.onFailure { WeLogger.w("VoiceSpeedPlayback", "failed to set speed", it) }
    }

    LaunchedEffect(player) {
        applySpeed(speed)
    }

    AlertDialogContent(
        title = { Text("语音播放 ${"%.1f".format(speed)}×") },
        text = {
            DefaultColumn {
                Slider(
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
                Button(onClick = {
                    if (playing) {
                        runCatching { player.pause() }
                        playing = false
                    } else {
                        if (position >= duration) runCatching { player.seekTo(0) }
                        runCatching { player.start() }
                        playing = true
                        applySpeed(speed)
                    }
                }) {
                    Text(if (playing) "暂停" else "继续")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                runCatching { player.stop() }
                onDismiss()
            }) { Text("关闭") }
        },
    )
}

private fun formatTime(ms: Int): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    return "%d:%02d".format(total / 60, total % 60)
}
