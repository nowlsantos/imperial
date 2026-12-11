package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.presentation.PlacedOrder
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.close_label
import com.nowlsantos.imperial.resources.lang_english
import com.nowlsantos.imperial.ui.theme.BlackPen
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

enum class TopBarDialogType {
    NONE,
    LANGUAGE,
    MY_ORDERS,
    MESSAGES
}

private val MODAL_CARD_CORNER = 20.dp
private val MODAL_CARD_SHAPE = RoundedCornerShape(MODAL_CARD_CORNER)
private val MODAL_BORDER_WIDTH = 1.dp
private val CLOSE_PILL_CORNER = 24.dp
private val CLOSE_PILL_SHAPE = RoundedCornerShape(CLOSE_PILL_CORNER)
private const val DISMISS_DEBOUNCE_MS = 300L

private val MODAL_OVERLAY_ENTER = fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS))
private val MODAL_OVERLAY_EXIT = fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_EXIT_MS))
private val MODAL_CARD_ENTER = scaleIn(
    initialScale = 0.94f,
    animationSpec = ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)
) + MODAL_OVERLAY_ENTER
private val MODAL_CARD_EXIT = scaleOut(
    targetScale = 0.94f,
    animationSpec = ConciergeMotion.smoothTween(ConciergeMotion.MODAL_EXIT_MS)
) + MODAL_OVERLAY_EXIT

private class TopBarDialogTracker {
    var lastDialogType: TopBarDialogType = TopBarDialogType.NONE
    var lastDismissClickMs: Long = 0L
}

/**
 * TOP BAR MODAL DIALOG
 * Custom dark in-window modal overlay for Language selector, My Orders, and Penchat / Messages.
 * Eliminates OS DialogWindow inset recalculations so background layout remains 100% stationary.
 */
@Composable
fun TopBarModalDialog(
    dialogType: TopBarDialogType,
    selections: Map<String, String> = emptyMap(),
    pastOrders: List<PlacedOrder> = emptyList(),
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onLanguageSelected: (String) -> Unit = {},
    onCancelOrder: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val tracker = remember { TopBarDialogTracker() }
    if (dialogType != TopBarDialogType.NONE) {
        tracker.lastDialogType = dialogType
    }

    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val debouncedDismiss = remember(tracker) {
        {
            val now = currentTimeMillis()
            if (now - tracker.lastDismissClickMs >= DISMISS_DEBOUNCE_MS) {
                tracker.lastDismissClickMs = now
                latestOnDismiss()
            }
        }
    }

    AnimatedVisibility(
        visible = dialogType != TopBarDialogType.NONE,
        enter = MODAL_OVERLAY_ENTER,
        exit = MODAL_OVERLAY_EXIT
    ) {
        val colors = ImperialTheme.colors
        val backdropColor = remember(colors.isDark) {
            BlackPen.copy(alpha = if (colors.isDark) 0.85f else 0.50f)
        }
        val modalBgColor = colors.modalBackground
        val borderColor = colors.borderSubtle
        val renderedDialogType = tracker.lastDialogType

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropColor)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = debouncedDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 700.dp)
                    .heightIn(min = 340.dp, max = 640.dp)
                    .animateEnterExit(
                        enter = MODAL_CARD_ENTER,
                        exit = MODAL_CARD_EXIT
                    )
                    .clip(MODAL_CARD_SHAPE)
                    .drawWithCache {
                        val cornerPx = MODAL_CARD_CORNER.toPx()
                        val fillRadius = CornerRadius(cornerPx)
                        val strokePx = MODAL_BORDER_WIDTH.toPx()
                        val halfStroke = strokePx * 0.5f
                        val borderTopLeft = Offset(halfStroke, halfStroke)
                        val borderSize = Size(
                            width = (size.width - strokePx).coerceAtLeast(0f),
                            height = (size.height - strokePx).coerceAtLeast(0f)
                        )
                        val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                        val borderStroke = Stroke(width = strokePx)

                        onDrawBehind {
                            drawRoundRect(color = modalBgColor, cornerRadius = fillRadius)
                            drawRoundRect(
                                color = borderColor,
                                topLeft = borderTopLeft,
                                size = borderSize,
                                cornerRadius = borderRadius,
                                style = borderStroke
                            )
                        }
                    }
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        enabled = false,
                        onClick = {}
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (renderedDialogType) {
                        TopBarDialogType.LANGUAGE -> {
                            val activeLanguage = selections["Language"] ?: stringResource(Res.string.lang_english)
                            LanguagesModal(
                                activeLanguage = activeLanguage,
                                scrollEvent = scrollEvent,
                                onScrollStatusChanged = onScrollStatusChanged,
                                onLanguageSelected = onLanguageSelected,
                                onDismiss = debouncedDismiss
                            )
                        }
                        TopBarDialogType.MESSAGES -> MessagesModal()
                        TopBarDialogType.MY_ORDERS -> MyOrdersModal(
                            pastOrders = pastOrders,
                            scrollEvent = scrollEvent,
                            onScrollStatusChanged = onScrollStatusChanged,
                            onCancelOrder = onCancelOrder
                        )
                        TopBarDialogType.NONE -> Unit
                    }
                }

                // Close Pill Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .clip(CLOSE_PILL_SHAPE)
                        .drawWithCache {
                            val cornerPx = CLOSE_PILL_CORNER.toPx()
                            val strokePx = MODAL_BORDER_WIDTH.toPx()
                            val halfStroke = strokePx * 0.5f
                            val borderTopLeft = Offset(halfStroke, halfStroke)
                            val borderSize = Size(
                                width = (size.width - strokePx).coerceAtLeast(0f),
                                height = (size.height - strokePx).coerceAtLeast(0f)
                            )
                            val borderRadius = CornerRadius((cornerPx - halfStroke).coerceAtLeast(0f))
                            val borderStroke = Stroke(width = strokePx)

                            onDrawBehind {
                                drawRoundRect(
                                    color = borderColor,
                                    topLeft = borderTopLeft,
                                    size = borderSize,
                                    cornerRadius = borderRadius,
                                    style = borderStroke
                                )
                            }
                        }
                        .clickable(role = Role.Button, onClick = debouncedDismiss)
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.close_label),
                        style = sfTypography.titleLarge,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}
