package com.nowlsantos.imperial.ui.component.room

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.curtains_left_format
import com.nowlsantos.imperial.resources.curtains_right_format
import com.nowlsantos.imperial.resources.curtains_title
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val LEFT_MIN = 0f
private const val LEFT_MAX = 0.47f
private const val RIGHT_MIN = 0.53f
private const val RIGHT_MAX = 1f
private val FULL_TRACK_RANGE = 0f..1f

private val TRACK_HEIGHT = 5.dp
private val VERTICAL_HANDLE_WIDTH = 8.dp
private val VERTICAL_HANDLE_HEIGHT = 24.dp
private val VERTICAL_HANDLE_CORNER = 4.dp
private val SOFT_SQUARE_SIZE = 20.dp
private val SOFT_SQUARE_CORNER = 6.dp
private val CLASSIC_ROUND_SIZE = DpSize(20.dp, 20.dp)

private fun clampCurtainRange(
    range: ClosedFloatingPointRange<Float>
): ClosedFloatingPointRange<Float> {
    val start = range.start.coerceIn(LEFT_MIN, LEFT_MAX)
    val end = range.endInclusive.coerceIn(RIGHT_MIN, RIGHT_MAX)
    return if (start == range.start && end == range.endInclusive) range else start..end
}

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
    val curtainRange: ClosedFloatingPointRange<Float> = FULL_TRACK_RANGE
)

/**
 * CURTAIN RANGE SLIDER CARD
 * Dual-thumb RangeSlider with strict 47% / 53% physical track limits inside a portrait RoomControlCard.
 * Isolates slider drags from title & opposite-side percentage readouts without per-pixel MutableState churn.
 */
@Composable
fun CurtainSlider(
    state: CurtainSliderState,
    onCurtainRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    thumbStyle: CurtainThumbStyle = CurtainThumbStyle.VERTICAL_HANDLE
) {
    val colors = ImperialTheme.colors

    RoomControlCard(
        modifier = modifier,
        isHighlighted = isHighlighted
    ) {
        Text(
            text = stringResource(Res.string.curtains_title),
            style = sfTypography.titleMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        CurtainRangeSliderContent(
            externalRange = state.curtainRange,
            thumbStyle = thumbStyle,
            onCurtainRangeChange = onCurtainRangeChange
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurtainRangeSliderContent(
    externalRange: ClosedFloatingPointRange<Float>,
    thumbStyle: CurtainThumbStyle,
    onCurtainRangeChange: (ClosedFloatingPointRange<Float>) -> Unit
) {
    val sliderRangeState = remember { mutableStateOf(clampCurtainRange(externalRange)) }
    var sliderRange by sliderRangeState

    LaunchedEffect(externalRange) {
        val clampedIncoming = clampCurtainRange(externalRange)
        if (sliderRangeState.value != clampedIncoming) {
            sliderRangeState.value = clampedIncoming
        }
    }

    val latestOnCurtainRangeChange by rememberUpdatedState(onCurtainRangeChange)
    val onRangeValueChange = remember(sliderRangeState) {
        { rawRange: ClosedFloatingPointRange<Float> ->
            val clamped = clampCurtainRange(rawRange)
            if (clamped != sliderRangeState.value) {
                sliderRangeState.value = clamped
                latestOnCurtainRangeChange(clamped)
            }
        }
    }

    val leftPctState = remember(sliderRangeState) {
        derivedStateOf { (sliderRangeState.value.start * 100f).roundToInt() }
    }
    val rightPctState = remember(sliderRangeState) {
        derivedStateOf { (sliderRangeState.value.endInclusive * 100f).roundToInt() }
    }

    val startInteractionSource = remember { MutableInteractionSource() }
    val endInteractionSource = remember { MutableInteractionSource() }
    val colors = ImperialTheme.colors

    val sliderColors = SliderDefaults.colors(
        thumbColor = colors.textSecondary,
        activeTrackColor = colors.accentGoldBright,
        inactiveTrackColor = colors.controlTrackInactive,
        activeTickColor = colors.accentGold,
        inactiveTickColor = colors.controlSurfaceInactive
    )

    RangeSlider(
        value = sliderRange,
        onValueChange = onRangeValueChange,
        startThumb = {
            CurtainThumb(style = thumbStyle, interactionSource = startInteractionSource)
        },
        endThumb = {
            CurtainThumb(style = thumbStyle, interactionSource = endInteractionSource)
        },
        valueRange = FULL_TRACK_RANGE,
        colors = sliderColors,
        track = { rangeSliderState ->
            SliderDefaults.Track(
                rangeSliderState = rangeSliderState,
                modifier = Modifier.height(TRACK_HEIGHT),
                colors = sliderColors,
                drawStopIndicator = {}
            )
        }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurtainPercentLabel(
            formatRes = Res.string.curtains_left_format,
            percentState = leftPctState
        )
        CurtainPercentLabel(
            formatRes = Res.string.curtains_right_format,
            percentState = rightPctState
        )
    }
}

@Composable
private fun CurtainPercentLabel(
    formatRes: StringResource,
    percentState: State<Int>
) {
    Text(
        text = stringResource(formatRes, percentState.value),
        style = sfTypography.bodySmall,
        color = ImperialTheme.colors.textSecondary,
        fontSize = 13.sp
    )
}

@Composable
private fun CurtainThumb(
    style: CurtainThumbStyle,
    interactionSource: MutableInteractionSource
) {
    val colors = ImperialTheme.colors
    when (style) {
        CurtainThumbStyle.VERTICAL_HANDLE -> {
            val fillColor = colors.accentGoldBright
            Box(
                modifier = Modifier
                    .size(width = VERTICAL_HANDLE_WIDTH, height = VERTICAL_HANDLE_HEIGHT)
                    .drawWithCache {
                        val cornerRadius = CornerRadius(VERTICAL_HANDLE_CORNER.toPx())
                        onDrawBehind {
                            drawRoundRect(color = fillColor, cornerRadius = cornerRadius)
                        }
                    }
            )
        }
        CurtainThumbStyle.SOFT_SQUARE -> {
            val fillColor = colors.accentGoldBright
            Box(
                modifier = Modifier
                    .size(SOFT_SQUARE_SIZE)
                    .drawWithCache {
                        val cornerRadius = CornerRadius(SOFT_SQUARE_CORNER.toPx())
                        onDrawBehind {
                            drawRoundRect(color = fillColor, cornerRadius = cornerRadius)
                        }
                    }
            )
        }
        CurtainThumbStyle.CLASSIC_ROUND -> {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                thumbSize = CLASSIC_ROUND_SIZE,
                colors = SliderDefaults.colors(thumbColor = colors.textSecondary)
            )
        }
    }
}
