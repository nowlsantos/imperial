package com.nowlsantos.imperial.ui.component.media

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.utils.getMediaDrawable
import org.jetbrains.compose.resources.painterResource

private val CHANNEL_CARD_CORNER = 4.dp
private val CHANNEL_CARD_SHAPE = RoundedCornerShape(CHANNEL_CARD_CORNER)
private val BORDER_WIDTH_SELECTED = 2.dp
private val BORDER_WIDTH_UNSELECTED = 0.5.dp
private const val CHANNEL_ASPECT_RATIO = 1.55f
private const val CLICK_DEBOUNCE_MS = 250L
private val COLOR_ANIM_SPEC = ConciergeMotion.smoothTween<Color>()
private val DP_ANIM_SPEC = ConciergeMotion.smoothTween<Dp>()

@Composable
fun MediaChannelCard(
    node: DocumentNode,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    val containerColorState = animateColorAsState(
        targetValue = if (isSelected && colors.isDark) {
            colors.accentGold.copy(alpha = 0.18f)
        } else {
            colors.mediaArtworkBacking
        },
        animationSpec = COLOR_ANIM_SPEC,
        label = "channelCardBg"
    )
    val borderColorState = animateColorAsState(
        targetValue = if (isSelected) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = COLOR_ANIM_SPEC,
        label = "channelCardBorderColor"
    )
    val borderWidthState = animateDpAsState(
        targetValue = if (isSelected) BORDER_WIDTH_SELECTED else BORDER_WIDTH_UNSELECTED,
        animationSpec = DP_ANIM_SPEC,
        label = "channelCardBorderWidth"
    )

    val drawableRes = getMediaDrawable(node.imageAsset, node.name)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(CHANNEL_ASPECT_RATIO)
            .clip(CHANNEL_CARD_SHAPE)
            .drawWithCache {
                val cornerPx = CHANNEL_CARD_CORNER.toPx()
                val fillRadius = CornerRadius(cornerPx)

                onDrawWithContent {
                    drawRoundRect(
                        color = containerColorState.value,
                        cornerRadius = fillRadius
                    )
                    drawContent()

                    val strokePx = borderWidthState.value.toPx()
                    val halfStroke = strokePx * 0.5f
                    drawRoundRect(
                        color = borderColorState.value,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size(
                            width = (size.width - strokePx).coerceAtLeast(0f),
                            height = (size.height - strokePx).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f)),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .debouncedClick(
                debounceTimeMs = CLICK_DEBOUNCE_MS,
                role = Role.Button,
                onClick = onClick
            )
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = node.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
    }
}
