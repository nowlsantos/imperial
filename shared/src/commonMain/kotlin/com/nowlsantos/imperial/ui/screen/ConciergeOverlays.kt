package com.nowlsantos.imperial.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ConciergeUiEvent
import com.nowlsantos.imperial.presentation.OrderState
import com.nowlsantos.imperial.presentation.PlacedOrder
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.lang_english
import com.nowlsantos.imperial.ui.component.modal.ConciergeMenuSheet
import com.nowlsantos.imperial.ui.component.modal.DetailBottomSheet
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.ui.component.modal.TopBarModalDialog
import org.jetbrains.compose.resources.stringResource

/**
 * Synchronously suppresses voice-triggered [ScrollEvent] IDs emitted while an overlay sits above
 * a lower layer, preventing stale scroll events from replaying when the overlay closes—without
 * allocating [androidx.compose.runtime.LaunchedEffect] coroutines or causing a 1-frame leak.
 */
internal class ScrollEventGate {
    private var suppressedPageScrollId: Long? = null
    private var suppressedSheetScrollId: Long? = null

    fun resolvePageScroll(scrollEvent: ScrollEvent?, isOverlayOpen: Boolean): ScrollEvent? {
        if (isOverlayOpen) {
            suppressedPageScrollId = scrollEvent?.id
            return null
        }
        return scrollEvent?.takeIf { it.id != suppressedPageScrollId }
    }

    fun resolveSheetScroll(
        scrollEvent: ScrollEvent?,
        hasDetailNode: Boolean,
        isDetailTopOverlay: Boolean
    ): ScrollEvent? {
        if (!hasDetailNode) return null
        if (!isDetailTopOverlay) {
            suppressedSheetScrollId = scrollEvent?.id
            return null
        }
        return scrollEvent?.takeIf { it.id != suppressedSheetScrollId }
    }
}

@Composable
internal fun ConciergeOverlays(
    currentNode: DocumentNode?,
    detailNode: DocumentNode?,
    rootChildren: List<DocumentNode>,
    navStack: List<DocumentNode>,
    actionParams: Map<String, String>?,
    roomStates: Map<String, String>,
    mediaState: Map<String, String>,
    selections: Map<String, String>,
    pastOrders: List<PlacedOrder>,
    isDarkMode: Boolean,
    isMenuOpen: Boolean,
    activeTopBarDialog: TopBarDialogType,
    rawScrollEvent: ScrollEvent?,
    sheetScrollEvent: ScrollEvent?,
    onScrollStatusChanged: (DocumentNode?, Boolean, Boolean) -> Unit,
    onEvent: (ConciergeUiEvent) -> Unit
) {
    val isTopBarDialogOpen = activeTopBarDialog != TopBarDialogType.NONE
    val isMenuTopOverlay = isMenuOpen && !isTopBarDialogOpen
    val activeOrdersCount = remember(pastOrders) {
        pastOrders.count { it.state == OrderState.CONFIRMED }
    }

    DetailBottomSheet(
        node = detailNode,
        actionParams = actionParams,
        roomStates = roomStates,
        mediaState = mediaState,
        navStack = navStack,
        scrollEvent = sheetScrollEvent,
        onScrollStatusChanged = { canDown, canUp ->
            if (!isMenuOpen && !isTopBarDialogOpen && detailNode != null) {
                onScrollStatusChanged(detailNode, canDown, canUp)
            }
        },
        onDismiss = {
            if (navStack.size > 1) {
                onEvent(ConciergeUiEvent.OnBackClicked)
            } else {
                onEvent(ConciergeUiEvent.OnHomeClicked)
            }
        }
    )

    ConciergeMenuSheet(
        visible = isMenuOpen,
        nodes = rootChildren,
        activeLanguage = selections["Language"] ?: stringResource(Res.string.lang_english),
        activeOrdersCount = activeOrdersCount,
        isDarkMode = isDarkMode,
        scrollEvent = if (isMenuTopOverlay) rawScrollEvent else null,
        onScrollStatusChanged = { canDown, canUp ->
            if (isMenuTopOverlay) {
                onScrollStatusChanged(currentNode, canDown, canUp)
            }
        },
        onDismiss = { onEvent(ConciergeUiEvent.OnMenuToggled(false)) },
        onHomeClick = { onEvent(ConciergeUiEvent.OnHomeClicked) },
        onNodeClick = { onEvent(ConciergeUiEvent.OnNodeSelected(it)) },
        onOpenModal = { onEvent(ConciergeUiEvent.OnTopBarDialogChanged(it)) },
        onThemeToggle = { onEvent(ConciergeUiEvent.OnThemeToggled) }
    )

    TopBarModalDialog(
        dialogType = activeTopBarDialog,
        selections = selections,
        pastOrders = pastOrders,
        scrollEvent = if (isTopBarDialogOpen) rawScrollEvent else null,
        onScrollStatusChanged = { canDown, canUp ->
            if (isTopBarDialogOpen) {
                onScrollStatusChanged(currentNode, canDown, canUp)
            }
        },
        onLanguageSelected = { onEvent(ConciergeUiEvent.OnLanguageSelected(it)) },
        onCancelOrder = { onEvent(ConciergeUiEvent.OnCancelOrder(it)) },
        onDismiss = { onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.NONE)) }
    )
}
