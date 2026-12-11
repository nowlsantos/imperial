package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.aris_status_listening
import com.nowlsantos.imperial.resources.aris_status_speaking
import com.nowlsantos.imperial.resources.aris_status_tap_to_speak
import com.nowlsantos.imperial.resources.aris_status_thinking
import com.nowlsantos.imperial.resources.listening
import com.nowlsantos.imperial.resources.microphone
import com.nowlsantos.imperial.ui.theme.IndicatorBlue
import com.nowlsantos.imperial.ui.theme.IndicatorGreen
import com.nowlsantos.imperial.ui.theme.IndicatorMuted
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val MIC_ICON_HEIGHT = 40.dp
private val WAVEFORM_HEIGHT = 24.dp
private val COLOR_TRANSITION_SPEC = tween<Color>(300)
private const val CLICK_DEBOUNCE_MS = 500L

enum class VoiceIndicatorState {
    STANDBY,
    GUEST_SPEAKING,
    ARIS_SPEAKING
}

@Composable
fun ArisVoiceIndicator(
    isListening: Boolean,
    isSpeaking: Boolean,
    isStreaming: Boolean,
    voiceVolume: Float,
    onClick: () -> Unit,
    arisSpeakingIconRes: DrawableResource? = null
) {
    // Priority Rule: ARIS_SPEAKING takes precedence over GUEST_SPEAKING when Aris is actively streaming speech
    val indicatorState = when {
        isSpeaking || isStreaming -> VoiceIndicatorState.ARIS_SPEAKING
        isListening -> VoiceIndicatorState.GUEST_SPEAKING
        else -> VoiceIndicatorState.STANDBY
    }

    val activeColorState = animateColorAsState(
        targetValue = when (indicatorState) {
            VoiceIndicatorState.GUEST_SPEAKING -> IndicatorGreen
            VoiceIndicatorState.ARIS_SPEAKING -> IndicatorBlue
            VoiceIndicatorState.STANDBY -> IndicatorMuted
        },
        animationSpec = COLOR_TRANSITION_SPEC,
        label = "activeColor"
    )

    val iconRes = if (indicatorState == VoiceIndicatorState.ARIS_SPEAKING && arisSpeakingIconRes != null) {
        arisSpeakingIconRes
    } else {
        Res.drawable.microphone
    }

    val statusTextRes = when {
        isSpeaking -> Res.string.aris_status_speaking
        isStreaming -> Res.string.aris_status_thinking
        isListening -> Res.string.aris_status_listening
        else -> Res.string.aris_status_tap_to_speak
    }

    Row(
        modifier = Modifier.fillMaxHeight(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = stringResource(Res.string.listening),
            modifier = Modifier
                .height(MIC_ICON_HEIGHT)
                .debouncedClick(
                    debounceTimeMs = CLICK_DEBOUNCE_MS,
                    enabled = !isSpeaking && !isStreaming,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentScale = ContentScale.Fit
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            if (indicatorState != VoiceIndicatorState.STANDBY) {
                WaveformSlot(
                    indicatorState = indicatorState,
                    voiceVolume = voiceVolume,
                    activeColorState = activeColorState
                )
            }

            VoiceStatusLabel(
                statusText = stringResource(statusTextRes),
                activeColorState = activeColorState
            )
        }
    }
}

@Composable
private fun WaveformSlot(
    indicatorState: VoiceIndicatorState,
    voiceVolume: Float,
    activeColorState: State<Color>
) {
    AudioWaveformBars(
        modifier = Modifier.height(WAVEFORM_HEIGHT),
        indicatorState = indicatorState,
        voiceVolume = voiceVolume,
        activeColor = activeColorState.value,
        isLeft = true
    )
}

@Composable
private fun VoiceStatusLabel(
    statusText: String,
    activeColorState: State<Color>
) {
    val baseStyle = sfTypography.bodyMedium
    val statusStyle = remember(baseStyle) {
        baseStyle.copy(letterSpacing = 0.6.sp)
    }
    BasicText(
        text = statusText,
        style = statusStyle,
        color = { activeColorState.value.copy(alpha = 0.9f) }
    )
}
