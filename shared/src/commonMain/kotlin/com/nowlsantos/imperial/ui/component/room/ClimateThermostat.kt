package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberUpdatedState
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
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * THERMOSTAT STATE
 * Dedicated component state for climate gauge (16°C.30°C / 61°F.86°F).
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
    val activeTempC = state.targetTempC.coerceIn(16, 30)
    var isDragging by remember { mutableStateOf(false) }

    val targetProgress = ((activeTempC - 16f) / 14f).coerceIn(0f, 1f)
    var dragProgress by remember { mutableFloatStateOf(targetProgress) }

    val animatedProgress by animateFloatAsState(
        targetValue = if (isDragging) dragProgress else targetProgress,
        animationSpec = if (isDragging) snap() else tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "thermostatProgress"
    )
    val activeProgress = if (isDragging) dragProgress else animatedProgress

    LaunchedEffect(activeTempC) {
        if (!isDragging) {
            dragProgress = targetProgress
        }
    }

    val currentActiveTempC by rememberUpdatedState(activeTempC)
    val currentActiveProgress by rememberUpdatedState(activeProgress)
    val currentOnTempChange by rememberUpdatedState(onTempChange)
    val colors = ImperialTheme.colors

    val arcAccentColor by animateColorAsState(
        targetValue = if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.35f),
        animationSpec = ConciergeMotion.smoothTween(240),
        label = "thermostatArcColor"
    )
    val thumbFillColor by animateColorAsState(
        targetValue = if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.85f),
        animationSpec = ConciergeMotion.smoothTween(240),
        label = "thermostatThumbColor"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .size(236.dp)
                .pointerInput(Unit) {
                    fun updateTempFromTouch(position: Offset) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = position.x - center.x
                        val dy = position.y - center.y

                        val angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                        var normalizedAngle = angleDeg - 135f
                        if (normalizedAngle < 0f) normalizedAngle += 360f
                        if (normalizedAngle > 270f) {
                            normalizedAngle = if (normalizedAngle > 315f) 0f else 270f
                        }

                        val newProgress = (normalizedAngle / 270f).coerceIn(0f, 1f)
                        dragProgress = newProgress

                        val newTempC = (16f + newProgress * 14f).roundToInt().coerceIn(16, 30)
                        if (newTempC != currentActiveTempC) {
                            currentOnTempChange(newTempC)
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val canvasInsetPx = 18.dp.toPx()
                        val strokeWidthPx = 4.dp.toPx()
                        val arcRadiusPx = ((size.width - (canvasInsetPx * 2f) - strokeWidthPx) / 2f).coerceAtLeast(0f)

                        val thumbAngleRad = (135f + currentActiveProgress * 270f).toDouble() * PI / 180.0
                        val thumbCenter = Offset(
                            x = center.x + (arcRadiusPx * cos(thumbAngleRad)).toFloat(),
                            y = center.y + (arcRadiusPx * sin(thumbAngleRad)).toFloat()
                        )
                        val distToThumb = hypot(
                            down.position.x - thumbCenter.x,
                            down.position.y - thumbCenter.y
                        )
                        val thumbHitRadiusPx = 32.dp.toPx()

                        if (distToThumb <= thumbHitRadiusPx) {
                            // Claim the thumb gesture so parent verticalScroll does not steal it,
                            // but only move the thumb once the user actually drags past touch slop.
                            down.consume()
                            val dragThresholdPx = 4.dp.toPx()
                            var hasStartedDrag = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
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
                                                isDragging = true
                                            }
                                        }
                                        if (hasStartedDrag) {
                                            updateTempFromTouch(change.position)
                                        }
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
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                val strokeWidth = 4.dp.toPx()
                val padding = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val radiusPx = arcSize.width / 2f
                val centerPx = Offset(size.width / 2f, size.height / 2f)

                // Background circular track
                drawArc(
                    color = colors.controlTrackInactive,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(padding, padding),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active arc sweep
                val sweepAngle = activeProgress * 270f
                drawArc(
                    color = arcAccentColor,
                    startAngle = 135f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(padding, padding),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Perimeter draggable thumb dot
                val thumbAngleDeg = 135f + sweepAngle
                val thumbAngleRad = thumbAngleDeg.toDouble() * PI / 180.0
                val thumbX = centerPx.x + (radiusPx * cos(thumbAngleRad)).toFloat()
                val thumbY = centerPx.y + (radiusPx * sin(thumbAngleRad)).toFloat()

                drawCircle(
                    color = thumbFillColor,
                    radius = 11.dp.toPx(),
                    center = Offset(thumbX, thumbY)
                )
                drawCircle(
                    color = colors.knobCenterSurface,
                    radius = 4.5.dp.toPx(),
                    center = Offset(thumbX, thumbY)
                )
            }

            // Center Stack: + button / temperature readout / - button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val nextTemp = (activeTempC + 1).coerceIn(16, 30)
                            if (nextTemp != activeTempC || !state.isPowerOn) {
                                onTempChange(nextTemp)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(Res.string.thermostat_increase_temp),
                        tint = if (activeTempC < 30) {
                            if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.85f)
                        } else {
                            colors.textPrimary.copy(alpha = 0.25f)
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                val displayTemp = if (state.isCelsius) {
                    stringResource(Res.string.thermostat_temp_c_format, activeTempC)
                } else {
                    stringResource(Res.string.thermostat_temp_f_format, state.targetTempF)
                }

                AnimatedContent(
                    targetState = displayTemp,
                    transitionSpec = {
                        (slideInVertically(ConciergeMotion.smoothTween(300)) { height -> height / 2 } +
                            fadeIn(ConciergeMotion.smoothTween(300))).togetherWith(
                            slideOutVertically(ConciergeMotion.smoothTween(300)) { height -> -height / 2 } +
                                fadeOut(ConciergeMotion.smoothTween(300))
                        )
                    },
                    label = "tempDisplayAnimation"
                ) { animatedText ->
                    Text(
                        text = animatedText,
                        style = sfTypography.headlineLarge,
                        fontSize = 36.sp,
                        color = if (state.isPowerOn) colors.textPrimary else colors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val nextTemp = (activeTempC - 1).coerceIn(16, 30)
                            if (nextTemp != activeTempC || !state.isPowerOn) {
                                onTempChange(nextTemp)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = stringResource(Res.string.thermostat_decrease_temp),
                        tint = if (activeTempC > 16) {
                            if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.85f)
                        } else {
                            colors.textPrimary.copy(alpha = 0.25f)
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Card: °C / F & ON/OFF power buttons
        RoomControlCard(isHighlighted = isHighlighted) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val unitC = stringResource(Res.string.thermostat_unit_c)
                val unitSep = stringResource(Res.string.thermostat_unit_sep)
                val unitF = stringResource(Res.string.thermostat_unit_f)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.controlSurfaceInactive,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .debouncedClick(debounceTimeMs = 200L) {
                            onUnitToggle(!state.isCelsius)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = if (state.isCelsius) colors.accentGoldBright else colors.textMuted,
                                        fontWeight = if (state.isCelsius) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                ) {
                                    append(unitC)
                                }
                                withStyle(SpanStyle(color = colors.textMuted)) {
                                    append(unitSep)
                                }
                                withStyle(
                                    SpanStyle(
                                        color = if (!state.isCelsius) colors.accentGoldBright else colors.textMuted,
                                        fontWeight = if (!state.isCelsius) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                ) {
                                    append(unitF)
                                }
                            },
                            style = sfTypography.labelLarge,
                            fontSize = 14.sp
                        )
                    }
                }

                val powerBg by animateColorAsState(
                    targetValue = if (state.isPowerOn) colors.accentGoldBright.copy(alpha = 0.20f) else colors.controlSurfaceInactive,
                    animationSpec = ConciergeMotion.smoothTween(220),
                    label = "acPowerBg"
                )
                val powerBorder by animateColorAsState(
                    targetValue = if (state.isPowerOn) colors.accentGoldBright else colors.borderSubtle,
                    animationSpec = ConciergeMotion.smoothTween(220),
                    label = "acPowerBorder"
                )
                val powerTextColor by animateColorAsState(
                    targetValue = if (state.isPowerOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.9f),
                    animationSpec = ConciergeMotion.smoothTween(220),
                    label = "acPowerText"
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = powerBg,
                    border = BorderStroke(1.dp, powerBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .debouncedClick(debounceTimeMs = 200L) {
                            onPowerToggle()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(if (state.isPowerOn) Res.string.room_toggle_on else Res.string.room_toggle_off),
                            style = sfTypography.labelLarge,
                            fontSize = 14.sp,
                            color = powerTextColor,
                            fontWeight = if (state.isPowerOn) FontWeight.SemiBold else FontWeight.Medium,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }
    }
}
