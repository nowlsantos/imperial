package com.nowlsantos.imperial.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowlsantos.common.ActionIntent
import com.nowlsantos.common.ActionType
import com.nowlsantos.common.UiTemplate
import com.nowlsantos.imperial.presentation.ConciergeUiEvent
import kotlinx.coroutines.launch
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.presentation.OrderState
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.back_label
import com.nowlsantos.imperial.resources.connecting_residence
import com.nowlsantos.imperial.resources.lang_english
import com.nowlsantos.imperial.resources.menu_back_to_main
import com.nowlsantos.imperial.resources.open_menu_label
import com.nowlsantos.imperial.resources.the_imperial
import com.nowlsantos.imperial.resources.tv_control_title
import com.nowlsantos.imperial.ui.component.CategoryGrid
import com.nowlsantos.imperial.ui.component.ChoiceList
import com.nowlsantos.imperial.ui.component.DetailView
import com.nowlsantos.imperial.ui.component.OrderSummaryView
import com.nowlsantos.imperial.ui.component.RibbonHub
import com.nowlsantos.imperial.ui.component.media.MediaHubView
import com.nowlsantos.imperial.ui.component.modal.DetailBottomSheet
import com.nowlsantos.imperial.ui.component.modal.HamburgerMenuSheet
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.ui.component.modal.TopBarModalDialog
import com.nowlsantos.imperial.ui.component.room.RoomControlDashboardView
import com.nowlsantos.imperial.ui.component.selection.SelectionView
import com.nowlsantos.imperial.ui.component.widget.ArisVoiceIndicator
import com.nowlsantos.imperial.ui.theme.ConciergeMotion
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

@Composable
fun ConciergeScreen(
    viewModel: ConciergeViewModel
) {
    val colors = ImperialTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentNode = uiState.currentNode
    val detailNode = currentNode?.takeIf { it.uiTemplate == UiTemplate.DETAIL_VIEW }
    val activeStack = if (uiState.navStack.isNotEmpty()) {
        uiState.navStack
    } else if (currentNode != null) {
        listOf(currentNode)
    } else {
        emptyList()
    }
    val pageStack = if (detailNode != null && activeStack.size > 1) {
        activeStack.dropLast(1)
    } else {
        activeStack
    }
    val pageNode = pageStack.lastOrNull() ?: currentNode
    val isMainHub = pageStack.size <= 1 || pageNode?.uiTemplate == UiTemplate.RIBBON_HUB
    val rootChildren = uiState.navStack.firstOrNull()?.children ?: currentNode?.children.orEmpty()
    val isTopBarDialogOpen = uiState.activeTopBarDialog != TopBarDialogType.NONE
    val isMenuTopOverlay = uiState.isMenuOpen && !isTopBarDialogOpen
    val isDetailTopOverlay = detailNode != null && !uiState.isMenuOpen && !isTopBarDialogOpen
    val isOverlayOpen = detailNode != null || uiState.isMenuOpen || isTopBarDialogOpen

    var suppressedScrollId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(isOverlayOpen, uiState.scrollEvent?.id) {
        if (isOverlayOpen) {
            suppressedScrollId = uiState.scrollEvent?.id
        }
    }
    val pageScrollEvent = if (!isOverlayOpen && uiState.scrollEvent?.id != suppressedScrollId) {
        uiState.scrollEvent
    } else {
        null
    }

    var suppressedSheetScrollId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(isDetailTopOverlay, detailNode, uiState.scrollEvent?.id) {
        if (detailNode != null && !isDetailTopOverlay) {
            suppressedSheetScrollId = uiState.scrollEvent?.id
        }
    }
    val sheetScrollEvent = if (isDetailTopOverlay && uiState.scrollEvent?.id != suppressedSheetScrollId) {
        uiState.scrollEvent
    } else {
        null
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(uiState.error) {
        uiState.error?.let { errorMsg ->
            viewModel.onEvent(ConciergeUiEvent.OnErrorDismissed)
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = errorMsg,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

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
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        color = colors.background
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Back Button on sub-screens; spacer on MainScreen so title stays centered
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !isMainHub,
                                    enter = fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)) +
                                        slideInHorizontally(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS)) { -it / 2 },
                                    exit = fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)) +
                                        slideOutHorizontally(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)) { -it / 2 }
                                ) {
                                    IconButton(
                                        onClick = { viewModel.onEvent(ConciergeUiEvent.OnBackClicked) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(Res.string.back_label),
                                            tint = colors.textPrimary
                                        )
                                    }
                                }
                            }

                            // Center: Screen title ("THE IMPERIAL" on MainScreen, "TV control" on TV, node name elsewhere)
                            val isTvScreen = pageNode?.uiTemplate == UiTemplate.MEDIA_HUB
                            val topBarTitle = when {
                                isMainHub -> stringResource(Res.string.the_imperial)
                                isTvScreen -> stringResource(Res.string.tv_control_title)
                                else -> pageNode?.name ?: stringResource(Res.string.the_imperial)
                            }
                            AnimatedContent(
                                targetState = topBarTitle to isMainHub,
                                modifier = Modifier.weight(1f),
                                transitionSpec = {
                                    fadeIn(ConciergeMotion.smoothTween(ConciergeMotion.FADE_IN_MS))
                                        .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
                                        .using(SizeTransform(clip = false))
                                },
                                contentAlignment = Alignment.Center,
                                label = "topBarTitle"
                            ) { (titleText, mainHubMode) ->
                                Text(
                                    text = titleText,
                                    modifier = Modifier.fillMaxWidth(),
                                    color = if (mainHubMode) colors.mainHubTitle else colors.accentGold,
                                    fontFamily = sfTypography.titleMedium.fontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = if (mainHubMode) 18.sp else 17.sp,
                                    letterSpacing = if (mainHubMode) 2.5.sp else 0.3.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }

                            // Right: Hamburger Menu icon
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                IconButton(
                                    onClick = { viewModel.onEvent(ConciergeUiEvent.OnMenuToggled(true)) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = stringResource(Res.string.open_menu_label),
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(colors.background)
            ) {
                AnimatedContent(
                    targetState = uiState.isLoading || currentNode == null,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        fadeIn(ConciergeMotion.smoothTween(400))
                            .togetherWith(fadeOut(ConciergeMotion.smoothTween(ConciergeMotion.FADE_OUT_MS)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "loadingTransition"
                ) { isShowingLoading ->
                    if (isShowingLoading || currentNode == null) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = colors.accentGold,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = stringResource(Res.string.connecting_residence),
                                style = sfTypography.titleMedium,
                                color = colors.accentGold.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.2.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    } else {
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

                                val spec = ConciergeMotion.pageSpec<androidx.compose.ui.unit.IntOffset>()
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
                            val node = stack.lastOrNull() ?: pageNode ?: currentNode
                            if (node.uiTemplate == UiTemplate.RIBBON_HUB) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.background)
                            ) {
                                RibbonHub(
                                    nodes = node.children,
                                    isListening = uiState.isListening,
                                    isSpeaking = uiState.isSpeaking,
                                    isStreaming = uiState.isStreaming,
                                    voiceVolume = uiState.voiceVolume,
                                    scrollEvent = pageScrollEvent,
                                    onScrollStatusChanged = { canDown, canUp ->
                                        if (!isOverlayOpen) {
                                            viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                        }
                                    },
                                    onNodeClick = { viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(it)) },
                                    onPenchatClick = {
                                        viewModel.onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.MESSAGES))
                                    },
                                    onMicClick = { viewModel.onEvent(ConciergeUiEvent.OnMicClicked) }
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.background)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        when (node.uiTemplate) {
                                            UiTemplate.ROOM_CONTROLS -> RoomControlDashboardView(
                                                node = node,
                                                roomStates = uiState.roomStates,
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                onRoomControlChange = { category, target, value ->
                                                    viewModel.onEvent(ConciergeUiEvent.OnRoomControlChanged(category, target, value))
                                                }
                                            )

                                            UiTemplate.MEDIA_HUB -> MediaHubView(
                                                node = node,
                                                mediaState = uiState.mediaState,
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                onMediaControlClick = { category, action, item ->
                                                    viewModel.processActionIntent(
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
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                onNodeClick = { viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(it)) }
                                            )

                                            UiTemplate.CHOICE_LIST -> ChoiceList(
                                                title = node.name,
                                                nodes = node.children,
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                onNodeClick = { viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(it)) }
                                            )

                                            UiTemplate.SELECTION_VIEW -> SelectionView(
                                                node = node,
                                                currentSelections = uiState.selections,
                                                onSelectionChange = { g, o -> viewModel.onEvent(ConciergeUiEvent.OnSelectionChanged(g, o)) },
                                                onOrderClick = { viewModel.onEvent(ConciergeUiEvent.OnSubmitOrder) },
                                                department = uiState.navStack.getOrNull(1)?.name ?: "Service",
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                expandedGroupIndices = uiState.expandedSelectionGroups,
                                                focusedGroupEvent = uiState.focusedSelectionGroup,
                                                onToggleGroupExpand = { groupIndex ->
                                                    viewModel.onEvent(ConciergeUiEvent.OnToggleSelectionGroup(groupIndex))
                                                }
                                            )

                                            UiTemplate.DETAIL_VIEW -> DetailView(
                                                node = node,
                                                actionParams = uiState.actionParams,
                                                roomStates = uiState.roomStates,
                                                mediaState = uiState.mediaState,
                                                navStack = uiState.navStack,
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                }
                                            )

                                            UiTemplate.ORDER_SUMMARY -> OrderSummaryView(
                                                node = node,
                                                selections = uiState.selections,
                                                orderTitle = stack.getOrNull(stack.size - 2)?.name ?: node.name,
                                                isConfirmed = uiState.isOrderConfirmed,
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                onConfirm = { viewModel.onEvent(ConciergeUiEvent.OnConfirmOrder) },
                                                onViewOrders = {
                                                    viewModel.onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.MY_ORDERS))
                                                },
                                                onHomeClick = { viewModel.onEvent(ConciergeUiEvent.OnHomeClicked) }
                                            )

                                            else -> RibbonHub(
                                                nodes = node.children,
                                                isListening = uiState.isListening,
                                                isSpeaking = uiState.isSpeaking,
                                                isStreaming = uiState.isStreaming,
                                                voiceVolume = uiState.voiceVolume,
                                                scrollEvent = pageScrollEvent,
                                                onScrollStatusChanged = { canDown, canUp ->
                                                    if (!isOverlayOpen) {
                                                        viewModel.onScrollStatusChanged(node, canDown = canDown, canUp = canUp)
                                                    }
                                                },
                                                onNodeClick = { viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(it)) },
                                                onPenchatClick = {
                                                    viewModel.onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.MESSAGES))
                                                },
                                                onMicClick = { viewModel.onEvent(ConciergeUiEvent.OnMicClicked) }
                                            )
                                        }
                                    }
                                }

                                // Docked sub-screen bottom bar (slides cleanly with the page without resizing Scaffold)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp),
                                    color = colors.scrimBottomBar
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = colors.dividerSubtle
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                ArisVoiceIndicator(
                                                    isListening = uiState.isListening,
                                                    isSpeaking = uiState.isSpeaking,
                                                    isStreaming = uiState.isStreaming,
                                                    voiceVolume = uiState.voiceVolume,
                                                    onClick = { viewModel.onEvent(ConciergeUiEvent.OnMicClicked) }
                                                )
                                            }

                                            Surface(
                                                modifier = Modifier.size(42.dp),
                                                shape = CircleShape,
                                                color = colors.textPrimary.copy(alpha = 0.12f),
                                                onClick = { viewModel.onEvent(ConciergeUiEvent.OnHomeClicked) }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Home,
                                                        contentDescription = stringResource(Res.string.menu_back_to_main),
                                                        tint = colors.accentGold,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }

        // 3. Leaf Detail Bottom Sheet (smooth portrait overlay over parent list)
        DetailBottomSheet(
            node = detailNode,
            actionParams = uiState.actionParams,
            roomStates = uiState.roomStates,
            mediaState = uiState.mediaState,
            navStack = uiState.navStack,
            scrollEvent = sheetScrollEvent,
            onScrollStatusChanged = { canDown, canUp ->
                if (!uiState.isMenuOpen && !isTopBarDialogOpen) {
                    detailNode?.let { viewModel.onScrollStatusChanged(it, canDown = canDown, canUp = canUp) }
                }
            },
            onDismiss = {
                if (uiState.navStack.size > 1) {
                    viewModel.onEvent(ConciergeUiEvent.OnBackClicked)
                } else {
                    viewModel.onEvent(ConciergeUiEvent.OnHomeClicked)
                }
            }
        )

        // 4. Hamburger Menu Bottom Sheet (matches Menu Screen design)
        HamburgerMenuSheet(
            visible = uiState.isMenuOpen,
            nodes = rootChildren,
            activeLanguage = uiState.selections["Language"] ?: stringResource(Res.string.lang_english),
            activeOrdersCount = uiState.pastOrders.count { it.state == OrderState.CONFIRMED },
            isDarkMode = uiState.isDarkMode,
            scrollEvent = if (isMenuTopOverlay) uiState.scrollEvent else null,
            onScrollStatusChanged = { canDown, canUp ->
                if (isMenuTopOverlay) {
                    viewModel.onScrollStatusChanged(currentNode, canDown = canDown, canUp = canUp)
                }
            },
            onDismiss = { viewModel.onEvent(ConciergeUiEvent.OnMenuToggled(false)) },
            onHomeClick = { viewModel.onEvent(ConciergeUiEvent.OnHomeClicked) },
            onNodeClick = { viewModel.onEvent(ConciergeUiEvent.OnNodeSelected(it)) },
            onOpenModal = { viewModel.onEvent(ConciergeUiEvent.OnTopBarDialogChanged(it)) },
            onThemeToggle = { viewModel.onEvent(ConciergeUiEvent.OnThemeToggled) }
        )

        // 4. TopBar Modal Dialog (Languages, My Orders, Messages / Penchat)
        TopBarModalDialog(
            dialogType = uiState.activeTopBarDialog,
            selections = uiState.selections,
            pastOrders = uiState.pastOrders,
            scrollEvent = if (isTopBarDialogOpen) uiState.scrollEvent else null,
            onScrollStatusChanged = { canDown, canUp ->
                if (isTopBarDialogOpen) {
                    viewModel.onScrollStatusChanged(currentNode, canDown = canDown, canUp = canUp)
                }
            },
            onLanguageSelected = { viewModel.onEvent(ConciergeUiEvent.OnLanguageSelected(it)) },
            onCancelOrder = { viewModel.onEvent(ConciergeUiEvent.OnCancelOrder(it)) },
            onDismiss = { viewModel.onEvent(ConciergeUiEvent.OnTopBarDialogChanged(TopBarDialogType.NONE)) }
        )
    }
}
