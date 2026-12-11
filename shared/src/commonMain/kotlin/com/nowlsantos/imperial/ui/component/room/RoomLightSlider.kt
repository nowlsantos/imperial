package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_light_brightness_format
import com.nowlsantos.imperial.resources.room_light_title
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private val THUMB_SIZE = 20.dp
private val THUMB_BORDER_WIDTH = 1.dp
private val TRACK_HEIGHT = 5.dp
private val BRIGHTNESS_VALUE_RANGE = 0f..100f
private val BRIGHTNESS_GLIDE_SPEC = tween<Float>(durationMillis = 550, easing = FastOutSlowInEasing)

/**
 * ROOM LIGHT CARD
 * Continuous 0%-100% brightness dimmer with ON/OFF pill toggle and live percentage readout.
 * Header row and toggle pill are isolated from slider drag / 550ms glide recompositions.
 */
@Composable
fun RoomLightCard(
    isOn: Boolean,
    brightnessPercent: Int,
    onTogglePower: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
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
                text = stringResource(Res.string.room_light_title),
                style = sfTypography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp
            )

            RoomTogglePillButton(
                isOn = isOn,
                onClick = onTogglePower
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        RoomBrightnessSliderContent(
            brightnessPercent = brightnessPercent,
            onBrightnessChange = onBrightnessChange
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomBrightnessSliderContent(
    brightnessPercent: Int,
    onBrightnessChange: (Int) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()

    val clampedPercent = brightnessPercent.coerceIn(0, 100)
    val targetBrightness = clampedPercent.toFloat()
    val brightnessAnimatable = remember { Animatable(targetBrightness) }

    LaunchedEffect(targetBrightness, isDragged) {
        if (isDragged) {
            if (brightnessAnimatable.value != targetBrightness) {
                brightnessAnimatable.snapTo(targetBrightness)
            }
        } else if (brightnessAnimatable.value != targetBrightness) {
            brightnessAnimatable.animateTo(targetBrightness, BRIGHTNESS_GLIDE_SPEC)
        }
    }

    val sliderValue = if (isDragged) targetBrightness else brightnessAnimatable.value
    val animatedIntPercent by remember(brightnessAnimatable) {
        derivedStateOf { brightnessAnimatable.value.roundToInt().coerceIn(0, 100) }
    }
    val displayedPercent = if (isDragged) clampedPercent else animatedIntPercent
    val isActiveBrightness = displayedPercent > 0

    val onSliderValueChange = remember(onBrightnessChange) {
        { rawValue: Float ->
            onBrightnessChange(rawValue.roundToInt().coerceIn(0, 100))
        }
    }

    val colors = ImperialTheme.colors
    val trackColors = SliderDefaults.colors(
        activeTrackColor = colors.accentGoldBright,
        inactiveTrackColor = colors.controlTrackInactive
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = sliderValue,
            onValueChange = onSliderValueChange,
            valueRange = BRIGHTNESS_VALUE_RANGE,
            interactionSource = interactionSource,
            thumb = {
                RoomLightThumb(isActive = isActiveBrightness)
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    modifier = Modifier.height(TRACK_HEIGHT),
                    colors = trackColors,
                    drawStopIndicator = {}
                )
            }
        )

        Spacer(modifier = Modifier.height(2.dp))

        RoomBrightnessReadout(displayedPercent = displayedPercent)
    }
}

@Composable
private fun RoomLightThumb(isActive: Boolean) {
    val colors = ImperialTheme.colors
    val fillColor = if (isActive) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.85f)
    val borderColor = if (isActive) colors.accentGold else colors.borderSubtle

    Box(
        modifier = Modifier
            .size(THUMB_SIZE)
            .drawWithCache {
                val radiusPx = size.minDimension * 0.5f
                val strokePx = THUMB_BORDER_WIDTH.toPx()
                val strokeRadiusPx = (radiusPx - strokePx * 0.5f).coerceAtLeast(0f)
                val borderStroke = Stroke(width = strokePx)

                onDrawBehind {
                    drawCircle(color = fillColor, radius = radiusPx)
                    drawCircle(color = borderColor, radius = strokeRadiusPx, style = borderStroke)
                }
            }
    )
}

@Composable
private fun RoomBrightnessReadout(displayedPercent: Int) {
    val colors = ImperialTheme.colors
    Text(
        text = stringResource(Res.string.room_light_brightness_format, displayedPercent),
        style = sfTypography.bodySmall,
        color = if (displayedPercent > 0) colors.accentGoldBright else colors.textSecondary,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    )
}
