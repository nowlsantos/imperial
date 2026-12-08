package com.nowlsantos.imperial.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ImperialColors(
    val isDark: Boolean,
    val background: Color,
    val cardGradientTop: Color,
    val cardGradientMid: Color,
    val cardGradientBottom: Color,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val modalBackground: Color,
    val sheetBackground: Color,
    val iconBadgeBackground: Color,
    val closeButtonBackground: Color,
    val mediaArtworkBacking: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val mainHubTitle: Color,
    val accentGold: Color,
    val accentGoldBright: Color,
    val onAccentGold: Color,
    val borderSubtle: Color,
    val dividerSubtle: Color,
    val pillBackground: Color,
    val controlTrackInactive: Color,
    val controlSurfaceInactive: Color,
    val knobSurface: Color,
    val knobCenterSurface: Color,
    val scrimBackdrop: Color,
    val scrimBottomBar: Color,
    val photoOverlayScrim: Color,
    val photoOverlayText: Color
)

internal val DarkImperialColors = ImperialColors(
    isDark = true,
    background = PhoneBackgroundDark,
    cardGradientTop = PhoneCardGradientTop,
    cardGradientMid = PhoneCardGradientMid,
    cardGradientBottom = PhoneCardGradientBottom,
    cardSurface = MenuCardSurface,
    cardSurfaceElevated = Color(0xFF2C2C2E),
    modalBackground = ModalCardDark,
    sheetBackground = MenuSheetBackground,
    iconBadgeBackground = MenuIconBadgeBackground,
    closeButtonBackground = MenuCloseButtonBackground,
    mediaArtworkBacking = MenuCardSurface,
    textPrimary = WhitePen,
    textSecondary = WhitePen.copy(alpha = 0.72f),
    textMuted = MenuSectionHeaderGrey,
    mainHubTitle = GoldPen,
    accentGold = GoldPen,
    accentGoldBright = ImperialGold,
    onAccentGold = BlackPen,
    borderSubtle = WhitePen.copy(alpha = 0.10f),
    dividerSubtle = WhitePen.copy(alpha = 0.08f),
    pillBackground = WhitePen.copy(alpha = 0.06f),
    controlTrackInactive = WhitePen.copy(alpha = 0.14f),
    controlSurfaceInactive = MenuCloseButtonBackground,
    knobSurface = DarkPen.copy(alpha = 0.6f),
    knobCenterSurface = BackgroundPen,
    scrimBackdrop = BlackPen.copy(alpha = 0.65f),
    scrimBottomBar = PhoneBackgroundDark.copy(alpha = 0.96f),
    photoOverlayScrim = BlackPen.copy(alpha = 0.82f),
    photoOverlayText = WhitePen
)

internal val LightImperialColors = ImperialColors(
    isDark = false,
    background = PhoneBackgroundLight,
    cardGradientTop = PhoneCardLightTop,
    cardGradientMid = PhoneCardLightMid,
    cardGradientBottom = PhoneCardLightBottom,
    cardSurface = MenuCardSurfaceLight,
    cardSurfaceElevated = Color(0xFFF3EFE8),
    modalBackground = ModalCardLight,
    sheetBackground = MenuSheetBackgroundLight,
    iconBadgeBackground = MenuIconBadgeLight,
    closeButtonBackground = MenuCloseButtonLight,
    mediaArtworkBacking = GoldPen,
    textPrimary = InkCharcoal,
    textSecondary = InkCharcoal.copy(alpha = 0.72f),
    textMuted = MenuSectionHeaderLight,
    mainHubTitle = BlackPen,
    accentGold = BronzeGoldPen,
    accentGoldBright = DeepImperialGold,
    onAccentGold = WhitePen,
    borderSubtle = InkCharcoal.copy(alpha = 0.12f),
    dividerSubtle = InkCharcoal.copy(alpha = 0.09f),
    pillBackground = InkCharcoal.copy(alpha = 0.05f),
    controlTrackInactive = InkCharcoal.copy(alpha = 0.14f),
    controlSurfaceInactive = Color(0xFFE8E3DA),
    knobSurface = Color(0xFFECE7DD),
    knobCenterSurface = Color(0xFFFFFFFF),
    scrimBackdrop = BlackPen.copy(alpha = 0.45f),
    scrimBottomBar = PhoneBackgroundLight.copy(alpha = 0.96f),
    photoOverlayScrim = BlackPen.copy(alpha = 0.82f),
    photoOverlayText = WhitePen
)

val LocalImperialColors = staticCompositionLocalOf { DarkImperialColors }

object ImperialTheme {
    val colors: ImperialColors
        @Composable
        @ReadOnlyComposable
        get() = LocalImperialColors.current
}

private val DarkColorScheme = darkColorScheme(
    primary = ImperialGold,
    onPrimary = BlackPen,
    secondary = ImperialGold,
    background = PhoneBackgroundDark,
    surface = MenuCardSurface,
    onBackground = WhitePen,
    onSurface = WhitePen,
    secondaryContainer = MenuCardSurface,
    onSecondaryContainer = ImperialGold
)

private val LightColorScheme = lightColorScheme(
    primary = DeepImperialGold,
    onPrimary = WhitePen,
    secondary = BronzeGoldPen,
    background = PhoneBackgroundLight,
    surface = MenuCardSurfaceLight,
    onBackground = InkCharcoal,
    onSurface = InkCharcoal,
    secondaryContainer = MenuCardSurfaceLight,
    onSecondaryContainer = DeepImperialGold
)

@Composable
fun ImperialTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val imperialColors = if (darkTheme) DarkImperialColors else LightImperialColors
    val typography = rememberImperialTypography()

    CompositionLocalProvider(
        LocalImperialColors provides imperialColors,
        LocalImperialTypography provides typography
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
