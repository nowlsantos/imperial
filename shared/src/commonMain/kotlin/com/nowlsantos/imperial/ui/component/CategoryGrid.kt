package com.nowlsantos.imperial.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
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

private val BANNER_CORNER_RADIUS = 8.dp
private val BANNER_SHAPE = RoundedCornerShape(BANNER_CORNER_RADIUS)
private val BANNER_LIST_PADDING = PaddingValues(top = 12.dp, bottom = 24.dp)
private val BANNER_FALLBACK_ICON_SIZE = 56.dp
private val BANNER_BORDER_DARK = 0.5.dp
private val BANNER_BORDER_LIGHT = 0.8.dp
private const val BANNER_ASPECT_RATIO = 2.60f
private const val VOICE_SCROLL_STEP = 2

private const val CONTENT_TYPE_PHOTO_BANNER = "photo_banner"
private const val CONTENT_TYPE_ICON_BANNER = "icon_banner"

private class CategoryGridTracker(
    var lastNodes: List<DocumentNode>,
    var lastHandledScrollId: Long?
) {
    var lastLoggedTitle: String? = null
    var lastLoggedNodes: List<DocumentNode>? = null
    var lastCanScrollDown: Boolean? = null
    var lastCanScrollUp: Boolean? = null
}

@Composable
fun CategoryGrid(
    title: String,
    nodes: List<DocumentNode>,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onNodeClick: (DocumentNode) -> Unit,
) {
    val tracker = remember(title) {
        CategoryGridTracker(
            lastNodes = nodes,
            lastHandledScrollId = scrollEvent?.id
        )
    }

    SideEffect {
        if (tracker.lastLoggedTitle != title || tracker.lastLoggedNodes !== nodes) {
            tracker.lastLoggedTitle = title
            tracker.lastLoggedNodes = nodes
            Logger.d("CategoryGrid '$title' rendering ${nodes.size} nodes", "CATEGORY_GRID")
        }
    }

    val listState = key(title) { rememberLazyListState() }

    LaunchedEffect(title, nodes) {
        if (tracker.lastNodes !== nodes) {
            tracker.lastNodes = nodes
            listState.scrollToItem(0)
        }
    }

    val canScrollDown by remember(listState) { derivedStateOf { listState.canScrollForward } }
    val canScrollUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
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
            val maxIndex = (nodes.size - 1).coerceAtLeast(0)
            when (scrollEvent.direction) {
                "DOWN" -> {
                    val targetIndex = (listState.firstVisibleItemIndex + VOICE_SCROLL_STEP).coerceAtMost(maxIndex)
                    listState.animateScrollToItem(targetIndex)
                }
                "UP" -> {
                    val targetIndex = (listState.firstVisibleItemIndex - VOICE_SCROLL_STEP).coerceAtLeast(0)
                    listState.animateScrollToItem(targetIndex)
                }
                "TOP" -> listState.animateScrollToItem(0)
                "BOTTOM" -> listState.animateScrollToItem(maxIndex)
            }
        }
    }

    val latestOnNodeClick by rememberUpdatedState(onNodeClick)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = BANNER_LIST_PADDING,
    ) {
        itemsIndexed(
            items = nodes,
            key = { index, node -> "${node.name}_$index" },
            contentType = { _, node ->
                if (resolveExactPhotoDrawable(node.imageAsset) != null) {
                    CONTENT_TYPE_PHOTO_BANNER
                } else {
                    CONTENT_TYPE_ICON_BANNER
                }
            }
        ) { _, node ->
            val onClick = remember(node) { { latestOnNodeClick(node) } }
            CategoryBannerCard(
                node = node,
                onClick = onClick,
            )
        }
    }
}

@Composable
fun CategoryBannerCard(
    node: DocumentNode,
    onClick: () -> Unit,
) {
    val colors = ImperialTheme.colors
    val cardSurfaceColor = colors.cardSurface
    val borderColor = colors.borderSubtle
    val borderWidth = if (colors.isDark) BANNER_BORDER_DARK else BANNER_BORDER_LIGHT
    val scrimColor = colors.photoOverlayScrim

    val bannerPhoto = remember(node.imageAsset) { resolveExactPhotoDrawable(node.imageAsset) }
    val displayTitle = remember(node.name) { node.name.uppercase() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(BANNER_ASPECT_RATIO)
            .clip(BANNER_SHAPE)
            .drawWithCache {
                val cornerPx = BANNER_CORNER_RADIUS.toPx()
                val fillRadius = CornerRadius(cornerPx)
                val strokePx = borderWidth.toPx()
                val halfStroke = strokePx * 0.5f
                val borderTopLeft = Offset(halfStroke, halfStroke)
                val borderSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )
                val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                val borderStroke = Stroke(width = strokePx)

                onDrawWithContent {
                    drawRoundRect(color = cardSurfaceColor, cornerRadius = fillRadius)
                    drawContent()
                    drawRoundRect(
                        color = borderColor,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderRadius,
                        style = borderStroke
                    )
                }
            }
            .debouncedClick(debounceTimeMs = 200L, onClick = onClick)
    ) {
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
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val scrimBrush = Brush.verticalGradient(
                            0.35f to Transparent,
                            1.0f to scrimColor,
                            startY = 0f,
                            endY = size.height
                        )
                        onDrawBehind {
                            drawRect(brush = scrimBrush)
                        }
                    }
            )
        } else {
            val fallbackIcon = getCardImageResource(node)
            Image(
                painter = painterResource(fallbackIcon),
                contentDescription = node.name,
                contentScale = ContentScale.Fit,
                colorFilter = iconColorFilter(fallbackIcon, colors),
                modifier = Modifier
                    .size(BANNER_FALLBACK_ICON_SIZE)
                    .align(Alignment.Center)
                    .padding(bottom = 18.dp)
            )
        }

        Text(
            text = displayTitle,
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
