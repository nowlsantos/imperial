package com.nowlsantos.imperial.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.utils.Logger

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
    Logger.d("ChoiceList '$title' rendering ${nodes.size} nodes", "CHOICE_LIST")
    val lazyListState = key(title) { rememberLazyListState() }

    LaunchedEffect(title, nodes) {
        lazyListState.scrollToItem(0)
    }

    val canScrollDown by remember(lazyListState) { derivedStateOf { lazyListState.canScrollForward } }
    val canScrollUp by remember(lazyListState) { derivedStateOf { lazyListState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    // Voice-Controlled Smooth Scroll Animations
    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            when (event.direction) {
                "DOWN" -> {
                    val currentIndex = lazyListState.firstVisibleItemIndex
                    val targetIndex = (currentIndex + 2).coerceAtMost((nodes.size - 1).coerceAtLeast(0))
                    lazyListState.animateScrollToItem(targetIndex)
                }
                "UP" -> {
                    val currentIndex = lazyListState.firstVisibleItemIndex
                    val targetIndex = (currentIndex - 2).coerceAtLeast(0)
                    lazyListState.animateScrollToItem(targetIndex)
                }
                "TOP" -> lazyListState.animateScrollToItem(0)
                "BOTTOM" -> lazyListState.animateScrollToItem((nodes.size - 1).coerceAtLeast(0))
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        ) {
            itemsIndexed(nodes, key = { index, node -> "${node.name}_$index" }) { _, node ->
                CategoryBannerCard(
                    node = node,
                    onClick = { onNodeClick(node) },
                )
            }
        }
    }
}
