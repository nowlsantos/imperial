package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.getMediaDrawable
import com.nowlsantos.imperial.utils.iconColorFilter
import org.jetbrains.compose.resources.painterResource

private val ZONE_ICON_SIZE = 35.dp
private const val ZONE_CLICK_DEBOUNCE_MS = 200L

@Composable
fun ZoneItem(
    id: String,
    label: String,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    val drawableRes = getMediaDrawable(id)
    val colorFilter = remember(drawableRes, colors) { iconColorFilter(drawableRes, colors) }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .debouncedClick(
                debounceTimeMs = ZONE_CLICK_DEBOUNCE_MS,
                role = Role.Button,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = label,
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
            modifier = Modifier.size(ZONE_ICON_SIZE)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = label,
            style = sfTypography.titleSmall,
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}
