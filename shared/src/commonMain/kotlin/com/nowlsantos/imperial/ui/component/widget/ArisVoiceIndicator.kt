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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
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

    val activeColor by animateColorAsState(
        targetValue = when (indicatorState) {
            VoiceIndicatorState.GUEST_SPEAKING -> IndicatorGreen
            VoiceIndicatorState.ARIS_SPEAKING -> IndicatorBlue
            VoiceIndicatorState.STANDBY -> IndicatorMuted
        },
        animationSpec = tween(300),
        label = "activeColor"
    )

    val isExpanded = indicatorState == VoiceIndicatorState.STANDBY

    Row(
        modifier = Modifier.fillMaxHeight(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val iconRes = if (indicatorState == VoiceIndicatorState.ARIS_SPEAKING && arisSpeakingIconRes != null) {
            arisSpeakingIconRes
        } else {
            Res.drawable.microphone
        }

        Image(
            painter = painterResource(iconRes),
            contentDescription = stringResource(Res.string.listening),
            modifier = Modifier
                .height(40.dp)
                .debouncedClick(
                    debounceTimeMs = 500L,
                    enabled = !isSpeaking && !isStreaming,
                    onClick = onClick
                ),
            contentScale = ContentScale.Fit,
            /*colorFilter = if (indicatorState == VoiceIndicatorState.STANDBY) {
                ColorFilter.tint(IndicatorMuted)
            } else {
                ColorFilter.tint(activeColor)
            }*/
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            if (!isExpanded) {
                AudioWaveformBars(
                    modifier = Modifier.height(24.dp),
                    indicatorState = indicatorState,
                    voiceVolume = voiceVolume,
                    activeColor = activeColor,
                    isLeft = true
                )
            }

            // Status Subtitle Text
            Text(
                text = stringResource(
                    when {
                        isSpeaking -> Res.string.aris_status_speaking
                        isStreaming -> Res.string.aris_status_thinking
                        isListening -> Res.string.aris_status_listening
                        else -> Res.string.aris_status_tap_to_speak
                    }
                ),
                color = activeColor.copy(alpha = 0.9f),
                style = sfTypography.bodyMedium,
                letterSpacing = 0.6.sp
            )
        }
    }
}
