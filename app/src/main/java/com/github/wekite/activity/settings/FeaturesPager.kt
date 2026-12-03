package com.github.wekite.activity.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.composables.icons.materialsymbols.outlined.Close
import com.composables.icons.materialsymbols.outlined.Info
import com.composables.icons.materialsymbols.outlined.Search
import com.github.wekite.features.core.BaseFeature
import com.github.wekite.features.core.ClickableFeature
import com.github.wekite.features.core.FeaturesProvider
import com.github.wekite.features.core.SwitchFeature
import com.github.wekite.preferences.WePrefs
import com.github.wekite.ui.content.MiuixSmallTitle
import com.github.wekite.ui.content.liquid.GlassDivider
import com.github.wekite.ui.content.liquid.LiquidGlassCard
import com.github.wekite.ui.utils.theme.ThemeSettings
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

// ---------------------------------------------------------------------------
//  Shared switch state
// ---------------------------------------------------------------------------

/** Special category shown first in the feature grid: only features currently enabled. */
const val ENABLED_FEATURES_CATEGORY = "__enabled_features__"

private fun isFeatureCurrentlyEnabled(feature: SwitchFeature): Boolean =
    WePrefs.getBoolOrDef(feature.name, feature.defaultEnabled) ||
        (feature is ClickableFeature && feature.alwaysEnabled)

private fun enabledFeatureItems(): List<SwitchFeature> =
    FeaturesProvider.ALL_HOOK_ITEMS
        .associateBy { it.name }
        .values
        .filterIsInstance<SwitchFeature>()
        .filter(::isFeatureCurrentlyEnabled)
        .sortedBy { it.name }

/**
 * Current switch state of [item], read straight from MMKV using the feature's own
 * [SwitchFeature.defaultEnabled] — the very default `SwitchFeature.startup()` applies.
 */
@Composable
internal fun featureChecked(item: BaseFeature): Boolean {
    val revision = SettingsFeatureToggleBus.revision
    return remember(item.name, revision) {
        WePrefs.getBoolOrDef(item.name, (item as? SwitchFeature)?.defaultEnabled == true)
    }
}

private data class CategoryTileSpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val subtitle: String,
    val active: Boolean,
    val emphasized: Boolean = false,
)

// ---------------------------------------------------------------------------
//  Page 1 — Features (search bar + adaptive two-column glass category grid)
// ---------------------------------------------------------------------------

@Composable
fun FeaturesPager(onOpenCategory: (String) -> Unit) {
    val instanceState = LocalInstanceEnabledState.current
    val instanceEnabled = instanceState.enabled
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    val searching = query.isNotBlank()
    val revision = SettingsFeatureToggleBus.revision
    val bottomInset = contentBottomInset(hasFloatingBar = true)
    val fontScale = LocalDensity.current.fontScale
    val compactWidth = LocalConfiguration.current.screenWidthDp < 340
    val columns = SettingsUiLogic.categoryColumnCount(fontScale = fontScale, compactWidth = compactWidth)

    val searchableItems = remember {
        FeaturesProvider.ALL_HOOK_ITEMS
            .associateBy { it.name }
            .values
            .filterIsInstance<SwitchFeature>()
            .toList()
    }
    val filteredItems = remember(query, searchableItems) {
        if (!searching) emptyList()
        else searchableItems.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
        }
    }

    val categoryTiles = remember(revision, searchableItems) {
        val totalEnabled = searchableItems.count(::isFeatureCurrentlyEnabled)
        buildList {
            add(
                CategoryTileSpec(
                    id = ENABLED_FEATURES_CATEGORY,
                    title = "已启用功能",
                    icon = MaterialSymbols.Outlined.Checklist,
                    subtitle = SettingsUiLogic.formatEnabledOverviewSubtitle(totalEnabled, searchableItems.size),
                    active = totalEnabled > 0,
                    emphasized = true,
                ),
            )
            for ((name, icon) in FEATURE_CATEGORIES) {
                val categoryFeatures = FeaturesProvider.ALL_HOOK_ITEMS.filter { name in it.categories }
                val enabledCount = categoryFeatures
                    .filterIsInstance<SwitchFeature>()
                    .count(::isFeatureCurrentlyEnabled)
                val metrics = SettingsUiLogic.summarizeCategory(categoryFeatures.size, enabledCount)
                add(
                    CategoryTileSpec(
                        id = name,
                        title = name,
                        icon = icon,
                        subtitle = metrics.subtitle,
                        active = metrics.hasEnabled,
                    ),
                )
            }
        }
    }

    // A back press while searching clears the query first (after the IME's own
    // back has dismissed the keyboard) rather than exiting the module settings.
    BackHandler(enabled = searching) { queryState.clearText() }

    MiuixListScaffold(title = "功能") {
        item {
            TextField(
                state = queryState,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth(),
                label = "搜索功能名称或说明",
                leadingIcon = {
                    Icon(
                        imageVector = MaterialSymbols.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                },
                trailingIcon = {
                    if (searching) {
                        IconButton(onClick = { queryState.clearText() }) {
                            Icon(
                                imageVector = MaterialSymbols.Outlined.Close,
                                contentDescription = "清除搜索",
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                },
            )
        }

        if (!instanceEnabled) {
            item {
                LiquidGlassCard(
                    Modifier
                        .padding(top = 12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Outlined.Info,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "当前微信实例功能开关已停用。前往「设置」启用当前实例并自行重启微信后即可调整功能。",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }

        if (searching) {
            item {
                MiuixSmallTitle(
                    text = if (filteredItems.isEmpty()) "搜索结果" else "找到 ${filteredItems.size} 项功能",
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (filteredItems.isEmpty()) {
                item {
                    EmptyStateGlassCard(
                        icon = MaterialSymbols.Outlined.Search,
                        title = "未找到与「${query.trim()}」匹配的功能",
                        subtitle = "尝试更换关键词，或清除搜索查看全部分类。",
                        actionLabel = "清除搜索",
                        onAction = { queryState.clearText() },
                    )
                }
            } else {
                itemsIndexed(filteredItems, key = { _, item -> item.name }) { index, item ->
                    Column(
                        modifier = Modifier
                            .then(if (index == 0) Modifier.padding(top = 4.dp) else Modifier)
                            .groupedCardItem(index, filteredItems.size),
                    ) {
                        FeatureEntryRow(
                            item = item,
                            checked = featureChecked(item),
                            onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                        )
                        if (index < filteredItems.lastIndex) {
                            GlassDivider()
                        }
                    }
                }
            }
        } else {
            for (rowTiles in categoryTiles.chunked(columns)) {
                item(key = rowTiles.joinToString("|") { it.id }) {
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
        }

        item { Spacer(Modifier.height(bottomInset)) }
    }
}

@Composable
private fun CategoryGlassTile(
    tile: CategoryTileSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val dark = ThemeSettings.themeMode.resolve()
    val scheme = MiuixTheme.colorScheme
    val badgeBg = when {
        tile.emphasized -> scheme.primary.copy(alpha = if (dark) 0.28f else 0.16f)
        tile.active -> scheme.primary.copy(alpha = if (dark) 0.22f else 0.13f)
        else -> scheme.primary.copy(alpha = if (dark) 0.14f else 0.09f)
    }
    val badgeBorder = if (tile.emphasized || tile.active) {
        scheme.primary.copy(alpha = if (dark) 0.42f else 0.26f)
    } else {
        Color.White.copy(alpha = if (dark) 0.12f else 0.48f)
    }

    LiquidGlassCard(
        modifier = modifier.semantics(mergeDescendants = true) {},
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 132.dp)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg)
                        .border(1.dp, badgeBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = scheme.primary,
                    )
                }
                if (tile.active) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, end = 2.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tile.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tile.subtitle,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = 12.sp,
                    color = if (tile.active) scheme.primary else scheme.onSurfaceVariantSummary,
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
    LiquidGlassCard(Modifier.padding(top = 12.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    text = actionLabel,
                    onClick = onAction,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
//  Category detail
// ---------------------------------------------------------------------------

@Composable
fun CategoryDetailScreen(categoryName: String, onBack: () -> Unit) {
    val bottomInset = contentBottomInset(hasFloatingBar = false)
    val revision = SettingsFeatureToggleBus.revision
    val items = remember(categoryName, revision) {
        if (categoryName == ENABLED_FEATURES_CATEGORY) {
            enabledFeatureItems()
        } else {
            // 置顶项排第一（KSP 生成顺序无法用命名控制，见 BaseFeature.pinnedFirst）；
            // sortedByDescending 是稳定排序 ⇒ 其余项保持原顺序。
            FeaturesProvider.ALL_HOOK_ITEMS
                .filter { categoryName in it.categories }
                .sortedByDescending { it.pinnedFirst }
        }
    }
    val enabledCount = remember(items, revision) {
        items.filterIsInstance<SwitchFeature>().count(::isFeatureCurrentlyEnabled)
    }

    MiuixListScaffold(
        title = if (categoryName == ENABLED_FEATURES_CATEGORY) "已启用功能" else categoryName,
        navigationIcon = { SettingsBackButton(onClick = onBack) },
    ) {
        if (items.isEmpty()) {
            item {
                EmptyStateGlassCard(
                    icon = MaterialSymbols.Outlined.Checklist,
                    title = if (categoryName == ENABLED_FEATURES_CATEGORY) "当前没有已启用的功能" else "当前分类暂无功能",
                    subtitle = if (categoryName == ENABLED_FEATURES_CATEGORY) {
                        "在功能分类中开启需要的功能后，它们会集中展示在这里。"
                    } else {
                        "该分类目前没有可配置的开关项。"
                    },
                )
            }
            item { Spacer(Modifier.height(bottomInset)) }
            return@MiuixListScaffold
        }

        item {
            MiuixSmallTitle(
                text = if (categoryName == ENABLED_FEATURES_CATEGORY) {
                    "共启用 ${items.size} 项功能"
                } else {
                    SettingsUiLogic.summarizeCategory(items.size, enabledCount).subtitle
                },
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        itemsIndexed(items, key = { _, item -> item.name }) { index, item ->
            Column(
                modifier = Modifier
                    .then(if (index == 0) Modifier.padding(top = 4.dp) else Modifier)
                    .groupedCardItem(index, items.size),
            ) {
                FeatureEntryRow(
                    item = item,
                    checked = featureChecked(item),
                    onCheckedChange = { SettingsFeatureToggleBus.notifyChanged() },
                )
                if (index < items.lastIndex) {
                    GlassDivider()
                }
            }
        }

        item { Spacer(Modifier.height(bottomInset)) }
    }
}
