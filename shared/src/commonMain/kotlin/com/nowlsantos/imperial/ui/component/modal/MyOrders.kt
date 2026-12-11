package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.platform.formatDecimal2
import com.nowlsantos.imperial.presentation.OrderState
import com.nowlsantos.imperial.presentation.PlacedOrder
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.currency_price_format
import com.nowlsantos.imperial.resources.my_orders_cancel
import com.nowlsantos.imperial.resources.my_orders_empty_subtitle
import com.nowlsantos.imperial.resources.my_orders_empty_title
import com.nowlsantos.imperial.resources.my_orders_title
import com.nowlsantos.imperial.resources.order_default_dining_name
import com.nowlsantos.imperial.resources.order_included_label
import com.nowlsantos.imperial.resources.order_item_bullet_format
import com.nowlsantos.imperial.resources.order_item_quantity_format
import com.nowlsantos.imperial.resources.order_package_format
import com.nowlsantos.imperial.resources.order_status_cancelled
import com.nowlsantos.imperial.resources.order_status_dispatched
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.RedPen
import com.nowlsantos.imperial.ui.theme.WhitePen
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private val ORDER_CARD_CORNER = 16.dp
private val ORDER_CARD_BORDER_WIDTH = 1.dp
private val STATUS_BADGE_CORNER = 6.dp
private val CANCEL_BUTTON_SHAPE = RoundedCornerShape(10.dp)
private val SCROLL_GLIDE_SPEC = ConciergeMotion.smoothTween<Float>(ConciergeMotion.SCROLL_GLIDE_MS)
private const val CANCEL_DEBOUNCE_MS = 300L

private const val CONTENT_TYPE_HEADER = "orders_header"
private const val CONTENT_TYPE_ORDER_CARD = "order_card"
private const val CONTENT_TYPE_EMPTY = "orders_empty"

private class MyOrdersTracker(
    var lastOrderCount: Int,
    var lastHandledScrollId: Long?
) {
    var lastCanScrollDown: Boolean? = null
    var lastCanScrollUp: Boolean? = null
    var lastCancelClickMs: Long = 0L
}

@Composable
fun MyOrdersModal(
    pastOrders: List<PlacedOrder>,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onCancelOrder: (String) -> Unit
) {
    val tracker = remember {
        MyOrdersTracker(
            lastOrderCount = pastOrders.size,
            lastHandledScrollId = scrollEvent?.id
        )
    }

    val listState = rememberLazyListState()
    LaunchedEffect(pastOrders.size) {
        if (tracker.lastOrderCount != pastOrders.size) {
            tracker.lastOrderCount = pastOrders.size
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
            when (scrollEvent.direction) {
                "DOWN" -> listState.animateScrollBy(500f, animationSpec = SCROLL_GLIDE_SPEC)
                "UP" -> listState.animateScrollBy(-500f, animationSpec = SCROLL_GLIDE_SPEC)
                "TOP" -> listState.animateScrollToItem(0)
                "BOTTOM" -> {
                    val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.animateScrollToItem(lastIndex)
                }
            }
        }
    }

    val orderedHistory = remember(pastOrders) { pastOrders.asReversed() }
    val latestOnCancelOrder by rememberUpdatedState(onCancelOrder)
    val onDebouncedCancel = remember(tracker) {
        { orderId: String ->
            val now = currentTimeMillis()
            if (now - tracker.lastCancelClickMs >= CANCEL_DEBOUNCE_MS) {
                tracker.lastCancelClickMs = now
                latestOnCancelOrder(orderId)
            }
        }
    }

    val colors = ImperialTheme.colors

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "orders_header", contentType = CONTENT_TYPE_HEADER) {
            Text(
                text = stringResource(Res.string.my_orders_title),
                style = sfTypography.headlineMedium,
                color = colors.accentGoldBright,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        if (orderedHistory.isNotEmpty()) {
            items(
                items = orderedHistory,
                key = { it.id },
                contentType = { CONTENT_TYPE_ORDER_CARD }
            ) { order ->
                OrderHistoryCard(
                    order = order,
                    onCancelClick = onDebouncedCancel
                )
            }
        } else {
            item(key = "orders_empty", contentType = CONTENT_TYPE_EMPTY) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = stringResource(Res.string.my_orders_empty_title),
                        style = sfTypography.titleMedium,
                        color = colors.accentGoldBright.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.my_orders_empty_subtitle),
                        style = sfTypography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryCard(
    order: PlacedOrder,
    onCancelClick: (String) -> Unit
) {
    val colors = ImperialTheme.colors
    val isCancelled = order.state == OrderState.CANCELLED
    val accentColor = if (isCancelled) RedPen.copy(alpha = 0.85f) else colors.accentGoldBright
    val cardSurfaceColor = colors.pillBackground
    val cardBorderColor = remember(accentColor, isCancelled, colors.accentGoldBright) {
        if (isCancelled) RedPen.copy(alpha = 0.35f) else colors.accentGoldBright.copy(alpha = 0.35f)
    }
    val statusBadgeBg = remember(accentColor) { accentColor.copy(alpha = 0.14f) }

    val displayOrderName = if (order.hasDefaultOrderName || order.orderName.isBlank()) {
        stringResource(Res.string.order_default_dining_name)
    } else {
        order.orderName
    }
    val displayStatus = when (order.state) {
        OrderState.CANCELLED -> stringResource(Res.string.order_status_cancelled)
        OrderState.CONFIRMED -> stringResource(Res.string.order_status_dispatched)
        else -> order.statusText
    }

    val formattedTotal = remember(order.total) { formatDecimal2(order.total) }
    val formattedBasePrice = remember(order.basePrice) {
        if (order.basePrice > 0.0) formatDecimal2(order.basePrice) else null
    }
    val onCancel = remember(order.id, onCancelClick) { { onCancelClick(order.id) } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawWithCache {
                val cornerPx = ORDER_CARD_CORNER.toPx()
                val fillRadius = CornerRadius(cornerPx)
                val strokePx = ORDER_CARD_BORDER_WIDTH.toPx()
                val halfStroke = strokePx * 0.5f
                val borderTopLeft = Offset(halfStroke, halfStroke)
                val borderSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )
                val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                val borderStroke = Stroke(width = strokePx)

                onDrawBehind {
                    drawRoundRect(color = cardSurfaceColor, cornerRadius = fillRadius)
                    drawRoundRect(
                        color = cardBorderColor,
                        topLeft = borderTopLeft,
                        size = borderSize,
                        cornerRadius = borderRadius,
                        style = borderStroke
                    )
                }
            }
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = displayOrderName,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                style = sfTypography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.currency_price_format, formattedTotal),
                style = sfTypography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .drawWithCache {
                    val cornerRadius = CornerRadius(STATUS_BADGE_CORNER.toPx())
                    onDrawBehind {
                        drawRoundRect(color = statusBadgeBg, cornerRadius = cornerRadius)
                    }
                }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = displayStatus,
                style = sfTypography.labelMedium,
                color = accentColor,
                fontWeight = FontWeight.Medium
            )
        }

        val hasItems = formattedBasePrice != null || order.items.isNotEmpty() || order.lineItems.isNotEmpty()
        if (hasItems) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = colors.dividerSubtle)
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (formattedBasePrice != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        Res.string.order_item_bullet_format,
                        stringResource(Res.string.order_package_format, displayOrderName)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    style = sfTypography.bodyMedium,
                    color = colors.textPrimary.copy(alpha = 0.9f)
                )
                Text(
                    text = stringResource(Res.string.currency_price_format, formattedBasePrice),
                    style = sfTypography.labelLarge,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }

        if (order.lineItems.isNotEmpty()) {
            for (lineItem in order.lineItems) {
                val itemDisplay = if (lineItem.quantity > 1) {
                    stringResource(
                        Res.string.order_item_quantity_format,
                        lineItem.baseName,
                        lineItem.quantity
                    )
                } else {
                    lineItem.baseName
                }
                OrderHistoryItemRow(
                    itemDisplay = itemDisplay,
                    itemPrice = lineItem.totalPrice
                )
            }
        } else {
            for ((itemName, itemPrice) in order.items) {
                OrderHistoryItemRow(
                    itemDisplay = itemName,
                    itemPrice = itemPrice
                )
            }
        }

        if (order.state == OrderState.CONFIRMED) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                shape = CANCEL_BUTTON_SHAPE,
                colors = ButtonDefaults.buttonColors(containerColor = RedPen.copy(alpha = 0.85f))
            ) {
                Text(
                    text = stringResource(Res.string.my_orders_cancel),
                    style = sfTypography.titleSmall,
                    color = WhitePen
                )
            }
        }
    }
}

@Composable
private fun OrderHistoryItemRow(
    itemDisplay: String,
    itemPrice: Double
) {
    val colors = ImperialTheme.colors
    val formattedPrice = remember(itemPrice) {
        if (itemPrice > 0.0) formatDecimal2(itemPrice) else null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(Res.string.order_item_bullet_format, itemDisplay),
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            style = sfTypography.bodyMedium,
            color = colors.textPrimary.copy(alpha = 0.9f)
        )
        Text(
            text = if (formattedPrice != null) {
                stringResource(Res.string.currency_price_format, formattedPrice)
            } else {
                stringResource(Res.string.order_included_label)
            },
            style = sfTypography.labelLarge,
            color = if (formattedPrice != null) colors.textSecondary else colors.textMuted,
            maxLines = 1
        )
    }
}
