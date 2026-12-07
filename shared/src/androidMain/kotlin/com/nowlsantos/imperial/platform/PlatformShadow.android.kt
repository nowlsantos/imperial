package com.nowlsantos.imperial.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePaint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp

@Composable
actual fun Modifier.platformRoundedShadow(
    cornerRadius: Dp,
    color: Color,
    alpha: Float,
    shadowBlurRadius: Dp,
    offsetY: Dp,
    offsetX: Dp
): Modifier {
    val shadowColor = remember(color, alpha) { color.copy(alpha = alpha).toArgb() }
    val transparentColor = remember(color) { color.copy(alpha = 0f).toArgb() }
    val (nativePaint, composePaint) = remember(color) {
        val paint = android.graphics.Paint().apply {
            this.color = transparentColor
        }
        paint to paint.asComposePaint()
    }

    return this.drawBehind {
        nativePaint.color = transparentColor
        nativePaint.setShadowLayer(
            shadowBlurRadius.toPx(),
            offsetX.toPx(),
            offsetY.toPx(),
            shadowColor
        )

        drawIntoCanvas { canvas ->
            canvas.drawRoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                radiusX = cornerRadius.toPx(),
                radiusY = cornerRadius.toPx(),
                paint = composePaint
            )
        }
    }
}
