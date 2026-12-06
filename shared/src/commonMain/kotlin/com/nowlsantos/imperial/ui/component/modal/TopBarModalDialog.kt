package com.nowlsantos.imperial.ui.component.modal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
    val activeLanguage = selections["Language"] ?: stringResource(Res.string.lang_english)
    var renderedDialogType by remember { mutableStateOf(dialogType) }
    if (dialogType != TopBarDialogType.NONE) {
        renderedDialogType = dialogType
    }

    AnimatedVisibility(
        visible = dialogType != TopBarDialogType.NONE,
        enter = fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)),
        exit = fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_EXIT_MS))
    ) {
        val colors = ImperialTheme.colors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BlackPen.copy(alpha = if (colors.isDark) 0.85f else 0.50f))
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 700.dp)
                    .heightIn(min = 340.dp, max = 640.dp)
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.94f,
                            animationSpec = ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)
                        ) + fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_ENTER_MS)),
                        exit = scaleOut(
                            targetScale = 0.94f,
                            animationSpec = ConciergeMotion.smoothTween(ConciergeMotion.MODAL_EXIT_MS)
                        ) + fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.MODAL_EXIT_MS))
                    )
                    .clickable(enabled = false) {}, // Consume clicks on card so backdrop click dismisses
                shape = RoundedCornerShape(20.dp),
                color = colors.modalBackground,
                border = BorderStroke(1.dp, colors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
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
                            TopBarDialogType.LANGUAGE -> LanguagesModal(
                                activeLanguage = activeLanguage,
                                scrollEvent = scrollEvent,
                                onScrollStatusChanged = onScrollStatusChanged,
                                onLanguageSelected = onLanguageSelected,
                                onDismiss = onDismiss
                            )
                            TopBarDialogType.MESSAGES -> MessagesModal()
                            TopBarDialogType.MY_ORDERS -> MyOrdersModal(
                                pastOrders = pastOrders,
                                scrollEvent = scrollEvent,
                                onScrollStatusChanged = onScrollStatusChanged,
                                onCancelOrder = onCancelOrder
                            )
                            else -> {}
                        }
                    }

                    // Close Pill Button
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .clickable { onDismiss() }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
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
    }
}
