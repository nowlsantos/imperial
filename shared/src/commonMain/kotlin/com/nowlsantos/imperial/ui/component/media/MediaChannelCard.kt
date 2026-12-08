package com.nowlsantos.imperial.ui.component.media

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.utils.getMediaDrawable
import org.jetbrains.compose.resources.painterResource

@Composable
fun MediaChannelCard(
    node: DocumentNode,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = ImperialTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (isSelected && colors.isDark) {
            colors.accentGold.copy(alpha = 0.18f)
        } else {
            colors.mediaArtworkBacking
        },
        animationSpec = ConciergeMotion.smoothTween(),
        label = "channelCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accentGoldBright else colors.borderSubtle,
        animationSpec = ConciergeMotion.smoothTween(),
        label = "channelCardBorderColor"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 0.5.dp,
        animationSpec = ConciergeMotion.smoothTween(),
        label = "channelCardBorderWidth"
    )

    val cardShape = remember { RoundedCornerShape(4.dp) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.55f)
            .clip(cardShape)
            .debouncedClick(debounceTimeMs = 250L, onClick = onClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(width = borderWidth, color = borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            val drawableRes = getMediaDrawable(node.imageAsset, node.name)
            Image(
                painter = painterResource(drawableRes),
                contentDescription = node.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}
