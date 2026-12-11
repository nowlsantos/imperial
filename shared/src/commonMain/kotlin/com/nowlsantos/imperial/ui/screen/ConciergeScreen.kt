package com.nowlsantos.imperial.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowlsantos.common.ActionIntent
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import com.nowlsantos.imperial.presentation.ConciergeUiEvent
import com.nowlsantos.imperial.presentation.ConciergeUiState
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.the_imperial
import com.nowlsantos.imperial.resources.tv_control_title
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun ConciergeScreen(
    viewModel: ConciergeViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = remember(viewModel) { { event: ConciergeUiEvent -> viewModel.onEvent(event) } }
    val onMediaIntent = remember(viewModel) {
        { intent: ActionIntent ->
            viewModel.processActionIntent(intent)
            Unit
        }
    }
    val onScrollStatusChanged = remember(viewModel) {
        { node: DocumentNode?, canDown: Boolean, canUp: Boolean ->
            viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
        }
    }

    ConciergeScreenContent(
        uiState = uiState,
        onEvent = onEvent,
        onMediaIntent = onMediaIntent,
        onScrollStatusChanged = onScrollStatusChanged
    )
}

@Composable
fun ConciergeScreenContent(
    uiState: ConciergeUiState,
    onEvent: (ConciergeUiEvent) -> Unit,
    onMediaIntent: (ActionIntent) -> Unit = {},
    onScrollStatusChanged: (DocumentNode?, Boolean, Boolean) -> Unit = { _, _, _ -> }
) {
    val colors = ImperialTheme.colors
    val currentNode = uiState.currentNode
    val detailNode = currentNode?.takeIf { it.uiTemplate == UiTemplate.DETAIL_VIEW }

    val pageStack = remember(uiState.navStack, currentNode) {
        val activeStack = when {
            uiState.navStack.isNotEmpty() -> uiState.navStack
            currentNode != null -> listOf(currentNode)
            else -> emptyList()
        }
        if (detailNode != null && activeStack.size > 1) {
            activeStack.dropLast(1)
        } else {
            activeStack
        }
    }

    val pageNode = pageStack.lastOrNull() ?: currentNode
    val isMainHub = pageStack.size <= 1 || pageNode?.uiTemplate == UiTemplate.RIBBON_HUB
    val rootChildren = uiState.navStack.firstOrNull()?.children ?: currentNode?.children.orEmpty()
    val isTopBarDialogOpen = uiState.activeTopBarDialog != TopBarDialogType.NONE
    val isDetailTopOverlay = detailNode != null && !uiState.isMenuOpen && !isTopBarDialogOpen
    val isOverlayOpen = detailNode != null || uiState.isMenuOpen || isTopBarDialogOpen

    val scrollGate = remember { ScrollEventGate() }
    val pageScrollEvent = scrollGate.resolvePageScroll(uiState.scrollEvent, isOverlayOpen)
    val sheetScrollEvent = scrollGate.resolveSheetScroll(
        scrollEvent = uiState.scrollEvent,
        hasDetailNode = detailNode != null,
        isDetailTopOverlay = isDetailTopOverlay
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val errorMsg = uiState.error
    if (errorMsg != null) {
        LaunchedEffect(errorMsg) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = errorMsg,
                duration = SnackbarDuration.Short
            )
            onEvent(ConciergeUiEvent.OnErrorDismissed)
        }
    }

    val onBackClick = remember(onEvent) { { onEvent(ConciergeUiEvent.OnBackClicked) } }
    val onOpenMenuClick = remember(onEvent) { { onEvent(ConciergeUiEvent.OnMenuToggled(true)) } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Scaffold(
            containerColor = colors.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.cardSurface,
                        contentColor = colors.textPrimary,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(insets = WindowInsets.safeDrawing),
            topBar = {
                if (!uiState.isLoading) {
                    val isTvScreen = pageNode?.uiTemplate == UiTemplate.MEDIA_HUB
                    val topBarTitle = when {
                        isMainHub -> stringResource(Res.string.the_imperial)
                        isTvScreen -> stringResource(Res.string.tv_control_title)
                        else -> pageNode?.name ?: stringResource(Res.string.the_imperial)
                    }
                    ConciergeTopBar(
                        title = topBarTitle,
                        isMainHub = isMainHub,
                        onBackClick = onBackClick,
                        onMenuClick = onOpenMenuClick
                    )
                }
            }
        ) { innerPadding ->
            AnimatedContent(
                targetState = uiState.isLoading || currentNode == null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                transitionSpec = {
                    fadeIn(ConciergeMotion.smoothTween(400))
                        .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
                        .using(SizeTransform(clip = false))
                },
                label = "loadingTransition"
            ) { isShowingLoading ->
                if (isShowingLoading || currentNode == null) {
                    ConciergeLoadingView()
                } else {
                    ConciergePageRouter(
                        pageStack = pageStack,
                        fallbackNode = pageNode ?: currentNode,
                        navStack = uiState.navStack,
                        isListening = uiState.isListening,
                        isSpeaking = uiState.isSpeaking,
                        isStreaming = uiState.isStreaming,
                        voiceVolume = uiState.voiceVolume,
                        roomStates = uiState.roomStates,
                        mediaState = uiState.mediaState,
                        selections = uiState.selections,
                        actionParams = uiState.actionParams,
                        isOrderConfirmed = uiState.isOrderConfirmed,
                        isMediaFilterExpanded = uiState.isMediaFilterExpanded && !isOverlayOpen,
                        expandedSelectionGroups = uiState.expandedSelectionGroups,
                        focusedSelectionGroup = uiState.focusedSelectionGroup,
                        pageScrollEvent = pageScrollEvent,
                        isOverlayOpen = isOverlayOpen,
                        onScrollStatusChanged = onScrollStatusChanged,
                        onMediaIntent = onMediaIntent,
                        onEvent = onEvent
                    )
                }
            }
        }

        ConciergeOverlays(
            currentNode = currentNode,
            detailNode = detailNode,
            rootChildren = rootChildren,
            navStack = uiState.navStack,
            actionParams = uiState.actionParams,
            roomStates = uiState.roomStates,
            mediaState = uiState.mediaState,
            selections = uiState.selections,
            pastOrders = uiState.pastOrders,
            isDarkMode = uiState.isDarkMode,
            isMenuOpen = uiState.isMenuOpen,
            activeTopBarDialog = uiState.activeTopBarDialog,
            rawScrollEvent = uiState.scrollEvent,
            sheetScrollEvent = sheetScrollEvent,
            onScrollStatusChanged = onScrollStatusChanged,
            onEvent = onEvent
        )
    }
}
