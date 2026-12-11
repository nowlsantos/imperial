package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography

private val WIDGET_CARD_SIZE = 200.dp
private val WIDGET_CARD_CORNER = 24.dp
private val WIDGET_ICON_SIZE = 80.dp

private fun resolveRoomWidgetIcon(type: String): ImageVector = when {
    type.equals("CLIMATE", ignoreCase = true) -> Icons.Default.Thermostat
    type.equals("LIGHTING", ignoreCase = true) -> Icons.Default.Lightbulb
    type.equals("CURTAINS", ignoreCase = true) -> Icons.Default.Window
    type.equals("FANS", ignoreCase = true) -> Icons.Default.Air
    type.equals("TV", ignoreCase = true) -> Icons.Default.Tv
    type.equals("RADIO", ignoreCase = true) -> Icons.Default.Radio
    type.equals("MOVIES", ignoreCase = true) -> Icons.Default.Movie
    else -> Icons.Default.Settings
}

@Composable
fun RoomControlWidget(type: String, value: String?) {
    val colors = ImperialTheme.colors
    val cardSurfaceColor = colors.cardSurface
    val accentGold = colors.accentGoldBright
    val icon = remember(type) { resolveRoomWidgetIcon(type) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(WIDGET_CARD_SIZE)
                .drawWithCache {
                    val cornerRadius = CornerRadius(WIDGET_CARD_CORNER.toPx())
                    onDrawBehind {
                        drawRoundRect(color = cardSurfaceColor, cornerRadius = cornerRadius)
                    }
                }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(WIDGET_ICON_SIZE),
                tint = accentGold
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = type,
            style = sfTypography.labelLarge,
            color = accentGold
        )

        if (value != null) {
            Text(
                text = value,
                style = sfTypography.displayMedium,
                color = colors.textPrimary
            )
        }
    }
}
