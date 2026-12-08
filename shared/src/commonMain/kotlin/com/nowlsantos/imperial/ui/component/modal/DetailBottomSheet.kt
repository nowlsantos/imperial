package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.close_label
import com.nowlsantos.imperial.ui.component.widget.RoomControlWidget
import com.nowlsantos.imperial.ui.component.widget.ServiceActionWidget
import com.nowlsantos.imperial.ui.component.widget.SmartText
import com.nowlsantos.imperial.ui.component.widget.resolveServiceActionDisplay
import com.nowlsantos.imperial.ui.theme.BlackPen
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.MenuCloseButtonBackground
import com.nowlsantos.imperial.ui.theme.Transparent
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.rememberAsyncPhotoBitmap
import com.nowlsantos.imperial.utils.resolveDrawableByName
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * DETAIL BOTTOM SHEET
 * Presents leaf DETAIL_VIEW nodes inside a smooth portrait modal bottom sheet
 * over the parent list/category screen.
 */
@Composable
fun DetailBottomSheet(
    node: DocumentNode?,
    actionParams: Map<String, String>? = null,
    roomStates: Map<String, String> = emptyMap(),
    mediaState: Map<String, String> = emptyMap(),
    navStack: List<DocumentNode> = emptyList(),
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    var renderedNode by remember { mutableStateOf(node) }
    if (node != null) {
        renderedNode = node
    }
    val isVisible = node != null

    AnimatedVisibility(
        visible = isVisible,
        enter = EnterTransition.None,
        exit = ExitTransition.None
    ) {
        val activeNode = renderedNode ?: return@AnimatedVisibility
        val colors = ImperialTheme.colors
        val scrollState = key(activeNode.name) { rememberScrollState() }

        LaunchedEffect(activeNode.name) {
            scrollState.scrollTo(0)
        }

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

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .animateEnterExit(
                        enter = fadeIn(
                            tween(
                                durationMillis = ConciergeMotion.DETAIL_SHEET_ENTER_MS,
                                easing = LinearOutSlowInEasing
                            )
                        ),
                        exit = fadeOut(
                            tween(
                                durationMillis = ConciergeMotion.DETAIL_SHEET_EXIT_MS,
                                easing = ConciergeMotion.DetailSheetExitEasing
                            )
                        )
                    )
                    .background(colors.scrimBackdrop)
                    .clickable(
                        enabled = isVisible,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .layout { measurable, constraints ->
                        val maxSheetPx = (constraints.maxHeight * 0.88f).roundToInt()
                        val placeable = measurable.measure(
                            constraints.copy(
                                minHeight = 0,
                                maxHeight = maxSheetPx.coerceAtMost(constraints.maxHeight)
                            )
                        )
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .animateEnterExit(
                        enter = slideInVertically(
                            animationSpec = tween(
                                durationMillis = ConciergeMotion.DETAIL_SHEET_ENTER_MS,
                                easing = ConciergeMotion.DetailSheetEnterEasing
                            )
                        ) { fullHeight -> fullHeight },
                        exit = slideOutVertically(
                            animationSpec = tween(
                                durationMillis = ConciergeMotion.DETAIL_SHEET_EXIT_MS,
                                easing = ConciergeMotion.DetailSheetExitEasing
                            )
                        ) { fullHeight -> fullHeight }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = colors.sheetBackground
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    val photoDrawable = remember(activeNode.imageAsset) {
                        resolveExactPhotoDrawable(activeNode.imageAsset)
                    }

                    // Scrollable Hero (bleeding top, left, right) + Title & Body Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(bottom = 24.dp)
                    ) {
                        if (photoDrawable != null) {
                            val decodedPhoto = rememberAsyncPhotoBitmap(photoDrawable, maxDimensionPx = 960)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.40f)
                                    .background(colors.cardSurface)
                            ) {
                                if (decodedPhoto != null) {
                                    Image(
                                        bitmap = decodedPhoto,
                                        contentDescription = activeNode.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        } else if (!activeNode.imageAsset.isNullOrBlank()) {
                            val fallbackRes = resolveDrawableByName(activeNode.imageAsset)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(162.dp)
                                    .background(colors.cardSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(fallbackRes),
                                    contentDescription = activeNode.name,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = iconColorFilter(fallbackRes, colors),
                                    modifier = Modifier.size(72.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        } else {
                            val parentNode = navStack.getOrNull(navStack.size - 2) ?: activeNode
                            val resolvedIcon = activeNode.iconName ?: parentNode.iconName
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 48.dp)
                                    .height(180.dp)
                            ) {
                                when (resolvedIcon) {
                                    "controls" -> {
                                        val category = parentNode.name.uppercase()
                                        val geminiValue = roomStates["$category-All"]
                                        RoomControlWidget(
                                            type = actionParams?.get("type") ?: category,
                                            value = geminiValue ?: actionParams?.get("value") ?: activeNode.name
                                        )
                                    }
                                    "media" -> {
                                        val category = parentNode.name.uppercase()
                                        val currentPlay = mediaState[category] ?: activeNode.name
                                        RoomControlWidget(
                                            type = category.uppercase(),
                                            value = currentPlay
                                        )
                                    }
                                    else -> {
                                        val (resolvedSubtitle, resolvedStatus) = resolveServiceActionDisplay(
                                            actionParams = actionParams,
                                            fallbackSubtitle = parentNode.name
                                        )
                                        ServiceActionWidget(
                                            title = activeNode.name,
                                            subtitle = resolvedSubtitle,
                                            status = resolvedStatus,
                                            iconType = "SERVICE"
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Text(
                                text = activeNode.name,
                                style = sfTypography.titleMedium,
                                color = colors.accentGoldBright,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.5.sp
                            )

                            if (activeNode.content.isNotBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                SmartText(
                                    text = activeNode.content,
                                    color = colors.textPrimary.copy(alpha = 0.88f),
                                    bodyStyle = sfTypography.bodyLarge,
                                    listStyle = sfTypography.labelSmall
                                )
                            }
                        }
                    }

                    // Top scrim + overlaid drag handle and Close button
                    val topOverlayBg = if (photoDrawable != null) {
                        Brush.verticalGradient(
                            listOf(
                                BlackPen.copy(alpha = 0.52f),
                                Transparent
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Transparent, Transparent))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .align(Alignment.TopCenter)
                            .background(topOverlayBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .size(width = 38.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (photoDrawable != null) WhitePen.copy(alpha = 0.65f)
                                    else colors.textPrimary.copy(alpha = 0.25f)
                                )
                        )

                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 14.dp)
                                .size(48.dp),
                            shape = CircleShape,
                            color = if (photoDrawable != null) MenuCloseButtonBackground.copy(alpha = 0.85f)
                            else colors.closeButtonBackground,
                            border = BorderStroke(
                                0.5.dp,
                                if (photoDrawable != null) WhitePen.copy(alpha = 0.25f)
                                else colors.borderSubtle
                            ),
                            enabled = isVisible,
                            onClick = onDismiss
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(Res.string.close_label),
                                    tint = if (photoDrawable != null) WhitePen else colors.textPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
