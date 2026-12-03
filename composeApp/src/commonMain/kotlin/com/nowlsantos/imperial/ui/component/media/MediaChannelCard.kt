package com.nowlsantos.imperial.ui.component.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.GoldPen
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.getMediaDrawable
import com.nowlsantos.common.DocumentNode

@Composable
fun MediaChannelCard(
    node: DocumentNode,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxSize()
            .debouncedClick(debounceTimeMs = 250L, onClick = onClick),
        //.debouncedClick(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) GoldPen.copy(alpha = 0.2f) else WhitePen.copy(alpha = 0.1f)
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) GoldPen else GoldPen.copy(alpha = 0.25f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val drawableRes = getMediaDrawable(node.imageAsset, node.name)
            Image(
                painter = painterResource(drawableRes),
                contentDescription = node.name,
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = node.name,
                style = sfTypography.titleSmall,
                color = if (isSelected) GoldPen else WhitePen,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}