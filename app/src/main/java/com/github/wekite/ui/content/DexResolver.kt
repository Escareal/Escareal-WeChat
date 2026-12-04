package com.github.wekite.ui.content

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Auto_awesome
import com.composables.icons.materialsymbols.outlined.Check
import com.composables.icons.materialsymbols.outlined.Close
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Refresh
import com.composables.icons.materialsymbols.outlined.Sync
import com.github.wekite.dexkit.abc.IResolveDex
import com.github.wekite.dexkit.cache.DexCacheManager
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.ui.ios26.Ios26GlassPillButton
import com.github.wekite.ui.ios26.Ios26GlassVariant
import com.github.wekite.ui.ios26.Ios26HairlineDivider
import com.github.wekite.ui.ios26.Ios26Motion
import com.github.wekite.ui.ios26.Ios26Radii
import com.github.wekite.ui.ios26.Ios26SecondaryPillButton
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Palette
import com.github.wekite.ui.ios26.ios26LiquidGlass
import com.github.wekite.ui.ios26.rememberIos26Palette
import com.github.wekite.ui.utils.theme.ThemeSettings
import com.github.wekite.utils.WeLogger
import com.github.wekite.utils.android.copyToClipboard
import com.github.wekite.utils.android.showToast
import com.github.wekite.utils.reflection.withDexKitSuspending
import com.github.wekite.utils.restartHost
import com.github.wekite.utils.unreachable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import org.luckypray.dexkit.DexKitBridge
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Locale
import kotlin.math.roundToInt

private sealed class ScanProgress {
    data class Start(val displayName: String) : ScanProgress()
    data class Complete(val displayName: String) : ScanProgress()
    data class Failed(val displayName: String, val error: Exception) : ScanProgress()
}

internal sealed class DexScanFailure(
    val displayName: String,
    val message: String,
    val error: Throwable? = null,
) {
    class Runtime(displayName: String, error: Exception) :
        DexScanFailure(displayName, error.message ?: error.javaClass.simpleName, error)

    class Preview(displayName: String, message: String) :
        DexScanFailure(displayName, message, null)
}

internal data class DexRecentEntry(
    val name: String,
    val success: Boolean,
)

internal sealed interface DexResolverPhase {
    data object Idle : DexResolverPhase
    data object Scanning : DexResolverPhase
    data class Done(
        val total: Int,
        val elapsedMs: Long,
        val failed: List<DexScanFailure>,
    ) : DexResolverPhase

    data class Error(val message: String) : DexResolverPhase
}

private const val TAG = "DexResolver"

/**
 * Original Escareal WeChat Apple iOS 26 Liquid Glass DEX Cache Update UI.
 * Replaces the legacy Material 3 dialog with an `r=34dp` RegularMedium Liquid Glass card,
 * live capsule progress bar, real-time module feed, and crisp iOS 26 action pills.
 */
@Composable
fun DexResolver(
    context: Context,
    outdatedItems: List<IResolveDex>,
    scope: CoroutineScope,
    dismiss: () -> Unit,
) {
    var phase by remember { mutableStateOf<DexResolverPhase>(DexResolverPhase.Idle) }
    var activeItemName by remember { mutableStateOf("正在初始化 DexKit 引擎…") }
    var completed by remember { mutableIntStateOf(0) }
    var startedAtMs by remember { mutableLongStateOf(0L) }
    val scanResults = remember { mutableStateMapOf<String, Boolean>() }
    val recentEntries = remember { mutableStateListOf<DexRecentEntry>() }

    val pendingNames = remember(outdatedItems) {
        outdatedItems.mapNotNull { (it as? BaseFeature)?.name ?: (it as? BaseFeature)?.displayName }
    }

    fun updateProgress(progress: ScanProgress) {
        when (progress) {
            is ScanProgress.Start -> {
                activeItemName = progress.displayName
            }
            is ScanProgress.Complete -> {
                scanResults[progress.displayName] = true
                completed = scanResults.size
                recentEntries.add(0, DexRecentEntry(progress.displayName, success = true))
                if (recentEntries.size > 4) recentEntries.removeAt(recentEntries.lastIndex)
            }
            is ScanProgress.Failed -> {
                scanResults[progress.displayName] = false
                completed = scanResults.size
                recentEntries.add(0, DexRecentEntry(progress.displayName, success = false))
                if (recentEntries.size > 4) recentEntries.removeAt(recentEntries.lastIndex)
            }
        }
    }

    suspend fun scanItem(
        item: IResolveDex,
        dexKit: DexKitBridge,
        progressChannel: Channel<ScanProgress>,
    ): DexScanFailure? {
        val displayName = if (item is BaseFeature) item.displayName else unreachable()
        return try {
            progressChannel.send(ScanProgress.Start(displayName))
            item.resolveInlineDex(dexKit)
            item.resolveDex(dexKit)
            DexCacheManager.saveItemCache(item)
            progressChannel.send(ScanProgress.Complete(displayName))
            null
        } catch (e: Exception) {
            WeLogger.e(TAG, "failed to scan: $displayName", e)
            progressChannel.send(ScanProgress.Failed(displayName, e))
            DexScanFailure.Runtime(displayName, e)
        }
    }

    fun startScanning() {
        startedAtMs = System.currentTimeMillis()
        completed = 0
        scanResults.clear()
        recentEntries.clear()
        phase = DexResolverPhase.Scanning

        scope.launch {
            val progressChannel = Channel<ScanProgress>(Channel.UNLIMITED)
            try {
                launch(Dispatchers.Main) {
                    for (p in progressChannel) updateProgress(p)
                }

                val failures = withDexKitSuspending { dexKit ->
                    outdatedItems.asFlow()
                        .map { item ->
                            async(Dispatchers.IO) {
                                scanItem(item, dexKit, progressChannel)
                            }
                        }
                        .buffer(8)
                        .map { it.await() }
                        .toList()
                        .filterNotNull()
                }

                val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(100L)
                phase = DexResolverPhase.Done(
                    total = outdatedItems.size,
                    elapsedMs = elapsed,
                    failed = failures,
                )
            } catch (e: Exception) {
                WeLogger.e(TAG, "scanning failed", e)
                phase = DexResolverPhase.Error("扫描过程中发生异常：${e.message ?: e.javaClass.simpleName}")
            } finally {
                progressChannel.close()
            }
        }
    }

    val dark = ThemeSettings.themeMode.resolve()
    DexResolverGlassCard(
        dark = dark,
        phase = phase,
        totalCount = outdatedItems.size,
        completedCount = completed,
        activeItemName = activeItemName,
        pendingNames = pendingNames,
        recentEntries = recentEntries,
        onStart = ::startScanning,
        onDismiss = dismiss,
        onRestart = {
            dismiss()
            restartHost()
        },
        onCopyReport = { failed ->
            copyToClipboard(context, buildErrorReport(failed))
            showToast(context, "已复制 DEX 适配诊断报告")
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DexResolverGlassCard(
    dark: Boolean,
    phase: DexResolverPhase,
    totalCount: Int,
    completedCount: Int,
    activeItemName: String,
    pendingNames: List<String>,
    recentEntries: List<DexRecentEntry>,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    onRestart: () -> Unit,
    onCopyReport: (List<DexScanFailure>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberIos26Palette(dark = dark)
    val safeTotal = totalCount.coerceAtLeast(1)
    val rawProgress = (completedCount.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = if (phase is DexResolverPhase.Done) 1f else rawProgress,
        animationSpec = Ios26Motion.snappySpring,
        label = "dex-progress",
    )

    CompositionLocalProvider(LocalIos26Palette provides palette) {
        Column(
            modifier = modifier
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .widthIn(min = 312.dp, max = 408.dp)
                .fillMaxWidth()
                .ios26LiquidGlass(
                    backdrop = null,
                    variant = Ios26GlassVariant.REGULAR_MEDIUM,
                    cornerRadius = Ios26Radii.alert,
                    palette = palette,
                )
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Dynamic Apple System Hero Emblem
            DexPhaseEmblem(phase = phase)

            // 2. Crisp Title & Subtitle
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val title = when (phase) {
                    DexResolverPhase.Idle -> "版本适配与缓存更新"
                    DexResolverPhase.Scanning -> "正在适配微信版本"
                    is DexResolverPhase.Done -> if (phase.failed.isEmpty()) "版本适配已完成" else "适配完成（部分异常）"
                    is DexResolverPhase.Error -> "适配中断"
                }
                val subtitle = when (phase) {
                    DexResolverPhase.Idle -> "检测到 $totalCount 项功能需更新本地 DEX 缓存，适配完成后重启微信即可生效。"
                    DexResolverPhase.Scanning -> "正在本地并发扫描目标方法，不会上传任何数据。"
                    is DexResolverPhase.Done -> if (phase.failed.isEmpty()) {
                        val secs = String.format(Locale.US, "%.1f", phase.elapsedMs / 1000f)
                        "已成功更新 ${phase.total} 项缓存（耗时 ${secs}s），重启微信生效。"
                    } else {
                        val ok = (phase.total - phase.failed.size).coerceAtLeast(0)
                        "成功 $ok 项，失败 ${phase.failed.size} 项，失败项不影响其余功能。"
                    }
                    is DexResolverPhase.Error -> phase.message
                }

                Text(
                    text = title,
                    style = Ios26Typography.title2Emphasized,
                    color = palette.labelPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = subtitle,
                    style = Ios26Typography.footnote,
                    color = palette.labelSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            // 3. Phase-Specific InsetGrouped Info Panel
            AnimatedContent(
                targetState = phase,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "dex-phase-body",
                modifier = Modifier.fillMaxWidth(),
            ) { currentPhase ->
                when (currentPhase) {
                    DexResolverPhase.Idle -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.fillQuaternary),
                        ) {
                            DexMetricRow(label = "待更新模块", value = "$totalCount 项")
                            Ios26HairlineDivider(startInset = 14.dp)
                            DexMetricRow(label = "扫描模式", value = "本地并发（8 线程）")
                            if (pendingNames.isNotEmpty()) {
                                Ios26HairlineDivider(startInset = 14.dp)
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val preview = pendingNames.take(5)
                                    preview.forEach { name ->
                                        DexTagChip(
                                            text = name,
                                            bg = palette.fillTertiary,
                                            fg = palette.labelPrimary,
                                        )
                                    }
                                    if (pendingNames.size > preview.size) {
                                        DexTagChip(
                                            text = "+${pendingNames.size - preview.size} 项",
                                            bg = palette.accent.copy(alpha = if (palette.dark) 0.22f else 0.12f),
                                            fg = palette.accent,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DexResolverPhase.Scanning -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(palette.fillQuaternary)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(
                                    text = "${(animatedProgress * 100f).roundToInt()}%",
                                    fontSize = 26.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.labelPrimary,
                                    style = Ios26Typography.title2Emphasized.copy(fontFeatureSettings = "tnum"),
                                )
                                DexTagChip(
                                    text = "$completedCount / $totalCount",
                                    bg = palette.accent.copy(alpha = if (palette.dark) 0.24f else 0.12f),
                                    fg = palette.accent,
                                )
                            }

                            // Crisp Apple iOS 26 6dp capsule progress track (zero wavy Material You bar)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.fillSecondary),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.04f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(palette.blue, palette.cyan),
                                            ),
                                        ),
                                )
                            }

                            Text(
                                text = "当前扫描：$activeItemName",
                                style = Ios26Typography.footnote,
                                color = palette.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (recentEntries.isNotEmpty()) {
                                Ios26HairlineDivider(startInset = 0.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    recentEntries.take(3).forEach { entry ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (entry.success) palette.green else palette.red,
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = if (entry.success) {
                                                        MaterialSymbols.Outlined.Check
                                                    } else {
                                                        MaterialSymbols.Outlined.Close
                                                    },
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(11.dp),
                                                )
                                            }
                                            Text(
                                                text = entry.name,
                                                style = Ios26Typography.footnote,
                                                color = palette.labelPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = if (entry.success) "已缓存" else "失败",
                                                style = Ios26Typography.caption2,
                                                color = if (entry.success) palette.green else palette.red,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is DexResolverPhase.Done -> {
                        if (currentPhase.failed.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.green.copy(alpha = if (palette.dark) 0.18f else 0.10f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(palette.green),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = "全部 ${currentPhase.total} 项 DEX 缓存已校验并写入本地",
                                    style = Ios26Typography.footnote,
                                    color = palette.labelPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            DexErrorDetailsCard(
                                failed = currentPhase.failed,
                                onCopy = { onCopyReport(currentPhase.failed) },
                            )
                        }
                    }

                    is DexResolverPhase.Error -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.red.copy(alpha = if (palette.dark) 0.18f else 0.10f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = MaterialSymbols.Outlined.Info,
                                contentDescription = null,
                                tint = palette.red,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "请关闭后尝试重启微信，或在设置中清除 DEX 缓存后重试。",
                                style = Ios26Typography.footnote,
                                color = palette.labelPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 4. Apple iOS 26 Action Pills (Max 1 Tinted CTA + fillTertiary Secondary)
            when (phase) {
                DexResolverPhase.Idle -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Ios26SecondaryPillButton(
                            text = "稍后再说",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        Ios26GlassPillButton(
                            text = "开始适配",
                            onClick = onStart,
                            backdrop = null,
                            variant = Ios26GlassVariant.TINTED,
                            tint = palette.accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                DexResolverPhase.Scanning -> {
                    Ios26SecondaryPillButton(
                        text = "后台继续适配",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is DexResolverPhase.Done, is DexResolverPhase.Error -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Ios26SecondaryPillButton(
                            text = "稍后重启",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        Ios26GlassPillButton(
                            text = "重启微信",
                            onClick = onRestart,
                            backdrop = null,
                            variant = Ios26GlassVariant.TINTED,
                            tint = palette.accent,
                            leadingIcon = MaterialSymbols.Outlined.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DexPhaseEmblem(phase: DexResolverPhase) {
    val palette = LocalIos26Palette.current
    val infinite = rememberInfiniteTransition(label = "dex-emblem-spin")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dex-spin",
    )

    val colors = when (phase) {
        DexResolverPhase.Idle, DexResolverPhase.Scanning -> listOf(palette.blue, palette.cyan)
        is DexResolverPhase.Done -> if (phase.failed.isEmpty()) {
            listOf(palette.green, palette.mint)
        } else {
            listOf(palette.orange, palette.yellow)
        }
        is DexResolverPhase.Error -> listOf(palette.red, palette.pink)
    }
    val icon = when (phase) {
        DexResolverPhase.Idle -> MaterialSymbols.Outlined.Auto_awesome
        DexResolverPhase.Scanning -> MaterialSymbols.Outlined.Sync
        is DexResolverPhase.Done -> if (phase.failed.isEmpty()) {
            MaterialSymbols.Outlined.Check
        } else {
            MaterialSymbols.Outlined.Info
        }
        is DexResolverPhase.Error -> MaterialSymbols.Outlined.Close
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer {
                    if (phase is DexResolverPhase.Scanning) rotationZ = spin
                },
        )
    }
}

@Composable
private fun DexMetricRow(
    label: String,
    value: String,
) {
    val palette = LocalIos26Palette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = Ios26Typography.footnote,
            color = palette.labelSecondary,
        )
        Text(
            text = value,
            style = Ios26Typography.subheadline.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = palette.labelPrimary,
        )
    }
}

@Composable
private fun DexTagChip(
    text: String,
    bg: Color,
    fg: Color,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = Ios26Typography.caption2Emphasized,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DexErrorDetailsCard(
    failed: List<DexScanFailure>,
    onCopy: () -> Unit,
) {
    val palette = LocalIos26Palette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.red.copy(alpha = if (palette.dark) 0.16f else 0.08f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            failed.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d", idx + 1),
                        style = Ios26Typography.caption2Emphasized,
                        color = palette.red,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = item.displayName,
                            style = Ios26Typography.footnote.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.labelPrimary,
                        )
                        Text(
                            text = item.message,
                            style = Ios26Typography.caption2,
                            color = palette.labelSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (idx < failed.lastIndex) {
                    Ios26HairlineDivider(startInset = 0.dp)
                }
            }
        }
        Ios26HairlineDivider(startInset = 0.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onCopy,
                )
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "复制完整诊断报告",
                style = Ios26Typography.subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = palette.accent,
            )
        }
    }
}

private fun buildErrorReport(failedResults: List<DexScanFailure>) = buildString {
    append("=== Escareal WeChat DEX 适配诊断报告 ===\n\n")
    failedResults.forEachIndexed { i, r ->
        append("${i + 1}. ${r.displayName}\n")
        append("   错误信息: ${r.message}\n")
        if (r.error != null) {
            append("   堆栈跟踪:\n")
            val sw = StringWriter()
            r.error.printStackTrace(PrintWriter(sw))
            append(sw.toString())
        }
        append("\n")
    }
}
