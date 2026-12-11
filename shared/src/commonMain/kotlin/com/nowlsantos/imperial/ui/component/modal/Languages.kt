package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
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
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val LANGUAGE_ROW_SHAPE = RoundedCornerShape(12.dp)
private val RADIO_CONTAINER_SIZE = 24.dp
private val RADIO_OUTER_SIZE = 22.dp
private val RADIO_INNER_SIZE = 10.dp
private val RADIO_STROKE_WIDTH = 2.dp
private val SCROLL_GLIDE_SPEC = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
private const val LANGUAGE_CLICK_DEBOUNCE_MS = 250L

private val LANGUAGE_KEYWORDS = arrayOf("English", "Chinese", "Arabic", "French", "Spanish", "Japanese")

private class LanguagesScrollTracker(var lastHandledScrollId: Long?) {
    var lastCanScrollDown: Boolean? = null
    var lastCanScrollUp: Boolean? = null
}

private fun isLanguageMatched(
    activeLanguage: String,
    languageName: String,
    index: Int
): Boolean {
    if (activeLanguage.equals(languageName, ignoreCase = true)) return true
    if (index == 0) {
        return languageName.startsWith("English") && activeLanguage.startsWith("English")
    }
    val keyword = LANGUAGE_KEYWORDS.getOrNull(index) ?: return false
    return activeLanguage.contains(keyword, ignoreCase = true) &&
        languageName.contains(keyword, ignoreCase = true)
}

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

    val selectedIndex = remember(activeLanguage, supportedLanguages) {
        var matched = -1
        for (idx in supportedLanguages.indices) {
            if (isLanguageMatched(activeLanguage, supportedLanguages[idx].name, idx)) {
                matched = idx
                break
            }
        }
        matched
    }

    val tracker = remember { LanguagesScrollTracker(lastHandledScrollId = scrollEvent?.id) }
    val scrollState = rememberScrollState()
    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val latestOnScrollStatusChanged by rememberUpdatedState(onScrollStatusChanged)

    SideEffect {
        if (tracker.lastCanScrollDown != canScrollDown || tracker.lastCanScrollUp != canScrollUp) {
            tracker.lastCanScrollDown = canScrollDown
            tracker.lastCanScrollUp = canScrollUp
            latestOnScrollStatusChanged(canScrollDown, canScrollUp)
        }
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == tracker.lastHandledScrollId) return@LaunchedEffect
            tracker.lastHandledScrollId = scrollEvent.id
            when (scrollEvent.direction) {
                "DOWN" -> scrollState.animateScrollTo(
                    (scrollState.value + 500).coerceAtMost(scrollState.maxValue),
                    animationSpec = SCROLL_GLIDE_SPEC
                )
                "UP" -> scrollState.animateScrollTo(
                    (scrollState.value - 500).coerceAtLeast(0),
                    animationSpec = SCROLL_GLIDE_SPEC
                )
                "TOP" -> scrollState.animateScrollTo(0, animationSpec = SCROLL_GLIDE_SPEC)
                "BOTTOM" -> scrollState.animateScrollTo(scrollState.maxValue, animationSpec = SCROLL_GLIDE_SPEC)
            }
        }
    }

    val latestOnLanguageSelected by rememberUpdatedState(onLanguageSelected)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val onSelectLanguage = remember {
        { name: String ->
            latestOnLanguageSelected(name)
            latestOnDismiss()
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
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        for (index in supportedLanguages.indices) {
            val lang = supportedLanguages[index]
            LanguageOptionRow(
                language = lang,
                isSelected = index == selectedIndex,
                onSelect = onSelectLanguage
            )
        }
    }
}

@Composable
private fun LanguageOptionRow(
    language: LanguageItem,
    isSelected: Boolean,
    onSelect: (String) -> Unit
) {
    val colors = ImperialTheme.colors
    val accentGold = colors.accentGoldBright
    val unselectedRingColor = remember(colors.textPrimary) { colors.textPrimary.copy(alpha = 0.4f) }
    val ringColor = if (isSelected) accentGold else unselectedRingColor
    val onClick = remember(language.name, onSelect) { { onSelect(language.name) } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LANGUAGE_ROW_SHAPE)
            .debouncedClick(
                debounceTimeMs = LANGUAGE_CLICK_DEBOUNCE_MS,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(RADIO_CONTAINER_SIZE)
                .drawWithCache {
                    val strokePx = RADIO_STROKE_WIDTH.toPx()
                    val outerRadius = (RADIO_OUTER_SIZE.toPx() - strokePx) * 0.5f
                    val innerRadius = RADIO_INNER_SIZE.toPx() * 0.5f
                    val ringStroke = Stroke(width = strokePx)

                    onDrawBehind {
                        drawCircle(
                            color = ringColor,
                            radius = outerRadius,
                            style = ringStroke
                        )
                        if (isSelected) {
                            drawCircle(
                                color = accentGold,
                                radius = innerRadius
                            )
                        }
                    }
                }
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = language.flagEmoji,
            fontSize = 22.sp,
            modifier = Modifier.padding(end = 12.dp)
        )

        Text(
            text = language.name,
            style = sfTypography.titleMedium,
            color = if (isSelected) accentGold else colors.textPrimary,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
