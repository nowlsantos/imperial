package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

@Composable
fun MyOrdersModal(
    pastOrders: List<PlacedOrder>,
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onCancelOrder: (String) -> Unit
) {
    val scrollState = key(pastOrders.size) { rememberScrollState() }
    LaunchedEffect(pastOrders.size) {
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

    val orderedHistory = pastOrders.asReversed()
    val colors = ImperialTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.my_orders_title),
            style = sfTypography.headlineMedium,
            color = colors.accentGoldBright,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 18.dp)
        )

        if (orderedHistory.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                orderedHistory.forEach { order ->
                    val isCancelled = order.state == OrderState.CANCELLED
                    val accentColor = if (isCancelled) RedPen.copy(alpha = 0.85f) else colors.accentGoldBright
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

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.pillBackground,
                        border = BorderStroke(
                            1.dp,
                            if (isCancelled) RedPen.copy(alpha = 0.35f) else colors.accentGoldBright.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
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
                                    text = stringResource(Res.string.currency_price_format, formatDecimal2(order.total)),
                                    style = sfTypography.titleMedium,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accentColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = displayStatus,
                                    style = sfTypography.labelMedium,
                                    color = accentColor,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            if (order.basePrice > 0.0 || order.items.isNotEmpty() || order.lineItems.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = colors.dividerSubtle)
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            if (order.basePrice > 0.0) {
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
                                        text = stringResource(Res.string.currency_price_format, formatDecimal2(order.basePrice)),
                                        style = sfTypography.labelLarge,
                                        color = colors.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (order.lineItems.isNotEmpty()) {
                                order.lineItems.forEach { lineItem ->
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
                                order.items.forEach { (itemName, itemPrice) ->
                                    OrderHistoryItemRow(
                                        itemDisplay = itemName,
                                        itemPrice = itemPrice
                                    )
                                }
                            }

                            if (order.state == OrderState.CONFIRMED) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { onCancelOrder(order.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp),
                                    shape = RoundedCornerShape(10.dp),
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
                }
            }
        } else {
            Spacer(modifier = Modifier.height(36.dp))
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

@Composable
private fun OrderHistoryItemRow(
    itemDisplay: String,
    itemPrice: Double
) {
    val colors = ImperialTheme.colors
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
            text = if (itemPrice > 0) {
                stringResource(Res.string.currency_price_format, formatDecimal2(itemPrice))
            } else {
                stringResource(Res.string.order_included_label)
            },
            style = sfTypography.labelLarge,
            color = if (itemPrice > 0) colors.textSecondary else colors.textMuted,
            maxLines = 1
        )
    }
}
