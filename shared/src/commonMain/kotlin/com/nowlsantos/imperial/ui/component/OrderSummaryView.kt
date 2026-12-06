package com.nowlsantos.imperial.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.sp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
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
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import com.nowlsantos.imperial.utils.Logger
import org.jetbrains.compose.resources.stringResource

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
    Logger.d("OrderSummaryView rendering node '${node.name}' (isConfirmed=$isConfirmed)", "ORDER_SUMMARY_VIEW")

    val colors = ImperialTheme.colors
    val calculated = remember(node, selections) {
        SelectionOrderCalculator.calculateOrderSummary(node, selections)
    }
    val baseSetPrice = calculated.baseSetPrice
    val selectedItems = calculated.lineItems
    val total = calculated.total

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompact = maxWidth < 600.dp
        val cardModifier = if (isCompact) {
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        } else {
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(24.dp)
        }
        val innerPadding = if (isCompact) 20.dp else 32.dp

        Card(
            modifier = cardModifier,
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = colors.cardSurface
            ),
            border = BorderStroke(1.dp, colors.accentGold.copy(alpha = 0.25f))
        ) {
            AnimatedContent(
                targetState = isConfirmed,
                transitionSpec = {
                    (fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)) +
                        scaleIn(
                            initialScale = 0.96f,
                            animationSpec = ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)
                        ))
                        .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
                        .using(SizeTransform(clip = false))
                },
                label = "orderSummaryState"
            ) { confirmed ->
                if (confirmed) {
                    LaunchedEffect(confirmed) {
                        onScrollStatusChanged(false, false)
                    }
                    // ORDER DISPATCHED CONFIRMATION CARD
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
                                text = stringResource(Res.string.currency_price_format, formatDecimal2(total)),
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
                            shape = RoundedCornerShape(12.dp),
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
                            shape = RoundedCornerShape(12.dp),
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
                } else {
                    // ORDER RECAP / REVIEW CARD
                    val scrollState = key(node.name) { rememberScrollState() }
                    LaunchedEffect(node.name) {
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
                            text = orderTitle.uppercase(),
                            modifier = Modifier.padding(top = 6.dp),
                            style = sfTypography.labelLarge,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Base Set Row (only shown if set package price exists)
                        if (baseSetPrice > 0) {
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
                                    text = stringResource(Res.string.currency_price_format, formatDecimal2(baseSetPrice)),
                                    style = sfTypography.bodyLarge,
                                    color = colors.accentGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            HorizontalDivider(color = colors.borderSubtle)
                        }

                        // Itemized Selections
                        selectedItems.forEach { lineItem ->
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
                                    color = colors.textPrimary.copy(alpha = 0.85f),
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (extraPrice > 0) {
                                        stringResource(Res.string.currency_extra_price_format, formatDecimal2(extraPrice))
                                    } else {
                                        stringResource(Res.string.order_included_label)
                                    },
                                    style = sfTypography.labelLarge,
                                    color = if (extraPrice > 0) colors.accentGoldBright else colors.textMuted,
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
                                text = stringResource(Res.string.currency_price_format, formatDecimal2(total)),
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
                            shape = RoundedCornerShape(12.dp),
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
            }
        }
    }
}
