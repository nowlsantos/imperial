package com.nowlsantos.imperial.ui.component

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.ui.component.widget.RoomControlWidget
import com.nowlsantos.imperial.ui.component.widget.ServiceActionWidget
import com.nowlsantos.imperial.ui.component.widget.SmartText
import com.nowlsantos.imperial.ui.component.widget.resolveServiceActionDisplay
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.LoadImage
import com.nowlsantos.imperial.utils.Logger

private val HERO_CORNER_SHAPE = RoundedCornerShape(16.dp)
private val SCROLL_GLIDE_SPEC = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)

private class DetailViewTracker(
    var lastNode: DocumentNode,
    var lastHandledScrollId: Long?
) {
    var lastLoggedNode: DocumentNode? = null
    var lastCanScrollDown: Boolean? = null
    var lastCanScrollUp: Boolean? = null
}

@Composable
fun DetailView(
    node: DocumentNode,
    actionParams: Map<String, String>? = null,
    roomStates: Map<String, String> = emptyMap(),
    mediaState: Map<String, String> = emptyMap(),
    navStack: List<DocumentNode> = emptyList(),
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> }
) {
    val tracker = remember(node.name) {
        DetailViewTracker(
            lastNode = node,
            lastHandledScrollId = scrollEvent?.id
        )
    }

    SideEffect {
        if (tracker.lastLoggedNode !== node) {
            tracker.lastLoggedNode = node
            Logger.d("DetailView rendering node: '${node.name}' (imageAsset: ${node.imageAsset})", "DETAIL_VIEW")
        }
    }

    val scrollState = key(node.name) { rememberScrollState() }

    LaunchedEffect(node) {
        if (tracker.lastNode !== node) {
            tracker.lastNode = node
            scrollState.scrollTo(0)
        }
    }

    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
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
            when (scrollEvent.direction) {
                "DOWN" -> scrollState.animateScrollBy(500f, animationSpec = SCROLL_GLIDE_SPEC)
                "UP" -> scrollState.animateScrollBy(-500f, animationSpec = SCROLL_GLIDE_SPEC)
                "TOP" -> scrollState.animateScrollTo(0, animationSpec = SCROLL_GLIDE_SPEC)
                "BOTTOM" -> scrollState.animateScrollTo(scrollState.maxValue, animationSpec = SCROLL_GLIDE_SPEC)
            }
        }
    }

    val colors = ImperialTheme.colors
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left Column: Item Title & Description
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
        ) {
            Text(
                text = node.name,
                style = sfTypography.headlineMedium,
                color = colors.accentGoldBright,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
            SmartText(text = node.content)
        }

        // Right Column: High-Definition Hero Image Asset OR Action Widget
        DetailVisualOrWidgetPane(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(HERO_CORNER_SHAPE),
            node = node,
            actionParams = actionParams,
            roomStates = roomStates,
            mediaState = mediaState,
            navStack = navStack
        )
    }
}

@Composable
private fun DetailVisualOrWidgetPane(
    modifier: Modifier,
    node: DocumentNode,
    actionParams: Map<String, String>?,
    roomStates: Map<String, String>,
    mediaState: Map<String, String>,
    navStack: List<DocumentNode>
) {
    Box(modifier = modifier) {
        if (!node.imageAsset.isNullOrBlank()) {
            LoadImage(
                modifier = Modifier.fillMaxSize(),
                assetName = node.imageAsset,
                description = node.name,
                contentScale = ContentScale.Crop
            )
        } else {
            val parentNode = navStack.getOrNull(navStack.size - 2) ?: node
            val resolvedIcon = node.iconName ?: parentNode.iconName

            when (resolvedIcon) {
                "controls" -> {
                    val category = remember(parentNode.name) { parentNode.name.uppercase() }
                    val geminiValue = roomStates["$category-All"]
                    RoomControlWidget(
                        type = actionParams?.get("type") ?: category,
                        value = geminiValue ?: actionParams?.get("value") ?: node.name
                    )
                }
                "media" -> {
                    val category = remember(parentNode.name) { parentNode.name.uppercase() }
                    val currentPlay = mediaState[category] ?: node.name
                    RoomControlWidget(
                        type = category,
                        value = currentPlay
                    )
                }
                else -> {
                    val (resolvedSubtitle, resolvedStatus) = resolveServiceActionDisplay(
                        actionParams = actionParams,
                        fallbackSubtitle = parentNode.name
                    )
                    ServiceActionWidget(
                        title = node.name,
                        subtitle = resolvedSubtitle,
                        status = resolvedStatus,
                        iconType = "SERVICE"
                    )
                }
            }
        }
    }
}
