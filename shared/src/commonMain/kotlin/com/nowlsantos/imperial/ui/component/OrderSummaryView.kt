package com.nowlsantos.imperial.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.domain.order.OrderLineItem
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.platform.formatDecimal2
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.currency_extra_price_format
import com.nowlsantos.imperial.resources.currency_price_format
import com.nowlsantos.imperial.resources.order_confirm_place
import com.nowlsantos.imperial.resources.order_confirmed_label
import com.nowlsantos.imperial.resources.order_dispatched_subtitle
import com.nowlsantos.imperial.resources.order_dispatched_title
import com.nowlsantos.imperial.resources.order_included_label
import com.nowlsantos.imperial.resources.order_item_bullet_format
import com.nowlsantos.imperial.resources.order_item_quantity_format
import com.nowlsantos.imperial.resources.order_package_format
import com.nowlsantos.imperial.resources.order_return_home
import com.nowlsantos.imperial.resources.order_summary_title
import com.nowlsantos.imperial.resources.order_total_label
import com.nowlsantos.imperial.resources.order_total_short
import com.nowlsantos.imperial.resources.order_view_my_orders
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialColors
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import org.jetbrains.compose.resources.stringResource

private val EXPANDED_LAYOUT_MIN_WIDTH = 600.dp
private val OUTER_HORIZONTAL_PADDING = 32.dp
private val MAX_CARD_WIDTH = 520.dp
private const val ACTION_DEBOUNCE_MS = 350L

private val SUMMARY_CARD_SHAPE = RoundedCornerShape(16.dp)
private val ACTION_BUTTON_SHAPE = RoundedCornerShape(12.dp)

private fun AnimatedContentTransitionScope<Boolean>.orderSummaryTransitionSpec(): ContentTransform =
    (fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)) +
        scaleIn(
            initialScale = 0.96f,
            animationSpec = ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)
        ))
        .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
        .using(SizeTransform(clip = false))

private class OrderSummaryTracker(
    var lastHandledScrollId: Long?,
    var lastLoggedNode: DocumentNode? = null,
    var lastLoggedConfirmed: Boolean? = null,
    var lastCanDown: Boolean? = null,
    var lastCanUp: Boolean? = null,
    var lastActionClickMs: Long = 0L
)

/**
 * ORDER SUMMARY VIEW
 * Renders the itemized order summary, total calculation, and kitchen dispatch confirmation.
 */
@Composable
fun OrderSummaryView(
    node: DocumentNode,
    selections: Map<String, String>,
    orderTitle: String = node.name,
    isConfirmed: Boolean = false,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onConfirm: () -> Unit,
    onViewOrders: () -> Unit = {},
    onHomeClick: () -> Unit = {}
) {
    val tracker = remember { OrderSummaryTracker(lastHandledScrollId = scrollEvent?.id) }
    val colors = ImperialTheme.colors

    val calculated = remember(node, selections) {
        SelectionOrderCalculator.calculateOrderSummary(node, selections)
    }
    val baseSetPrice = calculated.baseSetPrice
    val selectedItems = calculated.lineItems
    val formattedTotal = remember(calculated.total) { formatDecimal2(calculated.total) }
    val formattedBaseSetPrice = remember(baseSetPrice) {
        if (baseSetPrice > 0.0) formatDecimal2(baseSetPrice) else ""
    }
    val upperOrderTitle = remember(orderTitle) { orderTitle.uppercase() }

    val reviewScrollState = key(node.name) { rememberScrollState() }
    val reviewCanScrollDown by remember(reviewScrollState) {
        derivedStateOf { reviewScrollState.canScrollForward }
    }
    val reviewCanScrollUp by remember(reviewScrollState) {
        derivedStateOf { reviewScrollState.canScrollBackward }
    }
    val effectiveCanDown = if (isConfirmed) false else reviewCanScrollDown
    val effectiveCanUp = if (isConfirmed) false else reviewCanScrollUp

    SideEffect {
        if (tracker.lastLoggedNode !== node || tracker.lastLoggedConfirmed != isConfirmed) {
            tracker.lastLoggedNode = node
            tracker.lastLoggedConfirmed = isConfirmed
            Logger.d(
                "OrderSummaryView rendering node '${node.name}' (isConfirmed=$isConfirmed)",
                "ORDER_SUMMARY_VIEW"
            )
        }
        if (tracker.lastCanDown != effectiveCanDown || tracker.lastCanUp != effectiveCanUp) {
            tracker.lastCanDown = effectiveCanDown
            tracker.lastCanUp = effectiveCanUp
            onScrollStatusChanged(effectiveCanDown, effectiveCanUp)
        }
    }

    if (!isConfirmed && scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == tracker.lastHandledScrollId) return@LaunchedEffect
            tracker.lastHandledScrollId = scrollEvent.id
            if (reviewScrollState.maxValue <= 0) return@LaunchedEffect

            val scrollSpec = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
            when (scrollEvent.direction) {
                "DOWN" -> reviewScrollState.animateScrollTo(
                    (reviewScrollState.value + 500).coerceAtMost(reviewScrollState.maxValue),
                    animationSpec = scrollSpec
                )
                "UP" -> reviewScrollState.animateScrollTo(
                    (reviewScrollState.value - 500).coerceAtLeast(0),
                    animationSpec = scrollSpec
                )
                "TOP" -> reviewScrollState.animateScrollTo(0, animationSpec = scrollSpec)
                "BOTTOM" -> reviewScrollState.animateScrollTo(
                    reviewScrollState.maxValue,
                    animationSpec = scrollSpec
                )
            }
        }
    }

    val latestOnConfirm by rememberUpdatedState(onConfirm)
    val latestOnViewOrders by rememberUpdatedState(onViewOrders)
    val latestOnHomeClick by rememberUpdatedState(onHomeClick)

    val debouncedConfirm = remember(tracker) {
        {
            val now = currentTimeMillis()
            if (now - tracker.lastActionClickMs >= ACTION_DEBOUNCE_MS) {
                tracker.lastActionClickMs = now
                latestOnConfirm()
            }
        }
    }
    val debouncedViewOrders = remember(tracker) {
        {
            val now = currentTimeMillis()
            if (now - tracker.lastActionClickMs >= ACTION_DEBOUNCE_MS) {
                tracker.lastActionClickMs = now
                latestOnViewOrders()
            }
        }
    }
    val debouncedHomeClick = remember(tracker) {
        {
            val now = currentTimeMillis()
            if (now - tracker.lastActionClickMs >= ACTION_DEBOUNCE_MS) {
                tracker.lastActionClickMs = now
                latestOnHomeClick()
            }
        }
    }

    val windowWidthPx = LocalWindowInfo.current.containerSize.width
    val isExpandedWidth = windowWidthPx > 0 &&
        with(LocalDensity.current) {
            (windowWidthPx.toDp() - OUTER_HORIZONTAL_PADDING) >= EXPANDED_LAYOUT_MIN_WIDTH
        }

    val cardModifier = if (isExpandedWidth) {
        Modifier
            .widthIn(max = MAX_CARD_WIDTH)
            .fillMaxWidth()
            .padding(24.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    }
    val innerPadding = if (isExpandedWidth) 32.dp else 20.dp

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = cardModifier
                .clip(SUMMARY_CARD_SHAPE)
                .background(colors.cardSurface)
                .border(1.dp, colors.accentGold.copy(alpha = 0.25f), SUMMARY_CARD_SHAPE)
        ) {
            AnimatedContent(
                targetState = isConfirmed,
                transitionSpec = { orderSummaryTransitionSpec() },
                label = "orderSummaryState"
            ) { confirmed ->
                if (confirmed) {
                    OrderConfirmedContent(
                        formattedTotal = formattedTotal,
                        innerPadding = innerPadding,
                        colors = colors,
                        onViewOrders = debouncedViewOrders,
                        onHomeClick = debouncedHomeClick
                    )
                } else {
                    OrderReviewContent(
                        orderTitle = orderTitle,
                        upperOrderTitle = upperOrderTitle,
                        baseSetPrice = baseSetPrice,
                        formattedBaseSetPrice = formattedBaseSetPrice,
                        selectedItems = selectedItems,
                        formattedTotal = formattedTotal,
                        innerPadding = innerPadding,
                        scrollState = reviewScrollState,
                        colors = colors,
                        onConfirm = debouncedConfirm
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderConfirmedContent(
    formattedTotal: String,
    innerPadding: Dp,
    colors: ImperialColors,
    onViewOrders: () -> Unit,
    onHomeClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(innerPadding)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(colors.accentGoldBright, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(Res.string.order_confirmed_label),
                tint = colors.onAccentGold,
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(Res.string.order_dispatched_title),
            style = sfTypography.titleLarge,
            color = colors.accentGoldBright,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(Res.string.order_dispatched_subtitle),
            style = sfTypography.bodyMedium,
            color = colors.textPrimary.copy(alpha = 0.85f),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        HorizontalDivider(color = colors.dividerSubtle)

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.order_total_label),
                style = sfTypography.titleSmall,
                color = colors.textSecondary
            )
            Text(
                text = stringResource(Res.string.currency_price_format, formattedTotal),
                style = sfTypography.titleLarge,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedButton(
            onClick = onViewOrders,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = ACTION_BUTTON_SHAPE,
            border = BorderStroke(1.dp, colors.accentGold.copy(alpha = 0.65f))
        ) {
            Text(
                text = stringResource(Res.string.order_view_my_orders),
                style = sfTypography.titleSmall,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = onHomeClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = ACTION_BUTTON_SHAPE,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentGoldBright)
        ) {
            Text(
                text = stringResource(Res.string.order_return_home),
                style = sfTypography.titleSmall,
                color = colors.onAccentGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OrderReviewContent(
    orderTitle: String,
    upperOrderTitle: String,
    baseSetPrice: Double,
    formattedBaseSetPrice: String,
    selectedItems: List<OrderLineItem>,
    formattedTotal: String,
    innerPadding: Dp,
    scrollState: ScrollState,
    colors: ImperialColors,
    onConfirm: () -> Unit
) {
    val includedLabel = stringResource(Res.string.order_included_label)
    val itemTextColor = colors.textPrimary.copy(alpha = 0.85f)

    Column(
        modifier = Modifier
            .padding(innerPadding)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.order_summary_title),
            style = sfTypography.titleLarge,
            color = colors.accentGoldBright,
            letterSpacing = 2.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Text(
            text = upperOrderTitle,
            modifier = Modifier.padding(top = 6.dp),
            style = sfTypography.labelLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        if (baseSetPrice > 0.0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.order_package_format, orderTitle),
                    style = sfTypography.bodyLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(Res.string.currency_price_format, formattedBaseSetPrice),
                    style = sfTypography.bodyLarge,
                    color = colors.accentGoldBright,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = colors.borderSubtle)
        }

        for (i in selectedItems.indices) {
            val lineItem = selectedItems[i]
            val itemDisplay = if (lineItem.quantity > 1) {
                stringResource(
                    Res.string.order_item_quantity_format,
                    lineItem.baseName,
                    lineItem.quantity
                )
            } else {
                lineItem.baseName
            }
            val extraPrice = lineItem.totalPrice
            val hasExtraPrice = extraPrice > 0.0

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.order_item_bullet_format, itemDisplay),
                    style = sfTypography.bodyMedium,
                    color = itemTextColor,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (hasExtraPrice) {
                        stringResource(
                            Res.string.currency_extra_price_format,
                            formatDecimal2(extraPrice)
                        )
                    } else {
                        includedLabel
                    },
                    style = sfTypography.labelLarge,
                    color = if (hasExtraPrice) colors.accentGoldBright else colors.textMuted,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            HorizontalDivider(color = colors.dividerSubtle)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.order_total_short),
                style = sfTypography.titleMedium,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.currency_price_format, formattedTotal),
                style = sfTypography.headlineSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onConfirm,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = ACTION_BUTTON_SHAPE,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accentGoldBright)
        ) {
            Text(
                text = stringResource(Res.string.order_confirm_place),
                style = sfTypography.titleSmall,
                color = colors.onAccentGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
