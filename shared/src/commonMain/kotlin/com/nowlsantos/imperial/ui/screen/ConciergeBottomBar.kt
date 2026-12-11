package com.nowlsantos.imperial.ui.screen

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.connecting_residence
import com.nowlsantos.imperial.resources.menu_back_to_main
import com.nowlsantos.imperial.ui.component.widget.ArisVoiceIndicator
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val BOTTOM_BAR_HEIGHT = 64.dp
private val HOME_BUTTON_SIZE = 42.dp
private val HOME_ICON_SIZE = 22.dp
private const val HOME_CLICK_DEBOUNCE_MS = 250L

@Composable
internal fun ConciergeLoadingView() {
    val colors = ImperialTheme.colors
    val labelColor = remember(colors.accentGold) { colors.accentGold.copy(alpha = 0.9f) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = colors.accentGold,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(Res.string.connecting_residence),
            style = sfTypography.titleMedium,
            color = labelColor,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.2.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
internal fun ConciergeSubScreenBottomBar(
    isListening: Boolean,
    isSpeaking: Boolean,
    isStreaming: Boolean,
    voiceVolume: Float,
    onMicClick: () -> Unit,
    onHomeClick: () -> Unit
) {
    val colors = ImperialTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(BOTTOM_BAR_HEIGHT)
            .background(colors.scrimBottomBar)
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.dividerSubtle
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ArisVoiceIndicator(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isStreaming = isStreaming,
                    voiceVolume = voiceVolume,
                    onClick = onMicClick
                )
            }

            BottomBarHomeButton(onHomeClick = onHomeClick)
        }
    }
}

@Composable
private fun BottomBarHomeButton(onHomeClick: () -> Unit) {
    val colors = ImperialTheme.colors
    val buttonBg = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.12f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(HOME_BUTTON_SIZE)
            .clip(CircleShape)
            .drawWithCache {
                val radius = size.minDimension * 0.5f
                onDrawBehind {
                    drawCircle(color = buttonBg, radius = radius)
                }
            }
            .debouncedClick(
                debounceTimeMs = HOME_CLICK_DEBOUNCE_MS,
                role = Role.Button,
                onClick = onHomeClick
            )
    ) {
        Icon(
            imageVector = Icons.Default.Home,
            contentDescription = stringResource(Res.string.menu_back_to_main),
            tint = colors.accentGold,
            modifier = Modifier.size(HOME_ICON_SIZE)
        )
    }
}
