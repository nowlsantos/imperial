package com.nowlsantos.imperial.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.hub_aris_listening
import com.nowlsantos.imperial.resources.hub_aris_speaking
import com.nowlsantos.imperial.resources.hub_aris_thinking
import com.nowlsantos.imperial.resources.hub_dining
import com.nowlsantos.imperial.resources.hub_guest_services
import com.nowlsantos.imperial.resources.hub_penchat
import com.nowlsantos.imperial.resources.hub_room_control
import com.nowlsantos.imperial.resources.hub_shopping
import com.nowlsantos.imperial.resources.hub_spa_wellness
import com.nowlsantos.imperial.resources.hub_speak_to_aris
import com.nowlsantos.imperial.resources.hub_tv_remote
import com.nowlsantos.imperial.resources.microphone
import com.nowlsantos.imperial.resources.penchat
import com.nowlsantos.imperial.resources.synthetic_node_request_format
import com.nowlsantos.imperial.ui.component.widget.AudioWaveformBars
import com.nowlsantos.imperial.ui.component.widget.VoiceIndicatorState
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.IndicatorBlue
import com.nowlsantos.imperial.ui.theme.IndicatorGreen
import com.nowlsantos.imperial.ui.theme.Transparent
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.resolveCardImageResource
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val HUB_CARD_SHAPE = RoundedCornerShape(14.dp)
private val HUB_HORIZONTAL_PADDING = 16.dp
private val HUB_TOP_PADDING = 8.dp
private val HUB_BOTTOM_PADDING = 14.dp
private val HUB_ROW_SPACING = 12.dp
private val HUB_COLUMN_SPACING = 12.dp
private val HUB_MIN_ROW_HEIGHT = 108.dp

private class ScrollIdTracker(var lastHandledId: Long? = null)

private data class ResolvedHubNodes(
    val roomControl: DocumentNode,
    val roomControlIcon: DrawableResource,
    val tvRemote: DocumentNode,
    val tvRemoteIcon: DrawableResource,
    val guestServices: DocumentNode,
    val guestServicesIcon: DrawableResource,
    val dining: DocumentNode,
    val diningIcon: DrawableResource,
    val spaWellness: DocumentNode,
    val spaWellnessIcon: DrawableResource,
    val shopping: DocumentNode,
    val shoppingIcon: DrawableResource
)

@Composable
fun ImperialDashboardHub(
    nodes: List<DocumentNode>,
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    isStreaming: Boolean = false,
    voiceVolume: Float = 0f,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onNodeClick: (DocumentNode) -> Unit,
    onPenchatClick: () -> Unit = {},
    onMicClick: () -> Unit = {}
) {
    val roomControlTitle = stringResource(Res.string.hub_room_control)
    val tvRemoteTitle = stringResource(Res.string.hub_tv_remote)
    val guestServicesTitle = stringResource(Res.string.hub_guest_services)
    val diningTitle = stringResource(Res.string.hub_dining)
    val spaWellnessTitle = stringResource(Res.string.hub_spa_wellness)
    val shoppingTitle = stringResource(Res.string.hub_shopping)
    val penchatTitle = stringResource(Res.string.hub_penchat)

    val roomControlSynthetic = stringResource(Res.string.synthetic_node_request_format, roomControlTitle)
    val tvRemoteSynthetic = stringResource(Res.string.synthetic_node_request_format, tvRemoteTitle)
    val guestServicesSynthetic = stringResource(Res.string.synthetic_node_request_format, guestServicesTitle)
    val diningSynthetic = stringResource(Res.string.synthetic_node_request_format, diningTitle)
    val spaWellnessSynthetic = stringResource(Res.string.synthetic_node_request_format, spaWellnessTitle)
    val shoppingSynthetic = stringResource(Res.string.synthetic_node_request_format, shoppingTitle)

    val resolved = remember(
        nodes,
        roomControlSynthetic,
        tvRemoteSynthetic,
        guestServicesSynthetic,
        diningSynthetic,
        spaWellnessSynthetic,
        shoppingSynthetic
    ) {
        val roomControl = findNodeOrSynthetic(nodes, "Room Controls", syntheticContent = roomControlSynthetic)
        val tvRemote = findNodeOrSynthetic(nodes, "TV", displayName = "TV", syntheticContent = tvRemoteSynthetic)
        val guestServices = findNodeOrSynthetic(nodes, "Guest Services", syntheticContent = guestServicesSynthetic)
        val dining = findNodeOrSynthetic(nodes, "Dining", syntheticContent = diningSynthetic)
        val spaWellness = findNodeOrSynthetic(nodes, "Spa and Wellness", syntheticContent = spaWellnessSynthetic)
        val shopping = findNodeOrSynthetic(nodes, "Shopping", syntheticContent = shoppingSynthetic)

        ResolvedHubNodes(
            roomControl = roomControl,
            roomControlIcon = resolveCardImageResource(roomControl),
            tvRemote = tvRemote,
            tvRemoteIcon = resolveCardImageResource(tvRemote),
            guestServices = guestServices,
            guestServicesIcon = resolveCardImageResource(guestServices),
            dining = dining,
            diningIcon = resolveCardImageResource(dining),
            spaWellness = spaWellness,
            spaWellnessIcon = resolveCardImageResource(spaWellness),
            shopping = shopping,
            shoppingIcon = resolveCardImageResource(shopping)
        )
    }

    val colors = ImperialTheme.colors
    val cardGradientBrush = remember(colors.cardGradientTop, colors.cardGradientMid, colors.cardGradientBottom) {
        Brush.verticalGradient(
            colors = listOf(
                colors.cardGradientTop,
                colors.cardGradientMid,
                colors.cardGradientBottom
            )
        )
    }

    val scrollState = rememberScrollState()
    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val scrollTracker = remember { ScrollIdTracker(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == scrollTracker.lastHandledId) return@LaunchedEffect
            scrollTracker.lastHandledId = scrollEvent.id
            if (scrollState.maxValue <= 0) return@LaunchedEffect

            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (scrollEvent.direction) {
                "DOWN" -> scrollState.animateScrollTo(
                    (scrollState.value + 500).coerceAtMost(scrollState.maxValue),
                    animationSpec = scrollSpec
                )
                "UP" -> scrollState.animateScrollTo(
                    (scrollState.value - 500).coerceAtLeast(0),
                    animationSpec = scrollSpec
                )
                "TOP" -> scrollState.animateScrollTo(0, animationSpec = scrollSpec)
                "BOTTOM" -> scrollState.animateScrollTo(scrollState.maxValue, animationSpec = scrollSpec)
            }
        }
    }

    DashboardHubGrid(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(scrollState)
    ) {
        // Row 1: Room Control | TV Control
        NodeHubCard(
            title = roomControlTitle,
            iconRes = resolved.roomControlIcon,
            node = resolved.roomControl,
            gradientBrush = cardGradientBrush,
            onNodeClick = onNodeClick
        )
        NodeHubCard(
            title = tvRemoteTitle,
            iconRes = resolved.tvRemoteIcon,
            node = resolved.tvRemote,
            gradientBrush = cardGradientBrush,
            onNodeClick = onNodeClick
        )

        // Row 2: Guest Services | Dining
        NodeHubCard(
            title = guestServicesTitle,
            iconRes = resolved.guestServicesIcon,
            node = resolved.guestServices,
            gradientBrush = cardGradientBrush,
            onNodeClick = onNodeClick
        )
        NodeHubCard(
            title = diningTitle,
            iconRes = resolved.diningIcon,
            node = resolved.dining,
            gradientBrush = cardGradientBrush,
            onNodeClick = onNodeClick
        )

        // Row 3: Spa & Wellness | Shopping
        NodeHubCard(
            title = spaWellnessTitle,
            iconRes = resolved.spaWellnessIcon,
            node = resolved.spaWellness,
            gradientBrush = cardGradientBrush,
            onNodeClick = onNodeClick
        )
        NodeHubCard(
            title = shoppingTitle,
            iconRes = resolved.shoppingIcon,
            node = resolved.shopping,
            gradientBrush = cardGradientBrush,
            onNodeClick = onNodeClick
        )

        // Row 4: Penchat | Aris Microphone button
        ActionHubCard(
            title = penchatTitle,
            iconRes = Res.drawable.penchat,
            gradientBrush = cardGradientBrush,
            onClick = onPenchatClick
        )
        ArisHubMicCard(
            isListening = isListening,
            isSpeaking = isSpeaking,
            isStreaming = isStreaming,
            voiceVolume = voiceVolume,
            gradientBrush = cardGradientBrush,
            onClick = onMicClick
        )
    }
}

/**
 * Single-pass 2-column dashboard grid that fills the viewport evenly when tall enough
 * (yielding `scrollState.maxValue == 0`) and enforces [HUB_MIN_ROW_HEIGHT] when vertically
 * constrained—eliminating `BoxWithConstraints` / `SubcomposeLayout` and 5 intermediate Row/Column wrappers.
 */
@Composable
private fun DashboardHubGrid(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val rowCount = (measurables.size + 1) / 2
        if (rowCount == 0) {
            return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        }

        val horizPadPx = HUB_HORIZONTAL_PADDING.roundToPx()
        val topPadPx = HUB_TOP_PADDING.roundToPx()
        val bottomPadPx = HUB_BOTTOM_PADDING.roundToPx()
        val rowSpacingPx = HUB_ROW_SPACING.roundToPx()
        val colSpacingPx = HUB_COLUMN_SPACING.roundToPx()
        val minRowHeightPx = HUB_MIN_ROW_HEIGHT.roundToPx()

        val layoutWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val viewportHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight

        val availableWidthPx = (layoutWidthPx - horizPadPx * 2 - colSpacingPx).coerceAtLeast(0)
        val leftColWidthPx = availableWidthPx / 2
        val rightColWidthPx = availableWidthPx - leftColWidthPx

        val totalVerticalFixedPx = topPadPx + bottomPadPx + rowSpacingPx * (rowCount - 1)
        val availableRowsHeightPx = viewportHeightPx - totalVerticalFixedPx
        val needsScroll = availableRowsHeightPx < minRowHeightPx * rowCount

        val baseRowHeightPx: Int
        val extraHeightRows: Int
        val layoutHeightPx: Int
        if (needsScroll) {
            baseRowHeightPx = minRowHeightPx
            extraHeightRows = 0
            layoutHeightPx = minRowHeightPx * rowCount + totalVerticalFixedPx
        } else {
            baseRowHeightPx = availableRowsHeightPx / rowCount
            extraHeightRows = availableRowsHeightPx % rowCount
            layoutHeightPx = viewportHeightPx
        }

        val placeables = Array(measurables.size) { index ->
            val rowIndex = index / 2
            val isLeftCol = (index % 2) == 0
            val cardWidthPx = if (isLeftCol) leftColWidthPx else rightColWidthPx
            val cardHeightPx = baseRowHeightPx + if (rowIndex < extraHeightRows) 1 else 0
            measurables[index].measure(Constraints.fixed(cardWidthPx, cardHeightPx))
        }

        layout(layoutWidthPx, layoutHeightPx) {
            var y = topPadPx
            val rightColX = horizPadPx + leftColWidthPx + colSpacingPx
            for (row in 0 until rowCount) {
                val leftIndex = row * 2
                val rowHeightPx = baseRowHeightPx + if (row < extraHeightRows) 1 else 0
                placeables[leftIndex].placeRelative(x = horizPadPx, y = y)
                val rightIndex = leftIndex + 1
                if (rightIndex < placeables.size) {
                    placeables[rightIndex].placeRelative(x = rightColX, y = y)
                }
                y += rowHeightPx + rowSpacingPx
            }
        }
    }
}

@Composable
private fun NodeHubCard(
    title: String,
    iconRes: DrawableResource,
    node: DocumentNode,
    gradientBrush: Brush,
    onNodeClick: (DocumentNode) -> Unit
) {
    val onClick = remember(node, onNodeClick) { { onNodeClick(node) } }
    ActionHubCard(
        title = title,
        iconRes = iconRes,
        gradientBrush = gradientBrush,
        onClick = onClick
    )
}

@Composable
private fun ActionHubCard(
    title: String,
    iconRes: DrawableResource,
    gradientBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors

    Surface(
        modifier = modifier
            .clip(HUB_CARD_SHAPE)
            .background(gradientBrush, HUB_CARD_SHAPE)
            .border(
                BorderStroke(if (colors.isDark) 1.dp else 0.8.dp, colors.borderSubtle),
                shape = HUB_CARD_SHAPE
            )
            .debouncedClick(debounceTimeMs = 200L, onClick = onClick),
        shape = HUB_CARD_SHAPE,
        color = Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = title,
                    modifier = Modifier
                        .sizeIn(maxWidth = 86.dp, maxHeight = 86.dp)
                        .fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    colorFilter = iconColorFilter(iconRes, colors)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = title,
                style = sfTypography.labelMedium,
                color = colors.textPrimary.copy(alpha = 0.92f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ArisHubMicCard(
    isListening: Boolean,
    isSpeaking: Boolean,
    isStreaming: Boolean,
    voiceVolume: Float,
    gradientBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    val indicatorState = when {
        isSpeaking || isStreaming -> VoiceIndicatorState.ARIS_SPEAKING
        isListening -> VoiceIndicatorState.GUEST_SPEAKING
        else -> VoiceIndicatorState.STANDBY
    }

    val activeColor by animateColorAsState(
        targetValue = when (indicatorState) {
            VoiceIndicatorState.GUEST_SPEAKING -> IndicatorGreen
            VoiceIndicatorState.ARIS_SPEAKING -> IndicatorBlue
            VoiceIndicatorState.STANDBY -> colors.accentGold
        },
        animationSpec = tween(300),
        label = "arisHubMicColor"
    )

    val statusText = when {
        isSpeaking -> stringResource(Res.string.hub_aris_speaking)
        isStreaming -> stringResource(Res.string.hub_aris_thinking)
        isListening -> stringResource(Res.string.hub_aris_listening)
        else -> stringResource(Res.string.hub_speak_to_aris)
    }

    val isActive = indicatorState != VoiceIndicatorState.STANDBY

    Surface(
        modifier = modifier
            .clip(HUB_CARD_SHAPE)
            .background(gradientBrush, HUB_CARD_SHAPE)
            .border(
                BorderStroke(
                    width = if (isActive) 1.5.dp else if (colors.isDark) 1.dp else 0.8.dp,
                    color = if (isActive) activeColor.copy(alpha = 0.75f) else colors.borderSubtle
                ),
                shape = HUB_CARD_SHAPE
            )
            .debouncedClick(
                debounceTimeMs = 500L,
                enabled = !isSpeaking && !isStreaming,
                onClick = onClick
            ),
        shape = HUB_CARD_SHAPE,
        color = Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(Res.drawable.microphone),
                        contentDescription = statusText,
                        modifier = if (isActive) {
                            Modifier
                                .weight(1f, fill = false)
                                .sizeIn(maxWidth = 48.dp, maxHeight = 48.dp)
                                .aspectRatio(1f)
                        } else {
                            Modifier
                                .sizeIn(maxWidth = 68.dp, maxHeight = 68.dp)
                                .fillMaxSize()
                        },
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(activeColor)
                    )

                    if (isActive) {
                        Spacer(modifier = Modifier.height(6.dp))
                        AudioWaveformBars(
                            modifier = Modifier.height(22.dp),
                            indicatorState = indicatorState,
                            voiceVolume = voiceVolume,
                            activeColor = activeColor,
                            isLeft = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = statusText,
                style = sfTypography.labelMedium,
                color = if (isActive) activeColor else colors.textPrimary.copy(alpha = 0.92f),
                fontSize = 15.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private inline fun firstChildMatching(
    nodes: List<DocumentNode>,
    predicate: (DocumentNode) -> Boolean
): DocumentNode? {
    for (i in nodes.indices) {
        val children = nodes[i].children
        for (j in children.indices) {
            val child = children[j]
            if (predicate(child)) return child
        }
    }
    return null
}

/**
 * Finds a node in the root children or sub-children, or creates a synthetic DocumentNode if needed.
 */
internal fun findNodeOrSynthetic(
    nodes: List<DocumentNode>,
    targetName: String,
    displayName: String? = null,
    syntheticContent: String = ""
): DocumentNode {
    val cleanTarget = targetName.trim().lowercase()
    val match = nodes.firstOrNull { it.name.trim().equals(cleanTarget, ignoreCase = true) }
        ?: firstChildMatching(nodes) { it.name.trim().equals(cleanTarget, ignoreCase = true) }
        ?: nodes.firstOrNull { it.name.lowercase().contains(cleanTarget) }
        ?: firstChildMatching(nodes) { it.name.lowercase().contains(cleanTarget) }

    if (match != null) {
        return if (displayName != null) match.copy(name = displayName) else match
    }

    return DocumentNode(
        name = displayName ?: targetName,
        level = 2,
        uiTemplate = "DETAIL_VIEW",
        content = syntheticContent,
        iconName = targetName.lowercase()
    )
}
