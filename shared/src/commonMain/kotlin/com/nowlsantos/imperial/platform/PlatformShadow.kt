package com.nowlsantos.imperial.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.ui.theme.BlackPen

@Composable
expect fun Modifier.platformRoundedShadow(
    cornerRadius: Dp = 16.dp,
    color: Color = BlackPen,
    alpha: Float = 0.2f,
    shadowBlurRadius: Dp = 8.dp,
    offsetY: Dp = 4.dp,
    offsetX: Dp = 0.dp
): Modifier

@Composable
expect fun Modifier.platformCircleShadow(
    color: Color = BlackPen,
    alpha: Float = 0.2f,
    shadowBlurRadius: Dp = 8.dp,
    offsetY: Dp = 4.dp,
    offsetX: Dp = 0.dp
): Modifier
