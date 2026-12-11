package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.messages_empty
import com.nowlsantos.imperial.resources.messages_title
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

@Composable
fun MessagesModal() {
    val colors = ImperialTheme.colors
    val subtitleColor = remember(colors.accentGoldBright) {
        colors.accentGoldBright.copy(alpha = 0.85f)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.messages_title),
            style = sfTypography.headlineMedium,
            color = colors.accentGoldBright,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 60.dp)
        )

        Text(
            text = stringResource(Res.string.messages_empty),
            style = sfTypography.bodyLarge,
            color = subtitleColor,
            fontSize = 18.sp
        )
    }
}
