package com.nowlsantos.imperial.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PeninsulaGold,
    onPrimary = BlackPen,
    secondary = PeninsulaGold,
    background = PeninsulaCharcoal,
    surface = PeninsulaDarkCard,
    onBackground = WhitePen,
    onSurface = WhitePen,
    secondaryContainer = PeninsulaDarkCard,
    onSecondaryContainer = PeninsulaGold
)

private val LightColorScheme = lightColorScheme(
    primary = PeninsulaGold,
    onPrimary = WhitePen,
    secondary = PeninsulaGold,
    background = PeninsulaIvory,
    surface = PeninsulaLightCard,
    onBackground = PeninsulaCharcoal,
    onSurface = PeninsulaCharcoal,
    secondaryContainer = PeninsulaLightCard,
    onSecondaryContainer = PeninsulaGold
)

@Composable
fun PeninsulaTheme(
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
