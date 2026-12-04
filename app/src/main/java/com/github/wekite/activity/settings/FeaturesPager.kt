package com.github.wekite.activity.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.outlined.Checklist
import com.composables.icons.materialsymbols.outlined.Chevron_right
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Search
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.FeaturesProvider
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.GlassTier
import com.github.wekite.ui.content.liquid.LiquidButtonStyle
import com.github.wekite.ui.content.liquid.LiquidGlassBadge
import com.github.wekite.ui.content.liquid.LiquidGlassButton
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.content.liquid.LiquidGlassIconWell
import com.github.wekite.ui.content.liquid.LiquidGlassScaffold
import com.github.wekite.ui.content.liquid.LiquidGlassSearchBar
import com.github.wekite.ui.content.liquid.LiquidGlassSectionHeader
import com.github.wekite.ui.content.liquid.LiquidGlassSegmentedControl
import com.github.wekite.ui.content.liquid.LiquidGlassStatusBanner
import com.github.wekite.ui.content.liquid.LiquidType
import com.github.wekite.ui.content.liquid.LocalLiquidPalette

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

private data class CategoryTileSpec(
    val id: String,
    val title: String,
    val tagline: String,
    val icon: ImageVector,
    val subtitle: String,
    val enabledCount: Int,
    val totalCount: Int,
    val active: Boolean,
)

private fun categoryTagline(categoryId: String): String = when (categoryId) {
    "界面美化" -> "悬浮玻璃底栏、聊天悬浮顶栏与输入框、沉浸与自定义背景"
    "聊天" -> "防撤回、消息增强、语音与快捷交互"
    "去广告" -> "净化公众号、朋友圈与信息流推广"
    "朋友圈" -> "动态防撤回、高清图片与浏览增强"
    "小程序" -> "窗口与加载体验优化"
    "系统与隐私" -> "权限隔离、隐私保护与底层系统辅助"
    else -> "模块化微信功能增强"
}

internal fun categoryAccentColor(categoryId: String, dark: Boolean, fallback: Color): Color = when (categoryId) {
    "界面美化" -> if (dark) Color(0xFF5AC8FA) else Color(0xFF007AFF)
    "聊天" -> if (dark) Color(0xFF30D158) else Color(0xFF1F9D45)
    "去广告" -> if (dark) Color(0xFFFF9F0A) else Color(0xFFD97706)
    "朋友圈" -> if (dark) Color(0xFFD49BFF) else Color(0xFF7C3AED)
    "小程序" -> if (dark) Color(0xFF64D2FF) else Color(0xFF0284C7)
    "系统与隐私" -> if (dark) Color(0xFF93A8FF) else Color(0xFF4338CA)
    else -> fallback
}

// ---------------------------------------------------------------------------
//  Tab 2 — Features (Asymmetric iOS 26 Liquid Glass Bento Hub)
// ---------------------------------------------------------------------------

@Composable
fun FeaturesPager(
    shellMode: AppShellMode = AppShellMode.IN_WECHAT,
    onOpenCategory: (String) -> Unit,
) {
    val palette = LocalLiquidPalette.current
    val instanceEnabled = LocalInstanceEnabledState.current.enabled
    val queryState = rememberTextFieldState()
    val rawQuery = queryState.text.toString()
    val query = rawQuery.trim()
    val searching = query.isNotBlank()
    val revision = SettingsFeatureToggleBus.revision
    val bottomInset = contentBottomInset(hasFloatingBar = true)
    val fontScale = LocalDensity.current.fontScale
    val compactWidth = LocalConfiguration.current.screenWidthDp < 340
    val columns = SettingsUiLogic.categoryColumnCount(fontScale = fontScale, compactWidth = compactWidth)
    var modeTab by remember { mutableIntStateOf(0) } // 0 = All Categories, 1 = Enabled Only

    val searchableItems = remember {
        FeaturesProvider.ALL_HOOK_ITEMS
            .associateBy { it.name }
            .values
            .filterIsInstance<SwitchFeature>()
            .toList()
    }
    val enabledItems = remember(revision, searchableItems) {
        searchableItems.filter(::isFeatureCurrentlyEnabled).sortedBy { it.name }
    }
    val filteredItems = remember(query, searchableItems) {
        if (!searching) emptyList()
        else searchableItems.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
        }
    }

    val categoryTiles = remember(revision, searchableItems) {
        FEATURE_CATEGORIES.map { (name, icon) ->
            val categoryFeatures = FeaturesProvider.ALL_HOOK_ITEMS.filter { name in it.categories }
            val enabledCount = categoryFeatures
                .filterIsInstance<SwitchFeature>()
                .count(::isFeatureCurrentlyEnabled)
            val metrics = SettingsUiLogic.summarizeCategory(categoryFeatures.size, enabledCount)
            CategoryTileSpec(
                id = name,
                title = name,
                tagline = categoryTagline(name),
                icon = icon,
                subtitle = metrics.subtitle,
                enabledCount = enabledCount,
                totalCount = categoryFeatures.size,
                active = metrics.hasEnabled,
            )
        }
    }

    BackHandler(enabled = rawQuery.isNotEmpty()) { queryState.clearText() }

    LiquidGlassScaffold(
        title = "功能",
        subtitle = "共 ${searchableItems.size} 项模块 · ${enabledItems.size} 项已启用",
        bottomInset = bottomInset,
    ) {
        item(key = "features_search_bar") {
            LiquidGlassSearchBar(
                state = queryState,
                placeholder = "搜索功能名称或说明",
                onClear = { queryState.clearText() },
            )
        }

        if (shellMode == AppShellMode.IN_WECHAT && !instanceEnabled) {
            item(key = "features_disabled_notice") {
                Spacer(Modifier.height(12.dp))
                LiquidGlassStatusBanner(
                    text = "当前微信实例总开关已停用。前往「概览」开启并重启微信后即可生效。",
                    accent = palette.warning,
                    icon = MaterialSymbols.Outlined.Info,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        if (!searching) {
            item(key = "features_mode_segment") {
                Spacer(Modifier.height(12.dp))
                LiquidGlassSegmentedControl(
                    options = listOf("全部分类", "已启用 (${enabledItems.size})"),
                    selectedIndex = modeTab,
                    onSelect = { modeTab = it },
                )
            }
        }

        if (searching) {
            item(key = "search_header") {
                LiquidGlassSectionHeader(
                    title = if (filteredItems.isEmpty()) "搜索结果" else "找到 ${filteredItems.size} 项匹配功能",
                )
            }
            if (filteredItems.isEmpty()) {
                item(key = "search_empty") {
                    EmptyStateGlassCard(
                        icon = MaterialSymbols.Outlined.Search,
                        title = "未找到与「$query」匹配的功能",
                        subtitle = "尝试更换关键词，或清除搜索查看全部分类。",
                        actionLabel = "清除搜索",
                        onAction = { queryState.clearText() },
                    )
                }
            } else {
                itemsIndexed(filteredItems, key = { _, item -> "s_${item.name}" }) { index, item ->
                    Column(
                        modifier = Modifier.groupedCardItem(index, filteredItems.size),
                    ) {
                        FeatureEntryRow(
                            item = item,
                            checked = featureChecked(item),
                            onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                        )
                        if (index < filteredItems.lastIndex) {
                            GlassDivider(horizontalPadding = 18.dp)
                        }
                    }
                }
            }
        } else if (modeTab == 1) {
            if (enabledItems.isEmpty()) {
                item(key = "enabled_empty") {
                    Spacer(Modifier.height(14.dp))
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
                            GlassDivider(horizontalPadding = 18.dp)
                        }
                    }
                }
            }
        } else {
            // Sculptural Asymmetric Bento:
            // 1) Full-width Hero Card for 界面美化
            val heroTile = categoryTiles.firstOrNull()
            val middleTiles = if (categoryTiles.size > 2) categoryTiles.subList(1, categoryTiles.lastIndex) else categoryTiles.drop(1)
            val tailTile = if (categoryTiles.size > 2) categoryTiles.last() else null

            if (heroTile != null) {
                item(key = "hero_${heroTile.id}") {
                    Spacer(Modifier.height(14.dp))
                    WideCategoryHeroGlassCard(
                        tile = heroTile,
                        emphasized = true,
                        onClick = { onOpenCategory(heroTile.id) },
                    )
                }
            }

            // 2) Balanced 2-column Bento Grid for Chat / Ads / Moments / MiniProgram
            for (rowTiles in middleTiles.chunked(columns)) {
                item(key = "row_${rowTiles.joinToString("|") { it.id }}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        for (tile in rowTiles) {
                            CategoryGlassTile(
                                tile = tile,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenCategory(tile.id) },
                            )
                        }
                        if (columns == 2 && rowTiles.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // 3) Full-width Footer Bento Card for 系统与隐私
            if (tailTile != null) {
                item(key = "tail_${tailTile.id}") {
                    Spacer(Modifier.height(12.dp))
                    WideCategoryHeroGlassCard(
                        tile = tailTile,
                        emphasized = false,
                        onClick = { onOpenCategory(tailTile.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WideCategoryHeroGlassCard(
    tile: CategoryTileSpec,
    emphasized: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalLiquidPalette.current
    val accent = categoryAccentColor(tile.id, palette.isDark, palette.accent)
    val wash = if (emphasized) {
        Brush.linearGradient(
            listOf(
                accent.copy(alpha = if (palette.isDark) 0.22f else 0.12f),
                Color.Transparent,
            ),
        )
    } else {
        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    }

    LiquidGlassCard(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        onClick = onClick,
        tier = GlassTier.SHEET,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(wash)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LiquidGlassIconWell(
                icon = tile.icon,
                accent = accent,
                dark = palette.isDark,
                size = 48.dp,
                iconSize = 25.dp,
                cornerRadius = 12.dp,
                active = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tile.title,
                        style = LiquidType.cardTitle,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LiquidGlassBadge(
                        text = "${tile.enabledCount}/${tile.totalCount}",
                        accent = if (tile.active) accent else palette.textTertiary,
                        dark = palette.isDark,
                        showDot = tile.active,
                    )
                }
                Text(
                    text = tile.tagline,
                    style = LiquidType.rowBody,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = MaterialSymbols.Outlined.Chevron_right,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = palette.textTertiary,
            )
        }
    }
}

@Composable
private fun CategoryGlassTile(
    tile: CategoryTileSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalLiquidPalette.current
    val accent = categoryAccentColor(tile.id, palette.isDark, palette.accent)

    LiquidGlassCard(
        modifier = modifier.semantics(mergeDescendants = true) {},
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 136.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                LiquidGlassIconWell(
                    icon = tile.icon,
                    accent = accent,
                    dark = palette.isDark,
                    size = 44.dp,
                    iconSize = 23.dp,
                    cornerRadius = 12.dp,
                    active = tile.active,
                )
                LiquidGlassBadge(
                    text = "${tile.enabledCount}/${tile.totalCount}",
                    accent = if (tile.active) accent else palette.textTertiary,
                    dark = palette.isDark,
                    showDot = tile.active,
                )
            }

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = tile.title,
                    style = LiquidType.cardTitle,
                    fontSize = 16.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tile.subtitle,
                    style = TextStyle(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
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
    val palette = LocalLiquidPalette.current
    LiquidGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassIconWell(
                icon = icon,
                accent = palette.accent,
                dark = palette.isDark,
                size = 48.dp,
                iconSize = 24.dp,
                cornerRadius = 14.dp,
                active = false,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = LiquidType.cardTitle,
                fontSize = 16.sp,
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = LiquidType.rowBody,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                LiquidGlassButton(
                    text = actionLabel,
                    onClick = onAction,
                    style = LiquidButtonStyle.PRIMARY,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Category Detail Screen (Detached Floating Glass Header + Filter + Rows)
// ---------------------------------------------------------------------------

@Composable
fun CategoryDetailScreen(categoryName: String, onBack: () -> Unit) {
    val palette = LocalLiquidPalette.current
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
                LiquidGlassSegmentedControl(
                    options = listOf("全部 (${allItems.size})", "已启用 ($enabledCount)"),
                    selectedIndex = filterTab,
                    onSelect = { filterTab = it },
                )
                Spacer(Modifier.height(14.dp))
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
                    GlassDivider(horizontalPadding = 16.dp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Global Search Screen (Launched from the detached iOS 26 Search Orb!)
// ---------------------------------------------------------------------------

@Composable
fun GlobalSearchScreen(onBack: () -> Unit) {
    val bottomInset = contentBottomInset(hasFloatingBar = false)
    val queryState = rememberTextFieldState()
    val rawQuery = queryState.text.toString()
    val query = rawQuery.trim()
    val revision = SettingsFeatureToggleBus.revision

    val searchableItems = remember {
        FeaturesProvider.ALL_HOOK_ITEMS
            .associateBy { it.name }
            .values
            .filterIsInstance<SwitchFeature>()
            .sortedBy { it.name }
    }
    val matches = remember(query, searchableItems, revision) {
        if (query.isBlank()) searchableItems.take(24)
        else searchableItems.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true) ||
                it.categories.any { c -> c.contains(query, ignoreCase = true) }
        }
    }

    BackHandler(enabled = rawQuery.isNotEmpty()) { queryState.clearText() }

    LiquidGlassScaffold(
        title = "搜索",
        subtitle = if (query.isBlank()) "快速查找任意功能开关或配置项" else "找到 ${matches.size} 项匹配结果",
        onBack = onBack,
        bottomInset = bottomInset,
    ) {
        item(key = "global_search_input") {
            LiquidGlassSearchBar(
                state = queryState,
                placeholder = "输入功能名称、分类或关键词",
                onClear = { queryState.clearText() },
            )
            Spacer(Modifier.height(14.dp))
        }

        if (matches.isEmpty()) {
            item(key = "global_search_empty") {
                EmptyStateGlassCard(
                    icon = MaterialSymbols.Outlined.Search,
                    title = "未找到「$query」",
                    subtitle = "尝试输入更简短的关键词，例如「防撤回」「广告」「背景」。",
                    actionLabel = "清除关键词",
                    onAction = { queryState.clearText() },
                )
            }
        } else {
            item(key = "global_search_section") {
                LiquidGlassSectionHeader(
                    title = if (query.isBlank()) "常用与全部功能" else "匹配功能 · ${matches.size} 项",
                )
            }
            itemsIndexed(matches, key = { _, item -> "gs_${item.name}" }) { index, item ->
                Column(
                    modifier = Modifier.groupedCardItem(index, matches.size),
                ) {
                    FeatureEntryRow(
                        item = item,
                        checked = featureChecked(item),
                        onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                    )
                    if (index < matches.lastIndex) {
                        GlassDivider(horizontalPadding = 18.dp)
                    }
                }
            }
        }
    }
}
