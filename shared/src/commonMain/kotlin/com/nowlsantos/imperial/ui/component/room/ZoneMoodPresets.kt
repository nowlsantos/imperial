package com.nowlsantos.imperial.ui.component.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.scene_cinema_subtitle
import com.nowlsantos.imperial.resources.scene_cinema_title
import com.nowlsantos.imperial.resources.scene_daylight_subtitle
import com.nowlsantos.imperial.resources.scene_daylight_title
import com.nowlsantos.imperial.resources.scene_lounge_subtitle
import com.nowlsantos.imperial.resources.scene_lounge_title
import com.nowlsantos.imperial.resources.scene_presets_subtitle
import com.nowlsantos.imperial.resources.scene_presets_title
import com.nowlsantos.imperial.resources.scene_relax_subtitle
import com.nowlsantos.imperial.resources.scene_relax_title
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val PRESET_CARD_CORNER = 8.dp
private val PRESET_CARD_SHAPE = RoundedCornerShape(PRESET_CARD_CORNER)
private val PRESET_CARD_HEIGHT = 70.dp
private val PRESET_BORDER_WIDTH = 1.dp
private val PRESET_ICON_SIZE = 26.dp
private const val PRESET_DEBOUNCE_MS = 300L

private data class MoodPresetOption(
    val key: String,
    val titleRes: StringResource,
    val subtitleRes: StringResource,
    val icon: ImageVector
)

private val MOOD_PRESET_OPTIONS = arrayOf(
    MoodPresetOption("Relax", Res.string.scene_relax_title, Res.string.scene_relax_subtitle, Icons.Default.Bedtime),
    MoodPresetOption("Cinema", Res.string.scene_cinema_title, Res.string.scene_cinema_subtitle, Icons.Default.Movie),
    MoodPresetOption("Daylight", Res.string.scene_daylight_title, Res.string.scene_daylight_subtitle, Icons.Default.WbSunny),
    MoodPresetOption("Lounge", Res.string.scene_lounge_title, Res.string.scene_lounge_subtitle, Icons.Default.Celebration)
)

/**
 * ZONE MOOD PRESETS
 * Interactive preset scene cards (Relax, Cinema, Daylight, Lounge) with icons and detail descriptions.
 */
@Composable
fun ZoneMoodPresets(
    selectedMood: String,
    onMoodSelect: (String) -> Unit
) {
    val colors = ImperialTheme.colors
    val latestOnMoodSelect by rememberUpdatedState(onMoodSelect)
    val selectMood = remember { { key: String -> latestOnMoodSelect(key) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(Res.string.scene_presets_title),
                style = sfTypography.titleMedium,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.scene_presets_subtitle),
                style = sfTypography.labelMedium,
                color = colors.textMuted
            )
        }

        for (mood in MOOD_PRESET_OPTIONS) {
            MoodPresetCard(
                mood = mood,
                isSelected = selectedMood.equals(mood.key, ignoreCase = true),
                onSelect = selectMood
            )
        }
    }
}

@Composable
private fun MoodPresetCard(
    mood: MoodPresetOption,
    isSelected: Boolean,
    onSelect: (String) -> Unit
) {
    val colors = ImperialTheme.colors
    val accentGold = colors.accentGoldBright
    val selectedBg = remember(accentGold) { accentGold.copy(alpha = 0.18f) }
    val bgColor = if (isSelected) selectedBg else colors.pillBackground
    val borderColor = if (isSelected) accentGold else colors.borderSubtle

    val titleText = stringResource(mood.titleRes)
    val subtitleText = stringResource(mood.subtitleRes)
    val onClick = remember(mood.key, onSelect) { { onSelect(mood.key) } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PRESET_CARD_HEIGHT)
            .clip(PRESET_CARD_SHAPE)
            .drawWithCache {
                val cornerPx = PRESET_CARD_CORNER.toPx()
                val fillRadius = CornerRadius(cornerPx)
                val strokePx = PRESET_BORDER_WIDTH.toPx()
                val halfStroke = strokePx * 0.5f
                val borderTopLeft = Offset(halfStroke, halfStroke)
                val borderSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )
                val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                val borderStroke = Stroke(width = strokePx)

                onDrawBehind {
                    drawRoundRect(color = bgColor, cornerRadius = fillRadius)
                    drawRoundRect(
                        color = borderColor,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderRadius,
                        style = borderStroke
                    )
                }
            }
            .debouncedClick(
                debounceTimeMs = PRESET_DEBOUNCE_MS,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = mood.icon,
            contentDescription = titleText,
            tint = if (isSelected) accentGold else colors.textSecondary,
            modifier = Modifier.size(PRESET_ICON_SIZE)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = titleText,
                style = sfTypography.titleSmall,
                color = if (isSelected) accentGold else colors.textPrimary,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
            )
            Text(
                text = subtitleText,
                style = sfTypography.labelMedium,
                color = colors.textMuted,
                maxLines = 1
            )
        }
    }
}
