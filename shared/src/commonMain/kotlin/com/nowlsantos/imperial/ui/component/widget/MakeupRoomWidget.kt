package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.makeup_room_icon
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.IndicatorGreen
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.iconColorFilter
import org.jetbrains.compose.resources.painterResource

@Composable
fun MakeupRoomWidget(
    isActive: Boolean = false,
    onClick: () -> Unit = {}
) {
    val colors = ImperialTheme.colors
    val activeColorAnimation by animateColorAsState(
        targetValue = if (isActive) IndicatorGreen else colors.accentGoldBright,
        animationSpec = tween(300),
        label = "makeupColor"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.debouncedClick(debounceTimeMs = 250L, onClick = onClick)
    ) {
        Image(
            painter = painterResource(Res.drawable.makeup_room_icon),
            contentDescription = "Makeup Room",
            modifier = Modifier,
            contentScale = ContentScale.Fit,
            colorFilter = if (isActive) ColorFilter.tint(activeColorAnimation) else iconColorFilter(Res.drawable.makeup_room_icon, colors)
        )

        Text(
            text = if (isActive) "Requested" else "Makeup Room",
            textAlign = TextAlign.Center,
            color = activeColorAnimation,
            style = sfTypography.titleSmall,
            //fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 1.sp
        )
    }
}
