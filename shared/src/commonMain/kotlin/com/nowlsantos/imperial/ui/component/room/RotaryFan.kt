package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.fan_center_label
import com.nowlsantos.imperial.resources.fan_level_high
import com.nowlsantos.imperial.resources.fan_level_low
import com.nowlsantos.imperial.resources.fan_level_max
import com.nowlsantos.imperial.resources.fan_level_mid
import com.nowlsantos.imperial.resources.fan_level_off
import com.nowlsantos.imperial.resources.fan_speed_title
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.RedPen
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * ROTARY FAN STATE
 * Dedicated component state for rotary fan speed knob.
 */
data class RotaryFanState(
    val fanSpeedIndex: Int = 0 // 0: OFF, 1: LOW, 2: MID, 3: HIGH, 4: MAX
)

/**
 * ROTARY FAN CARD
 * Interactive stepped rotary dial knob matching Imperial luxury specs with red indicator notch,
 * arc labels (OFF, LOW, MID, HIGH, MAX), mechanical end-stop clamping, scroll-safe drag gestures,
 * and smooth 600ms AI rotation animation when not actively dragged.
 */
@Composable
fun RotaryFan(
    state: RotaryFanState,
    onFanSpeedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val levels = listOf(
        stringResource(Res.string.fan_level_off),
        stringResource(Res.string.fan_level_low),
        stringResource(Res.string.fan_level_mid),
        stringResource(Res.string.fan_level_high),
        stringResource(Res.string.fan_level_max)
    )
    // Angles for steps across upper arc: 180° (OFF), 135° (LOW), 90° (MID), 45° (HIGH), 0° (MAX)
    val stepAngles = listOf(180f, 135f, 90f, 45f, 0f)

    val activeIndex = state.fanSpeedIndex.coerceIn(0, 4)
    val currentActiveIndex by rememberUpdatedState(activeIndex)
    val currentOnFanSpeedChange by rememberUpdatedState(onFanSpeedChange)

    var isDragging by remember { mutableStateOf(false) }
    val colors = ImperialTheme.colors

    RoomControlCard(
        modifier = modifier,
        isHighlighted = isHighlighted
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(Res.string.fan_speed_title),
                style = sfTypography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                // STEPPED TEXT LABELS (OFF, LOW, MID, HIGH, MAX) AROUND UPPER ARC
                val labelRadius = 112.dp
                levels.forEachIndexed { index, label ->
                    val angleDeg = stepAngles[index]
                    val angleRad = angleDeg.toDouble() * PI / 180.0
                    val offsetX = (labelRadius.value * cos(angleRad)).dp
                    val offsetY = (-(labelRadius.value * sin(angleRad)) + 16f).dp

                    val isSelected = index == activeIndex

                    Text(
                        text = label,
                        style = sfTypography.labelLarge,
                        color = if (isSelected) colors.accentGoldBright else colors.textMuted,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier
                            .offset(x = offsetX, y = offsetY)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                currentOnFanSpeedChange(index)
                            }
                            .padding(4.dp)
                    )
                }

                // ROTARY DIAL KNOB WITH RED NOTCH & SCROLL-SAFE CLAMPED DRAG GESTURE
                Box(
                    modifier = Modifier
                        .offset(y = 16.dp)
                        .size(164.dp)
                        .pointerInput(Unit) {
                            fun updateFromPosition(touchPos: Offset) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val dx = touchPos.x - center.x
                                val dy = center.y - touchPos.y // Invert Y for screen coordinates

                                var angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                                if (angleDeg < 0f) {
                                    angleDeg = if (dx < 0) 180f else 0f
                                }

                                val rawIndex = stepAngles.indices.minByOrNull { i ->
                                    abs(stepAngles[i] - angleDeg)
                                } ?: currentActiveIndex

                                // MECHANICAL CLAMP: Prevent jumping across bottom barrier (0 <-> 4)
                                val stepDiff = abs(rawIndex - currentActiveIndex)
                                val nextIndex = if (stepDiff > 1) {
                                    if (rawIndex > currentActiveIndex) {
                                        (currentActiveIndex + 1).coerceAtMost(4)
                                    } else {
                                        (currentActiveIndex - 1).coerceAtLeast(0)
                                    }
                                } else {
                                    rawIndex
                                }

                                if (nextIndex != currentActiveIndex) {
                                    currentOnFanSpeedChange(nextIndex)
                                }
                            }

                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val distFromCenter = hypot(down.position.x - center.x, down.position.y - center.y)
                                if (distFromCenter <= size.width * 0.55f) {
                                    down.consume()
                                    isDragging = true
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                break
                                            }
                                            if (change.positionChanged()) {
                                                updateFromPosition(change.position)
                                                change.consume()
                                            }
                                        }
                                    } finally {
                                        isDragging = false
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val targetAngle = stepAngles[activeIndex]
                    val animatedAngle by animateFloatAsState(
                        targetValue = targetAngle,
                        animationSpec = if (isDragging) snap() else tween(durationMillis = 600, easing = FastOutSlowInEasing),
                        label = "fanNotchRotation"
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val centerPx = Offset(size.width / 2f, size.height / 2f)
                        val outerRadiusPx = size.width / 2f

                        drawCircle(
                            color = colors.knobSurface,
                            radius = outerRadiusPx
                        )

                        drawCircle(
                            color = colors.borderSubtle,
                            radius = outerRadiusPx,
                            style = Stroke(width = 4.dp.toPx())
                        )

                        // Red Indicator Notch pointing to active speed
                        val rad = animatedAngle.toDouble() * PI / 180.0
                        val notchLength = 14.dp.toPx()
                        val startDist = outerRadiusPx - 22.dp.toPx()
                        val endDist = startDist + notchLength

                        val startX = centerPx.x + (startDist * cos(rad)).toFloat()
                        val startY = centerPx.y - (startDist * sin(rad)).toFloat()
                        val endX = centerPx.x + (endDist * cos(rad)).toFloat()
                        val endY = centerPx.y - (endDist * sin(rad)).toFloat()

                        drawLine(
                            color = RedPen,
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = 9.dp.toPx(),
                            cap = StrokeCap.Square
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.knobCenterSurface,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.size(66.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(Res.string.fan_center_label),
                                style = sfTypography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
