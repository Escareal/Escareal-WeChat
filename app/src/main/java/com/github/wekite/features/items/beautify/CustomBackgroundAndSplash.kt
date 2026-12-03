package com.github.wekite.features.items.beautify

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.github.wekite.activity.TransparentActivity
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.Feature
import com.github.wekite.preferences.WePrefs.Companion.prefOption
import com.github.wekite.ui.content.AlertDialogContent
import com.github.wekite.ui.content.Button
import com.github.wekite.ui.content.DefaultColumn
import com.github.wekite.ui.content.TextButton
import com.github.wekite.ui.content.dialogListItemColors
import com.github.wekite.ui.content.dialogSliderColors
import com.github.wekite.ui.content.dialogSwitchColors
import com.github.wekite.ui.utils.showComposeDialog
import com.github.wekite.utils.HostInfo
import com.github.wekite.utils.WeLogger
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.android.showToastSuspend
import com.github.wekite.utils.fs.KnownPaths
import com.github.wekite.utils.fs.createDirsSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.io.path.div
import kotlin.math.roundToInt

/**
 * Custom background (Homepage + Chat) and custom launch animation.
 *
 * Supported background sources:
 * - Static image / animated GIF / WebP
 * - Dynamic looping video (MP4 / WebM / Wallpaper Engine exported video)
 * - Live Photo (实况): plays ONCE when opening a chat, stops on the last frame,
 *   and replays once the next time the chat is opened.
 * - System Wallpaper Engine live wallpaper pass-through (FLAG_SHOW_WALLPAPER).
 * - Custom WeChat launch animation (user-imported MP4 / GIF / image, non-blocking overlay).
 *
 * Ban-risk profile: Pure local View/Window presentation layer; never patches APK/DEX on disk,
 * never intercepts network traffic or chat DB.
 */
@Feature(
    name = "自定义背景与启动动画",
    categories = ["界面美化"],
    description = "自定义微信首页与聊天背景（支持动态视频、实况单次播放、Wallpaper Engine 壁纸），并支持导入自定义微信启动动画",
)
object CustomBackgroundAndSplash : ClickableFeature() {

    private const val TAG = "CustomBackgroundAndSplash"
    private const val BG_LAYER_TAG = "escareal_custom_bg_layer"
    private const val SPLASH_LAYER_TAG = "escareal_custom_splash_layer"

    enum class BgMode(val label: String) {
        OFF("关闭"),
        IMAGE_OR_GIF("图片 / GIF"),
        VIDEO_LOOP("动态视频 / Wallpaper Engine 导出视频"),
        LIVE_PHOTO_ONCE("实况照片（打开播放一次）"),
        SYSTEM_WALLPAPER_ENGINE("跟随系统 Wallpaper Engine 动态壁纸"),
    }

    private var homeModeName by prefOption("custom_home_bg_mode", BgMode.OFF.name)
    private var homeMediaPath by prefOption("custom_home_bg_path", "")
    private var chatModeName by prefOption("custom_chat_bg_mode", BgMode.OFF.name)
    private var chatMediaPath by prefOption("custom_chat_bg_path", "")
    private var bgDimAlpha by prefOption("custom_bg_dim_alpha", 28) // 0..80 (%)

    private var splashEnabled by prefOption("custom_splash_enabled", false)
    private var splashMediaPath by prefOption("custom_splash_path", "")
    private var splashDurationMs by prefOption("custom_splash_duration_ms", 2600)

    private data class PlayerHolder(
        val player: MediaPlayer,
        val surface: Surface,
        @Volatile var prepared: Boolean = false,
        @Volatile var shouldPlay: Boolean = true,
    )

    private data class WatcherEntry(
        val root: ViewGroup,
        val listener: android.view.ViewTreeObserver.OnGlobalLayoutListener,
        var currentChatRoot: ViewGroup? = null,
    )

    private val splashShownForProcess = AtomicBoolean(false)
    private val activePlayers = WeakHashMap<View, PlayerHolder>()
    private val chatVisibilityWatchers = WeakHashMap<Activity, WatcherEntry>()
    private var lifecycleCallbacks: Application.ActivityLifecycleCallbacks? = null
    private val decodeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "Escareal-BgDecode").apply { isDaemon = true }
    }

    private fun parseMode(name: String): BgMode =
        runCatching { BgMode.valueOf(name) }.getOrDefault(BgMode.OFF)

    private fun mediaDir(): File =
        (KnownPaths.moduleData / "custom_media").createDirsSafe().toFile()

    private fun isVideoFile(path: String): Boolean {
        val lower = path.lowercase()
        return lower.endsWith(".mp4") || lower.endsWith(".webm") ||
            lower.endsWith(".mkv") || lower.endsWith(".mov") || lower.endsWith(".m4v")
    }

    override fun onEnable() {
        val app = HostInfo.application
        if (lifecycleCallbacks != null) return
        val cb = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                tryShowSplash(activity)
            }

            override fun onActivityStarted(activity: Activity) = Unit

            override fun onActivityResumed(activity: Activity) {
                val cls = activity.javaClass.name
                when {
                    cls == "com.tencent.mm.ui.LauncherUI" -> {
                        tryShowSplash(activity)
                        activity.window?.decorView?.post {
                            applyBackgroundToActivity(activity, parseMode(homeModeName), homeMediaPath, isChat = false)
                            attachChatFragmentWatcher(activity)
                        }
                    }
                    cls.contains("ChattingUI") -> {
                        activity.window?.decorView?.post {
                            applyBackgroundToActivity(activity, parseMode(chatModeName), chatMediaPath, isChat = true)
                        }
                    }
                }
            }

            override fun onActivityPaused(activity: Activity) {
                val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content)
                if (contentRoot != null) {
                    activePlayers[contentRoot]?.let { holder ->
                        holder.shouldPlay = false
                        runCatching { if (holder.player.isPlaying) holder.player.pause() }
                    }
                    findChattingLayout(contentRoot)?.let { chatLayout ->
                        activePlayers[chatLayout]?.let { holder ->
                            holder.shouldPlay = false
                            runCatching { if (holder.player.isPlaying) holder.player.pause() }
                        }
                    }
                }
            }

            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) {
                unregisterWatcher(activity)
                val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content)
                if (contentRoot != null) {
                    releasePlayer(contentRoot)
                    findChattingLayout(contentRoot)?.let(::releasePlayer)
                }
            }
        }
        lifecycleCallbacks = cb
        app.registerActivityLifecycleCallbacks(cb)
    }

    private fun unregisterWatcher(activity: Activity) {
        chatVisibilityWatchers.remove(activity)?.let { entry ->
            runCatching {
                val vto = entry.root.viewTreeObserver
                if (vto.isAlive) vto.removeOnGlobalLayoutListener(entry.listener)
            }
            entry.currentChatRoot?.let(::releasePlayer)
        }
    }

    private fun tryShowSplash(activity: Activity) {
        if (activity.javaClass.name != "com.tencent.mm.ui.LauncherUI") return
        if (!splashEnabled || splashMediaPath.isBlank()) return
        if (splashShownForProcess.compareAndSet(false, true)) {
            activity.window?.decorView?.post {
                if (lifecycleCallbacks == null || activity.isFinishing || activity.isDestroyed) return@post
                runCatching { showCustomSplashOverlay(activity, File(splashMediaPath)) }
                    .onFailure { WeLogger.w(TAG, "custom splash failed", it) }
            }
        }
    }

    /**
     * WeChat 8.0.80 opens chats inside LauncherUI via ChattingUILayout (not a separate Activity).
     * Tracks the actual visible ChattingUILayout instance so replacements, resumes, and Live Photo
     * play-once transitions all stay synchronized and cleanly unregistered on disable/destroy.
     */
    private fun attachChatFragmentWatcher(activity: Activity) {
        val existingEntry = chatVisibilityWatchers[activity]
        if (existingEntry != null) {
            // Re-activate currently visible chat when LauncherUI resumes from background.
            val currentChat = findChattingLayout(existingEntry.root)
            if (currentChat != null && currentChat.isShown && currentChat.width > 0 && currentChat.height > 0) {
                applyBackgroundToHost(activity, currentChat, parseMode(chatModeName), chatMediaPath, isChat = true)
            }
            return
        }
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        var entryRef: WatcherEntry? = null
        val listener = android.view.ViewTreeObserver.OnGlobalLayoutListener {
            if (lifecycleCallbacks == null) return@OnGlobalLayoutListener
            val entry = entryRef ?: return@OnGlobalLayoutListener
            val chatRoot = findChattingLayout(contentRoot)
            val nowVisible = chatRoot != null && chatRoot.isShown && chatRoot.width > 0 && chatRoot.height > 0
            val visibleRoot = if (nowVisible) chatRoot else null
            if (visibleRoot !== entry.currentChatRoot) {
                entry.currentChatRoot?.let { prev ->
                    activePlayers[prev]?.let { holder ->
                        holder.shouldPlay = false
                        runCatching { if (holder.player.isPlaying) holder.player.pause() }
                    }
                    if (visibleRoot != null) releasePlayer(prev)
                }
                entry.currentChatRoot = visibleRoot
                if (visibleRoot != null) {
                    applyBackgroundToHost(activity, visibleRoot, parseMode(chatModeName), chatMediaPath, isChat = true)
                }
            }
        }
        val entry = WatcherEntry(contentRoot, listener)
        entryRef = entry
        chatVisibilityWatchers[activity] = entry
        contentRoot.viewTreeObserver.addOnGlobalLayoutListener(listener)
    }

    private fun findDirectBgLayer(hostRoot: ViewGroup): FrameLayout? {
        for (i in 0 until hostRoot.childCount) {
            val child = hostRoot.getChildAt(i)
            if (child.tag == BG_LAYER_TAG && child is FrameLayout) return child
        }
        return null
    }

    private fun findChattingLayout(root: View): ViewGroup? {
        val name = root.javaClass.name
        if (root is ViewGroup && (name.endsWith("ChattingUILayout") || name.endsWith("ChattingContent"))) {
            return root
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findChattingLayout(root.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    override fun onDisable() {
        lifecycleCallbacks?.let { cb ->
            runCatching { HostInfo.application.unregisterActivityLifecycleCallbacks(cb) }
        }
        lifecycleCallbacks = null
        chatVisibilityWatchers.keys.toList().forEach(::unregisterWatcher)
        activePlayers.keys.toList().forEach(::releasePlayer)
    }

    private fun releasePlayer(host: View) {
        activePlayers.remove(host)?.let { holder ->
            runCatching { if (holder.player.isPlaying) holder.player.stop() }
            runCatching { holder.player.release() }
            runCatching { holder.surface.release() }
        }
    }

    private fun applyBackgroundToActivity(
        activity: Activity,
        mode: BgMode,
        mediaPath: String,
        isChat: Boolean,
    ) {
        val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        applyBackgroundToHost(activity, contentRoot, mode, mediaPath, isChat)
    }

    private fun applyBackgroundToHost(
        activity: Activity,
        hostRoot: ViewGroup,
        mode: BgMode,
        mediaPath: String,
        isChat: Boolean,
    ) {
        val window = activity.window ?: return

        if (mode == BgMode.OFF) {
            removeExistingBgLayer(hostRoot)
            return
        }

        if (mode == BgMode.SYSTEM_WALLPAPER_ENGINE) {
            removeExistingBgLayer(hostRoot)
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            makeStructuralContainersTranslucent(hostRoot, isChat)
            return
        }

        val file = File(mediaPath)
        if (!file.exists() || !file.isFile) {
            removeExistingBgLayer(hostRoot)
            return
        }

        val existing = findDirectBgLayer(hostRoot)
        // Live Photo in Chat: replay ONCE each time the chat opens/resumes!
        if (existing != null && existing.getTag(0x574B4247) == "${mode.name}|$mediaPath|$bgDimAlpha") {
            makeStructuralContainersTranslucent(hostRoot, isChat)
            activePlayers[hostRoot]?.let { holder ->
                holder.shouldPlay = true
                if (holder.prepared) {
                    runCatching {
                        if (mode == BgMode.LIVE_PHOTO_ONCE) {
                            holder.player.seekTo(0)
                            holder.player.isLooping = false
                            holder.player.start()
                        } else if (!holder.player.isPlaying) {
                            holder.player.start()
                        }
                    }
                }
            }
            // Also replay one-shot AnimatedImageDrawable (GIF/WebP Live Photo) on chat re-entry.
            if (mode == BgMode.LIVE_PHOTO_ONCE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val iv = (0 until existing.childCount).map { existing.getChildAt(it) }.filterIsInstance<ImageView>().firstOrNull()
                val anim = iv?.drawable as? AnimatedImageDrawable
                if (anim != null) {
                    anim.repeatCount = 0
                    anim.stop()
                    anim.start()
                }
            }
            return
        }

        removeExistingBgLayer(hostRoot)

        val container = FrameLayout(activity).apply {
            tag = BG_LAYER_TAG
            setTag(0x574B4247, "${mode.name}|$mediaPath|$bgDimAlpha")
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isClickable = false
            isFocusable = false
        }

        val playAsVideo = isVideoFile(mediaPath) || (mode == BgMode.VIDEO_LOOP && !mediaPath.lowercase().endsWith(".gif"))
        if (playAsVideo) {
            val loop = mode != BgMode.LIVE_PHOTO_ONCE
            val textureView = TextureView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        startVideoPlayer(hostRoot, st, file, loop)
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        releasePlayer(hostRoot)
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
            container.addView(textureView)
        } else {
            val imageView = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadDrawableInto(imageView, file, playOnce = (mode == BgMode.LIVE_PHOTO_ONCE && isChat))
            container.addView(imageView)
        }

        val dimPercent = bgDimAlpha.coerceIn(0, 80)
        if (dimPercent > 0) {
            val scrim = View(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(Color.argb((dimPercent * 255 / 100), 0, 0, 0))
            }
            container.addView(scrim)
        }

        hostRoot.addView(container, 0)
        makeStructuralContainersTranslucent(hostRoot, isChat)
    }

    /**
     * Recursively clears opaque solid ColorDrawable backgrounds on WeChat's structural wrapper
     * containers (ViewPager, ListView, RecyclerView, FitSystemWindowLayoutView, ChattingUILayout)
     * so the index-0 custom background is actually visible, while leaving message bubbles,
     * ActionBar, ChatFooter, avatars, and cards untouched.
     */
    private fun makeStructuralContainersTranslucent(root: ViewGroup, isChat: Boolean, depth: Int = 0) {
        if (depth > 8) return
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child.tag == BG_LAYER_TAG || child.tag == SPLASH_LAYER_TAG) continue
            val cls = child.javaClass.name
            if (cls.contains("ActionBar", ignoreCase = true) ||
                cls.contains("ChatFooter", ignoreCase = true) ||
                cls.contains("BottomTab", ignoreCase = true) ||
                cls.contains("TabView", ignoreCase = true)
            ) {
                continue
            }
            if (!isChat && cls.endsWith("ChattingUILayout")) {
                continue
            }
            if (child is ViewGroup) {
                val bg = child.background
                if (bg is ColorDrawable && Color.alpha(bg.color) >= 240) {
                    child.setBackgroundColor(Color.TRANSPARENT)
                }
                // Stop descending into individual list row items so chat bubbles & row cards keep their own styling.
                val isListContainer = child is android.widget.AbsListView ||
                    cls.contains("RecyclerView", ignoreCase = true) ||
                    cls.contains("ListView", ignoreCase = true)
                if (!isListContainer) {
                    makeStructuralContainersTranslucent(child, isChat, depth + 1)
                }
            }
        }
    }

    private fun removeExistingBgLayer(hostRoot: ViewGroup) {
        releasePlayer(hostRoot)
        findDirectBgLayer(hostRoot)?.let { hostRoot.removeView(it) }
    }

    private fun startVideoPlayer(
        host: View,
        surfaceTexture: SurfaceTexture,
        file: File,
        loop: Boolean,
    ) {
        if (lifecycleCallbacks == null) return
        releasePlayer(host)
        val surface = Surface(surfaceTexture)
        val mp = MediaPlayer()
        val holder = PlayerHolder(mp, surface, prepared = false, shouldPlay = host.isShown)
        activePlayers[host] = holder
        runCatching {
            mp.setSurface(surface)
            mp.setDataSource(file.absolutePath)
            mp.setVolume(0f, 0f)
            mp.isLooping = loop
            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
            mp.setOnPreparedListener { player ->
                holder.prepared = true
                if (activePlayers[host] === holder && holder.shouldPlay && host.isShown) {
                    runCatching { player.start() }
                }
            }
            mp.setOnErrorListener { _, what, extra ->
                WeLogger.w(TAG, "MediaPlayer error ($what, $extra) for ${file.name}")
                releasePlayer(host)
                true
            }
            if (!loop) {
                mp.setOnCompletionListener { player ->
                    runCatching { player.pause() }
                }
            }
            mp.prepareAsync()
        }.onFailure {
            releasePlayer(host)
            WeLogger.w(TAG, "failed to start background video: ${file.name}", it)
        }
    }

    private fun loadDrawableInto(imageView: ImageView, file: File, playOnce: Boolean) {
        val dm = imageView.resources.displayMetrics
        val targetW = dm.widthPixels.coerceAtLeast(720)
        val targetH = dm.heightPixels.coerceAtLeast(1280)
        val requestToken = "${file.absolutePath}|${file.lastModified()}"
        imageView.setTag(0x574B494D, requestToken)
        decodeExecutor.execute {
            val decoded = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(file)
                    ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                        val srcW = info.size.width
                        val srcH = info.size.height
                        if (srcW > targetW || srcH > targetH) {
                            val scale = minOf(targetW.toFloat() / srcW, targetH.toFloat() / srcH)
                            decoder.setTargetSize(
                                (srcW * scale).roundToInt().coerceAtLeast(1),
                                (srcH * scale).roundToInt().coerceAtLeast(1),
                            )
                        }
                    }
                } else {
                    Drawable.createFromPath(file.absolutePath)
                }
            }.onFailure {
                WeLogger.w(TAG, "failed to decode image: ${file.name}", it)
            }.getOrNull() ?: return@execute

            imageView.post {
                if (imageView.getTag(0x574B494D) != requestToken || !imageView.isAttachedToWindow) return@post
                imageView.setImageDrawable(decoded)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && decoded is AnimatedImageDrawable) {
                    decoded.repeatCount = if (playOnce) 0 else AnimatedImageDrawable.REPEAT_INFINITE
                    decoded.start()
                }
            }
        }
    }

    private fun showCustomSplashOverlay(activity: Activity, file: File) {
        if (!file.exists() || !file.isFile) return
        val decor = activity.window?.decorView as? ViewGroup ?: return
        if (decor.findViewWithTag<View>(SPLASH_LAYER_TAG) != null) return

        val overlay = FrameLayout(activity).apply {
            tag = SPLASH_LAYER_TAG
            setBackgroundColor(Color.BLACK)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            elevation = 999f
        }

        var splashHolder: PlayerHolder? = null
        fun releaseSplashHolder() {
            splashHolder?.let { h ->
                runCatching { if (h.player.isPlaying) h.player.stop() }
                runCatching { h.player.release() }
                runCatching { h.surface.release() }
            }
            splashHolder = null
        }

        val dismissed = AtomicBoolean(false)
        fun dismissOverlay() {
            if (!dismissed.compareAndSet(false, true)) return
            overlay.animate()
                .alpha(0f)
                .setDuration(260L)
                .withEndAction {
                    releaseSplashHolder()
                    runCatching { decor.removeView(overlay) }
                }
                .start()
        }

        if (isVideoFile(file.absolutePath)) {
            val tv = TextureView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        val surface = Surface(st)
                        val mp = MediaPlayer()
                        runCatching {
                            mp.setSurface(surface)
                            mp.setDataSource(file.absolutePath)
                            mp.setVolume(0f, 0f)
                            mp.isLooping = false
                            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                            mp.setOnPreparedListener { it.start() }
                            mp.setOnCompletionListener { dismissOverlay() }
                            mp.prepareAsync()
                            splashHolder = PlayerHolder(mp, surface)
                        }.onFailure {
                            runCatching { mp.release() }
                            runCatching { surface.release() }
                            dismissOverlay()
                        }
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        releaseSplashHolder()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
            overlay.addView(tv)
        } else {
            val iv = ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            loadDrawableInto(iv, file, playOnce = true)
            overlay.addView(iv)
        }

        val skipBtn = TextView(activity).apply {
            text = "跳过"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(34, 16, 34, 16)
            setBackgroundColor(Color.argb(115, 0, 0, 0))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END,
            ).apply {
                topMargin = 120
                rightMargin = 42
            }
            setOnClickListener { dismissOverlay() }
        }
        overlay.addView(skipBtn)
        decor.addView(overlay)

        val maxMs = splashDurationMs.coerceIn(1200, 6000).toLong()
        overlay.postDelayed({ dismissOverlay() }, maxMs)
    }

    private fun pickAndCopyMedia(
        context: Context,
        slotName: String,
        mimeTypes: Array<String>,
        onImported: (String) -> Unit,
    ) {
        TransparentActivity.launch(context) {
            val launcher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri == null) {
                    finish()
                    return@registerForActivityResult
                }
                lifecycleScope.launch(Dispatchers.IO) {
                    val savedPath = runCatching {
                        val cr = HostInfo.application.contentResolver
                        val mime = cr.getType(uri).orEmpty()
                        val ext = when {
                            mime.contains("mp4") -> "mp4"
                            mime.contains("webm") -> "webm"
                            mime.contains("gif") -> "gif"
                            mime.contains("webp") -> "webp"
                            mime.contains("png") -> "png"
                            mime.contains("video") -> "mp4"
                            else -> "jpg"
                        }
                        val outFile = File(mediaDir(), "${slotName}_${System.currentTimeMillis()}.$ext")
                        cr.openInputStream(uri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("无法读取所选媒体文件")
                        outFile.absolutePath
                    }.onFailure {
                        WeLogger.e(TAG, "import media failed for $slotName", it)
                        showToastSuspend("导入失败，请确认文件可读")
                    }.getOrNull()

                    withContext(Dispatchers.Main) {
                        if (savedPath != null) {
                            onImported(savedPath)
                            showToast("已导入媒体，重启或重新打开界面生效")
                        }
                        finish()
                    }
                }
            }
            launcher.launch(mimeTypes)
        }
    }

    override fun onClick(context: ComponentActivity) {
        showComposeDialog(context) {
            var homeMode by remember { mutableStateOf(parseMode(homeModeName)) }
            var homePath by remember { mutableStateOf(homeMediaPath) }
            var chatMode by remember { mutableStateOf(parseMode(chatModeName)) }
            var chatPath by remember { mutableStateOf(chatMediaPath) }
            var dimValue by remember { mutableFloatStateOf(bgDimAlpha.toFloat()) }
            var splashOn by remember { mutableStateOf(splashEnabled) }
            var splashPath by remember { mutableStateOf(splashMediaPath) }
            var splashMs by remember { mutableIntStateOf(splashDurationMs) }

            val mediaMimes = arrayOf("image/*", "video/*")

            AlertDialogContent(
                title = { Text("自定义背景与启动动画") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "风控说明：本功能仅在本地窗口层渲染壁纸与启动动画，不修改微信安装包、不联网、不读数据库，封号风险极低。",
                            fontSize = 12.sp,
                        )

                        HorizontalDivider()
                        Text("1. 微信首页背景", fontSize = 14.sp)
                        TextButton({
                            val entries = BgMode.entries
                            homeMode = entries[(entries.indexOf(homeMode) + 1) % entries.size]
                        }) {
                            Text("首页模式：${homeMode.label}")
                        }
                        if (homeMode != BgMode.OFF && homeMode != BgMode.SYSTEM_WALLPAPER_ENGINE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton({
                                    pickAndCopyMedia(context, "home_bg", mediaMimes) { imported ->
                                        homePath = imported
                                    }
                                }) { Text(if (homePath.isBlank()) "选择图片/视频" else "更换媒体") }
                                if (homePath.isNotBlank()) {
                                    TextButton({ homePath = "" }) { Text("清除") }
                                }
                            }
                            if (homePath.isNotBlank()) {
                                Text("已选：${File(homePath).name}", fontSize = 11.sp)
                            }
                        }

                        HorizontalDivider()
                        Text("2. 聊天界面背景（支持实况单次播放 / Wallpaper Engine）", fontSize = 14.sp)
                        TextButton({
                            val entries = BgMode.entries
                            chatMode = entries[(entries.indexOf(chatMode) + 1) % entries.size]
                        }) {
                            Text("聊天模式：${chatMode.label}")
                        }
                        if (chatMode == BgMode.LIVE_PHOTO_ONCE) {
                            Text("实况模式：打开聊天播放一次后停在尾帧，下次重新打开聊天再播放一次。", fontSize = 11.sp)
                        } else if (chatMode == BgMode.SYSTEM_WALLPAPER_ENGINE) {
                            Text("请先在 Wallpaper Engine 应用中设为系统动态壁纸，微信聊天与首页会自动透显。", fontSize = 11.sp)
                        }
                        if (chatMode != BgMode.OFF && chatMode != BgMode.SYSTEM_WALLPAPER_ENGINE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton({
                                    pickAndCopyMedia(context, "chat_bg", mediaMimes) { imported ->
                                        chatPath = imported
                                    }
                                }) { Text(if (chatPath.isBlank()) "选择实况/视频/图片" else "更换媒体") }
                                if (chatPath.isNotBlank()) {
                                    TextButton({ chatPath = "" }) { Text("清除") }
                                }
                            }
                            if (chatPath.isNotBlank()) {
                                Text("已选：${File(chatPath).name}", fontSize = 11.sp)
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text("背景压暗遮罩：${dimValue.roundToInt()}%（保证文字清晰）", fontSize = 12.sp)
                        Slider(
                            value = dimValue,
                            onValueChange = { dimValue = it },
                            valueRange = 0f..80f,
                            colors = dialogSliderColors(),
                        )

                        HorizontalDivider()
                        Text("3. 自定义微信启动动画", fontSize = 14.sp)
                        ListItem(
                            colors = dialogListItemColors(),
                            modifier = Modifier.clickable { splashOn = !splashOn },
                            trailingContent = {
                                Switch(checked = splashOn, onCheckedChange = null, colors = dialogSwitchColors())
                            },
                            headlineContent = { Text("启用自定义启动动画") },
                            supportingContent = { Text("支持导入自己设计的 MP4 / GIF / 图片，右上角可随时跳过") },
                        )
                        if (splashOn) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton({
                                    pickAndCopyMedia(context, "splash_anim", mediaMimes) { imported ->
                                        splashPath = imported
                                    }
                                }) { Text(if (splashPath.isBlank()) "导入启动动画" else "更换动画") }
                                if (splashPath.isNotBlank()) {
                                    TextButton({ splashPath = "" }) { Text("清除") }
                                }
                            }
                            if (splashPath.isNotBlank()) {
                                Text("已选：${File(splashPath).name}", fontSize = 11.sp)
                            }
                            Text("最长展示时长：${splashMs / 1000.0} 秒", fontSize = 12.sp)
                            Slider(
                                value = splashMs.toFloat(),
                                onValueChange = { splashMs = (it / 200f).roundToInt() * 200 },
                                valueRange = 1200f..5000f,
                                colors = dialogSliderColors(),
                            )
                        }
                    }
                },
                dismissButton = { TextButton(onDismiss) { Text("取消") } },
                confirmButton = {
                    Button({
                        homeModeName = homeMode.name
                        homeMediaPath = homePath
                        chatModeName = chatMode.name
                        chatMediaPath = chatPath
                        bgDimAlpha = dimValue.roundToInt().coerceIn(0, 80)
                        splashEnabled = splashOn
                        splashMediaPath = splashPath
                        splashDurationMs = splashMs.coerceIn(1200, 5000)
                        // Safely prune obsolete media files only after preferences are saved
                        val activePaths = setOf(homePath, chatPath, splashPath).filter { it.isNotBlank() }.toSet()
                        runCatching {
                            mediaDir().listFiles()?.forEach { f ->
                                if (f.isFile && f.absolutePath !in activePaths) f.delete()
                            }
                        }
                        showToast(context, "背景与启动动画已保存，重启微信后生效")
                        onDismiss()
                    }) { Text("保存") }
                },
            )
        }
    }
}
