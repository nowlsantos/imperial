package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_toggle_off
import com.nowlsantos.imperial.resources.room_toggle_on
import com.nowlsantos.imperial.resources.thermostat_decrease_temp
import com.nowlsantos.imperial.resources.thermostat_increase_temp
import com.nowlsantos.imperial.resources.thermostat_temp_c_format
import com.nowlsantos.imperial.resources.thermostat_temp_f_format
import com.nowlsantos.imperial.resources.thermostat_unit_c
import com.nowlsantos.imperial.resources.thermostat_unit_f
import com.nowlsantos.imperial.resources.thermostat_unit_sep
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialColors
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val MIN_TEMP_C = 16
private const val MAX_TEMP_C = 30
private const val TEMP_RANGE_C = 14f
private const val DIAL_START_ANGLE_DEG = 135f
private const val DIAL_SWEEP_ANGLE_DEG = 270f
private const val DEG_TO_RAD = PI / 180.0
private const val RAD_TO_DEG = 180.0 / PI

private val DIAL_SIZE = 236.dp
private val DIAL_CANVAS_INSET = 18.dp
private val DIAL_STROKE_WIDTH = 4.dp
private val THUMB_OUTER_RADIUS = 11.dp
private val THUMB_INNER_RADIUS = 4.5.dp
private val THUMB_HIT_RADIUS = 32.dp
private val THUMB_DRAG_SLOP = 4.dp
private val STEP_BUTTON_SIZE = 44.dp
private val STEP_ICON_SIZE = 22.dp
private val CONTROL_PILL_HEIGHT = 42.dp
private val CONTROL_PILL_CORNER = 10.dp
private val CONTROL_PILL_SHAPE = RoundedCornerShape(CONTROL_PILL_CORNER)

private val DIAL_GLIDE_SPEC = tween<Float>(durationMillis = 800, easing = FastOutSlowInEasing)
private val THUMB_SETTLE_SPEC = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
private const val DIAL_COLOR_SPEC_MS = 240
private const val POWER_COLOR_SPEC_MS = 220

private val TEMP_ROLL_TRANSITION: ContentTransform =
    (slideInVertically(ConciergeMotion.smoothTween(300)) { height -> height / 2 } +
        fadeIn(ConciergeMotion.smoothTween(300)))
        .togetherWith(
            slideOutVertically(ConciergeMotion.smoothTween(300)) { height -> -height / 2 } +
                fadeOut(ConciergeMotion.smoothTween(300))
        )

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

/**
 * Non-snapshot holder keeping latest temperature/callback references accessible to the persistent
 * `pointerInput(Unit)` gesture coroutine without allocating extra `rememberUpdatedState` slots
 * or triggering Composition reads during 120Hz thumb drags.
 */
private class ThermostatGestureTracker(
    var activeTempC: Int,
    var targetProgress: Float,
    var onTempChange: (Int) -> Unit,
    var isDragging: Boolean = false
)

/**
 * THERMOSTAT STATE
 * Dedicated component state for climate gauge (16°C..30°C / 61°F..86°F).
 */
data class ThermostatState(
    val targetTempC: Int = 23,
    val isCelsius: Boolean = true,
    val isPowerOn: Boolean = false
) {
    val targetTempF: Int get() = ((targetTempC * 9f / 5f) + 32f).roundToInt()
}

/**
 * PORTRAIT CLIMATE THERMOSTAT SECTION
 * Circular interactive 270° thermostat dial with centered +, temperature readout, -,
 * and bottom control card with °C / F unit toggle and ON/OFF power toggle.
 */
@Composable
fun ClimateThermostat(
    state: ThermostatState,
    onTempChange: (Int) -> Unit,
    onUnitToggle: (Boolean) -> Unit,
    onPowerToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val activeTempC = state.targetTempC.coerceIn(MIN_TEMP_C, MAX_TEMP_C)
    val targetProgress = ((activeTempC - MIN_TEMP_C) / TEMP_RANGE_C).coerceIn(0f, 1f)

    // `dragProgressState` is Float.NaN while idle and 0f..1f while actively dragging.
    // Neither `dragProgressState.floatValue` nor `dialProgress.value` is read in Composition—both
    // are read exclusively inside `onDrawBehind` and `pointerInput`, yielding 0 recompositions/frame
    // across 120Hz drags and 800ms dial sweeps.
    val dialProgress = remember { Animatable(targetProgress) }
    val dragProgressState = remember { mutableFloatStateOf(Float.NaN) }
    val coroutineScope = rememberCoroutineScope()

    val gestureTracker = remember {
        ThermostatGestureTracker(
            activeTempC = activeTempC,
            targetProgress = targetProgress,
            onTempChange = onTempChange
        )
    }
    gestureTracker.activeTempC = activeTempC
    gestureTracker.targetProgress = targetProgress
    gestureTracker.onTempChange = onTempChange

    LaunchedEffect(targetProgress) {
        if (gestureTracker.isDragging) {
            dialProgress.snapTo(targetProgress)
        } else {
            dialProgress.animateTo(targetProgress, DIAL_GLIDE_SPEC)
        }
    }

    val colors = ImperialTheme.colors
    // Animated Color states are NOT unwrapped (`by`) in Composition—their `.value` is read in Draw.
    val arcAccentColorState = animateColorAsState(
        targetValue = if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.35f),
        animationSpec = ConciergeMotion.smoothTween(DIAL_COLOR_SPEC_MS),
        label = "thermostatArcColor"
    )
    val thumbFillColorState = animateColorAsState(
        targetValue = if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.85f),
        animationSpec = ConciergeMotion.smoothTween(DIAL_COLOR_SPEC_MS),
        label = "thermostatThumbColor"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .size(DIAL_SIZE)
                .pointerInput(Unit) {
                    fun updateTempFromTouch(position: Offset) {
                        val centerX = size.width * 0.5f
                        val centerY = size.height * 0.5f
                        val dx = position.x - centerX
                        val dy = position.y - centerY

                        val angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * RAD_TO_DEG).toFloat()
                        var normalizedAngle = angleDeg - DIAL_START_ANGLE_DEG
                        if (normalizedAngle < 0f) normalizedAngle += 360f
                        if (normalizedAngle > DIAL_SWEEP_ANGLE_DEG) {
                            normalizedAngle = if (normalizedAngle > 315f) 0f else DIAL_SWEEP_ANGLE_DEG
                        }

                        val newProgress = (normalizedAngle / DIAL_SWEEP_ANGLE_DEG).coerceIn(0f, 1f)
                        dragProgressState.floatValue = newProgress

                        val newTempC = (MIN_TEMP_C + newProgress * TEMP_RANGE_C)
                            .roundToInt()
                            .coerceIn(MIN_TEMP_C, MAX_TEMP_C)
                        if (newTempC != gestureTracker.activeTempC) {
                            gestureTracker.activeTempC = newTempC
                            gestureTracker.onTempChange(newTempC)
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val centerX = size.width * 0.5f
                        val centerY = size.height * 0.5f
                        val canvasInsetPx = DIAL_CANVAS_INSET.toPx()
                        val strokeWidthPx = DIAL_STROKE_WIDTH.toPx()
                        val arcRadiusPx = ((size.width - (canvasInsetPx * 2f) - strokeWidthPx) * 0.5f)
                            .coerceAtLeast(0f)

                        val liveDrag = dragProgressState.floatValue
                        val currentProgress = if (liveDrag.isNaN()) dialProgress.value else liveDrag
                        val thumbAngleRad = (DIAL_START_ANGLE_DEG + currentProgress * DIAL_SWEEP_ANGLE_DEG)
                            .toDouble() * DEG_TO_RAD
                        val thumbCenterX = centerX + (arcRadiusPx * cos(thumbAngleRad)).toFloat()
                        val thumbCenterY = centerY + (arcRadiusPx * sin(thumbAngleRad)).toFloat()
                        val distToThumb = hypot(
                            down.position.x - thumbCenterX,
                            down.position.y - thumbCenterY
                        )

                        if (distToThumb <= THUMB_HIT_RADIUS.toPx()) {
                            // Claim the thumb gesture so parent verticalScroll does not steal it,
                            // moving the thumb only once finger travel exceeds touch slop.
                            down.consume()
                            val dragThresholdPx = THUMB_DRAG_SLOP.toPx()
                            var hasStartedDrag = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = findPointerChange(event.changes, down.id) ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    if (change.positionChanged()) {
                                        if (!hasStartedDrag) {
                                            val movedDistance = hypot(
                                                change.position.x - down.position.x,
                                                change.position.y - down.position.y
                                            )
                                            if (movedDistance >= dragThresholdPx) {
                                                hasStartedDrag = true
                                                gestureTracker.isDragging = true
                                            }
                                        }
                                        if (hasStartedDrag) {
                                            updateTempFromTouch(change.position)
                                        }
                                        change.consume()
                                    }
                                }
                            } finally {
                                if (hasStartedDrag) {
                                    val releaseProgress = dragProgressState.floatValue
                                    gestureTracker.isDragging = false
                                    if (!releaseProgress.isNaN()) {
                                        coroutineScope.launch {
                                            dialProgress.snapTo(releaseProgress)
                                            dragProgressState.floatValue = Float.NaN
                                            dialProgress.animateTo(
                                                gestureTracker.targetProgress,
                                                THUMB_SETTLE_SPEC
                                            )
                                        }
                                    } else {
                                        dragProgressState.floatValue = Float.NaN
                                    }
                                }
                            }
                        }
                    }
                }
                .drawWithCache {
                    val insetPx = DIAL_CANVAS_INSET.toPx()
                    val strokeWidthPx = DIAL_STROKE_WIDTH.toPx()
                    val arcOffset = insetPx + strokeWidthPx * 0.5f
                    val arcDiameter = (size.width - insetPx * 2f - strokeWidthPx).coerceAtLeast(0f)
                    val arcTopLeft = Offset(arcOffset, arcOffset)
                    val arcSize = Size(arcDiameter, arcDiameter)
                    val radiusPx = arcDiameter * 0.5f
                    val centerPx = Offset(size.width * 0.5f, size.height * 0.5f)
                    val thumbOuterRadiusPx = THUMB_OUTER_RADIUS.toPx()
                    val thumbInnerRadiusPx = THUMB_INNER_RADIUS.toPx()
                    val arcStroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    val trackInactiveColor = colors.controlTrackInactive
                    val knobCenterColor = colors.knobCenterSurface

                    onDrawBehind {
                        drawArc(
                            color = trackInactiveColor,
                            startAngle = DIAL_START_ANGLE_DEG,
                            sweepAngle = DIAL_SWEEP_ANGLE_DEG,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = arcStroke
                        )

                        val liveDrag = dragProgressState.floatValue
                        val progress = if (liveDrag.isNaN()) dialProgress.value else liveDrag
                        val sweepAngle = progress * DIAL_SWEEP_ANGLE_DEG

                        drawArc(
                            color = arcAccentColorState.value,
                            startAngle = DIAL_START_ANGLE_DEG,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = arcStroke
                        )

                        val thumbAngleRad = (DIAL_START_ANGLE_DEG + sweepAngle).toDouble() * DEG_TO_RAD
                        val thumbCenter = Offset(
                            x = centerPx.x + (radiusPx * cos(thumbAngleRad)).toFloat(),
                            y = centerPx.y + (radiusPx * sin(thumbAngleRad)).toFloat()
                        )

                        drawCircle(
                            color = thumbFillColorState.value,
                            radius = thumbOuterRadiusPx,
                            center = thumbCenter
                        )
                        drawCircle(
                            color = knobCenterColor,
                            radius = thumbInnerRadiusPx,
                            center = thumbCenter
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            ThermostatCenterControls(
                activeTempC = activeTempC,
                targetTempF = state.targetTempF,
                isCelsius = state.isCelsius,
                isPowerOn = state.isPowerOn,
                colors = colors,
                onTempChange = onTempChange
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        RoomControlCard(isHighlighted = isHighlighted) {
            ThermostatBottomControlRow(
                isCelsius = state.isCelsius,
                isPowerOn = state.isPowerOn,
                colors = colors,
                onUnitToggle = onUnitToggle,
                onPowerToggle = onPowerToggle
            )
        }
    }
}

@Composable
private fun ThermostatCenterControls(
    activeTempC: Int,
    targetTempF: Int,
    isCelsius: Boolean,
    isPowerOn: Boolean,
    colors: ImperialColors,
    onTempChange: (Int) -> Unit
) {
    val incInteraction = remember { MutableInteractionSource() }
    val decInteraction = remember { MutableInteractionSource() }

    val activeIconTint = if (isPowerOn) {
        colors.accentGoldBright
    } else {
        colors.textPrimary.copy(alpha = 0.85f)
    }
    val disabledIconTint = colors.textPrimary.copy(alpha = 0.25f)

    val displayTemp = if (isCelsius) {
        stringResource(Res.string.thermostat_temp_c_format, activeTempC)
    } else {
        stringResource(Res.string.thermostat_temp_f_format, targetTempF)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(STEP_BUTTON_SIZE)
                .clip(CircleShape)
                .clickable(
                    interactionSource = incInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    val nextTemp = (activeTempC + 1).coerceIn(MIN_TEMP_C, MAX_TEMP_C)
                    if (nextTemp != activeTempC || !isPowerOn) {
                        onTempChange(nextTemp)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(Res.string.thermostat_increase_temp),
                tint = if (activeTempC < MAX_TEMP_C) activeIconTint else disabledIconTint,
                modifier = Modifier.size(STEP_ICON_SIZE)
            )
        }

        AnimatedContent(
            targetState = displayTemp,
            transitionSpec = { TEMP_ROLL_TRANSITION },
            label = "tempDisplayAnimation"
        ) { animatedText ->
            Text(
                text = animatedText,
                style = sfTypography.headlineLarge,
                fontSize = 36.sp,
                color = if (isPowerOn) colors.textPrimary else colors.textSecondary,
                fontWeight = FontWeight.Medium
            )
        }

        Box(
            modifier = Modifier
                .size(STEP_BUTTON_SIZE)
                .clip(CircleShape)
                .clickable(
                    interactionSource = decInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    val nextTemp = (activeTempC - 1).coerceIn(MIN_TEMP_C, MAX_TEMP_C)
                    if (nextTemp != activeTempC || !isPowerOn) {
                        onTempChange(nextTemp)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = stringResource(Res.string.thermostat_decrease_temp),
                tint = if (activeTempC > MIN_TEMP_C) activeIconTint else disabledIconTint,
                modifier = Modifier.size(STEP_ICON_SIZE)
            )
        }
    }
}

@Composable
private fun ThermostatBottomControlRow(
    isCelsius: Boolean,
    isPowerOn: Boolean,
    colors: ImperialColors,
    onUnitToggle: (Boolean) -> Unit,
    onPowerToggle: () -> Unit
) {
    val unitC = stringResource(Res.string.thermostat_unit_c)
    val unitSep = stringResource(Res.string.thermostat_unit_sep)
    val unitF = stringResource(Res.string.thermostat_unit_f)

    val unitAnnotatedText = remember(
        isCelsius,
        unitC,
        unitSep,
        unitF,
        colors.accentGoldBright,
        colors.textMuted
    ) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = if (isCelsius) colors.accentGoldBright else colors.textMuted,
                    fontWeight = if (isCelsius) FontWeight.SemiBold else FontWeight.Normal
                )
            ) {
                append(unitC)
            }
            withStyle(SpanStyle(color = colors.textMuted)) {
                append(unitSep)
            }
            withStyle(
                SpanStyle(
                    color = if (!isCelsius) colors.accentGoldBright else colors.textMuted,
                    fontWeight = if (!isCelsius) FontWeight.SemiBold else FontWeight.Normal
                )
            ) {
                append(unitF)
            }
        }
    }

    val powerBgState = animateColorAsState(
        targetValue = if (isPowerOn) colors.accentGoldBright.copy(alpha = 0.20f) else colors.controlSurfaceInactive,
        animationSpec = ConciergeMotion.smoothTween(POWER_COLOR_SPEC_MS),
        label = "acPowerBg"
    )
    val powerBorderState = animateColorAsState(
        targetValue = if (isPowerOn) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = ConciergeMotion.smoothTween(POWER_COLOR_SPEC_MS),
        label = "acPowerBorder"
    )
    val powerTextColorState = animateColorAsState(
        targetValue = if (isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.9f),
        animationSpec = ConciergeMotion.smoothTween(POWER_COLOR_SPEC_MS),
        label = "acPowerText"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(CONTROL_PILL_HEIGHT)
                .clip(CONTROL_PILL_SHAPE)
                .background(colors.controlSurfaceInactive)
                .border(1.dp, colors.borderSubtle, CONTROL_PILL_SHAPE)
                .debouncedClick(debounceTimeMs = 200L, role = Role.Button) {
                    onUnitToggle(!isCelsius)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = unitAnnotatedText,
                style = sfTypography.labelLarge,
                fontSize = 14.sp
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(CONTROL_PILL_HEIGHT)
                .clip(CONTROL_PILL_SHAPE)
                .drawWithCache {
                    val cornerPx = CONTROL_PILL_CORNER.toPx()
                    val cornerRadius = CornerRadius(cornerPx, cornerPx)
                    val borderStrokePx = 1.dp.toPx()
                    val halfStroke = borderStrokePx * 0.5f
                    val borderTopLeft = Offset(halfStroke, halfStroke)
                    val borderSize = Size(
                        (size.width - borderStrokePx).coerceAtLeast(0f),
                        (size.height - borderStrokePx).coerceAtLeast(0f)
                    )
                    val borderStroke = Stroke(width = borderStrokePx)

                    onDrawBehind {
                        drawRoundRect(
                            color = powerBgState.value,
                            cornerRadius = cornerRadius
                        )
                        drawRoundRect(
                            color = powerBorderState.value,
                            topLeft = borderTopLeft,
                            size = borderSize,
                            cornerRadius = cornerRadius,
                            style = borderStroke
                        )
                    }
                }
                .debouncedClick(debounceTimeMs = 200L, role = Role.Button, onClick = onPowerToggle),
            contentAlignment = Alignment.Center
        ) {
            ThermostatPowerLabel(
                isPowerOn = isPowerOn,
                colorState = powerTextColorState
            )
        }
    }
}

@Composable
private fun ThermostatPowerLabel(
    isPowerOn: Boolean,
    colorState: State<Color>
) {
    Text(
        text = stringResource(if (isPowerOn) Res.string.room_toggle_on else Res.string.room_toggle_off),
        style = sfTypography.labelLarge,
        fontSize = 14.sp,
        color = colorState.value,
        fontWeight = if (isPowerOn) FontWeight.SemiBold else FontWeight.Medium,
        letterSpacing = 0.5.sp
    )
}
