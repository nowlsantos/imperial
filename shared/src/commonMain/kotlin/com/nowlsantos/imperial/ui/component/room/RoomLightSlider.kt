package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_light_brightness_format
import com.nowlsantos.imperial.resources.room_light_title
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * ROOM LIGHT CARD
 * Continuous 0%-100% brightness dimmer with ON/OFF pill toggle and live percentage readout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomLightCard(
    isOn: Boolean,
    brightnessPercent: Int,
    onTogglePower: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()

    val targetBrightness = brightnessPercent.coerceIn(0, 100).toFloat()
    val animatedBrightness by animateFloatAsState(
        targetValue = targetBrightness,
        animationSpec = if (isDragged) snap() else tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "roomBrightnessAnimation"
    )
    val displayedPercent = if (isDragged) brightnessPercent else animatedBrightness.roundToInt()
    val colors = ImperialTheme.colors

    RoomControlCard(
        modifier = modifier,
        isHighlighted = isHighlighted
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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

            Slider(
                value = if (isDragged) targetBrightness else animatedBrightness,
                onValueChange = { onBrightnessChange(it.roundToInt().coerceIn(0, 100)) },
                valueRange = 0f..100f,
                interactionSource = interactionSource,
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (displayedPercent > 0) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.85f))
                            .border(
                                width = 1.dp,
                                color = if (displayedPercent > 0) colors.accentGold else colors.borderSubtle,
                                shape = CircleShape
                            )
                    )
                },
                track = { sliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        modifier = Modifier.height(5.dp),
                        colors = SliderDefaults.colors(
                            activeTrackColor = colors.accentGoldBright,
                            inactiveTrackColor = colors.controlTrackInactive
                        ),
                        drawStopIndicator = {}
                    )
                }
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = stringResource(Res.string.room_light_brightness_format, displayedPercent),
                style = sfTypography.bodySmall,
                color = if (displayedPercent > 0) colors.accentGoldBright else colors.textSecondary,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp
            )
        }
    }
}
