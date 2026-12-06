package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.getCardImageResource
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable
import com.nowlsantos.common.DocumentNode

/**
 * CHOICE LIST CARD COMPONENT
 * The global luxury standard for all choice-list card interactions in Imperial.
 * Refactored to Surface for built-in Material touch ripples and clean declarative code.
 */
@Composable
fun ChoiceListCard(
    node: DocumentNode,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .debouncedClick(debounceTimeMs = 250L, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Retrieve image resource ID dynamically from node.imageAsset, node.iconName, or node.name
            val exactPhoto = resolveExactPhotoDrawable(node.imageAsset)
            val imageResId = exactPhoto ?: getCardImageResource(node)

            Image(
                painter = painterResource(imageResId),
                contentDescription = node.name,
                contentScale = ContentScale.Crop,
                colorFilter = if (exactPhoto == null) iconColorFilter(imageResId, colors) else null,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(colors.photoOverlayScrim),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = node.name,
                    style = sfTypography.titleLarge,
                    color = colors.photoOverlayText,
                    textAlign = TextAlign.Center,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}
