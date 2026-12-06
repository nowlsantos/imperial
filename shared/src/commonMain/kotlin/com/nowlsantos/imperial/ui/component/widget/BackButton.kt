package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.ui.theme.ImperialTheme

@Composable
fun BackButton(
    onClick: () -> Unit,
) {
    val colors = ImperialTheme.colors
    Surface(
        modifier = Modifier
            .size(50.dp)
            .debouncedClick(debounceTimeMs = 250L, onClick = onClick),
        shape = CircleShape,
        color = colors.closeButtonBackground,
        contentColor = colors.textPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = colors.accentGoldBright,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}
