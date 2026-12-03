package com.nowlsantos.imperial.ui.component.timestamp

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.platform.getCurrentLocalDateFormatted
import com.nowlsantos.imperial.platform.getCurrentLocalTimeFormatted
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun LocalDateAndTime(
    modifier: Modifier = Modifier
) {
    var timeText by remember { mutableStateOf(getCurrentLocalTimeFormatted()) }
    var dateText by remember { mutableStateOf(getCurrentLocalDateFormatted()) }

    LaunchedEffect(Unit) {
        while (true) {
            timeText = getCurrentLocalTimeFormatted()
            dateText = getCurrentLocalDateFormatted()
            delay(1000.milliseconds)
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = timeText,
            style = sfTypography.headlineMedium,
            color = WhitePen,
            fontWeight = FontWeight.Normal
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = dateText,
            style = sfTypography.titleSmall,
            color = WhitePen.copy(alpha = 0.85f)
        )
    }
}
