package com.nowlsantos.imperial.ui.component.room

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private data class MoodPresetOption(
    val key: String,
    val titleRes: StringResource,
    val subtitleRes: StringResource,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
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
    val moods = listOf(
        MoodPresetOption("Relax", Res.string.scene_relax_title, Res.string.scene_relax_subtitle, Icons.Default.Bedtime),
        MoodPresetOption("Cinema", Res.string.scene_cinema_title, Res.string.scene_cinema_subtitle, Icons.Default.Movie),
        MoodPresetOption("Daylight", Res.string.scene_daylight_title, Res.string.scene_daylight_subtitle, Icons.Default.WbSunny),
        MoodPresetOption("Lounge", Res.string.scene_lounge_title, Res.string.scene_lounge_subtitle, Icons.Default.Celebration)
    )

    val colors = ImperialTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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

        moods.forEach { mood ->
            val isSelected = selectedMood.equals(mood.key, ignoreCase = true)
            val titleText = stringResource(mood.titleRes)
            val subtitleText = stringResource(mood.subtitleRes)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) colors.accentGoldBright.copy(alpha = 0.18f) else colors.pillBackground,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) colors.accentGoldBright else colors.borderSubtle
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .debouncedClick(debounceTimeMs = 300L) { onMoodSelect(mood.key) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = mood.icon,
                        contentDescription = titleText,
                        tint = if (isSelected) colors.accentGoldBright else colors.textSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = titleText,
                            style = sfTypography.titleSmall,
                            color = if (isSelected) colors.accentGoldBright else colors.textPrimary,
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
        }
    }
}
