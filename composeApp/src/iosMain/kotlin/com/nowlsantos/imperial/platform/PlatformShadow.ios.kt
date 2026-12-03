package com.nowlsantos.imperial.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect

@Composable
actual fun Modifier.platformRoundedShadow(
    cornerRadius: Dp,
    color: Color,
    alpha: Float,
    shadowBlurRadius: Dp,
    offsetY: Dp,
    offsetX: Dp
): Modifier = this.drawBehind {
    val shadowArgb = color.copy(alpha = alpha).toArgb()
    val blurPx = shadowBlurRadius.toPx()
    val dx = offsetX.toPx()
    val dy = offsetY.toPx()
    val radius = cornerRadius.toPx()

    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            this.color = shadowArgb
            isAntiAlias = true
            if (blurPx > 0f) {
                maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurPx / 2f)
            }
        }
        canvas.nativeCanvas.drawRRect(
            RRect.makeXYWH(dx, dy, size.width, size.height, radius),
            paint
        )
    }
}

@Composable
actual fun Modifier.platformCircleShadow(
    color: Color,
    alpha: Float,
    shadowBlurRadius: Dp,
    offsetY: Dp,
    offsetX: Dp
): Modifier = this.drawBehind {
    val shadowArgb = color.copy(alpha = alpha).toArgb()
    val blurPx = shadowBlurRadius.toPx()
    val dx = offsetX.toPx()
    val dy = offsetY.toPx()

    drawIntoCanvas { canvas ->
        val paint = Paint().apply {
            this.color = shadowArgb
            isAntiAlias = true
            if (blurPx > 0f) {
                maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurPx / 2f)
            }
        }
        val radius = minOf(size.width, size.height) / 2f
        canvas.nativeCanvas.drawCircle(
            size.width / 2f + dx,
            size.height / 2f + dy,
            radius,
            paint
        )
    }
}
