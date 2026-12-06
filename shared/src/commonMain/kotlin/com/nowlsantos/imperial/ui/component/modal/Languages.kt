package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.lang_arabic
import com.nowlsantos.imperial.resources.lang_chinese
import com.nowlsantos.imperial.resources.lang_english
import com.nowlsantos.imperial.resources.lang_french
import com.nowlsantos.imperial.resources.lang_japanese
import com.nowlsantos.imperial.resources.lang_spanish
import com.nowlsantos.imperial.resources.languages_title
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

data class LanguageItem(
    val name: String,
    val flagEmoji: String
)

@Composable
fun LanguagesModal(
    activeLanguage: String,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onLanguageSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val englishName = stringResource(Res.string.lang_english)
    val chineseName = stringResource(Res.string.lang_chinese)
    val arabicName = stringResource(Res.string.lang_arabic)
    val frenchName = stringResource(Res.string.lang_french)
    val spanishName = stringResource(Res.string.lang_spanish)
    val japaneseName = stringResource(Res.string.lang_japanese)
    val supportedLanguages = remember(englishName, chineseName, arabicName, frenchName, spanishName, japaneseName) {
        listOf(
            LanguageItem(englishName, "🇬🇧"),
            LanguageItem(chineseName, "🇨🇳"),
            LanguageItem(arabicName, "🇸🇦"),
            LanguageItem(frenchName, "🇫🇷"),
            LanguageItem(spanishName, "🇪🇸"),
            LanguageItem(japaneseName, "🇯🇵")
        )
    }

    val scrollState = rememberScrollState()
    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (event.direction) {
                "DOWN" -> scrollState.animateScrollTo(
                    (scrollState.value + 500).coerceAtMost(scrollState.maxValue),
                    animationSpec = scrollSpec
                )
                "UP" -> scrollState.animateScrollTo(
                    (scrollState.value - 500).coerceAtLeast(0),
                    animationSpec = scrollSpec
                )
                "TOP" -> scrollState.animateScrollTo(0, animationSpec = scrollSpec)
                "BOTTOM" -> scrollState.animateScrollTo(scrollState.maxValue, animationSpec = scrollSpec)
            }
        }
    }

    val colors = ImperialTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.languages_title),
            style = sfTypography.headlineMedium,
            color = colors.accentGoldBright,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        supportedLanguages.forEach { lang ->
            val isSelected = activeLanguage.equals(lang.name, ignoreCase = true) ||
                    (lang.name.startsWith("English") && activeLanguage.startsWith("English")) ||
                    (activeLanguage.contains("French", ignoreCase = true) && lang.name.contains("French", ignoreCase = true)) ||
                    (activeLanguage.contains("Spanish", ignoreCase = true) && lang.name.contains("Spanish", ignoreCase = true)) ||
                    (activeLanguage.contains("Chinese", ignoreCase = true) && lang.name.contains("Chinese", ignoreCase = true)) ||
                    (activeLanguage.contains("Arabic", ignoreCase = true) && lang.name.contains("Arabic", ignoreCase = true)) ||
                    (activeLanguage.contains("Japanese", ignoreCase = true) && lang.name.contains("Japanese", ignoreCase = true))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onLanguageSelected(lang.name)
                        onDismiss()
                    }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (isSelected) colors.accentGoldBright else colors.textPrimary.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.size(22.dp)
                    ) {}

                    if (isSelected) {
                        Surface(
                            shape = CircleShape,
                            color = colors.accentGoldBright,
                            modifier = Modifier.size(10.dp)
                        ) {}
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Text(
                    text = lang.flagEmoji,
                    fontSize = 22.sp,
                    modifier = Modifier.padding(end = 12.dp)
                )

                Text(
                    text = lang.name,
                    style = sfTypography.titleMedium,
                    color = if (isSelected) colors.accentGoldBright else colors.textPrimary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
