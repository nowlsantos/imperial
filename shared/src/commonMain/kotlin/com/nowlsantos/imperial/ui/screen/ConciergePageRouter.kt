package com.nowlsantos.imperial.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.ActionIntent
import com.nowlsantos.common.ActionType
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import com.nowlsantos.imperial.presentation.ConciergeUiEvent
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.presentation.SelectionGroupFocusEvent
import com.nowlsantos.imperial.ui.component.CategoryGrid
import com.nowlsantos.imperial.ui.component.ChoiceList
import com.nowlsantos.imperial.ui.component.DetailView
import com.nowlsantos.imperial.ui.component.OrderSummaryView
import com.nowlsantos.imperial.ui.component.RibbonHub
import com.nowlsantos.imperial.ui.component.media.MediaHubView
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.ui.component.room.RoomControlDashboardView
import com.nowlsantos.imperial.ui.component.selection.SelectionView
import com.nowlsantos.imperial.ui.theme.ConciergeMotion

private val SUB_SCREEN_TEMPLATES = setOf(
    UiTemplate.ROOM_CONTROLS,
    UiTemplate.MEDIA_HUB,
    UiTemplate.CATEGORY_GRID,
    UiTemplate.CHOICE_LIST,
    UiTemplate.SELECTION_VIEW,
    UiTemplate.DETAIL_VIEW,
    UiTemplate.ORDER_SUMMARY
)

@Composable
internal fun ConciergePageRouter(
    pageStack: List<DocumentNode>,
    fallbackNode: DocumentNode,
    navStack: List<DocumentNode>,
    isListening: Boolean,
    isSpeaking: Boolean,
    isStreaming: Boolean,
    voiceVolume: Float,
    roomStates: Map<String, String>,
    mediaState: Map<String, String>,
    selections: Map<String, String>,
    actionParams: Map<String, String>?,
    isOrderConfirmed: Boolean,
    isMediaFilterExpanded: Boolean,
    expandedSelectionGroups: Set<Int>?,
    focusedSelectionGroup: SelectionGroupFocusEvent?,
    pageScrollEvent: ScrollEvent?,
    isOverlayOpen: Boolean,
    onScrollStatusChanged: (DocumentNode?, Boolean, Boolean) -> Unit,
    onMediaIntent: (ActionIntent) -> Unit,
    onEvent: (ConciergeUiEvent) -> Unit
) {
    val onNodeSelected = remember(onEvent) {
        { selected: DocumentNode -> onEvent(ConciergeUiEvent.OnNodeSelected(selected)) }
    }
    val onMicClick = remember(onEvent) {
        { onEvent(ConciergeUiEvent.OnMicClicked) }
    }
    val onHomeClick = remember(onEvent) {
        { onEvent(ConciergeUiEvent.OnHomeClicked) }
    }
    val onPenchatClick = remember(onEvent) {
        { onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.MESSAGES)) }
    }
    val onMediaFilterExpandChange = remember(onEvent) {
        { expanded: Boolean -> onEvent(ConciergeUiEvent.OnMediaFilterExpandedChanged(expanded)) }
    }

    AnimatedContent(
        targetState = pageStack,
        contentKey = { stack -> stack.joinToString("/") { it.name } },
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds(),
        transitionSpec = {
            val initialTop = initialState.lastOrNull()
            val targetTop = targetState.lastOrNull()

            val isForwardFromMain = initialTop?.uiTemplate == UiTemplate.RIBBON_HUB &&
                targetTop?.uiTemplate != UiTemplate.RIBBON_HUB
            val isHomeNav = targetTop?.uiTemplate == UiTemplate.RIBBON_HUB &&
                initialTop?.uiTemplate != UiTemplate.RIBBON_HUB
            val isPopBack = targetState.size < initialState.size &&
                targetTop != null &&
                initialState.any { it.name == targetTop.name }
            val isBack = !isForwardFromMain && (isHomeNav || isPopBack)

            val spec = ConciergeMotion.pageSpec<IntOffset>()
            if (isBack) {
                slideInHorizontally(animationSpec = spec) { fullWidth -> -fullWidth }
                    .togetherWith(slideOutHorizontally(animationSpec = spec) { fullWidth -> fullWidth })
                    .using(SizeTransform(clip = false))
            } else {
                slideInHorizontally(animationSpec = spec) { fullWidth -> fullWidth }
                    .togetherWith(slideOutHorizontally(animationSpec = spec) { fullWidth -> -fullWidth })
                    .using(SizeTransform(clip = false))
            }
        },
        label = "nav"
    ) { stack ->
        val node = stack.lastOrNull() ?: fallbackNode
        val reportPageScroll = remember(node, isOverlayOpen, onScrollStatusChanged) {
            { canDown: Boolean, canUp: Boolean ->
                if (!isOverlayOpen) {
                    onScrollStatusChanged(node, canDown, canUp)
                }
            }
        }

        if (node.uiTemplate !in SUB_SCREEN_TEMPLATES) {
            RibbonHub(
                nodes = node.children,
                isListening = isListening,
                isSpeaking = isSpeaking,
                isStreaming = isStreaming,
                voiceVolume = voiceVolume,
                scrollEvent = pageScrollEvent,
                onScrollStatusChanged = reportPageScroll,
                onNodeClick = onNodeSelected,
                onPenchatClick = onPenchatClick,
                onMicClick = onMicClick
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    when (node.uiTemplate) {
                        UiTemplate.ROOM_CONTROLS -> RoomControlDashboardView(
                            node = node,
                            roomStates = roomStates,
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll,
                            onRoomControlChange = { category, target, value ->
                                onEvent(ConciergeUiEvent.OnRoomControlChanged(category, target, value))
                            }
                        )

                        UiTemplate.MEDIA_HUB -> MediaHubView(
                            node = node,
                            mediaState = mediaState,
                            isFilterDropdownExpanded = isMediaFilterExpanded,
                            onFilterDropdownExpandChange = onMediaFilterExpandChange,
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll,
                            onMediaControlClick = { category, action, item ->
                                onMediaIntent(
                                    ActionIntent(
                                        actionType = ActionType.MEDIA_CONTROL,
                                        category = category,
                                        value = action,
                                        targetSection = item
                                    )
                                )
                            }
                        )

                        UiTemplate.CATEGORY_GRID -> CategoryGrid(
                            title = node.name,
                            nodes = node.children,
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll,
                            onNodeClick = onNodeSelected
                        )

                        UiTemplate.CHOICE_LIST -> ChoiceList(
                            title = node.name,
                            nodes = node.children,
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll,
                            onNodeClick = onNodeSelected
                        )

                        UiTemplate.SELECTION_VIEW -> SelectionView(
                            node = node,
                            currentSelections = selections,
                            onSelectionChange = { g, o -> onEvent(ConciergeUiEvent.OnSelectionChanged(g, o)) },
                            onOrderClick = { onEvent(ConciergeUiEvent.OnSubmitOrder) },
                            department = navStack.getOrNull(1)?.name ?: "Service",
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll,
                            expandedGroupIndices = expandedSelectionGroups,
                            focusedGroupEvent = focusedSelectionGroup,
                            onToggleGroupExpand = { groupIndex ->
                                onEvent(ConciergeUiEvent.OnToggleSelectionGroup(groupIndex))
                            }
                        )

                        UiTemplate.DETAIL_VIEW -> DetailView(
                            node = node,
                            actionParams = actionParams,
                            roomStates = roomStates,
                            mediaState = mediaState,
                            navStack = navStack,
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll
                        )

                        UiTemplate.ORDER_SUMMARY -> OrderSummaryView(
                            node = node,
                            selections = selections,
                            orderTitle = stack.getOrNull(stack.size - 2)?.name ?: node.name,
                            isConfirmed = isOrderConfirmed,
                            scrollEvent = pageScrollEvent,
                            onScrollStatusChanged = reportPageScroll,
                            onConfirm = { onEvent(ConciergeUiEvent.OnConfirmOrder) },
                            onViewOrders = {
                                onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.MY_ORDERS))
                            },
                            onHomeClick = onHomeClick
                        )
                    }
                }

                ConciergeSubScreenBottomBar(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isStreaming = isStreaming,
                    voiceVolume = voiceVolume,
                    onMicClick = onMicClick,
                    onHomeClick = onHomeClick
                )
            }
        }
    }
}
