package com.nowlsantos.imperial.ui.component

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.nowlsantos.common.DocumentNode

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
    Logger.d("DetailView rendering node: '${node.name}' (imageAsset: ${node.imageAsset})", "DETAIL_VIEW")

    val scrollState = key(node.name) { rememberScrollState() }

    // Reset scroll position to TOP whenever a new detail page/node is displayed
    LaunchedEffect(node.name) {
        scrollState.scrollTo(0)
    }

    // Real-time Scroll Ability Detection
    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    // Voice-Controlled Smooth Scroll Animations
    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (event.direction) {
                "DOWN" -> scrollState.animateScrollBy(500f, animationSpec = scrollSpec)
                "UP" -> scrollState.animateScrollBy(-500f, animationSpec = scrollSpec)
                "TOP" -> scrollState.animateScrollTo(0, animationSpec = scrollSpec)
                "BOTTOM" -> scrollState.animateScrollTo(scrollState.maxValue, animationSpec = scrollSpec)
            }
        }
    }

    Box(modifier = Modifier
        .fillMaxSize()
        .padding(vertical = 24.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize(),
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
                    color = ImperialTheme.colors.accentGoldBright,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(24.dp))
                SmartText(text = node.content)
            }

            // Right Column: High-Definition Hero Image Asset OR Action Widget
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
            ) {
                if (!node.imageAsset.isNullOrBlank()) {
                    // Render High-Definition Hero Asset Image
                    LoadImage(
                        modifier = Modifier.fillMaxSize(),
                        assetName = node.imageAsset,
                        description = node.name,
                        contentScale = ContentScale.Crop
                    )
                } else {
                    // Fallback to Action Widgets
                    val parentNode = navStack.getOrNull(navStack.size - 2) ?: node
                    val resolvedIcon = node.iconName ?: parentNode.iconName

                    // This will render the image on the remote control
                    when (resolvedIcon) {
                        "controls" -> {
                            val category = parentNode.name.uppercase()
                            val geminiValue = roomStates["$category-All"]
                            RoomControlWidget(
                                type = actionParams?.get("type") ?: category,
                                value = geminiValue ?: actionParams?.get("value") ?: node.name
                            )
                        }
                        "media" -> {
                            val category = parentNode.name.uppercase()
                            val currentPlay = mediaState[category] ?: node.name
                            RoomControlWidget(
                                type = category.uppercase(),
                                value = currentPlay
                            )
                        }
                        // This will render the image asset as a fallback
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
    }
}
