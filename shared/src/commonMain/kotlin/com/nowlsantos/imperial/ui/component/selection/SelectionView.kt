package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.domain.order.CalculatedOrderSummary
import com.nowlsantos.imperial.domain.order.GroupTitleKind
import com.nowlsantos.imperial.domain.order.OrderLineItem
import com.nowlsantos.imperial.domain.order.SelectionGroupState
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.platform.formatDecimal2
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.presentation.SelectionGroupFocusEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.apply_settings
import com.nowlsantos.imperial.resources.complete_selection
import com.nowlsantos.imperial.resources.currency_price_format
import com.nowlsantos.imperial.resources.order_item_quantity_format
import com.nowlsantos.imperial.resources.play_now
import com.nowlsantos.imperial.resources.proceed
import com.nowlsantos.imperial.resources.review_order
import com.nowlsantos.imperial.resources.selection_additional_items
import com.nowlsantos.imperial.resources.selection_addons
import com.nowlsantos.imperial.resources.selection_customize_selection
import com.nowlsantos.imperial.resources.selection_default_title
import com.nowlsantos.imperial.resources.selection_included
import com.nowlsantos.imperial.resources.selection_many_items_selected_format
import com.nowlsantos.imperial.resources.selection_many_required_left_format
import com.nowlsantos.imperial.resources.selection_no_total_dash
import com.nowlsantos.imperial.resources.selection_one_item_selected
import com.nowlsantos.imperial.resources.selection_one_required_left
import com.nowlsantos.imperial.resources.selection_ready_to_proceed
import com.nowlsantos.imperial.resources.selection_select_at_least_one
import com.nowlsantos.imperial.resources.selection_set_package_format
import com.nowlsantos.imperial.resources.selection_summary_more_format
import com.nowlsantos.imperial.resources.services_icon
import com.nowlsantos.imperial.ui.component.widget.SmartText
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialColors
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.rememberAsyncPhotoBitmap
import com.nowlsantos.imperial.utils.resolveCardImageResource
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val EXPANDED_LAYOUT_MIN_WIDTH = 600.dp
private val OUTER_HORIZONTAL_PADDING = 32.dp
private const val HERO_MAX_DECODE_DIMENSION_PX = 800
private const val ORDER_SUBMIT_DEBOUNCE_MS = 350L

private val HERO_SHAPE = RoundedCornerShape(16.dp)
private val PACKAGE_BADGE_SHAPE = RoundedCornerShape(8.dp)
private val ORDER_BUTTON_SHAPE = RoundedCornerShape(12.dp)

private const val CONTENT_TYPE_HERO = "hero"
private const val CONTENT_TYPE_HEADER = "header"

private data class HeroVisualSpec(
    val drawable: DrawableResource,
    val isFallbackIcon: Boolean,
    val hasHeroVisual: Boolean
)

private class SelectionEventTracker(
    var lastHandledScrollId: Long?,
    var lastFocusedEventId: Long? = null,
    var lastLoggedNode: DocumentNode? = null,
    var lastCanDown: Boolean? = null,
    var lastCanUp: Boolean? = null,
    var lastOrderClickMs: Long = 0L
)

@Composable
fun SelectionView(
    node: DocumentNode,
    currentSelections: Map<String, String>,
    onSelectionChange: (String, String) -> Unit,
    onOrderClick: () -> Unit,
    department: String = "Dining",
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    expandedGroupIndices: Set<Int>? = null,
    focusedGroupEvent: SelectionGroupFocusEvent? = null,
    onToggleGroupExpand: ((Int) -> Unit)? = null
) {
    val tracker = remember { SelectionEventTracker(lastHandledScrollId = scrollEvent?.id) }
    val calculated = remember(node, currentSelections) {
        SelectionOrderCalculator.calculateOrderSummary(node, currentSelections)
    }
    val hasRequiredGroups = remember(calculated) {
        calculated.groupStates.any { it.isRequired }
    }
    val lazyListState = key(node.name) { rememberLazyListState() }

    val isCollapsible = calculated.groupStates.size > 2
    val defaultExpandedIndices = remember(calculated, isCollapsible) {
        if (isCollapsible) {
            SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
        } else {
            emptySet()
        }
    }
    var localExpandedIndices by remember(node.name) { mutableStateOf<Set<Int>?>(null) }
    val resolvedExpandedIndices = if (!isCollapsible) {
        emptySet()
    } else {
        expandedGroupIndices ?: localExpandedIndices ?: defaultExpandedIndices
    }

    val latestDefaultExpanded by rememberUpdatedState(defaultExpandedIndices)
    val latestOnToggleGroupExpand by rememberUpdatedState(onToggleGroupExpand)
    val handleToggleGroup = remember(node.name) {
        { groupIndex: Int ->
            val externalHandler = latestOnToggleGroupExpand
            if (externalHandler != null) {
                externalHandler(groupIndex)
            } else {
                val base = localExpandedIndices ?: latestDefaultExpanded
                localExpandedIndices = if (groupIndex in base) {
                    base - groupIndex
                } else {
                    base + groupIndex
                }
            }
        }
    }

    val latestOnOrderClick by rememberUpdatedState(onOrderClick)
    val debouncedOrderClick = remember(tracker) {
        {
            val now = currentTimeMillis()
            if (now - tracker.lastOrderClickMs >= ORDER_SUBMIT_DEBOUNCE_MS) {
                tracker.lastOrderClickMs = now
                latestOnOrderClick()
            }
        }
    }

    val canScrollDown by remember(lazyListState) { derivedStateOf { lazyListState.canScrollForward } }
    val canScrollUp by remember(lazyListState) { derivedStateOf { lazyListState.canScrollBackward } }

    SideEffect {
        if (tracker.lastLoggedNode !== node) {
            tracker.lastLoggedNode = node
            Logger.d(
                "SelectionView rendering node: '${node.name}' with ${node.children.size} groups",
                "SELECTION_VIEW"
            )
        }
        if (tracker.lastCanDown != canScrollDown || tracker.lastCanUp != canScrollUp) {
            tracker.lastCanDown = canScrollDown
            tracker.lastCanUp = canScrollUp
            onScrollStatusChanged(canScrollDown, canScrollUp)
        }
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == tracker.lastHandledScrollId) return@LaunchedEffect
            tracker.lastHandledScrollId = scrollEvent.id
            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (scrollEvent.direction) {
                "DOWN" -> lazyListState.animateScrollBy(500f, animationSpec = scrollSpec)
                "UP" -> lazyListState.animateScrollBy(-500f, animationSpec = scrollSpec)
                "TOP" -> lazyListState.animateScrollToItem(0)
                "BOTTOM" -> {
                    val lastIndex = (lazyListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    lazyListState.animateScrollToItem(lastIndex)
                }
            }
        }
    }

    val buttonText = when {
        department.contains("Dining", ignoreCase = true) -> stringResource(Res.string.review_order)
        department.contains("Media", ignoreCase = true) || department.equals("TV", ignoreCase = true) ->
            stringResource(Res.string.play_now)
        department.contains("Controls", ignoreCase = true) -> stringResource(Res.string.apply_settings)
        else -> stringResource(Res.string.proceed)
    }

    val heroSpec = remember(node.iconName, node.imageAsset, node.name) {
        val exactPhoto = resolveExactPhotoDrawable(node.imageAsset)
        val resolvedDrawable = exactPhoto ?: resolveCardImageResource(node)
        HeroVisualSpec(
            drawable = resolvedDrawable,
            isFallbackIcon = exactPhoto == null,
            hasHeroVisual = resolvedDrawable != Res.drawable.services_icon
        )
    }

    val showBottomDock = node.children.isNotEmpty() || node.displayType == "ACTION"
    val colors = ImperialTheme.colors
    val windowWidthPx = LocalWindowInfo.current.containerSize.width
    val isExpandedWidth = windowWidthPx > 0 &&
        with(LocalDensity.current) {
            (windowWidthPx.toDp() - OUTER_HORIZONTAL_PADDING) >= EXPANDED_LAYOUT_MIN_WIDTH
        }

    if (focusedGroupEvent != null) {
        val showHeroInList = !isExpandedWidth && heroSpec.hasHeroVisual
        LaunchedEffect(focusedGroupEvent.id) {
            if (focusedGroupEvent.id == tracker.lastFocusedEventId) return@LaunchedEffect
            tracker.lastFocusedEventId = focusedGroupEvent.id
            val headerCount = if (showHeroInList) 2 else 1
            val maxIndex = (headerCount + calculated.groupStates.size - 1).coerceAtLeast(0)
            val targetItemIndex = (headerCount + focusedGroupEvent.groupIndex).coerceIn(0, maxIndex)
            lazyListState.animateScrollToItem(targetItemIndex)
        }
    }

    if (isExpandedWidth) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
            ) {
                SelectionGroupsLazyList(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    node = node,
                    calculated = calculated,
                    colors = colors,
                    lazyListState = lazyListState,
                    showHeroInList = false,
                    heroSpec = heroSpec,
                    isCollapsible = isCollapsible,
                    expandedGroupIndices = resolvedExpandedIndices,
                    onToggleGroupExpand = handleToggleGroup,
                    onSelectionChange = onSelectionChange
                )

                if (showBottomDock) {
                    SelectionBottomActionDock(
                        calculated = calculated,
                        hasRequiredGroups = hasRequiredGroups,
                        buttonText = buttonText,
                        colors = colors,
                        onOrderClick = debouncedOrderClick
                    )
                }
            }

            if (heroSpec.hasHeroVisual) {
                SelectionHeroVisual(
                    drawable = heroSpec.drawable,
                    contentDescription = node.name,
                    isFallbackIcon = heroSpec.isFallbackIcon,
                    colors = colors,
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                )
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            SelectionGroupsLazyList(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                node = node,
                calculated = calculated,
                colors = colors,
                lazyListState = lazyListState,
                showHeroInList = heroSpec.hasHeroVisual,
                heroSpec = heroSpec,
                isCollapsible = isCollapsible,
                expandedGroupIndices = resolvedExpandedIndices,
                onToggleGroupExpand = handleToggleGroup,
                onSelectionChange = onSelectionChange
            )

            if (showBottomDock) {
                SelectionBottomActionDock(
                    calculated = calculated,
                    hasRequiredGroups = hasRequiredGroups,
                    buttonText = buttonText,
                    colors = colors,
                    onOrderClick = debouncedOrderClick
                )
            }
        }
    }
}

@Composable
private fun SelectionHeroVisual(
    drawable: DrawableResource,
    contentDescription: String,
    isFallbackIcon: Boolean,
    colors: ImperialColors,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(HERO_SHAPE)
            .background(colors.cardSurface)
    ) {
        if (isFallbackIcon) {
            Image(
                painter = painterResource(drawable),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                colorFilter = iconColorFilter(drawable, colors)
            )
        } else {
            val decodedPhoto = rememberAsyncPhotoBitmap(
                resource = drawable,
                maxDimensionPx = HERO_MAX_DECODE_DIMENSION_PX
            )
            if (decodedPhoto != null) {
                Image(
                    bitmap = decodedPhoto,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

@Composable
private fun SelectionGroupsLazyList(
    modifier: Modifier,
    node: DocumentNode,
    calculated: CalculatedOrderSummary,
    colors: ImperialColors,
    lazyListState: LazyListState,
    showHeroInList: Boolean,
    heroSpec: HeroVisualSpec,
    isCollapsible: Boolean,
    expandedGroupIndices: Set<Int>,
    onToggleGroupExpand: (Int) -> Unit,
    onSelectionChange: (String, String) -> Unit
) {
    LazyColumn(
        state = lazyListState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
    ) {
        if (showHeroInList) {
            item(
                key = "hero_${node.name}",
                contentType = CONTENT_TYPE_HERO
            ) {
                SelectionHeroVisual(
                    drawable = heroSpec.drawable,
                    contentDescription = node.name,
                    isFallbackIcon = heroSpec.isFallbackIcon,
                    colors = colors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                )
            }
        }

        item(
            key = "header_${node.name}",
            contentType = CONTENT_TYPE_HEADER
        ) {
            SelectionListHeader(
                title = node.name,
                content = node.content,
                baseSetPrice = calculated.baseSetPrice,
                colors = colors
            )
        }

        items(
            items = calculated.groupStates,
            key = { state -> "${state.index}_${state.storageKey}" },
            contentType = { state -> state.controlType }
        ) { state ->
            SelectionGroupListItem(
                state = state,
                isCollapsible = isCollapsible,
                isExpanded = !isCollapsible || state.index in expandedGroupIndices,
                onToggleGroupExpand = onToggleGroupExpand,
                onSelectionChange = onSelectionChange
            )
        }
    }
}

@Composable
private fun SelectionListHeader(
    title: String,
    content: String,
    baseSetPrice: Double,
    colors: ImperialColors
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = sfTypography.headlineSmall,
            color = colors.accentGoldBright,
            fontWeight = FontWeight.Normal
        )

        if (content.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            SmartText(
                text = content,
                bodyStyle = sfTypography.titleSmall,
                listStyle = sfTypography.labelMedium
            )
        }

        if (baseSetPrice > 0.0) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(
                    Res.string.selection_set_package_format,
                    formatDecimal2(baseSetPrice)
                ),
                style = sfTypography.labelLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Normal,
                modifier = Modifier
                    .background(colors.pillBackground, PACKAGE_BADGE_SHAPE)
                    .border(1.dp, colors.accentGoldBright.copy(alpha = 0.35f), PACKAGE_BADGE_SHAPE)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SelectionGroupListItem(
    state: SelectionGroupState,
    isCollapsible: Boolean,
    isExpanded: Boolean,
    onToggleGroupExpand: (Int) -> Unit,
    onSelectionChange: (String, String) -> Unit
) {
    val onToggleExpand = remember(state.index, onToggleGroupExpand) {
        { onToggleGroupExpand(state.index) }
    }
    val onValueChange = remember(state.storageKey, onSelectionChange) {
        { value: String -> onSelectionChange(state.storageKey, value) }
    }

    val resolvedTitle = when (state.titleKind) {
        GroupTitleKind.COUNTER_DEFAULT -> stringResource(Res.string.selection_additional_items)
        GroupTitleKind.CHECKBOX_DEFAULT -> stringResource(Res.string.selection_addons)
        GroupTitleKind.RADIO_DEFAULT -> stringResource(Res.string.selection_default_title)
        GroupTitleKind.CUSTOMIZE_SELECTION -> stringResource(Res.string.selection_customize_selection)
        GroupTitleKind.RAW -> state.displayTitle
    }

    val resolvedSummary = if (isCollapsible && !isExpanded) {
        resolveCollapsedGroupSummary(state)
    } else {
        null
    }

    when (state.controlType) {
        "checkbox" -> CheckboxSelectionGroupCard(
            group = state.group,
            selectionValue = state.rawSelectionValue,
            onSelectionChange = onValueChange,
            displayTitle = resolvedTitle,
            isRequired = state.isRequired,
            selectedSummary = resolvedSummary,
            isCollapsible = isCollapsible,
            isExpanded = isExpanded,
            onToggleExpand = onToggleExpand
        )

        "counter" -> CounterSelectionGroupCard(
            group = state.group,
            selectionValue = state.rawSelectionValue,
            onSelectionChange = onValueChange,
            displayTitle = resolvedTitle,
            isRequired = state.isRequired,
            selectedSummary = resolvedSummary,
            isCollapsible = isCollapsible,
            isExpanded = isExpanded,
            onToggleExpand = onToggleExpand
        )

        else -> RadioSelectionGroupCard(
            group = state.group,
            selectedOption = state.rawSelectionValue,
            onOptionClick = onValueChange,
            displayTitle = resolvedTitle,
            isRequired = state.isRequired,
            selectedSummary = resolvedSummary,
            isCollapsible = isCollapsible,
            isExpanded = isExpanded,
            onToggleExpand = onToggleExpand
        )
    }
}

@Composable
private fun resolveCollapsedGroupSummary(state: SelectionGroupState): String? {
    val items = state.summaryItems
    return when (items.size) {
        0 -> state.selectedSummary
        1 -> formatSummaryLineItem(items[0])
        2 -> "${formatSummaryLineItem(items[0])}, ${formatSummaryLineItem(items[1])}"
        else -> stringResource(
            Res.string.selection_summary_more_format,
            formatSummaryLineItem(items[0]),
            items.size - 1
        )
    }
}

@Composable
private fun formatSummaryLineItem(item: OrderLineItem): String =
    if (item.quantity > 1) {
        stringResource(Res.string.order_item_quantity_format, item.baseName, item.quantity)
    } else {
        item.baseName
    }

@Composable
private fun SelectionBottomActionDock(
    calculated: CalculatedOrderSummary,
    hasRequiredGroups: Boolean,
    buttonText: String,
    colors: ImperialColors,
    onOrderClick: () -> Unit
) {
    val selectedItemCount = calculated.items.size
    val isReady = calculated.isOrderReady
    val statusText = when {
        isReady && selectedItemCount == 1 ->
            stringResource(Res.string.selection_one_item_selected)
        isReady && selectedItemCount > 1 ->
            stringResource(Res.string.selection_many_items_selected_format, selectedItemCount)
        isReady ->
            stringResource(Res.string.selection_ready_to_proceed)
        hasRequiredGroups && calculated.missingRequiredCount == 1 ->
            stringResource(Res.string.selection_one_required_left)
        hasRequiredGroups ->
            stringResource(Res.string.selection_many_required_left_format, calculated.missingRequiredCount)
        else ->
            stringResource(Res.string.selection_select_at_least_one)
    }

    val totalDisplay = when {
        calculated.total > 0.0 ->
            stringResource(Res.string.currency_price_format, formatDecimal2(calculated.total))
        selectedItemCount > 0 ->
            stringResource(Res.string.selection_included)
        else ->
            stringResource(Res.string.selection_no_total_dash)
    }

    val ctaLabel = if (isReady) {
        buttonText
    } else {
        stringResource(Res.string.complete_selection)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.dividerSubtle
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusText,
                    style = sfTypography.labelLarge,
                    color = if (isReady) colors.accentGoldBright else colors.textSecondary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = totalDisplay,
                    style = sfTypography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = onOrderClick,
                enabled = isReady,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = ORDER_BUTTON_SHAPE,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentGoldBright,
                    disabledContainerColor = colors.controlSurfaceInactive
                )
            ) {
                Text(
                    text = ctaLabel,
                    style = sfTypography.titleSmall,
                    fontSize = if (isReady) sfTypography.titleSmall.fontSize else 16.sp,
                    color = if (isReady) colors.onAccentGold else colors.textMuted,
                    fontWeight = if (isReady) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
