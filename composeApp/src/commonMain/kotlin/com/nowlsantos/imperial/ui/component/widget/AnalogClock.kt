package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nowlsantos.imperial.platform.WallClockTime
import com.nowlsantos.imperial.platform.getLondonWallClockTime
import com.nowlsantos.imperial.platform.platformCircleShadow
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.clock_face3
import com.nowlsantos.imperial.ui.theme.BlackPen
import com.nowlsantos.imperial.ui.theme.GoldPen
import com.nowlsantos.imperial.ui.theme.GreyPen
import com.nowlsantos.imperial.ui.theme.PeninsulaGold
import com.nowlsantos.imperial.ui.theme.RedPen
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AnalogClock(modifier: Modifier = Modifier) {
    var currentTime by remember { mutableStateOf<WallClockTime?>(null) }
    val minuteHandColor = GreyPen
    val secondHandColor = RedPen
    val hourMarkerColor = GoldPen
    val minuteMarkerColor = GoldPen
    val markerLength = 5.dp
    val hourMarkerWidth = 2.5.dp
    val minuteMarkerWidth = 1.5f.dp
    val hourHandWidth = 8.dp
    val minuteHandWidth = 5.dp
    val secondHandWidth = 3.dp

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                currentTime = getLondonWallClockTime()
                delay(1000.milliseconds) // Update every second while visible
            }
        }
    }

    Box(contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(Res.drawable.clock_face3),
            contentDescription = "Analog Clock",
            modifier = Modifier
                .scale(0.98f)
                .circleShadow(
                    color = BlackPen,
                    alpha = 0.7f,
                    shadowBlurRadius = 16.dp,
                    offsetY = 10.dp
                ),
            contentScale = ContentScale.Fit,
        )

        Canvas(modifier = modifier.aspectRatio(1f)) {
            val center = size.center
            val radius = size.minDimension / 2f
            val now = currentTime // Capture current time for this draw pass

            // --- Draw Markers ---
            for (i in 1..60) {
                val angleRad = (i * 6 - 90) * (PI / 180f).toFloat() // 6 degrees per minute, -90 to start at 12
                val isHourMarker = i % 5 == 0
                val markerLengthPx = if (isHourMarker) markerLength.toPx() else markerLength.toPx() / 2
                val markerColor = if (isHourMarker) hourMarkerColor else minuteMarkerColor
                val markerStrokeWidth = (if (isHourMarker) hourMarkerWidth else minuteMarkerWidth).toPx()

                val start = Offset(
                    x = center.x + (radius - markerLengthPx) * cos(angleRad),
                    y = center.y + (radius - markerLengthPx) * sin(angleRad)
                )
                val end = Offset(
                    x = center.x + radius * cos(angleRad),
                    y = center.y + radius * sin(angleRad)
                )
                drawLine(
                    color = markerColor,
                    start = start,
                    end = end,
                    strokeWidth = markerStrokeWidth,
                    cap = StrokeCap.Round
                )
            }

            // --- Draw Hands (only if time is available) ---
            if (now != null) {
                val hour = now.hour % 12 // 0-11
                val minute = now.minute
                val second = now.second

                // Calculate hand lengths relative to radius
                val secondHandLength = radius * 0.9f
                val secondHandTailLength = radius * 0.2f
                val minuteHandLength = radius * 0.7f
                val hourHandLength = radius * 0.5f

                // --- Minute Hand ---
                val minuteAngle = (minute * 6f) + (second * 0.1f) - 90f
                rotate(degrees = minuteAngle, pivot = center) {
                    drawLine(
                        color = minuteHandColor,
                        start = center,
                        end = Offset(center.x, center.y - minuteHandLength),
                        strokeWidth = minuteHandWidth.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // --- Hour Hand ---
                val hourAngle = (hour * 30f) + (minute * 0.5f) + (second * (0.5f / 60f)) - 90f
                rotate(degrees = hourAngle, pivot = center) {
                    drawLine(
                        color = GoldPen,
                        start = center,
                        end = Offset(center.x, center.y - hourHandLength),
                        strokeWidth = hourHandWidth.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // --- Second Hand ---
                val secondAngle = (second * 6f - 90f) // 6 degrees per second, -90 to start at 12
                rotate(degrees = secondAngle, pivot = center) {
                    drawLine(
                        color = secondHandColor,
                        start = Offset(center.x, center.y + secondHandTailLength),
                        end = Offset(center.x, center.y - secondHandLength),
                        strokeWidth = secondHandWidth.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Center dot
                drawCircle(
                    color = PeninsulaGold,
                    radius = hourHandWidth.toPx() * 1.5f,
                    center = center
                )
            }
        }
    }
}

/**
 * Creates a perfectly circular drop shadow (KMP cross-platform).
 */
@Composable
private fun Modifier.circleShadow(
    color: Color = BlackPen,
    alpha: Float = 0.2f,
    shadowBlurRadius: Dp = 8.dp,
    offsetY: Dp = 4.dp,
    offsetX: Dp = 0.dp
): Modifier = platformCircleShadow(
    color = color,
    alpha = alpha,
    shadowBlurRadius = shadowBlurRadius,
    offsetY = offsetY,
    offsetX = offsetX
)
