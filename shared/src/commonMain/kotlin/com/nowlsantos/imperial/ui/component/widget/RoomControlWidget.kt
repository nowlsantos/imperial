package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography

@Composable
fun RoomControlWidget(type: String, value: String?) {
    val colors = ImperialTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val icon = when (type.uppercase()) {
            "CLIMATE" -> Icons.Default.Thermostat
            "LIGHTING" -> Icons.Default.Lightbulb
            "CURTAINS" -> Icons.Default.Window
            "FANS" -> Icons.Default.Air
            "TV" -> Icons.Default.Tv
            "RADIO" -> Icons.Default.Radio
            "MOVIES" -> Icons.Default.Movie
            else -> Icons.Default.Settings
        }
        
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.cardSurface,
            modifier = Modifier.size(200.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon, 
                    contentDescription = null, 
                    modifier = Modifier.size(80.dp),
                    tint = colors.accentGoldBright
                )
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            text = type,
            style = sfTypography.labelLarge,
            color = colors.accentGoldBright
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
