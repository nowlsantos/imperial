package com.nowlsantos.imperial.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.platform.platformRoundedShadow
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.hub_aris_listening
import com.nowlsantos.imperial.resources.hub_aris_speaking
import com.nowlsantos.imperial.resources.hub_speak_to_aris
import com.nowlsantos.imperial.resources.hub_aris_thinking
import com.nowlsantos.imperial.resources.hub_dining
import com.nowlsantos.imperial.resources.hub_guest_services
import com.nowlsantos.imperial.resources.hub_penchat
import com.nowlsantos.imperial.resources.hub_room_control
import com.nowlsantos.imperial.resources.hub_shopping
import com.nowlsantos.imperial.resources.hub_spa_wellness
import com.nowlsantos.imperial.resources.hub_tv_remote
import com.nowlsantos.imperial.resources.microphone
import com.nowlsantos.imperial.resources.penchat
import com.nowlsantos.imperial.resources.synthetic_node_request_format
import com.nowlsantos.imperial.ui.component.widget.AudioWaveformBars
import com.nowlsantos.imperial.ui.component.widget.VoiceIndicatorState
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.BlackPen
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.IndicatorBlue
import com.nowlsantos.imperial.ui.theme.IndicatorGreen
import com.nowlsantos.imperial.ui.theme.Transparent
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.getCardImageResource
import com.nowlsantos.imperial.utils.iconColorFilter
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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
    val roomControlSynthetic = stringResource(Res.string.synthetic_node_request_format, stringResource(Res.string.hub_room_control))
    val tvRemoteSynthetic = stringResource(Res.string.synthetic_node_request_format, stringResource(Res.string.hub_tv_remote))
    val guestServicesSynthetic = stringResource(Res.string.synthetic_node_request_format, stringResource(Res.string.hub_guest_services))
    val diningSynthetic = stringResource(Res.string.synthetic_node_request_format, stringResource(Res.string.hub_dining))
    val spaWellnessSynthetic = stringResource(Res.string.synthetic_node_request_format, stringResource(Res.string.hub_spa_wellness))
    val shoppingSynthetic = stringResource(Res.string.synthetic_node_request_format, stringResource(Res.string.hub_shopping))

    val roomControlNode = remember(nodes, roomControlSynthetic) {
        findNodeOrSynthetic(
            nodes = nodes,
            targetName = "Room Controls",
            syntheticContent = roomControlSynthetic
        )
    }
    val tvRemoteNode = remember(nodes, tvRemoteSynthetic) {
        findNodeOrSynthetic(
            nodes = nodes,
            targetName = "TV",
            displayName = "TV",
            syntheticContent = tvRemoteSynthetic
        )
    }
    val guestServicesNode = remember(nodes, guestServicesSynthetic) {
        findNodeOrSynthetic(
            nodes = nodes,
            targetName = "Guest Services",
            syntheticContent = guestServicesSynthetic
        )
    }
    val diningNode = remember(nodes, diningSynthetic) {
        findNodeOrSynthetic(
            nodes = nodes,
            targetName = "Dining",
            syntheticContent = diningSynthetic
        )
    }
    val spaWellnessNode = remember(nodes, spaWellnessSynthetic) {
        findNodeOrSynthetic(
            nodes = nodes,
            targetName = "Spa and Wellness",
            syntheticContent = spaWellnessSynthetic
        )
    }
    val shoppingNode = remember(nodes, shoppingSynthetic) {
        findNodeOrSynthetic(
            nodes = nodes,
            targetName = "Shopping",
            syntheticContent = shoppingSynthetic
        )
    }

    val colors = ImperialTheme.colors
    val scrollState = rememberScrollState()
    val canScrollDown by remember { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember { derivedStateOf { scrollState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val rowSpacing = 12.dp
        val topPadding = 8.dp
        val bottomPadding = 14.dp
        val minRowHeight = 108.dp
        val availableRowHeight = (maxHeight - topPadding - bottomPadding - rowSpacing * 3) / 4f
        val needsScroll = availableRowHeight < minRowHeight
        val effectiveCanScrollDown = needsScroll && canScrollDown
        val effectiveCanScrollUp = needsScroll && canScrollUp

        LaunchedEffect(effectiveCanScrollDown, effectiveCanScrollUp) {
            onScrollStatusChanged(effectiveCanScrollDown, effectiveCanScrollUp)
        }

        LaunchedEffect(scrollEvent, needsScroll) {
            if (!needsScroll) return@LaunchedEffect
            scrollEvent?.let { event ->
                if (event.id == lastHandledScrollId) return@let
                lastHandledScrollId = event.id
                val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
                when (event.direction) {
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

        val columnModifier = if (needsScroll) {
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 16.dp, top = topPadding, end = 16.dp, bottom = bottomPadding)
        } else {
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, top = topPadding, end = 16.dp, bottom = bottomPadding)
        }

        Column(
            modifier = columnModifier,
            verticalArrangement = Arrangement.spacedBy(rowSpacing)
        ) {
            val rowModifier = if (needsScroll) {
                Modifier
                    .fillMaxWidth()
                    .height(minRowHeight)
            } else {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            }

            // Row 1: Room Control | TV Control
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PhoneHubCard(
                    title = stringResource(Res.string.hub_room_control),
                    iconRes = getCardImageResource(roomControlNode),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onNodeClick(roomControlNode) }
                )
                PhoneHubCard(
                    title = stringResource(Res.string.hub_tv_remote),
                    iconRes = getCardImageResource(tvRemoteNode),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onNodeClick(tvRemoteNode) }
                )
            }

            // Row 2: Guest Services | Dining
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PhoneHubCard(
                    title = stringResource(Res.string.hub_guest_services),
                    iconRes = getCardImageResource(guestServicesNode),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onNodeClick(guestServicesNode) }
                )
                PhoneHubCard(
                    title = stringResource(Res.string.hub_dining),
                    iconRes = getCardImageResource(diningNode),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onNodeClick(diningNode) }
                )
            }

            // Row 3: Spa & Wellness | Shopping
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PhoneHubCard(
                    title = stringResource(Res.string.hub_spa_wellness),
                    iconRes = getCardImageResource(spaWellnessNode),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onNodeClick(spaWellnessNode) }
                )
                PhoneHubCard(
                    title = stringResource(Res.string.hub_shopping),
                    iconRes = getCardImageResource(shoppingNode),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onNodeClick(shoppingNode) }
                )
            }

            // Row 4: Penchat | Aris Microphone button
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PhoneHubCard(
                    title = stringResource(Res.string.hub_penchat),
                    iconRes = Res.drawable.penchat,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = onPenchatClick
                )

                ArisHubMicCard(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isStreaming = isStreaming,
                    voiceVolume = voiceVolume,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = onMicClick
                )
            }
        }
    }
}

@Composable
private fun PhoneHubCard(
    title: String,
    iconRes: DrawableResource,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    val cardShape = remember { RoundedCornerShape(14.dp) }
    val gradientBrush = remember(colors.cardGradientTop, colors.cardGradientMid, colors.cardGradientBottom) {
        Brush.verticalGradient(
            colors = listOf(
                colors.cardGradientTop,
                colors.cardGradientMid,
                colors.cardGradientBottom
            )
        )
    }

    Surface(
        modifier = modifier
            .clip(cardShape)
            .background(gradientBrush, cardShape)
            .border(
                BorderStroke(if (colors.isDark) 1.dp else 0.8.dp, colors.borderSubtle),
                shape = cardShape
            )
            .debouncedClick(debounceTimeMs = 200L, onClick = onClick),
        shape = cardShape,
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
    val cardShape = remember { RoundedCornerShape(14.dp) }
    val gradientBrush = remember(colors.cardGradientTop, colors.cardGradientMid, colors.cardGradientBottom) {
        Brush.verticalGradient(
            colors = listOf(
                colors.cardGradientTop,
                colors.cardGradientMid,
                colors.cardGradientBottom
            )
        )
    }

    Surface(
        modifier = modifier
            .clip(cardShape)
            .background(gradientBrush, cardShape)
            .border(
                BorderStroke(
                    width = if (isActive) 1.5.dp else if (colors.isDark) 1.dp else 0.8.dp,
                    color = if (isActive) activeColor.copy(alpha = 0.75f) else colors.borderSubtle
                ),
                shape = cardShape
            )
            .debouncedClick(
                debounceTimeMs = 500L,
                enabled = !isSpeaking && !isStreaming,
                onClick = onClick
            ),
        shape = cardShape,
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

/**
 * Finds a node in the root children or sub-children, or creates a synthetic DocumentNode if needed.
 */
internal fun findNodeOrSynthetic(
    nodes: List<DocumentNode>,
    targetName: String,
    displayName: String? = null,
    syntheticContent: String = ""
): DocumentNode {
    val cleanTarget = targetName.lowercase().trim()
    val exactMatch = nodes.firstOrNull { it.name.lowercase().trim() == cleanTarget }
        ?: nodes.flatMap { it.children }.firstOrNull { it.name.lowercase().trim() == cleanTarget }
    val match = exactMatch
        ?: nodes.firstOrNull { it.name.lowercase().contains(cleanTarget) }
        ?: nodes.flatMap { it.children }.firstOrNull { it.name.lowercase().contains(cleanTarget) }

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

/**
 * Creates a drop shadow specifically for RoundedCornerShape elements (KMP cross-platform).
 */
@Composable
fun Modifier.roundedShadow(
    cornerRadius: Dp = 16.dp,
    color: Color = BlackPen,
    alpha: Float = 0.2f,
    shadowBlurRadius: Dp = 8.dp,
    offsetY: Dp = 4.dp,
    offsetX: Dp = 0.dp
): Modifier = platformRoundedShadow(
    cornerRadius = cornerRadius,
    color = color,
    alpha = alpha,
    shadowBlurRadius = shadowBlurRadius,
    offsetY = offsetY,
    offsetX = offsetX
)
