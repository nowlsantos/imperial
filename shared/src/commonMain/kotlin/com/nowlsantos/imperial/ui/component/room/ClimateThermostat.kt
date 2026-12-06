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
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.BlackPen
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.GoldPen
import com.nowlsantos.imperial.ui.theme.ImperialGold
import com.nowlsantos.imperial.ui.theme.MenuCloseButtonBackground
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * THERMOSTAT STATE
 * Dedicated component state for climate gauge (16°C..30°C / 61°F..86°F).
 */
data class ThermostatState(
    val targetTempC: Int = 18,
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
    val currentOnTempChange by rememberUpdatedState(onTempChange)

    val arcAccentColor by animateColorAsState(
        targetValue = if (state.isPowerOn) GoldPen else WhitePen.copy(alpha = 0.35f),
        animationSpec = ConciergeMotion.smoothTween(240),
        label = "thermostatArcColor"
    )
    val thumbFillColor by animateColorAsState(
        targetValue = if (state.isPowerOn) ImperialGold else WhitePen.copy(alpha = 0.85f),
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
                        val dx = down.position.x - center.x
                        val dy = down.position.y - center.y
                        val distFromCenter = hypot(dx, dy)

                        val innerRingRadius = size.width * 0.27f
                        val outerRingRadius = size.width * 0.52f
                        var touchAngle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() - 135f
                        if (touchAngle < 0f) touchAngle += 360f
                        val onArcBand = touchAngle <= 285f || touchAngle >= 345f

                        if (distFromCenter in innerRingRadius..outerRingRadius && onArcBand) {
                            // Claim the ring/thumb gesture immediately so parent verticalScroll does not steal it
                            down.consume()
                            isDragging = true
                            try {
                                updateTempFromTouch(down.position)
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    if (change.positionChanged()) {
                                        updateTempFromTouch(change.position)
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
                    color = WhitePen.copy(alpha = 0.14f),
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
                    color = BlackPen.copy(alpha = 0.75f),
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
                        contentDescription = "Increase Temperature",
                        tint = if (activeTempC < 30) {
                            if (state.isPowerOn) ImperialGold else WhitePen.copy(alpha = 0.85f)
                        } else {
                            WhitePen.copy(alpha = 0.25f)
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                val displayTemp = if (state.isCelsius) {
                    "${activeTempC}°C"
                } else {
                    "${state.targetTempF}°F"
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
                        color = if (state.isPowerOn) WhitePen else WhitePen.copy(alpha = 0.75f),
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
                        contentDescription = "Decrease Temperature",
                        tint = if (activeTempC > 16) {
                            if (state.isPowerOn) ImperialGold else WhitePen.copy(alpha = 0.85f)
                        } else {
                            WhitePen.copy(alpha = 0.25f)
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MenuCloseButtonBackground,
                    border = BorderStroke(1.dp, WhitePen.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .debouncedClick(debounceTimeMs = 200L) {
                            onUnitToggle(!state.isCelsius)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = if (state.isCelsius) ImperialGold else WhitePen.copy(alpha = 0.55f),
                                        fontWeight = if (state.isCelsius) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                ) {
                                    append("°C")
                                }
                                withStyle(SpanStyle(color = WhitePen.copy(alpha = 0.45f))) {
                                    append(" / ")
                                }
                                withStyle(
                                    SpanStyle(
                                        color = if (!state.isCelsius) ImperialGold else WhitePen.copy(alpha = 0.55f),
                                        fontWeight = if (!state.isCelsius) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                ) {
                                    append("F")
                                }
                            },
                            style = sfTypography.labelLarge,
                            fontSize = 14.sp
                        )
                    }
                }

                val powerBg by animateColorAsState(
                    targetValue = if (state.isPowerOn) ImperialGold.copy(alpha = 0.22f) else MenuCloseButtonBackground,
                    animationSpec = ConciergeMotion.smoothTween(220),
                    label = "acPowerBg"
                )
                val powerBorder by animateColorAsState(
                    targetValue = if (state.isPowerOn) ImperialGold else WhitePen.copy(alpha = 0.12f),
                    animationSpec = ConciergeMotion.smoothTween(220),
                    label = "acPowerBorder"
                )
                val powerTextColor by animateColorAsState(
                    targetValue = if (state.isPowerOn) ImperialGold else WhitePen.copy(alpha = 0.9f),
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
                        .debouncedClick(debounceTimeMs = 200L) {
                            onPowerToggle()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (state.isPowerOn) "ON" else "OFF",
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
