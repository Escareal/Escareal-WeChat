package com.github.wekite.activity.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Checklist
import com.composables.icons.materialsymbols.outlined.Info
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.FeaturesProvider
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidGlassScaffold
import com.github.wekite.ui.content.liquid.LiquidGlassSectionHeader
import com.github.wekite.ui.content.liquid.LiquidGlassStatusBanner
import com.github.wekite.ui.ios26.Ios26Colors
import com.github.wekite.ui.ios26.Ios26GlassPillButton
import com.github.wekite.ui.ios26.Ios26GlassVariant
import com.github.wekite.ui.ios26.Ios26GroupedCard
import com.github.wekite.ui.ios26.Ios26HairlineDivider
import com.github.wekite.ui.ios26.Ios26IconBadge
import com.github.wekite.ui.ios26.Ios26ListRow
import com.github.wekite.ui.ios26.Ios26SegmentedControl
import com.github.wekite.ui.ios26.Ios26Spacing
import com.github.wekite.ui.ios26.Ios26Typography
import com.github.wekite.ui.ios26.LocalIos26Palette

/** Special category shown for currently enabled features. */
const val ENABLED_FEATURES_CATEGORY = "__enabled_features__"

internal fun isFeatureCurrentlyEnabled(feature: SwitchFeature): Boolean =
    WePrefs.getBoolOrDef(feature.name, feature.defaultEnabled) ||
        (feature is ClickableFeature && feature.alwaysEnabled)

private fun enabledFeatureItems(): List<SwitchFeature> =
    FeaturesProvider.ALL_HOOK_ITEMS
        .associateBy { it.name }
        .values
        .filterIsInstance<SwitchFeature>()
        .filter(::isFeatureCurrentlyEnabled)
        .sortedBy { it.name }

@Composable
internal fun featureChecked(item: BaseFeature): Boolean {
    val revision = SettingsFeatureToggleBus.revision
    return remember(item.name, revision) {
        if (item is SwitchFeature) {
            isFeatureCurrentlyEnabled(item)
        } else {
            WePrefs.getBoolOrDef(item.name, false)
        }
    }
}

private data class CategoryEntrySpec(
    val id: String,
    val title: String,
    val tagline: String,
    val icon: ImageVector,
    val enabledCount: Int,
    val totalCount: Int,
)

private fun categoryTagline(categoryId: String): String = when (categoryId) {
    "界面美化" -> "底栏、聊天悬浮顶栏与输入框、沉浸与背景"
    "聊天" -> "防撤回、消息增强、语音与快捷交互"
    "去广告" -> "净化公众号、朋友圈与信息流推广"
    "朋友圈" -> "动态防撤回、高清图片与浏览增强"
    "小程序" -> "窗口与加载体验优化"
    "系统与隐私" -> "更新拦截、隐私保护与系统辅助"
    else -> "模块化微信功能增强"
}

/** Exact Apple iOS 26 vivid system colors for Settings icon badges. */
internal fun categoryAccentColor(categoryId: String, dark: Boolean, fallback: Color): Color = when (categoryId) {
    "界面美化" -> if (dark) Ios26Colors.blueDark else Ios26Colors.blue
    "聊天" -> if (dark) Ios26Colors.greenDark else Ios26Colors.green
    "去广告" -> if (dark) Ios26Colors.orangeDark else Ios26Colors.orange
    "朋友圈" -> if (dark) Ios26Colors.purpleDark else Ios26Colors.purple
    "小程序" -> if (dark) Ios26Colors.cyanDark else Ios26Colors.cyan
    "系统与隐私" -> if (dark) Ios26Colors.indigoDark else Ios26Colors.indigo
    else -> fallback
}

// ---------------------------------------------------------------------------
//  Tab 2 — Features (Authentic Apple iOS 26 Settings InsetGrouped List)
// ---------------------------------------------------------------------------

@Composable
fun FeaturesPager(
    shellMode: AppShellMode = AppShellMode.IN_WECHAT,
    onOpenCategory: (String) -> Unit,
) {
    val iosPalette = LocalIos26Palette.current
    val instanceEnabled = LocalInstanceEnabledState.current.enabled
    val revision = SettingsFeatureToggleBus.revision
    val bottomInset = contentBottomInset(hasFloatingBar = true)
    var modeTab by remember { mutableIntStateOf(0) } // 0 = All Categories, 1 = Enabled Only

    val allSwitchItems = remember {
        FeaturesProvider.ALL_HOOK_ITEMS
            .associateBy { it.name }
            .values
            .filterIsInstance<SwitchFeature>()
            .toList()
    }
    val enabledItems = remember(revision, allSwitchItems) {
        allSwitchItems.filter(::isFeatureCurrentlyEnabled).sortedBy { it.name }
    }
    val categoriesById = remember(revision, allSwitchItems) {
        FEATURE_CATEGORIES.associate { (name, icon) ->
            val categoryFeatures = FeaturesProvider.ALL_HOOK_ITEMS.filter { name in it.categories }
            val enabledCount = categoryFeatures
                .filterIsInstance<SwitchFeature>()
                .count(::isFeatureCurrentlyEnabled)
            name to CategoryEntrySpec(
                id = name,
                title = name,
                tagline = categoryTagline(name),
                icon = icon,
                enabledCount = enabledCount,
                totalCount = categoryFeatures.size,
            )
        }
    }

    val groupedSections = remember(categoriesById) {
        listOf(
            "视觉与交互" to listOfNotNull(categoriesById["界面美化"], categoriesById["聊天"]),
            "净化与内容" to listOfNotNull(categoriesById["去广告"], categoriesById["朋友圈"], categoriesById["小程序"]),
            "系统与安全" to listOfNotNull(categoriesById["系统与隐私"]),
        ).filter { it.second.isNotEmpty() }
    }

    LiquidGlassScaffold(
        title = "功能",
        subtitle = "共 ${allSwitchItems.size} 项模块 · ${enabledItems.size} 项已启用",
        bottomInset = bottomInset,
    ) {
        if (shellMode == AppShellMode.IN_WECHAT && !instanceEnabled) {
            item(key = "features_disabled_notice") {
                LiquidGlassStatusBanner(
                    text = "当前微信实例总开关已停用。前往「概览」开启并重启微信后即可生效。",
                    accent = iosPalette.orange,
                    icon = MaterialSymbols.Outlined.Info,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        item(key = "features_mode_segment") {
            Ios26SegmentedControl(
                options = listOf("全部分类", "已启用 (${enabledItems.size})"),
                selectedIndex = modeTab,
                onSelect = { modeTab = it },
            )
        }

        if (modeTab == 1) {
            if (enabledItems.isEmpty()) {
                item(key = "enabled_empty") {
                    Spacer(Modifier.height(16.dp))
                    EmptyStateGlassCard(
                        icon = MaterialSymbols.Outlined.Checklist,
                        title = "当前没有已启用的功能",
                        subtitle = "切换到「全部分类」开启需要的功能后，它们会集中展示在这里。",
                        actionLabel = "查看全部分类",
                        onAction = { modeTab = 0 },
                    )
                }
            } else {
                item(key = "enabled_header") {
                    LiquidGlassSectionHeader(title = "正在运行 · ${enabledItems.size} 项")
                }
                itemsIndexed(enabledItems, key = { _, item -> "e_${item.name}" }) { index, item ->
                    Column(
                        modifier = Modifier.groupedCardItem(index, enabledItems.size),
                    ) {
                        FeatureEntryRow(
                            item = item,
                            checked = featureChecked(item),
                            onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                        )
                        if (index < enabledItems.lastIndex) {
                            GlassDivider(startPadding = 16.dp, endPadding = 0.dp)
                        }
                    }
                }
            }
        } else {
            groupedSections.forEach { (sectionTitle, entries) ->
                item(key = "cat_section_$sectionTitle") {
                    LiquidGlassSectionHeader(title = sectionTitle)
                    Ios26GroupedCard {
                        entries.forEachIndexed { idx, entry ->
                            Ios26ListRow(
                                title = entry.title,
                                subtitle = entry.tagline,
                                icon = entry.icon,
                                iconBg = categoryAccentColor(entry.id, iosPalette.dark, iosPalette.accent),
                                trailingText = "${entry.enabledCount}/${entry.totalCount}",
                                showChevron = true,
                                onClick = { onOpenCategory(entry.id) },
                            )
                            if (idx < entries.lastIndex) {
                                Ios26HairlineDivider(startInset = Ios26Spacing.separatorInsetWithIcon)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmptyStateGlassCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val iosPalette = LocalIos26Palette.current
    Ios26GroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Ios26IconBadge(
                icon = icon,
                backgroundColor = iosPalette.accent,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = Ios26Typography.headline,
                color = iosPalette.labelPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = Ios26Typography.footnote,
                color = iosPalette.labelSecondary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                Ios26GlassPillButton(
                    text = actionLabel,
                    onClick = onAction,
                    backdrop = null,
                    variant = Ios26GlassVariant.TINTED,
                    tint = iosPalette.accent,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Category Detail Screen (Floating 44dp Back Orb + Flat Segment + Grouped Rows)
// ---------------------------------------------------------------------------

@Composable
fun CategoryDetailScreen(categoryName: String, onBack: () -> Unit) {
    val bottomInset = contentBottomInset(hasFloatingBar = false)
    val revision = SettingsFeatureToggleBus.revision
    var filterTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Enabled Only

    val allItems = remember(categoryName, revision) {
        if (categoryName == ENABLED_FEATURES_CATEGORY) {
            enabledFeatureItems()
        } else {
            FeaturesProvider.ALL_HOOK_ITEMS
                .filter { categoryName in it.categories }
                .sortedByDescending { it.pinnedFirst }
        }
    }
    val enabledCount = remember(allItems, revision) {
        allItems.filterIsInstance<SwitchFeature>().count(::isFeatureCurrentlyEnabled)
    }
    val displayedItems = remember(allItems, filterTab, revision) {
        if (filterTab == 1 && categoryName != ENABLED_FEATURES_CATEGORY) {
            allItems.filter { it is SwitchFeature && isFeatureCurrentlyEnabled(it) }
        } else {
            allItems
        }
    }

    val screenTitle = if (categoryName == ENABLED_FEATURES_CATEGORY) "已启用功能" else categoryName
    val screenSubtitle = if (categoryName == ENABLED_FEATURES_CATEGORY) {
        "共 ${allItems.size} 项正在运行"
    } else {
        "${SettingsUiLogic.summarizeCategory(allItems.size, enabledCount).subtitle} · ${categoryTagline(categoryName)}"
    }

    LiquidGlassScaffold(
        title = screenTitle,
        subtitle = screenSubtitle,
        onBack = onBack,
        bottomInset = bottomInset,
    ) {
        if (categoryName != ENABLED_FEATURES_CATEGORY && allItems.isNotEmpty()) {
            item(key = "cat_filter") {
                Ios26SegmentedControl(
                    options = listOf("全部 (${allItems.size})", "已启用 ($enabledCount)"),
                    selectedIndex = filterTab,
                    onSelect = { filterTab = it },
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        if (displayedItems.isEmpty()) {
            item(key = "cat_empty") {
                EmptyStateGlassCard(
                    icon = MaterialSymbols.Outlined.Checklist,
                    title = if (filterTab == 1 || categoryName == ENABLED_FEATURES_CATEGORY) "当前没有已启用的功能" else "当前分类暂无功能",
                    subtitle = if (filterTab == 1) {
                        "切回「全部」即可开启该分类下的功能。"
                    } else if (categoryName == ENABLED_FEATURES_CATEGORY) {
                        "在功能分类中开启需要的功能后，它们会集中展示在这里。"
                    } else {
                        "该分类目前没有可配置的开关项。"
                    },
                    actionLabel = if (filterTab == 1) "显示全部" else null,
                    onAction = if (filterTab == 1) { { filterTab = 0 } } else null,
                )
            }
            return@LiquidGlassScaffold
        }

        itemsIndexed(displayedItems, key = { _, item -> item.name }) { index, item ->
            Column(
                modifier = Modifier.groupedCardItem(index, displayedItems.size),
            ) {
                FeatureEntryRow(
                    item = item,
                    checked = featureChecked(item),
                    onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                )
                if (index < displayedItems.lastIndex) {
                    GlassDivider(startPadding = 16.dp, endPadding = 0.dp)
                }
            }
        }
    }
}
