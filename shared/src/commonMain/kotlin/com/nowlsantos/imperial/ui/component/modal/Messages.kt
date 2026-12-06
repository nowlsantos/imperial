package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography

@Composable
fun MessagesModal() {
    val colors = ImperialTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Messages",
            style = sfTypography.headlineMedium,
            color = colors.accentGoldBright,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 60.dp)
        )

        Text(
            text = "There are no messages in your inbox.",
            style = sfTypography.bodyLarge,
            color = colors.accentGoldBright.copy(alpha = 0.85f),
            fontSize = 18.sp
        )
    }
}
