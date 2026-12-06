package com.nowlsantos.imperial.ui.component.room

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.ui.theme.GoldPen
import com.nowlsantos.imperial.ui.theme.GreyPen
import com.nowlsantos.imperial.ui.theme.ImperialCharcoal
import com.nowlsantos.imperial.ui.theme.ImperialGold
import com.nowlsantos.imperial.ui.theme.ImperialGreyCard
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography

enum class CurtainThumbStyle {
    VERTICAL_HANDLE,
    SOFT_SQUARE,
    CLASSIC_ROUND
}

/**
 * CURTAIN SLIDER STATE
 * Dedicated component state for motorized curtain range limits (Left: 0.0..0.47, Right: 0.53..1.0).
 */
data class CurtainSliderState(
    val curtainRange: ClosedFloatingPointRange<Float> = 0f..1f
)

/**
 * CURTAIN RANGE SLIDER CARD
 * Dual-thumb RangeSlider with strict 47% / 53% physical track limits inside a portrait RoomControlCard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurtainSlider(
    state: CurtainSliderState,
    onCurtainRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    thumbStyle: CurtainThumbStyle = CurtainThumbStyle.VERTICAL_HANDLE
) {
    var sliderRange by remember(state.curtainRange) {
        val s = state.curtainRange.start.coerceIn(0f, 0.47f)
        val e = state.curtainRange.endInclusive.coerceIn(0.53f, 1f)
        mutableStateOf(s..e)
    }

    val displayStart = sliderRange.start.coerceIn(0f, 0.47f)
    val displayEnd = sliderRange.endInclusive.coerceIn(0.53f, 1f)
    val activeRange = displayStart..displayEnd

    val leftPct = (displayStart * 100).toInt()
    val rightPct = (displayEnd * 100).toInt()

    val startInteractionSource = remember { MutableInteractionSource() }
    val endInteractionSource = remember { MutableInteractionSource() }

    RoomControlCard(
        modifier = modifier,
        isHighlighted = isHighlighted
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Curtains",
                style = sfTypography.titleMedium,
                color = WhitePen,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            RangeSlider(
                value = activeRange,
                onValueChange = { range ->
                    val newStart = range.start.coerceIn(0f, 0.47f)
                    val newEnd = range.endInclusive.coerceIn(0.53f, 1f)
                    val newRange = newStart..newEnd
                    sliderRange = newRange
                    onCurtainRangeChange(newRange)
                },
                startThumb = {
                    CurtainThumb(style = thumbStyle, interactionSource = startInteractionSource)
                },
                endThumb = {
                    CurtainThumb(style = thumbStyle, interactionSource = endInteractionSource)
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = GreyPen,
                    activeTickColor = GreyPen,
                    activeTrackColor = GoldPen,
                    inactiveTrackColor = WhitePen.copy(alpha = 0.2f)
                ),
                track = { rangeSliderState ->
                    SliderDefaults.Track(
                        rangeSliderState = rangeSliderState,
                        modifier = Modifier.height(5.dp),
                        colors = SliderDefaults.colors(
                            activeTrackColor = GoldPen,
                            inactiveTrackColor = ImperialCharcoal,
                            activeTickColor = ImperialGold,
                            inactiveTickColor = ImperialGreyCard
                        ),
                        drawStopIndicator = {}
                    )
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Left: $leftPct%",
                    style = sfTypography.bodySmall,
                    color = WhitePen.copy(alpha = 0.72f),
                    fontSize = 13.sp
                )
                Text(
                    text = "Right: $rightPct%",
                    style = sfTypography.bodySmall,
                    color = WhitePen.copy(alpha = 0.72f),
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CurtainThumb(
    style: CurtainThumbStyle,
    interactionSource: MutableInteractionSource
) {
    when (style) {
        CurtainThumbStyle.VERTICAL_HANDLE -> {
            Box(
                modifier = Modifier
                    .size(width = 8.dp, height = 24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(GoldPen)
            )
        }
        CurtainThumbStyle.SOFT_SQUARE -> {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(GoldPen)
            )
        }
        CurtainThumbStyle.CLASSIC_ROUND -> {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                thumbSize = DpSize(20.dp, 20.dp),
                colors = SliderDefaults.colors(thumbColor = GreyPen)
            )
        }
    }
}
