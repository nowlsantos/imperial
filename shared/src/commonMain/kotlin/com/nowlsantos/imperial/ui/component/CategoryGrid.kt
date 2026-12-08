package com.nowlsantos.imperial.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.ui.component.widget.debouncedClick
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.Transparent
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.imperial.utils.getCardImageResource
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.rememberAsyncPhotoBitmap
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable
import org.jetbrains.compose.resources.painterResource

@Composable
fun CategoryGrid(
    title: String,
    nodes: List<DocumentNode>,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onNodeClick: (DocumentNode) -> Unit,
) {
    Logger.d("CategoryGrid '$title' rendering ${nodes.size} nodes", "CATEGORY_GRID")
    val listState = key(title) { rememberLazyListState() }

    LaunchedEffect(title, nodes) {
        listState.scrollToItem(0)
    }

    val canScrollDown by remember(listState) { derivedStateOf { listState.canScrollForward } }
    val canScrollUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            when (event.direction) {
                "DOWN" -> {
                    val currentIndex = listState.firstVisibleItemIndex
                    val targetIndex = (currentIndex + 2).coerceAtMost((nodes.size - 1).coerceAtLeast(0))
                    listState.animateScrollToItem(targetIndex)
                }
                "UP" -> {
                    val currentIndex = listState.firstVisibleItemIndex
                    val targetIndex = (currentIndex - 2).coerceAtLeast(0)
                    listState.animateScrollToItem(targetIndex)
                }
                "TOP" -> listState.animateScrollToItem(0)
                "BOTTOM" -> listState.animateScrollToItem((nodes.size - 1).coerceAtLeast(0))
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        ) {
            itemsIndexed(nodes, key = { index, node -> "${node.name}_$index" }) { _, node ->
                CategoryBannerCard(
                    node = node,
                    onClick = { onNodeClick(node) },
                )
            }
        }
    }
}

@Composable
fun CategoryBannerCard(
    node: DocumentNode,
    onClick: () -> Unit,
) {
    val colors = ImperialTheme.colors
    val cardShape = remember { RoundedCornerShape(8.dp) }
    val bannerPhoto = remember(node.imageAsset) { resolveExactPhotoDrawable(node.imageAsset) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2.60f)
            .clip(cardShape)
            .debouncedClick(debounceTimeMs = 200L, onClick = onClick),
        shape = cardShape,
        color = colors.cardSurface,
        border = BorderStroke(if (colors.isDark) 0.5.dp else 0.8.dp, colors.borderSubtle)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bannerPhoto != null) {
                val decodedPhoto = rememberAsyncPhotoBitmap(bannerPhoto, maxDimensionPx = 720)
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = node.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.35f to Transparent,
                                1.0f to colors.photoOverlayScrim
                            )
                        )
                )
            } else {
                val fallbackIcon = getCardImageResource(node)
                Image(
                    painter = painterResource(fallbackIcon),
                    contentDescription = node.name,
                    contentScale = ContentScale.Fit,
                    colorFilter = iconColorFilter(fallbackIcon, colors),
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.Center)
                        .padding(bottom = 18.dp)
                )
            }

            Text(
                text = node.name.uppercase(),
                style = sfTypography.titleMedium,
                color = if (bannerPhoto != null) colors.photoOverlayText else colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}
