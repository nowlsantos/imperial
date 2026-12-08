package com.nowlsantos.imperial.ui.component.selection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.domain.order.CalculatedOrderSummary
import com.nowlsantos.imperial.domain.order.GroupTitleKind
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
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
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.imperial.utils.getCardImageResource
import com.nowlsantos.imperial.utils.iconColorFilter
import com.nowlsantos.imperial.utils.rememberAsyncPhotoBitmap
import com.nowlsantos.imperial.utils.resolveExactPhotoDrawable
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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
    Logger.d("SelectionView rendering node: '${node.name}' with ${node.children.size} groups", "SELECTION_VIEW")

    val calculated = remember(node, currentSelections) {
        SelectionOrderCalculator.calculateOrderSummary(node, currentSelections)
    }
    val lazyListState = key(node.name) { rememberLazyListState() }

    val isCollapsible = calculated.groupStates.size > 2
    var localExpandedIndices by remember(node.name) { mutableStateOf<Set<Int>?>(null) }
    val resolvedExpandedIndices = if (!isCollapsible) {
        calculated.groupStates.map { it.index }.toSet()
    } else {
        expandedGroupIndices
            ?: localExpandedIndices
            ?: SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
    }
    val handleToggleGroup: (Int) -> Unit = { groupIndex ->
        if (onToggleGroupExpand != null) {
            onToggleGroupExpand(groupIndex)
        } else {
            val base = localExpandedIndices
                ?: SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
            localExpandedIndices = if (groupIndex in base) {
                base - groupIndex
            } else {
                base + groupIndex
            }
        }
    }

    // Reset scroll position to TOP whenever a new page/node is displayed
    LaunchedEffect(node.name) {
        lazyListState.scrollToItem(0)
    }

    // Real-time Scroll Ability Detection
    val canScrollDown by remember(lazyListState) { derivedStateOf { lazyListState.canScrollForward } }
    val canScrollUp by remember(lazyListState) { derivedStateOf { lazyListState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    // Voice-Controlled Smooth Scroll Animations
    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (event.direction) {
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

    val exactPhotoDrawable = remember(node.imageAsset) { resolveExactPhotoDrawable(node.imageAsset) }
    val photoDrawable = exactPhotoDrawable ?: getCardImageResource(node)
    val isFallbackIcon = exactPhotoDrawable == null
    val hasHeroVisual = photoDrawable != Res.drawable.services_icon
    val showBottomDock = node.children.isNotEmpty() || node.displayType == "ACTION"
    val colors = ImperialTheme.colors

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedWidth = maxWidth >= 600.dp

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
                        lazyListState = lazyListState,
                        showHeroInList = false,
                        heroDrawable = photoDrawable,
                        isHeroFallbackIcon = isFallbackIcon,
                        isCollapsible = isCollapsible,
                        expandedGroupIndices = resolvedExpandedIndices,
                        focusedGroupEvent = focusedGroupEvent,
                        onToggleGroupExpand = handleToggleGroup,
                        onSelectionChange = onSelectionChange
                    )

                    if (showBottomDock) {
                        SelectionBottomActionDock(
                            calculated = calculated,
                            buttonText = buttonText,
                            onOrderClick = onOrderClick
                        )
                    }
                }

                if (hasHeroVisual) {
                    Box(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardSurface)
                    ) {
                        if (isFallbackIcon) {
                            Image(
                                painter = painterResource(photoDrawable),
                                contentDescription = node.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                colorFilter = iconColorFilter(photoDrawable, colors)
                            )
                        } else {
                            val decodedPhoto = rememberAsyncPhotoBitmap(photoDrawable, maxDimensionPx = 800)
                            if (decodedPhoto != null) {
                                Image(
                                    bitmap = decodedPhoto,
                                    contentDescription = node.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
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
                    lazyListState = lazyListState,
                    showHeroInList = hasHeroVisual,
                    heroDrawable = photoDrawable,
                    isHeroFallbackIcon = isFallbackIcon,
                    isCollapsible = isCollapsible,
                    expandedGroupIndices = resolvedExpandedIndices,
                    focusedGroupEvent = focusedGroupEvent,
                    onToggleGroupExpand = handleToggleGroup,
                    onSelectionChange = onSelectionChange
                )

                if (showBottomDock) {
                    SelectionBottomActionDock(
                        calculated = calculated,
                        buttonText = buttonText,
                        onOrderClick = onOrderClick
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionGroupsLazyList(
    modifier: Modifier,
    node: DocumentNode,
    calculated: CalculatedOrderSummary,
    lazyListState: LazyListState,
    showHeroInList: Boolean,
    heroDrawable: org.jetbrains.compose.resources.DrawableResource,
    isHeroFallbackIcon: Boolean,
    isCollapsible: Boolean,
    expandedGroupIndices: Set<Int>,
    focusedGroupEvent: SelectionGroupFocusEvent?,
    onToggleGroupExpand: (Int) -> Unit,
    onSelectionChange: (String, String) -> Unit
) {
    LaunchedEffect(focusedGroupEvent) {
        focusedGroupEvent?.let { event ->
            val headerCount = if (showHeroInList) 2 else 1
            val maxIndex = (headerCount + calculated.groupStates.size - 1).coerceAtLeast(0)
            val targetItemIndex = (headerCount + event.groupIndex).coerceIn(0, maxIndex)
            lazyListState.animateScrollToItem(targetItemIndex)
        }
    }

    LazyColumn(
        state = lazyListState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
    ) {
        if (showHeroInList) {
            item(key = "hero_${node.name}") {
                val colors = ImperialTheme.colors
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardSurface)
                ) {
                    if (isHeroFallbackIcon) {
                        Image(
                            painter = painterResource(heroDrawable),
                            contentDescription = node.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            colorFilter = iconColorFilter(heroDrawable, colors)
                        )
                    } else {
                        val decodedHero = rememberAsyncPhotoBitmap(heroDrawable, maxDimensionPx = 800)
                        if (decodedHero != null) {
                            Image(
                                bitmap = decodedHero,
                                contentDescription = node.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }

        item(key = "header_${node.name}") {
            val colors = ImperialTheme.colors
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = node.name,
                    style = sfTypography.headlineSmall,
                    color = colors.accentGoldBright,
                    fontWeight = FontWeight.Normal
                )

                if (node.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SmartText(
                        text = node.content,
                        bodyStyle = sfTypography.titleSmall,
                        listStyle = sfTypography.labelMedium
                    )
                }

                if (calculated.baseSetPrice > 0.0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.pillBackground,
                        border = BorderStroke(1.dp, colors.accentGoldBright.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.selection_set_package_format,
                                formatDecimal2(calculated.baseSetPrice)
                            ),
                            style = sfTypography.labelLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        items(
            items = calculated.groupStates,
            key = { "${it.index}_${it.storageKey}" }
        ) { state ->
            val isExpanded = !isCollapsible || state.index in expandedGroupIndices
            val onToggleExpand = { onToggleGroupExpand(state.index) }
            val resolvedTitle = when (state.titleKind) {
                GroupTitleKind.COUNTER_DEFAULT -> stringResource(Res.string.selection_additional_items)
                GroupTitleKind.CHECKBOX_DEFAULT -> stringResource(Res.string.selection_addons)
                GroupTitleKind.RADIO_DEFAULT -> stringResource(Res.string.selection_default_title)
                GroupTitleKind.CUSTOMIZE_SELECTION -> stringResource(Res.string.selection_customize_selection)
                GroupTitleKind.RAW -> state.displayTitle
            }
            val formattedSummaryLabels = state.summaryItems.map { item ->
                if (item.quantity > 1) {
                    stringResource(Res.string.order_item_quantity_format, item.baseName, item.quantity)
                } else {
                    item.baseName
                }
            }
            val resolvedSummary = when {
                formattedSummaryLabels.isEmpty() -> state.selectedSummary
                formattedSummaryLabels.size <= 2 -> formattedSummaryLabels.joinToString(", ")
                else -> stringResource(
                    Res.string.selection_summary_more_format,
                    formattedSummaryLabels.first(),
                    formattedSummaryLabels.size - 1
                )
            }

            when (state.controlType) {
                "checkbox" -> CheckboxSelectionGroupCard(
                    group = state.group,
                    selectionValue = state.rawSelectionValue,
                    onSelectionChange = { onSelectionChange(state.storageKey, it) },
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
                    onSelectionChange = { onSelectionChange(state.storageKey, it) },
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
                    onOptionClick = { onSelectionChange(state.storageKey, it) },
                    displayTitle = resolvedTitle,
                    isRequired = state.isRequired,
                    selectedSummary = resolvedSummary,
                    isCollapsible = isCollapsible,
                    isExpanded = isExpanded,
                    onToggleExpand = onToggleExpand
                )
            }
        }
    }
}

@Composable
private fun SelectionBottomActionDock(
    calculated: CalculatedOrderSummary,
    buttonText: String,
    onOrderClick: () -> Unit
) {
    val selectedItemCount = calculated.items.size
    val statusText = when {
        calculated.isOrderReady && selectedItemCount == 1 ->
            stringResource(Res.string.selection_one_item_selected)
        calculated.isOrderReady && selectedItemCount > 1 ->
            stringResource(Res.string.selection_many_items_selected_format, selectedItemCount)
        calculated.isOrderReady ->
            stringResource(Res.string.selection_ready_to_proceed)
        calculated.groupStates.any { it.isRequired } && calculated.missingRequiredCount == 1 ->
            stringResource(Res.string.selection_one_required_left)
        calculated.groupStates.any { it.isRequired } ->
            stringResource(Res.string.selection_many_required_left_format, calculated.missingRequiredCount)
        else ->
            stringResource(Res.string.selection_select_at_least_one)
    }

    val totalDisplay = if (calculated.total > 0.0) {
        stringResource(Res.string.currency_price_format, formatDecimal2(calculated.total))
    } else if (selectedItemCount > 0) {
        stringResource(Res.string.selection_included)
    } else {
        stringResource(Res.string.selection_no_total_dash)
    }

    val colors = ImperialTheme.colors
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
                .padding(top = 10.dp, bottom = 10.dp),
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
                    color = if (calculated.isOrderReady) colors.accentGoldBright else colors.textSecondary,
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
                enabled = calculated.isOrderReady,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentGoldBright,
                    disabledContainerColor = colors.controlSurfaceInactive
                )
            ) {
                Text(
                    text = if (calculated.isOrderReady) buttonText else stringResource(Res.string.complete_selection),
                    style = sfTypography.titleSmall,
                    fontSize = if (calculated.isOrderReady) sfTypography.titleSmall.fontSize else 16.sp,
                    color = if (calculated.isOrderReady) colors.onAccentGold else colors.textMuted,
                    fontWeight = if (calculated.isOrderReady) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
