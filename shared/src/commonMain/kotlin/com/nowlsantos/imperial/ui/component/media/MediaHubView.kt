package com.nowlsantos.imperial.ui.component.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.draw.rotate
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import org.jetbrains.compose.resources.stringResource

private val MEDIA_FILTER_QUERY_REGEX = Regex("[^a-z0-9&]")
private val MEDIA_CONTENT_CLEAN_REGEX = Regex("[^a-z0-9&,\\s]")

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
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onMediaControlClick: (category: String, action: String, item: String) -> Unit = { _, _, _ -> }
) {
    Logger.d("MediaHubView rendering section '${node.name}' with ${node.children.size} items", "MEDIA_HUB")

    val mediaCategory = remember(node.name) { MediaCategory.from(node.name) }
    val filterCategories = mediaCategory.filterCategories

    var userSelectedFilter by remember(node.name) { mutableStateOf<String?>(null) }
    var userSelectedItem by remember(node.name) { mutableStateOf<DocumentNode?>(null) }
    var isFilterDropdownExpanded by remember { mutableStateOf(false) }

    // Clear local user touch overrides whenever a voice command updates mediaState
    LaunchedEffect(mediaState) {
        userSelectedFilter = null
        userSelectedItem = null
    }

    // Synchronously derive active genre filter from mediaState on frame 1
    val activeMediaVal = mediaState[node.name.uppercase().trim()]

    val rawValue = if (!activeMediaVal.isNullOrBlank()) {
        activeMediaVal.replace("Play:", "", ignoreCase = true)
            .replace("Play", "", ignoreCase = true)
            .replace("Filter:", "", ignoreCase = true)
            .replace("Filter", "", ignoreCase = true).trim()
    } else ""

    val isFilterChipMatch = filterCategories.any { chip ->
        !chip.equals("All", ignoreCase = true) && chip.equals(rawValue, ignoreCase = true)
    }

    val isFilterAction = (activeMediaVal?.startsWith("Filter", ignoreCase = true) == true) || isFilterChipMatch

    val activeGenreFromState: String? = if (!activeMediaVal.isNullOrBlank() && rawValue.isNotBlank() && isFilterAction) {
        filterCategories.find { chip -> chip.equals(rawValue, ignoreCase = true) } ?: rawValue
    } else null

    val selectedFilter = userSelectedFilter ?: activeGenreFromState ?: "All"

    // Synchronously derive selected channel from mediaState on frame 1 ONLY when NOT a filter action
    val activeSelectedItem: DocumentNode? = if (!activeMediaVal.isNullOrBlank() && !isFilterAction) {
        val cleanActive = rawValue.lowercase()
        node.children.find { child ->
            val childName = child.name.lowercase()
            childName == cleanActive || (cleanActive.length >= 3 && childName.contains(cleanActive))
        }
    } else null

    // STRICT MANDATE: On filter action, update active filter ONLY!
    val activeItem = if (isFilterAction) null else (userSelectedItem ?: activeSelectedItem)

    val lazyGridState = key(node.name, selectedFilter) { rememberLazyGridState() }

    // Reset scroll position to TOP whenever a new genre filter is selected
    LaunchedEffect(node.name, selectedFilter) {
        lazyGridState.scrollToItem(0)
    }

    // STRICT MANDATE: Media filtering checks item.content ONLY!
    val filteredNodes = remember(selectedFilter, node.children) {
        if (selectedFilter.equals("All", ignoreCase = true) || (filterCategories.isEmpty() && selectedFilter.isBlank())) {
            node.children
        } else {
            val query = selectedFilter.lowercase().replace(MEDIA_FILTER_QUERY_REGEX, "").trim()
            node.children.filter { item ->
                val cleanedContent = item.content.lowercase().replace(MEDIA_CONTENT_CLEAN_REGEX, "")
                val contentTokens = cleanedContent.split(",", " ").map { it.trim() }.filter { it.isNotBlank() }

                contentTokens.any { token -> token == query || token.contains(query) || query.contains(token) }
            }
        }
    }

    // Real-time Scroll Ability Detection
    val canScrollDown by remember(lazyGridState) { derivedStateOf { lazyGridState.canScrollForward } }
    val canScrollUp by remember(lazyGridState) { derivedStateOf { lazyGridState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    val density = LocalDensity.current
    val fourRowsPx = with(density) { 576.dp.toPx() }

    // Voice-Controlled Smooth Silky Scroll Animations (800ms FastOutSlowInEasing Glide)
    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            when (event.direction) {
                "DOWN" -> {
                    lazyGridState.animateScrollBy(
                        value = fourRowsPx,
                        animationSpec = tween(durationMillis = 800, easing = ConciergeMotion.SmoothEasing)
                    )
                }
                "UP" -> {
                    lazyGridState.animateScrollBy(
                        value = -fourRowsPx,
                        animationSpec = tween(durationMillis = 800, easing = ConciergeMotion.SmoothEasing)
                    )
                }
                "TOP" -> lazyGridState.animateScrollToItem(0)
                "BOTTOM" -> lazyGridState.animateScrollToItem((filteredNodes.size - 1).coerceAtLeast(0))
            }
        }
    }

    val baseFilterLabel = stringResource(Res.string.tv_filter_label)
    val filterDisplayLabel = if (selectedFilter.equals("All", ignoreCase = true)) {
        baseFilterLabel
    } else {
        stringResource(
            Res.string.tv_filter_selected_format,
            baseFilterLabel,
            localizedMediaFilterLabel(selectedFilter)
        )
    }

    val colors = ImperialTheme.colors
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // TOP CATEGORY FILTER DROPDOWN
        if (filterCategories.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable { isFilterDropdownExpanded = true },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = if (!selectedFilter.equals("All", ignoreCase = true)) {
                            colors.accentGoldBright.copy(alpha = 0.5f)
                        } else {
                            colors.borderSubtle
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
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

                        val chevronRotation by animateFloatAsState(
                            targetValue = if (isFilterDropdownExpanded) 180f else 0f,
                            animationSpec = ConciergeMotion.smoothTween(260),
                            label = "filterChevronRotation"
                        )

                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = baseFilterLabel,
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }

                DropdownMenu(
                    expanded = isFilterDropdownExpanded,
                    onDismissRequest = { isFilterDropdownExpanded = false },
                    containerColor = colors.cardSurface,
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    filterCategories.forEach { category ->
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
                            } else null,
                            onClick = {
                                isFilterDropdownExpanded = false
                                userSelectedFilter = category
                                userSelectedItem = null
                                onMediaControlClick(node.name.uppercase().trim(), "Filter", category)
                            }
                        )
                    }
                }
            }
        }

        // 3-COLUMN TV CHANNEL GRID
        AnimatedContent(
            targetState = selectedFilter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            transitionSpec = {
                fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.STATE_CHANGE_MS))
                    .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
                    .using(SizeTransform(clip = false))
            },
            label = "tvFilterTransition"
        ) { _ ->
            if (filteredNodes.isEmpty()) {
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
                    state = lazyGridState,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredNodes, key = { it.name }) { item ->
                        val isSelected = activeItem?.name.equals(item.name, ignoreCase = true)
                        MediaChannelCard(
                            node = item,
                            isSelected = isSelected,
                            onClick = {
                                userSelectedItem = item
                                val cat = node.name.uppercase().trim()
                                onMediaControlClick(cat, "Play", item.name)
                            }
                        )
                    }
                }
            }
        }
    }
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
