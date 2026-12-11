package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val MAX_STEP_INDEX = 4
private const val DEG_TO_RAD = PI / 180.0
private const val RAD_TO_DEG = 180.0 / PI
private const val LABEL_RADIUS_DP = 112.0
private const val KNOB_VERTICAL_OFFSET_DP = 16.0

private val DIAL_CONTAINER_HEIGHT = 220.dp
private val KNOB_VERTICAL_OFFSET = 16.dp
private val KNOB_SIZE = 164.dp
private val KNOB_OUTER_STROKE_WIDTH = 4.dp
private val NOTCH_INSET = 22.dp
private val NOTCH_LENGTH = 14.dp
private val NOTCH_STROKE_WIDTH = 9.dp
private val CENTER_CAP_SIZE = 66.dp
private val CENTER_CAP_BORDER_WIDTH = 1.dp

// Angles across upper arc: 180° (OFF), 135° (LOW), 90° (MID), 45° (HIGH), 0° (MAX)
private val STEP_ANGLES_DEG = floatArrayOf(180f, 135f, 90f, 45f, 0f)

private val STEP_LABEL_RESOURCES = arrayOf(
    Res.string.fan_level_off,
    Res.string.fan_level_low,
    Res.string.fan_level_mid,
    Res.string.fan_level_high,
    Res.string.fan_level_max
)

private val STEP_LABEL_OFFSETS = Array(STEP_ANGLES_DEG.size) { index ->
    val angleRad = STEP_ANGLES_DEG[index].toDouble() * DEG_TO_RAD
    DpOffset(
        x = (LABEL_RADIUS_DP * cos(angleRad)).dp,
        y = (-(LABEL_RADIUS_DP * sin(angleRad)) + KNOB_VERTICAL_OFFSET_DP).dp
    )
}

private val KNOB_ROTATION_SPEC = tween<Float>(durationMillis = 600, easing = FastOutSlowInEasing)

private class RotaryGestureState {
    var isDragging: Boolean = false
    var lastDraggedStep: Int = -1
}

private fun findPointerChange(
    changes: List<PointerInputChange>,
    pointerId: PointerId
): PointerInputChange? {
    for (i in changes.indices) {
        val candidate = changes[i]
        if (candidate.id == pointerId) return candidate
    }
    return null
}

private fun findNearestStepIndex(angleDeg: Float): Int {
    var bestIndex = 0
    var minDiff = abs(STEP_ANGLES_DEG[0] - angleDeg)
    for (i in 1 until STEP_ANGLES_DEG.size) {
        val diff = abs(STEP_ANGLES_DEG[i] - angleDeg)
        if (diff < minDiff) {
            minDiff = diff
            bestIndex = i
        }
    }
    return bestIndex
}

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
 * and smooth draw-phase 600ms AI rotation animation when not actively dragged.
 */
@Composable
fun RotaryFan(
    state: RotaryFanState,
    onFanSpeedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val activeIndex = state.fanSpeedIndex.coerceIn(0, MAX_STEP_INDEX)
    val currentActiveIndex by rememberUpdatedState(activeIndex)
    val currentOnFanSpeedChange by rememberUpdatedState(onFanSpeedChange)

    val gestureState = remember { RotaryGestureState() }
    val angleAnimatable = remember { Animatable(STEP_ANGLES_DEG[activeIndex]) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(activeIndex) {
        val targetAngle = STEP_ANGLES_DEG[activeIndex]
        if (gestureState.isDragging || gestureState.lastDraggedStep == activeIndex) {
            gestureState.lastDraggedStep = -1
            if (angleAnimatable.value != targetAngle) {
                angleAnimatable.snapTo(targetAngle)
            }
        } else if (angleAnimatable.value != targetAngle) {
            angleAnimatable.animateTo(targetAngle, KNOB_ROTATION_SPEC)
        }
    }

    val onSelectStep = remember {
        { step: Int ->
            if (step != currentActiveIndex) {
                currentOnFanSpeedChange(step)
            }
        }
    }

    val colors = ImperialTheme.colors
    val knobSurfaceColor = colors.knobSurface
    val knobCenterSurfaceColor = colors.knobCenterSurface
    val borderSubtleColor = colors.borderSubtle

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
                    .height(DIAL_CONTAINER_HEIGHT),
                contentAlignment = Alignment.Center
            ) {
                // STEPPED TEXT LABELS (OFF, LOW, MID, HIGH, MAX) AROUND UPPER ARC
                for (index in STEP_LABEL_RESOURCES.indices) {
                    FanStepLabel(
                        labelRes = STEP_LABEL_RESOURCES[index],
                        offset = STEP_LABEL_OFFSETS[index],
                        stepIndex = index,
                        isSelected = index == activeIndex,
                        onSelectStep = onSelectStep
                    )
                }

                // SINGLE-NODE ROTARY DIAL KNOB: OUTER DIAL + RED NOTCH + CENTER CAP DRAWN IN CACHE
                Box(
                    modifier = Modifier
                        .offset(y = KNOB_VERTICAL_OFFSET)
                        .size(KNOB_SIZE)
                        .pointerInput(Unit) {
                            fun updateFromPosition(touchPos: Offset) {
                                val centerX = size.width * 0.5f
                                val centerY = size.height * 0.5f
                                val dx = touchPos.x - centerX
                                val dy = centerY - touchPos.y // Invert Y for screen coordinates

                                var angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * RAD_TO_DEG).toFloat()
                                if (angleDeg < 0f) {
                                    angleDeg = if (dx < 0f) 180f else 0f
                                }

                                val currentStep = currentActiveIndex
                                val rawIndex = findNearestStepIndex(angleDeg)

                                // MECHANICAL CLAMP: Prevent jumping across bottom barrier (0 <-> 4)
                                val stepDiff = abs(rawIndex - currentStep)
                                val nextIndex = if (stepDiff > 1) {
                                    if (rawIndex > currentStep) {
                                        (currentStep + 1).coerceAtMost(MAX_STEP_INDEX)
                                    } else {
                                        (currentStep - 1).coerceAtLeast(0)
                                    }
                                } else {
                                    rawIndex
                                }

                                if (nextIndex != currentStep) {
                                    gestureState.lastDraggedStep = nextIndex
                                    val snappedAngle = STEP_ANGLES_DEG[nextIndex]
                                    coroutineScope.launch {
                                        angleAnimatable.snapTo(snappedAngle)
                                    }
                                    currentOnFanSpeedChange(nextIndex)
                                }
                            }

                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val centerX = size.width * 0.5f
                                val centerY = size.height * 0.5f
                                val distFromCenter = hypot(down.position.x - centerX, down.position.y - centerY)
                                if (distFromCenter <= size.width * 0.55f) {
                                    down.consume()
                                    gestureState.isDragging = true
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Main)
                                            val change = findPointerChange(event.changes, down.id) ?: break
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
                                        gestureState.isDragging = false
                                    }
                                }
                            }
                        }
                        .drawWithCache {
                            val centerPx = Offset(size.width * 0.5f, size.height * 0.5f)
                            val outerRadiusPx = size.width * 0.5f
                            val outerStroke = Stroke(width = KNOB_OUTER_STROKE_WIDTH.toPx())

                            val notchStartDistPx = outerRadiusPx - NOTCH_INSET.toPx()
                            val notchEndDistPx = notchStartDistPx + NOTCH_LENGTH.toPx()
                            val notchStrokeWidthPx = NOTCH_STROKE_WIDTH.toPx()

                            val centerCapRadiusPx = CENTER_CAP_SIZE.toPx() * 0.5f
                            val centerCapBorderPx = CENTER_CAP_BORDER_WIDTH.toPx()
                            val centerCapStrokeRadiusPx = (centerCapRadiusPx - centerCapBorderPx * 0.5f).coerceAtLeast(0f)
                            val centerCapStroke = Stroke(width = centerCapBorderPx)

                            onDrawBehind {
                                drawCircle(
                                    color = knobSurfaceColor,
                                    radius = outerRadiusPx,
                                    center = centerPx
                                )
                                drawCircle(
                                    color = borderSubtleColor,
                                    radius = outerRadiusPx,
                                    center = centerPx,
                                    style = outerStroke
                                )

                                // Red Indicator Notch pointing to active speed (draw-phase read)
                                val rad = angleAnimatable.value.toDouble() * DEG_TO_RAD
                                val cosRad = cos(rad).toFloat()
                                val sinRad = sin(rad).toFloat()
                                val startX = centerPx.x + notchStartDistPx * cosRad
                                val startY = centerPx.y - notchStartDistPx * sinRad
                                val endX = centerPx.x + notchEndDistPx * cosRad
                                val endY = centerPx.y - notchEndDistPx * sinRad

                                drawLine(
                                    color = RedPen,
                                    start = Offset(startX, startY),
                                    end = Offset(endX, endY),
                                    strokeWidth = notchStrokeWidthPx,
                                    cap = StrokeCap.Square
                                )

                                // Inner 66.dp center cap circle + 1.dp border
                                drawCircle(
                                    color = knobCenterSurfaceColor,
                                    radius = centerCapRadiusPx,
                                    center = centerPx
                                )
                                drawCircle(
                                    color = borderSubtleColor,
                                    radius = centerCapStrokeRadiusPx,
                                    center = centerPx,
                                    style = centerCapStroke
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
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

@Composable
private fun FanStepLabel(
    labelRes: StringResource,
    offset: DpOffset,
    stepIndex: Int,
    isSelected: Boolean,
    onSelectStep: (Int) -> Unit
) {
    val colors = ImperialTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val onClick = remember(stepIndex, onSelectStep) { { onSelectStep(stepIndex) } }

    Text(
        text = stringResource(labelRes),
        style = sfTypography.labelLarge,
        color = if (isSelected) colors.accentGoldBright else colors.textMuted,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .offset(x = offset.x, y = offset.y)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(4.dp)
    )
}
