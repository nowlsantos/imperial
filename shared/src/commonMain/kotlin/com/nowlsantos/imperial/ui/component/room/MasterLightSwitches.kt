package com.nowlsantos.imperial.ui.component.room

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_toggle_off
import com.nowlsantos.imperial.resources.room_toggle_on
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

/**
 * Shared dark-luxury card container for portrait Room Control rows & modules.
 */
@Composable
fun RoomControlCard(
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ImperialTheme.colors
    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = ConciergeMotion.smoothTween(260),
        label = "roomCardBorder"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.cardSurface,
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 0.8.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            content = content
        )
    }
}

/**
 * Shared ON/OFF pill button matching the Imperial theme.
 */
@Composable
fun RoomTogglePillButton(
    isOn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ImperialTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (isOn) colors.accentGoldBright.copy(alpha = 0.20f) else colors.controlSurfaceInactive,
        animationSpec = ConciergeMotion.smoothTween(220),
        label = "pillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isOn) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = ConciergeMotion.smoothTween(220),
        label = "pillBorder"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isOn) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.9f),
        animationSpec = ConciergeMotion.smoothTween(220),
        label = "pillLabel"
    )

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .widthIn(min = 66.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .debouncedClick(debounceTimeMs = 200L, onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = stringResource(if (isOn) Res.string.room_toggle_on else Res.string.room_toggle_off),
                style = sfTypography.labelLarge,
                color = labelColor,
                fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.5.sp
            )
        }
    }
}

/**
 * Single-row card with a title on the left and an ON/OFF toggle button on the right
 * (Night Light, Valet, Privacy Please, Make Up Room).
 */
@Composable
fun RoomToggleRowCard(
    title: String,
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false
) {
    val colors = ImperialTheme.colors
    RoomControlCard(
        modifier = modifier,
        isHighlighted = isHighlighted
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = sfTypography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp
            )

            RoomTogglePillButton(
                isOn = isOn,
                onClick = onToggle
            )
        }
    }
}
