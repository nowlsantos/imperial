package com.nowlsantos.imperial.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable

private val CHOICE_LIST_PADDING = PaddingValues(top = 12.dp, bottom = 24.dp)
private const val VOICE_SCROLL_STEP = 2
private const val CONTENT_TYPE_PHOTO_BANNER = "photo_banner"
private const val CONTENT_TYPE_ICON_BANNER = "icon_banner"

private class ChoiceListTracker(
    var lastNodes: List<DocumentNode>,
    var lastHandledScrollId: Long?
) {
    var lastLoggedTitle: String? = null
    var lastLoggedNodes: List<DocumentNode>? = null
    var lastCanScrollDown: Boolean? = null
    var lastCanScrollUp: Boolean? = null
}

/**
 * CHOICE_LIST
 * Single-column vertical scrolling list of category/item banner cards for portrait phone UI.
 */
@Composable
fun ChoiceList(
    title: String,
    nodes: List<DocumentNode>,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onNodeClick: (DocumentNode) -> Unit,
) {
    val tracker = remember(title) {
        ChoiceListTracker(
            lastNodes = nodes,
            lastHandledScrollId = scrollEvent?.id
        )
    }

    SideEffect {
        if (tracker.lastLoggedTitle != title || tracker.lastLoggedNodes !== nodes) {
            tracker.lastLoggedTitle = title
            tracker.lastLoggedNodes = nodes
            Logger.d("ChoiceList '$title' rendering ${nodes.size} nodes", "CHOICE_LIST")
        }
    }

    val lazyListState = key(title) { rememberLazyListState() }

    LaunchedEffect(title, nodes) {
        if (tracker.lastNodes !== nodes) {
            tracker.lastNodes = nodes
            lazyListState.scrollToItem(0)
        }
    }

    val canScrollDown by remember(lazyListState) { derivedStateOf { lazyListState.canScrollForward } }
    val canScrollUp by remember(lazyListState) { derivedStateOf { lazyListState.canScrollBackward } }
    val latestOnScrollStatusChanged by rememberUpdatedState(onScrollStatusChanged)

    SideEffect {
        if (tracker.lastCanScrollDown != canScrollDown || tracker.lastCanScrollUp != canScrollUp) {
            tracker.lastCanScrollDown = canScrollDown
            tracker.lastCanScrollUp = canScrollUp
            latestOnScrollStatusChanged(canScrollDown, canScrollUp)
        }
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == tracker.lastHandledScrollId) return@LaunchedEffect
            tracker.lastHandledScrollId = scrollEvent.id
            val maxIndex = (nodes.size - 1).coerceAtLeast(0)
            when (scrollEvent.direction) {
                "DOWN" -> {
                    val targetIndex = (lazyListState.firstVisibleItemIndex + VOICE_SCROLL_STEP).coerceAtMost(maxIndex)
                    lazyListState.animateScrollToItem(targetIndex)
                }
                "UP" -> {
                    val targetIndex = (lazyListState.firstVisibleItemIndex - VOICE_SCROLL_STEP).coerceAtLeast(0)
                    lazyListState.animateScrollToItem(targetIndex)
                }
                "TOP" -> lazyListState.animateScrollToItem(0)
                "BOTTOM" -> lazyListState.animateScrollToItem(maxIndex)
            }
        }
    }

    val latestOnNodeClick by rememberUpdatedState(onNodeClick)

    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = CHOICE_LIST_PADDING,
    ) {
        itemsIndexed(
            items = nodes,
            key = { index, node -> "${node.name}_$index" },
            contentType = { _, node ->
                if (resolveExactPhotoDrawable(node.imageAsset) != null) {
                    CONTENT_TYPE_PHOTO_BANNER
                } else {
                    CONTENT_TYPE_ICON_BANNER
                }
            }
        ) { _, node ->
            val onClick = remember(node) { { latestOnNodeClick(node) } }
            CategoryBannerCard(
                node = node,
                onClick = onClick,
            )
        }
    }
}
