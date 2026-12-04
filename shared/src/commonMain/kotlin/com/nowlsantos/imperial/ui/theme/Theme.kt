package com.nowlsantos.imperial.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = ImperialGold,
    onPrimary = BlackPen,
    secondary = ImperialGold,
    background = ImperialCharcoal,
    surface = ImperialDarkCard,
    onBackground = WhitePen,
    onSurface = WhitePen,
    secondaryContainer = ImperialDarkCard,
    onSecondaryContainer = ImperialGold
)

private val LightColorScheme = lightColorScheme(
    primary = ImperialGold,
    onPrimary = WhitePen,
    secondary = ImperialGold,
    background = ImperialIvory,
    surface = ImperialLightCard,
    onBackground = ImperialCharcoal,
    onSurface = ImperialCharcoal,
    secondaryContainer = ImperialLightCard,
    onSecondaryContainer = ImperialGold
)

@Composable
fun ImperialTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = sfTypography,
        content = content
    )
}
