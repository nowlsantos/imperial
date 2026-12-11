package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.close_label
import com.nowlsantos.imperial.ui.component.widget.RoomControlWidget
import com.nowlsantos.imperial.ui.component.widget.ServiceActionWidget
import com.nowlsantos.imperial.ui.component.widget.SmartText
import com.nowlsantos.imperial.ui.component.widget.resolveServiceActionDisplay
import com.nowlsantos.imperial.ui.theme.BlackPen
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialColors
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.MenuCloseButtonBackground
import com.nowlsantos.imperial.ui.theme.Transparent
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.rememberAsyncPhotoBitmap
import com.nowlsantos.imperial.utils.resolveDrawableByName
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val MAX_SHEET_WIDTH = 560.dp
private const val SHEET_MAX_HEIGHT_RATIO = 0.88f
private const val PHOTO_MAX_DECODE_DIMENSION_PX = 960
private const val DISMISS_DEBOUNCE_MS = 300L

private val SHEET_SHAPE = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
private val DRAG_HANDLE_SHAPE = RoundedCornerShape(2.dp)

private val PHOTO_TOP_SCRIM_BRUSH = Brush.verticalGradient(
    listOf(
        BlackPen.copy(alpha = 0.52f),
        Transparent
    )
)

private val BACKDROP_ENTER = fadeIn(
    tween(
        durationMillis = ConciergeMotion.DETAIL_SHEET_ENTER_MS,
        easing = LinearOutSlowInEasing
    )
)
private val BACKDROP_EXIT = fadeOut(
    tween(
        durationMillis = ConciergeMotion.DETAIL_SHEET_EXIT_MS,
        easing = ConciergeMotion.DetailSheetExitEasing
    )
)
private val SHEET_ENTER = slideInVertically(
    animationSpec = tween(
        durationMillis = ConciergeMotion.DETAIL_SHEET_ENTER_MS,
        easing = ConciergeMotion.DetailSheetEnterEasing
    )
) { fullHeight -> fullHeight }
private val SHEET_EXIT = slideOutVertically(
    animationSpec = tween(
        durationMillis = ConciergeMotion.DETAIL_SHEET_EXIT_MS,
        easing = ConciergeMotion.DetailSheetExitEasing
    )
) { fullHeight -> fullHeight }

private class LastDetailNodeHolder(
    var lastNonNullNode: DocumentNode? = null,
    var lastDismissMs: Long = 0L
)

private class DetailSheetScrollTracker(
    var lastHandledScrollId: Long?,
    var lastCanDown: Boolean? = null,
    var lastCanUp: Boolean? = null
)

private data class DetailHeaderAsset(
    val exactPhotoDrawable: DrawableResource?,
    val fallbackIconDrawable: DrawableResource?
) {
    val hasExactPhoto: Boolean get() = exactPhotoDrawable != null
}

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
    onDismiss: () -> Unit
) {
    val holder = remember { LastDetailNodeHolder() }
    if (node != null) {
        holder.lastNonNullNode = node
    }
    val isVisible = node != null
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val debouncedDismiss = remember(holder) {
        {
            val now = currentTimeMillis()
            if (now - holder.lastDismissMs >= DISMISS_DEBOUNCE_MS) {
                holder.lastDismissMs = now
                latestOnDismiss()
            }
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = EnterTransition.None,
        exit = ExitTransition.None
    ) {
        val activeNode = holder.lastNonNullNode ?: return@AnimatedVisibility
        DetailBottomSheetContent(
            activeNode = activeNode,
            isVisible = isVisible,
            actionParams = actionParams,
            roomStates = roomStates,
            mediaState = mediaState,
            navStack = navStack,
            scrollEvent = scrollEvent,
            onScrollStatusChanged = onScrollStatusChanged,
            onDismiss = debouncedDismiss
        )
    }
}

@Composable
private fun AnimatedVisibilityScope.DetailBottomSheetContent(
    activeNode: DocumentNode,
    isVisible: Boolean,
    actionParams: Map<String, String>?,
    roomStates: Map<String, String>,
    mediaState: Map<String, String>,
    navStack: List<DocumentNode>,
    scrollEvent: ScrollEvent?,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ImperialTheme.colors
    val scrollState = key(activeNode.name) { rememberScrollState() }
    val scrollTracker = remember { DetailSheetScrollTracker(lastHandledScrollId = scrollEvent?.id) }

    val canScrollDown by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
    val canScrollUp by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }

    SideEffect {
        if (scrollTracker.lastCanDown != canScrollDown || scrollTracker.lastCanUp != canScrollUp) {
            scrollTracker.lastCanDown = canScrollDown
            scrollTracker.lastCanUp = canScrollUp
            onScrollStatusChanged(canScrollDown, canScrollUp)
        }
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == scrollTracker.lastHandledScrollId) return@LaunchedEffect
            scrollTracker.lastHandledScrollId = scrollEvent.id
            if (scrollState.maxValue <= 0) return@LaunchedEffect

            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (scrollEvent.direction) {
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

    val headerAsset = remember(activeNode.imageAsset) {
        val exactPhoto = resolveExactPhotoDrawable(activeNode.imageAsset)
        val fallbackIcon = if (exactPhoto == null && !activeNode.imageAsset.isNullOrBlank()) {
            resolveDrawableByName(activeNode.imageAsset)
        } else {
            null
        }
        DetailHeaderAsset(
            exactPhotoDrawable = exactPhoto,
            fallbackIconDrawable = fallbackIcon
        )
    }

    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetConsumerInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .animateEnterExit(enter = BACKDROP_ENTER, exit = BACKDROP_EXIT)
                .background(colors.scrimBackdrop)
                .clickable(
                    enabled = isVisible,
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = onDismiss
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = MAX_SHEET_WIDTH)
                .layout { measurable, constraints ->
                    val maxSheetPx = (constraints.maxHeight * SHEET_MAX_HEIGHT_RATIO).roundToInt()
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
                .animateEnterExit(enter = SHEET_ENTER, exit = SHEET_EXIT)
                .clip(SHEET_SHAPE)
                .background(colors.sheetBackground)
                .clickable(
                    interactionSource = sheetConsumerInteraction,
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(bottom = 24.dp)
            ) {
                DetailHeroSection(
                    activeNode = activeNode,
                    headerAsset = headerAsset,
                    actionParams = actionParams,
                    roomStates = roomStates,
                    mediaState = mediaState,
                    navStack = navStack,
                    colors = colors
                )

                Spacer(modifier = Modifier.height(20.dp))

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

            DetailTopOverlayBar(
                hasPhotoHeader = headerAsset.hasExactPhoto,
                isVisible = isVisible,
                colors = colors,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun DetailHeroSection(
    activeNode: DocumentNode,
    headerAsset: DetailHeaderAsset,
    actionParams: Map<String, String>?,
    roomStates: Map<String, String>,
    mediaState: Map<String, String>,
    navStack: List<DocumentNode>,
    colors: ImperialColors
) {
    val exactPhoto = headerAsset.exactPhotoDrawable
    val fallbackIcon = headerAsset.fallbackIconDrawable

    when {
        exactPhoto != null -> {
            val decodedPhoto = rememberAsyncPhotoBitmap(
                resource = exactPhoto,
                maxDimensionPx = PHOTO_MAX_DECODE_DIMENSION_PX
            )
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
        }

        fallbackIcon != null -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(162.dp)
                    .background(colors.cardSurface),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(fallbackIcon),
                    contentDescription = activeNode.name,
                    contentScale = ContentScale.Fit,
                    colorFilter = iconColorFilter(fallbackIcon, colors),
                    modifier = Modifier.size(72.dp)
                )
            }
        }

        else -> {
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
                            type = category,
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
        }
    }
}

@Composable
private fun BoxScope.DetailTopOverlayBar(
    hasPhotoHeader: Boolean,
    isVisible: Boolean,
    colors: ImperialColors,
    onDismiss: () -> Unit
) {
    val overlayModifier = Modifier
        .fillMaxWidth()
        .height(72.dp)
        .align(Alignment.TopCenter)
        .let { base ->
            if (hasPhotoHeader) base.background(PHOTO_TOP_SCRIM_BRUSH) else base
        }

    val handleColor = if (hasPhotoHeader) {
        WhitePen.copy(alpha = 0.65f)
    } else {
        colors.textPrimary.copy(alpha = 0.25f)
    }
    val closeBgColor = if (hasPhotoHeader) {
        MenuCloseButtonBackground.copy(alpha = 0.85f)
    } else {
        colors.closeButtonBackground
    }
    val closeBorderColor = if (hasPhotoHeader) {
        WhitePen.copy(alpha = 0.25f)
    } else {
        colors.borderSubtle
    }
    val closeIconTint = if (hasPhotoHeader) WhitePen else colors.textPrimary

    Box(modifier = overlayModifier) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(width = 38.dp, height = 4.dp)
                .background(handleColor, DRAG_HANDLE_SHAPE)
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(closeBgColor)
                .border(0.5.dp, closeBorderColor, CircleShape)
                .clickable(
                    enabled = isVisible,
                    role = Role.Button,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(Res.string.close_label),
                tint = closeIconTint,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
