package com.nowlsantos.imperial.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.sf_pro_text_black
import com.nowlsantos.imperial.resources.sf_pro_text_bold
import com.nowlsantos.imperial.resources.sf_pro_text_light
import com.nowlsantos.imperial.resources.sf_pro_text_medium
import com.nowlsantos.imperial.resources.sf_pro_text_regular
import org.jetbrains.compose.resources.Font

@Composable
private fun sfFontFamily(): FontFamily = FontFamily(
    Font(Res.font.sf_pro_text_light, FontWeight.Light),
    Font(Res.font.sf_pro_text_regular, FontWeight.Normal),
    Font(Res.font.sf_pro_text_medium, FontWeight.Medium),
    Font(Res.font.sf_pro_text_bold, FontWeight.Bold),
    Font(Res.font.sf_pro_text_black, FontWeight.Black)
)

// Use the font family to define a custom typography
val sfTypography: Typography
    @Composable
    get() {
        val fontFamily = sfFontFamily()
        return remember(fontFamily) {
            Typography(
                displayLarge = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 57.sp,
                    lineHeight = 67.sp,
                    letterSpacing = 0.5.sp
                ),
                displayMedium = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 45.sp,
                    lineHeight = 55.sp,
                    letterSpacing = 0.5.sp
                ),
                displaySmall = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 36.sp,
                    lineHeight = 46.sp,
                    letterSpacing = 0.5.sp
                ),
                headlineLarge = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 32.sp,
                    lineHeight = 42.sp,
                    letterSpacing = 0.5.sp
                ),
                headlineMedium = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 28.sp,
                    lineHeight = 38.sp,
                    letterSpacing = 0.5.sp
                ),
                headlineSmall = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 24.sp,
                    lineHeight = 34.sp,
                    letterSpacing = 0.5.sp
                ),
                titleLarge = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 22.sp,
                    lineHeight = 32.sp,
                    letterSpacing = 0.sp
                ),
                titleMedium = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    lineHeight = 30.sp,
                    letterSpacing = 0.sp
                ),
                titleSmall = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 18.sp,
                    lineHeight = 28.sp,
                    letterSpacing = 0.5.sp
                ),
                bodyLarge = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                    letterSpacing = 0.5.sp
                ),
                bodyMedium = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.5.sp
                ),
                bodySmall = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 22.sp,
                    letterSpacing = 0.5.sp
                ),
                labelLarge = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                    letterSpacing = 0.5.sp
                ),
                labelMedium = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    lineHeight = 24.sp,
                    letterSpacing = 0.5.sp
                ),
                labelSmall = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 22.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
