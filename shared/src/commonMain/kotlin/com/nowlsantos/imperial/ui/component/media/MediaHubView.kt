package com.nowlsantos.imperial.ui.component.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.MediaCategory
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.media_filter_action
import com.nowlsantos.imperial.resources.media_filter_all
import com.nowlsantos.imperial.resources.media_filter_comedy
import com.nowlsantos.imperial.resources.media_filter_dance_electronic
import com.nowlsantos.imperial.resources.media_filter_drama
import com.nowlsantos.imperial.resources.media_filter_entertainment
import com.nowlsantos.imperial.resources.media_filter_family
import com.nowlsantos.imperial.resources.media_filter_local
import com.nowlsantos.imperial.resources.media_filter_news
import com.nowlsantos.imperial.resources.media_filter_pop
import com.nowlsantos.imperial.resources.media_filter_relaxing
import com.nowlsantos.imperial.resources.media_filter_scifi
import com.nowlsantos.imperial.resources.media_filter_sports
import com.nowlsantos.imperial.resources.media_filter_top_40
import com.nowlsantos.imperial.resources.tv_filter_label
import com.nowlsantos.imperial.resources.tv_filter_selected_format
import com.nowlsantos.imperial.resources.tv_no_channels
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialColors
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource

private val MEDIA_FILTER_QUERY_REGEX = Regex("[^a-z0-9&]")
private val MEDIA_CONTENT_CLEAN_REGEX = Regex("[^a-z0-9&,\\s]")

private val FILTER_BAR_SHAPE = RoundedCornerShape(10.dp)
private val VOICE_SCROLL_DISTANCE = 576.dp
private val VOICE_SCROLL_SPEC = tween<Float>(durationMillis = 800, easing = ConciergeMotion.SmoothEasing)
private const val CONTENT_TYPE_CHANNEL = "media_channel"
private const val DEFAULT_FILTER_ALL = "All"

private fun AnimatedContentTransitionScope<String>.mediaFilterTransitionSpec(): ContentTransform =
    fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.STATE_CHANGE_MS))
        .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
        .using(SizeTransform(clip = false))

/**
 * Pre-indexed media item metadata.
 * `contentTokens` is derived strictly from [DocumentNode.content] (never `name` or `keywords`)
 * to uphold the MediaHub content-only filtering mandate while avoiding per-switch Regex passes.
 */
private class IndexedMediaItem(
    val node: DocumentNode,
    val lowerName: String,
    val contentTokens: List<String>
)

private data class ResolvedMediaState(
    val activeGenre: String?,
    val activeSelectedItem: DocumentNode?,
    val isFilterAction: Boolean
)

private class MediaHubTracker(
    var lastHandledScrollId: Long?,
    var lastLoggedNode: DocumentNode? = null
)

private fun resolveMediaState(
    activeMediaVal: String?,
    filterCategories: List<String>,
    indexedItems: List<IndexedMediaItem>
): ResolvedMediaState {
    if (activeMediaVal.isNullOrBlank()) {
        return ResolvedMediaState(
            activeGenre = null,
            activeSelectedItem = null,
            isFilterAction = false
        )
    }

    val rawValue = activeMediaVal
        .replace("Play:", "", ignoreCase = true)
        .replace("Play", "", ignoreCase = true)
        .replace("Filter:", "", ignoreCase = true)
        .replace("Filter", "", ignoreCase = true)
        .trim()

    val isFilterChipMatch = filterCategories.any { chip ->
        !chip.equals(DEFAULT_FILTER_ALL, ignoreCase = true) && chip.equals(rawValue, ignoreCase = true)
    }
    val isFilterAction = activeMediaVal.startsWith("Filter", ignoreCase = true) || isFilterChipMatch

    val activeGenre = if (rawValue.isNotBlank() && isFilterAction) {
        filterCategories.find { chip -> chip.equals(rawValue, ignoreCase = true) } ?: rawValue
    } else {
        null
    }

    // STRICT MANDATE: Derive selected channel ONLY when NOT a filter action
    val activeSelectedItem = if (!isFilterAction && rawValue.isNotBlank()) {
        val cleanActive = rawValue.lowercase()
        indexedItems.firstOrNull { indexed ->
            indexed.lowerName == cleanActive ||
                (cleanActive.length >= 3 && indexed.lowerName.contains(cleanActive))
        }?.node
    } else {
        null
    }

    return ResolvedMediaState(
        activeGenre = activeGenre,
        activeSelectedItem = activeSelectedItem,
        isFilterAction = isFilterAction
    )
}

/**
 * STRICT MANDATE: Media filtering checks `item.content` tokens ONLY (zero reference to `name` or `keywords`).
 */
private fun filterMediaItemsByContent(
    allNodes: List<DocumentNode>,
    indexedItems: List<IndexedMediaItem>,
    filter: String,
    hasFilterCategories: Boolean
): List<DocumentNode> {
    if (filter.equals(DEFAULT_FILTER_ALL, ignoreCase = true) || (!hasFilterCategories && filter.isBlank())) {
        return allNodes
    }
    val query = filter.lowercase().replace(MEDIA_FILTER_QUERY_REGEX, "").trim()
    if (query.isEmpty()) return allNodes

    val result = ArrayList<DocumentNode>(indexedItems.size)
    for (i in indexedItems.indices) {
        val indexed = indexedItems[i]
        val tokens = indexed.contentTokens
        var matches = false
        for (t in tokens.indices) {
            val token = tokens[t]
            if (token == query || token.contains(query) || query.contains(token)) {
                matches = true
                break
            }
        }
        if (matches) {
            result.add(indexed.node)
        }
    }
    return result
}

/**
 * MEDIA HUB VIEW (Phone TV Control)
 * Top category filter dropdown + 3-column 60fps scrolling TV channel grid.
 * STRICT MANDATES:
 * 1. Media filtering checks item.content ONLY.
 * 2. Genre filter actions update the active filter state ONLY (channel cards are not highlighted).
 * 3. Zero reference to item.keywords or item.name during media filtering.
 */
@Composable
fun MediaHubView(
    node: DocumentNode,
    mediaState: Map<String, String> = emptyMap(),
    isFilterDropdownExpanded: Boolean = false,
    onFilterDropdownExpandChange: ((Boolean) -> Unit)? = null,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onMediaControlClick: (category: String, action: String, item: String) -> Unit = { _, _, _ -> }
) {
    val tracker = remember { MediaHubTracker(lastHandledScrollId = scrollEvent?.id) }
    val categoryKey = remember(node.name) { node.name.uppercase().trim() }
    val mediaCategory = remember(node.name) { MediaCategory.from(node.name) }
    val filterCategories = mediaCategory.filterCategories

    val indexedItems = remember(node.children) {
        node.children.map { item ->
            val cleanedContent = item.content.lowercase().replace(MEDIA_CONTENT_CLEAN_REGEX, "")
            val tokens = cleanedContent
                .split(',', ' ')
                .map { it.trim() }
                .filter { it.isNotBlank() }
            IndexedMediaItem(
                node = item,
                lowerName = item.name.lowercase(),
                contentTokens = tokens
            )
        }
    }

    // Keying local touch overrides on (node.name, mediaState) clears stale touch overrides
    // synchronously on Frame 1 whenever voice or state updates mediaState—without a 2nd-frame LaunchedEffect.
    var userSelectedFilter by remember(node.name, mediaState) { mutableStateOf<String?>(null) }
    var userSelectedItem by remember(node.name, mediaState) { mutableStateOf<DocumentNode?>(null) }
    var localFilterDropdownExpanded by remember(node.name) { mutableStateOf(false) }
    val effectiveFilterDropdownExpanded = if (onFilterDropdownExpandChange != null) {
        isFilterDropdownExpanded
    } else {
        localFilterDropdownExpanded
    }

    val activeMediaVal = mediaState[categoryKey]
    val resolvedState = remember(activeMediaVal, filterCategories, indexedItems) {
        resolveMediaState(
            activeMediaVal = activeMediaVal,
            filterCategories = filterCategories,
            indexedItems = indexedItems
        )
    }

    val selectedFilter = userSelectedFilter ?: resolvedState.activeGenre ?: DEFAULT_FILTER_ALL

    // STRICT MANDATE: On filter action, update active filter ONLY (channel cards are not highlighted)
    val activeItem = if (resolvedState.isFilterAction && userSelectedItem == null) {
        null
    } else {
        userSelectedItem ?: resolvedState.activeSelectedItem
    }
    val activeItemName = activeItem?.name

    val activeGridState = key(node.name, selectedFilter) { rememberLazyGridState() }
    val activeFilteredNodes = remember(selectedFilter, node.children, indexedItems, filterCategories) {
        filterMediaItemsByContent(
            allNodes = node.children,
            indexedItems = indexedItems,
            filter = selectedFilter,
            hasFilterCategories = filterCategories.isNotEmpty()
        )
    }

    val latestOnScrollStatusChanged by rememberUpdatedState(onScrollStatusChanged)

    SideEffect {
        if (tracker.lastLoggedNode !== node) {
            tracker.lastLoggedNode = node
            Logger.d(
                "MediaHubView rendering section '${node.name}' with ${node.children.size} items",
                "MEDIA_HUB"
            )
        }
    }

    LaunchedEffect(activeGridState, onScrollStatusChanged) {
        snapshotFlow {
            activeGridState.canScrollForward to activeGridState.canScrollBackward
        }
            .distinctUntilChanged()
            .collect { (canDown, canUp) ->
                latestOnScrollStatusChanged(canDown, canUp)
            }
    }

    if (scrollEvent != null) {
        val fourRowsPx = with(LocalDensity.current) { VOICE_SCROLL_DISTANCE.toPx() }
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == tracker.lastHandledScrollId) return@LaunchedEffect
            tracker.lastHandledScrollId = scrollEvent.id
            when (scrollEvent.direction) {
                "DOWN" -> activeGridState.animateScrollBy(
                    value = fourRowsPx,
                    animationSpec = VOICE_SCROLL_SPEC
                )
                "UP" -> activeGridState.animateScrollBy(
                    value = -fourRowsPx,
                    animationSpec = VOICE_SCROLL_SPEC
                )
                "TOP" -> activeGridState.animateScrollToItem(0)
                "BOTTOM" -> activeGridState.animateScrollToItem(
                    (activeFilteredNodes.size - 1).coerceAtLeast(0)
                )
            }
        }
    }

    val latestOnMediaControlClick by rememberUpdatedState(onMediaControlClick)
    val latestOnFilterDropdownExpandChange by rememberUpdatedState(onFilterDropdownExpandChange)
    val handleExpandChange = remember(node.name) {
        { expanded: Boolean ->
            val externalHandler = latestOnFilterDropdownExpandChange
            if (externalHandler != null) {
                externalHandler(expanded)
            } else {
                localFilterDropdownExpanded = expanded
            }
        }
    }
    val handleFilterSelected = remember(node.name, mediaState, categoryKey) {
        { category: String ->
            handleExpandChange(false)
            userSelectedFilter = category
            userSelectedItem = null
            latestOnMediaControlClick(categoryKey, "Filter", category)
        }
    }
    val handleChannelSelected = remember(node.name, mediaState, categoryKey) {
        { item: DocumentNode ->
            handleExpandChange(false)
            userSelectedItem = item
            latestOnMediaControlClick(categoryKey, "Play", item.name)
        }
    }

    val colors = ImperialTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        if (filterCategories.isNotEmpty()) {
            MediaFilterDropdownBar(
                filterCategories = filterCategories,
                selectedFilter = selectedFilter,
                isExpanded = effectiveFilterDropdownExpanded,
                colors = colors,
                onExpandChange = handleExpandChange,
                onFilterSelected = handleFilterSelected
            )
        }

        AnimatedContent(
            targetState = selectedFilter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            transitionSpec = { mediaFilterTransitionSpec() },
            label = "tvFilterTransition"
        ) { targetFilter ->
            val isTargetCurrent = targetFilter == selectedFilter
            val paneNodes = if (isTargetCurrent) {
                activeFilteredNodes
            } else {
                remember(targetFilter, node.children, indexedItems, filterCategories) {
                    filterMediaItemsByContent(
                        allNodes = node.children,
                        indexedItems = indexedItems,
                        filter = targetFilter,
                        hasFilterCategories = filterCategories.isNotEmpty()
                    )
                }
            }
            val paneGridState: LazyGridState = if (isTargetCurrent) {
                activeGridState
            } else {
                rememberLazyGridState()
            }

            if (paneNodes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.tv_no_channels),
                        style = sfTypography.bodyLarge,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    state = paneGridState,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(
                        items = paneNodes,
                        key = { item -> item.name },
                        contentType = { CONTENT_TYPE_CHANNEL }
                    ) { item ->
                        MediaChannelGridItem(
                            item = item,
                            isSelected = activeItemName != null &&
                                activeItemName.equals(item.name, ignoreCase = true),
                            onChannelSelected = handleChannelSelected
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaFilterDropdownBar(
    filterCategories: List<String>,
    selectedFilter: String,
    isExpanded: Boolean,
    colors: ImperialColors,
    onExpandChange: (Boolean) -> Unit,
    onFilterSelected: (String) -> Unit
) {
    val baseFilterLabel = stringResource(Res.string.tv_filter_label)
    val isAllSelected = selectedFilter.equals(DEFAULT_FILTER_ALL, ignoreCase = true)
    val filterDisplayLabel = if (isAllSelected) {
        baseFilterLabel
    } else {
        stringResource(
            Res.string.tv_filter_selected_format,
            baseFilterLabel,
            localizedMediaFilterLabel(selectedFilter)
        )
    }
    val borderColor = if (!isAllSelected) {
        colors.accentGoldBright.copy(alpha = 0.5f)
    } else {
        colors.borderSubtle
    }
    val chevronRotationState = animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = ConciergeMotion.smoothTween(260),
        label = "filterChevronRotation"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(FILTER_BAR_SHAPE)
                .background(colors.cardSurface)
                .border(0.5.dp, borderColor, FILTER_BAR_SHAPE)
                .clickable(role = Role.Button) { onExpandChange(true) }
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = filterDisplayLabel,
                style = sfTypography.bodyLarge,
                color = colors.textPrimary.copy(alpha = 0.9f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal
            )

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = baseFilterLabel,
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotationState.value }
            )
        }

        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { onExpandChange(false) },
            containerColor = colors.cardSurface,
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            for (i in filterCategories.indices) {
                val category = filterCategories[i]
                val isSelected = selectedFilter.equals(category, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = localizedMediaFilterLabel(category),
                            style = sfTypography.bodyLarge,
                            color = if (isSelected) colors.accentGoldBright else colors.textPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = colors.accentGoldBright,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        null
                    },
                    onClick = { onFilterSelected(category) }
                )
            }
        }
    }
}

@Composable
private fun MediaChannelGridItem(
    item: DocumentNode,
    isSelected: Boolean,
    onChannelSelected: (DocumentNode) -> Unit
) {
    val onClick = remember(item, onChannelSelected) {
        { onChannelSelected(item) }
    }
    MediaChannelCard(
        node = item,
        isSelected = isSelected,
        onClick = onClick
    )
}

@Composable
private fun localizedMediaFilterLabel(category: String): String {
    return when (category.trim().lowercase()) {
        "all" -> stringResource(Res.string.media_filter_all)
        "local" -> stringResource(Res.string.media_filter_local)
        "news" -> stringResource(Res.string.media_filter_news)
        "entertainment" -> stringResource(Res.string.media_filter_entertainment)
        "family" -> stringResource(Res.string.media_filter_family)
        "sports" -> stringResource(Res.string.media_filter_sports)
        "top 40" -> stringResource(Res.string.media_filter_top_40)
        "pop" -> stringResource(Res.string.media_filter_pop)
        "dance & electronic" -> stringResource(Res.string.media_filter_dance_electronic)
        "relaxing" -> stringResource(Res.string.media_filter_relaxing)
        "action" -> stringResource(Res.string.media_filter_action)
        "comedy" -> stringResource(Res.string.media_filter_comedy)
        "drama" -> stringResource(Res.string.media_filter_drama)
        "sci-fi" -> stringResource(Res.string.media_filter_scifi)
        else -> category
    }
}
