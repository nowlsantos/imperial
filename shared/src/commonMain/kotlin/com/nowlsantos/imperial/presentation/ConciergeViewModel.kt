package com.nowlsantos.imperial.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nowlsantos.imperial.domain.intent.ActionIntentProcessor
import com.nowlsantos.imperial.domain.navigation.NodeNavigationEngine
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
import com.nowlsantos.imperial.domain.sync.BrainConnectionWatchdog
import com.nowlsantos.imperial.domain.sync.SyncResult
import com.nowlsantos.imperial.platform.getPlatformBooleanPreference
import com.nowlsantos.imperial.platform.ioDispatcher
import com.nowlsantos.imperial.platform.requestRecordAudioPermission
import com.nowlsantos.imperial.platform.setPlatformBooleanPreference
import com.nowlsantos.imperial.presentation.coordinator.GeminiLiveActionCoordinator
import com.nowlsantos.imperial.repository.ConciergeRepository
import com.nowlsantos.imperial.speech.GeminiLiveManager
import com.nowlsantos.imperial.speech.GeminiLiveState
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.imperial.utils.buildPlacedOrder
import com.nowlsantos.common.ActionIntent
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds

class ConciergeViewModel(
    private val geminiLiveManager: GeminiLiveManager,
    private val repository: ConciergeRepository,
    private val navigationEngine: NodeNavigationEngine = NodeNavigationEngine(),
    private val intentProcessor: ActionIntentProcessor = ActionIntentProcessor(navigationEngine),
    private val watchdog: BrainConnectionWatchdog = BrainConnectionWatchdog(repository, navigationEngine),
    private val actionCoordinator: GeminiLiveActionCoordinator = GeminiLiveActionCoordinator(
        geminiLiveManager = geminiLiveManager,
        intentProcessor = intentProcessor,
        navigationEngine = navigationEngine
    ),
    initialRootTree: DocumentNode? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ConciergeUiState(
            isLoading = initialRootTree == null,
            isDarkMode = getPlatformBooleanPreference(THEME_PREF_KEY, defaultValue = true)
        )
    )
    val uiState: StateFlow<ConciergeUiState> = _uiState.asStateFlow()

    private var watchdogJob: Job? = null
    private var orderResetJob: Job? = null

    @Volatile
    private var isSyncInProgress = false

    @Volatile
    private var isStartupLoading = true

    @Volatile
    private var rootTree: DocumentNode? = initialRootTree

    init {
        isStartupLoading = false
        rootTree?.let { root ->
            val devPath = listOf(root)
            _uiState.update { state ->
                state.copy(
                    currentNode = root,
                    navStack = devPath,
                    responseText = root.content,
                    isLoading = false
                )
            }
        }

        actionCoordinator.bindCallbacks(
            updateState = { transform -> _uiState.update(transform) },
            getState = { _uiState.value },
            getRootNode = { getRootNode() },
            launchCoroutine = { block -> viewModelScope.launch { block() } }
        )
        observeGeminiState()
        startWatchdog()
    }

    override fun onCleared() {
        super.onCleared()
        watchdogJob?.cancel()
        orderResetJob?.cancel()
        actionCoordinator.unbindCallbacks()
        geminiLiveManager.stopSession(reWarmup = false)
    }

    fun onAppBackgrounded() {
        geminiLiveManager.stopSession(reWarmup = false)
    }

    fun onAppForegrounded() {
        if (_uiState.value.currentNode != null) {
            geminiLiveManager.warmupSession()
        }
    }

    private fun getRootNode(): DocumentNode? {
        return rootTree ?: _uiState.value.navStack.firstOrNull() ?: _uiState.value.currentNode
    }

    fun onScrollStatusChanged(@Suppress("UNUSED_PARAMETER") node: DocumentNode?, canDown: Boolean, canUp: Boolean) {
        _uiState.update { current ->
            if (current.canScrollDown == canDown && current.canScrollUp == canUp) {
                current
            } else {
                current.copy(canScrollDown = canDown, canScrollUp = canUp)
            }
        }
    }

    fun processActionIntent(intent: ActionIntent): String {
        var feedbackResult = ""
        _uiState.update { current ->
            val result = intentProcessor.processActionIntent(intent, current, getRootNode())
            feedbackResult = result.feedback
            result.newState
        }
        return feedbackResult
    }

    private fun observeGeminiState() {
        viewModelScope.launch {
            geminiLiveManager.state.collect { state ->
                when (state) {
                    is GeminiLiveState.Connecting -> {
                        _uiState.update { it.copy(isStreaming = true) }
                    }
                    is GeminiLiveState.Listening -> {
                        _uiState.update { it.copy(isListening = true, isSpeaking = false, isStreaming = false) }
                    }
                    is GeminiLiveState.Speaking -> {
                        _uiState.update { it.copy(isSpeaking = true, isListening = false, isStreaming = false) }
                    }
                    is GeminiLiveState.Error -> {
                        _uiState.update { it.copy(error = state.message, isStreaming = false) }
                    }
                    is GeminiLiveState.Idle -> {
                        _uiState.update { it.copy(isListening = false, isSpeaking = false, isStreaming = false) }
                    }
                }
            }
        }
    }

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = viewModelScope.launch(ioDispatcher) {
            while (isActive && _uiState.value.currentNode == null) {
                if (!isSyncInProgress) {
                    performInitialSync()
                }
                if (_uiState.value.currentNode != null) break
                delay(15.seconds)
            }
        }
    }

    private suspend fun performInitialSync() {
        if (isSyncInProgress) return
        isSyncInProgress = true
        _uiState.update { it.copy(isLoading = true) }

        val devStartTarget = "Home"
        when (val result = watchdog.performInitialSync(devStartTarget)) {
            is SyncResult.Success -> {
                rootTree = result.rootNode
                _uiState.update { state ->
                    state.copy(
                        isLoading = isStartupLoading,
                        isServerConnected = result.isServerConnected,
                        currentNode = result.startNode,
                        navStack = result.devPath,
                        responseText = result.responseText
                    )
                }
                geminiLiveManager.warmupSession()
            }
            is SyncResult.Failure -> {
                _uiState.update { state ->
                    state.copy(
                        isLoading = isStartupLoading,
                        isServerConnected = false
                    )
                }
            }
        }
        isSyncInProgress = false
    }

    fun onEvent(event: ConciergeUiEvent) {
        val logSummary = when (event) {
            is ConciergeUiEvent.OnNodeSelected -> "OnNodeSelected(name='${event.node.name}', template=${event.node.uiTemplate})"
            else -> event.toString()
        }
        Logger.d("UI EVENT: $logSummary")
        when (event) {
            is ConciergeUiEvent.OnMicClicked -> toggleListening()
            is ConciergeUiEvent.OnThemeToggled -> {
                var newDarkMode = true
                _uiState.update {
                    newDarkMode = !it.isDarkMode
                    it.copy(isDarkMode = newDarkMode)
                }
                setPlatformBooleanPreference(THEME_PREF_KEY, newDarkMode)
            }
            is ConciergeUiEvent.OnBackClicked -> navigateBackLocally()
            is ConciergeUiEvent.OnHomeClicked -> navigateHomeLocally()
            is ConciergeUiEvent.OnNodeSelected -> {
                orderResetJob?.cancel()
                val rootNode = getRootNode()
                val path = rootNode?.let {
                    navigationEngine.findPathByNode(event.node, it)
                        ?: navigationEngine.findPathToNode(event.node.name, it)
                } ?: (_uiState.value.navStack + event.node)
                val isNavigatingToNewNode = event.node !== _uiState.value.currentNode ||
                    path.size != _uiState.value.navStack.size ||
                    path.zip(_uiState.value.navStack).any { (a, b) -> a.name != b.name }
                val isOrderSummary = event.node.uiTemplate == UiTemplate.ORDER_SUMMARY
                _uiState.update { it.copy(
                    currentNode = event.node,
                    navStack = path,
                    selections = if (isNavigatingToNewNode && !isOrderSummary) {
                        it.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                    } else it.selections,
                    expandedSelectionGroups = if (isNavigatingToNewNode) null else it.expandedSelectionGroups,
                    focusedSelectionGroup = if (isNavigatingToNewNode) null else it.focusedSelectionGroup,
                    scrollEvent = if (isNavigatingToNewNode) null else it.scrollEvent,
                    isMediaFilterExpanded = false,
                    isOrderConfirmed = false,
                    isMenuOpen = false
                ) }
                actionCoordinator.notifyClientStateChanged(_uiState.value.currentNode)
            }
            is ConciergeUiEvent.OnSelectionChanged -> {
                _uiState.update { it.copy(selections = it.selections + (event.group to event.option)) }
            }
            is ConciergeUiEvent.OnToggleSelectionGroup -> {
                _uiState.update { state ->
                    val calculated = SelectionOrderCalculator.calculateOrderSummary(state.currentNode, state.selections)
                    val baseExpanded = state.expandedSelectionGroups
                        ?: SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
                    val updatedExpanded = if (event.groupIndex in baseExpanded) {
                        baseExpanded - event.groupIndex
                    } else {
                        baseExpanded + event.groupIndex
                    }
                    state.copy(expandedSelectionGroups = updatedExpanded)
                }
            }
            is ConciergeUiEvent.OnLanguageSelected -> {
                _uiState.update { it.copy(selections = it.selections + ("Language" to event.language), activeTopBarDialog = TopBarDialogType.NONE) }
                geminiLiveManager.sendContextUpdate("Guest selected language '${event.language}' from phone screen. Please switch your spoken language to '${event.language}' and confirm warmly to the guest now in '${event.language}'.")
            }
            is ConciergeUiEvent.OnTopBarDialogChanged -> {
                _uiState.update {
                    it.copy(
                        activeTopBarDialog = event.dialogType,
                        isMenuOpen = false,
                        isMediaFilterExpanded = if (event.dialogType != TopBarDialogType.NONE) false else it.isMediaFilterExpanded
                    )
                }
            }
            is ConciergeUiEvent.OnMenuToggled -> {
                _uiState.update {
                    it.copy(
                        isMenuOpen = event.isOpen,
                        isMediaFilterExpanded = if (event.isOpen) false else it.isMediaFilterExpanded
                    )
                }
            }
            is ConciergeUiEvent.OnMediaFilterExpandedChanged -> {
                _uiState.update { it.copy(isMediaFilterExpanded = event.expanded) }
            }
            is ConciergeUiEvent.OnActiveRoomZoneChanged -> {
                _uiState.update { it.copy(activeRoomZone = event.zone) }
            }
            is ConciergeUiEvent.OnRoomControlChanged -> {
                val catUpper = event.category.uppercase().trim()
                val targetUpper = event.target.uppercase().trim()
                val key = "$catUpper-$targetUpper"
                val isCurtain = catUpper.contains("CURTAIN") || catUpper.contains("DRAPE") || catUpper.contains("BLIND")
                _uiState.update { current ->
                    val cleanedStates = if (isCurtain) {
                        current.roomStates.filterKeys { k ->
                            val cat = k.uppercase().substringBefore("-").trim()
                            !cat.contains("CURTAIN") && !cat.contains("DRAPE") && !cat.contains("BLIND")
                        }
                    } else {
                        current.roomStates
                    }
                    var newRoomStates = cleanedStates + (key to event.value)
                    if (catUpper.contains("PRIVACY") || catUpper == "DND") {
                        newRoomStates = newRoomStates + (SystemStateKey.DND.key to event.value)
                    }
                    if (isCurtain || catUpper.contains("CLIMATE") || catUpper.contains("LIGHT") || catUpper.contains("FAN")) {
                        newRoomStates = newRoomStates.filterKeys { k ->
                            !k.startsWith("PRESET MOOD-$targetUpper") && !k.startsWith("MOOD-$targetUpper") && !k.startsWith("PRESET-$targetUpper")
                        }
                    }
                    current.copy(roomStates = newRoomStates)
                }
            }
            is ConciergeUiEvent.OnSubmitOrder -> {
                orderResetJob?.cancel()
                _uiState.value.currentNode?.let { node ->
                    val summary = node.copy(name = ActionDefaultText.ORDER_SUMMARY.value, uiTemplate = UiTemplate.ORDER_SUMMARY)
                    _uiState.update { it.copy(
                        currentNode = summary,
                        navStack = it.navStack + summary,
                        isOrderConfirmed = false,
                        isMediaFilterExpanded = false,
                        expandedSelectionGroups = null,
                        focusedSelectionGroup = null,
                        scrollEvent = null
                    ) }
                }
            }
            is ConciergeUiEvent.OnConfirmOrder -> {
                val snapshot = _uiState.value
                if (snapshot.isOrderConfirmed) return
                val newOrder = buildPlacedOrder(snapshot.currentNode, snapshot.selections, snapshot.navStack)

                // Keep selections while displaying confirmation so OrderSummaryView renders accurate total
                _uiState.update { it.copy(
                    isOrderConfirmed = true,
                    pastOrders = it.pastOrders + newOrder
                ) }
                orderResetJob?.cancel()
                orderResetJob = viewModelScope.launch {
                    delay(5.seconds)
                    while (_uiState.value.isOrderConfirmed &&
                        (_uiState.value.activeTopBarDialog != TopBarDialogType.NONE || _uiState.value.isMenuOpen)
                    ) {
                        delay(1.seconds)
                    }
                    if (_uiState.value.isOrderConfirmed) {
                        _uiState.value.navStack.firstOrNull()?.let { root ->
                            _uiState.update { it.copy(
                                currentNode = root,
                                navStack = listOf(root),
                                selections = it.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                                isOrderConfirmed = false,
                                expandedSelectionGroups = null,
                                focusedSelectionGroup = null,
                                scrollEvent = null
                            ) }
                        }
                    }
                }
            }
            is ConciergeUiEvent.OnCancelOrder -> {
                _uiState.update { state ->
                    val updatedOrders = state.pastOrders.map { order ->
                        if (order.id == event.orderId) {
                            order.copy(state = OrderState.CANCELLED, statusText = "Cancelled by Guest")
                        } else order
                    }
                    state.copy(pastOrders = updatedOrders)
                }
            }
            is ConciergeUiEvent.OnErrorDismissed -> _uiState.update { it.copy(error = null) }
        }
    }

    private fun toggleListening() {
        when (geminiLiveManager.state.value) {
            is GeminiLiveState.Speaking -> geminiLiveManager.interruptAssistant()
            is GeminiLiveState.Listening,
            is GeminiLiveState.Connecting -> geminiLiveManager.stopSession()
            is GeminiLiveState.Idle,
            is GeminiLiveState.Error -> {
                if (geminiLiveManager.hasRecordPermission()) {
                    geminiLiveManager.startSession()
                } else {
                    requestRecordAudioPermission { granted ->
                        if (granted) {
                            geminiLiveManager.startSession()
                        } else {
                            _uiState.update {
                                it.copy(error = "Microphone permission is required to speak with Aris.")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun navigateBackLocally() {
        orderResetJob?.cancel()
        if (_uiState.value.navStack.size > 1) {
            val updatedStack = _uiState.value.navStack.dropLast(1)
            val previousNode = updatedStack.last()
            val isReturningToConfigurator = previousNode.uiTemplate == UiTemplate.SELECTION_VIEW
            _uiState.update { it.copy(
                currentNode = previousNode,
                navStack = updatedStack,
                selections = if (isReturningToConfigurator) it.selections else it.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                isOrderConfirmed = false,
                isMenuOpen = false,
                isMediaFilterExpanded = false,
                expandedSelectionGroups = null,
                focusedSelectionGroup = null,
                scrollEvent = null
            ) }
            actionCoordinator.notifyClientStateChanged(_uiState.value.currentNode)
            speakLocal(ArisFeedback.navSuccess(previousNode.name, previousNode.content))
        }
    }

    private fun navigateHomeLocally() {
        orderResetJob?.cancel()
        _uiState.value.navStack.firstOrNull()?.let { root ->
            _uiState.update { it.copy(
                currentNode = root,
                navStack = listOf(root),
                selections = it.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                isOrderConfirmed = false,
                isMenuOpen = false,
                isMediaFilterExpanded = false,
                expandedSelectionGroups = null,
                focusedSelectionGroup = null,
                scrollEvent = null
            ) }
            actionCoordinator.notifyClientStateChanged(_uiState.value.currentNode)
            speakLocal(ArisFeedback.returningHome())
        }
    }

    private fun speakLocal(text: String) {
        _uiState.update { it.copy(responseText = text) }
    }

    internal fun findPathToNode(targetName: String, root: DocumentNode): List<DocumentNode>? {
        return navigationEngine.findPathToNode(targetName, root)
    }

    companion object {
        const val THEME_PREF_KEY = "is_dark_mode"
    }
}
