package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_toggle_off
import com.nowlsantos.imperial.resources.room_toggle_on
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val CARD_CORNER_RADIUS = 14.dp
private val CARD_HORIZONTAL_PADDING = 16.dp
private val CARD_VERTICAL_PADDING = 14.dp
private val CARD_BORDER_NORMAL = 0.8.dp
private val CARD_BORDER_HIGHLIGHTED = 1.5.dp
private const val CARD_BORDER_ANIM_MS = 260

private val PILL_CORNER_RADIUS = 8.dp
private val PILL_SHAPE = RoundedCornerShape(PILL_CORNER_RADIUS)
private val PILL_MIN_WIDTH = 66.dp
private val PILL_HEIGHT = 36.dp
private val PILL_BORDER_WIDTH = 1.dp
private val PILL_HORIZONTAL_PADDING = 16.dp
private const val PILL_DEBOUNCE_MS = 200L
private const val PILL_COLOR_ANIM_MS = 220

/**
 * Shared dark-luxury card container for portrait Room Control rows & modules.
 * Defers AI highlight border color and stroke-width transitions to the Draw phase
 * in a single [Column] node without Material [androidx.compose.material3.Surface] overhead.
 */
@Composable
fun RoomControlCard(
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ImperialTheme.colors
    val cardSurfaceColor = colors.cardSurface
    val borderColorState = animateColorAsState(
        targetValue = if (isHighlighted) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = ConciergeMotion.smoothTween(CARD_BORDER_ANIM_MS),
        label = "roomCardBorderColor"
    )
    val borderWidthState = animateDpAsState(
        targetValue = if (isHighlighted) CARD_BORDER_HIGHLIGHTED else CARD_BORDER_NORMAL,
        animationSpec = ConciergeMotion.smoothTween(CARD_BORDER_ANIM_MS),
        label = "roomCardBorderWidth"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val cornerPx = CARD_CORNER_RADIUS.toPx()
                val fillCornerRadius = CornerRadius(cornerPx)

                onDrawBehind {
                    drawRoundRect(
                        color = cardSurfaceColor,
                        cornerRadius = fillCornerRadius
                    )

                    val strokePx = borderWidthState.value.toPx()
                    val halfStroke = strokePx * 0.5f
                    val insetCorner = (cornerPx - halfStroke).coerceAtLeast(0f)
                    drawRoundRect(
                        color = borderColorState.value,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = Size(
                            width = (size.width - strokePx).coerceAtLeast(0f),
                            height = (size.height - strokePx).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(insetCorner),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .padding(horizontal = CARD_HORIZONTAL_PADDING, vertical = CARD_VERTICAL_PADDING),
        content = content
    )
}

/**
 * Shared ON/OFF pill button matching the Imperial theme.
 * Defers background, border, and label color animations entirely to the Draw phase.
 */
@Composable
fun RoomTogglePillButton(
    isOn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ImperialTheme.colors
    val containerColorState = animateColorAsState(
        targetValue = if (isOn) colors.accentGoldBright.copy(alpha = 0.20f) else colors.controlSurfaceInactive,
        animationSpec = ConciergeMotion.smoothTween(PILL_COLOR_ANIM_MS),
        label = "pillBg"
    )
    val borderColorState = animateColorAsState(
        targetValue = if (isOn) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = ConciergeMotion.smoothTween(PILL_COLOR_ANIM_MS),
        label = "pillBorder"
    )
    val labelColorState = animateColorAsState(
        targetValue = if (isOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.9f),
        animationSpec = ConciergeMotion.smoothTween(PILL_COLOR_ANIM_MS),
        label = "pillLabel"
    )

    val baseLabelStyle = sfTypography.labelLarge
    val labelStyle = remember(baseLabelStyle, isOn) {
        baseLabelStyle.copy(
            fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = 0.5.sp
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .widthIn(min = PILL_MIN_WIDTH)
            .height(PILL_HEIGHT)
            .clip(PILL_SHAPE)
            .drawWithCache {
                val cornerPx = PILL_CORNER_RADIUS.toPx()
                val fillCornerRadius = CornerRadius(cornerPx)
                val strokePx = PILL_BORDER_WIDTH.toPx()
                val halfStroke = strokePx * 0.5f
                val borderTopLeft = Offset(halfStroke, halfStroke)
                val borderSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )
                val borderCornerRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                val borderStroke = Stroke(width = strokePx)

                onDrawBehind {
                    drawRoundRect(
                        color = containerColorState.value,
                        cornerRadius = fillCornerRadius
                    )
                    drawRoundRect(
                        color = borderColorState.value,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderCornerRadius,
                        style = borderStroke
                    )
                }
            }
            .debouncedClick(
                debounceTimeMs = PILL_DEBOUNCE_MS,
                role = Role.Switch,
                onClick = onClick
            )
            .padding(horizontal = PILL_HORIZONTAL_PADDING)
    ) {
        BasicText(
            text = stringResource(if (isOn) Res.string.room_toggle_on else Res.string.room_toggle_off),
            style = labelStyle,
            color = { labelColorState.value }
        )
    }
}

/**
 * Single-row card with a title on the left and an ON/OFF toggle button on the right
 * (Night Light, Valet, Privacy Please, Make Up Room).
 */
@Composable
fun RoomToggleRowCard(
    title: String,
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val colors = ImperialTheme.colors
    RoomControlCard(
        modifier = modifier,
        isHighlighted = isHighlighted
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = sfTypography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp
            )

            RoomTogglePillButton(
                isOn = isOn,
                onClick = onToggle
            )
        }
    }
}
