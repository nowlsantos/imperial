package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private const val BAR_COUNT = 6
private val BAR_WIDTH = 3.5.dp
private val BAR_SPACING = 4.dp
private val BAR_CORNER_RADIUS = 2.dp
private val STANDBY_BAR_HEIGHT = 4.dp
private val TOTAL_WAVEFORM_WIDTH = 41.dp // 6 * 3.5.dp + 5 * 4.dp
private val DEFAULT_WAVEFORM_HEIGHT = 60.dp

private val LEFT_BAR_BASE_HEIGHTS_DP = floatArrayOf(10f, 18f, 28f, 16f, 24f, 12f)
private val RIGHT_BAR_BASE_HEIGHTS_DP = floatArrayOf(12f, 24f, 16f, 28f, 18f, 10f)

@Composable
fun AudioWaveformBars(
    modifier: Modifier = Modifier,
    indicatorState: VoiceIndicatorState,
    voiceVolume: Float,
    activeColor: Color,
    isLeft: Boolean,
) {
    val barScales: List<State<Float>>? = if (indicatorState != VoiceIndicatorState.STANDBY) {
        val infiniteTransition = rememberInfiniteTransition(label = "waveform")
        List(BAR_COUNT) { index ->
            infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 350 + (index * 80),
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "barScale_$index"
            )
        }
    } else {
        null
    }

    Spacer(
        modifier = modifier
            .size(width = TOTAL_WAVEFORM_WIDTH, height = DEFAULT_WAVEFORM_HEIGHT)
            .drawBehind {
                val barWidthPx = BAR_WIDTH.toPx()
                val spacingPx = BAR_SPACING.toPx()
                val cornerRadius = CornerRadius(BAR_CORNER_RADIUS.toPx())
                val standbyHeightPx = STANDBY_BAR_HEIGHT.toPx()
                val baseHeightsDp = if (isLeft) LEFT_BAR_BASE_HEIGHTS_DP else RIGHT_BAR_BASE_HEIGHTS_DP
                val barAlpha = if (indicatorState == VoiceIndicatorState.STANDBY) 0.3f else 0.85f
                val barColor = activeColor.copy(alpha = barAlpha)
                val volumeFactor = (voiceVolume.coerceIn(0f, 12f) / 12f).coerceIn(0.2f, 1.0f)

                for (i in 0 until BAR_COUNT) {
                    val rawHeightPx = when (indicatorState) {
                        VoiceIndicatorState.GUEST_SPEAKING -> {
                            val waveScale = barScales?.get(i)?.value ?: 0.3f
                            baseHeightsDp[i].dp.toPx() * (0.3f + (waveScale * volumeFactor * 0.9f))
                        }
                        VoiceIndicatorState.ARIS_SPEAKING -> {
                            val waveScale = barScales?.get(i)?.value ?: 0.3f
                            baseHeightsDp[i].dp.toPx() * (0.3f + (waveScale * 0.7f))
                        }
                        VoiceIndicatorState.STANDBY -> standbyHeightPx
                    }

                    val clampedHeightPx = rawHeightPx.coerceIn(0f, size.height)
                    val left = i * (barWidthPx + spacingPx)
                    val top = (size.height - clampedHeightPx) * 0.5f

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidthPx, clampedHeightPx),
                        cornerRadius = cornerRadius
                    )
                }
            }
    )
}
