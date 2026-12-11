package com.nowlsantos.imperial.presentation.coordinator

import com.nowlsantos.imperial.domain.intent.ActionIntentProcessor
import com.nowlsantos.imperial.domain.navigation.NodeNavigationEngine
import com.nowlsantos.imperial.domain.order.SelectionGroupState
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
import com.nowlsantos.imperial.platform.setPlatformBooleanPreference
import com.nowlsantos.imperial.presentation.ActionDefaultText
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.presentation.ActionStatus
import com.nowlsantos.imperial.presentation.ArisFeedback
import com.nowlsantos.imperial.presentation.ConciergeUiState
import com.nowlsantos.imperial.presentation.DevicePowerState
import com.nowlsantos.imperial.presentation.MediaCategory
import com.nowlsantos.imperial.presentation.OrderState
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.presentation.SectionNodes
import com.nowlsantos.imperial.presentation.SelectionGroupFocusEvent
import com.nowlsantos.imperial.presentation.ServiceSubtitleType
import com.nowlsantos.imperial.presentation.SystemStateKey
import com.nowlsantos.imperial.speech.GeminiLiveManager
import com.nowlsantos.imperial.speech.GeminiLiveState
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.imperial.utils.buildPlacedOrder
import com.nowlsantos.common.ActionIntent
import com.nowlsantos.common.ActionType
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.common.UiTemplate
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

private val COORDINATOR_DIGITS_REGEX = Regex("\\d+")
private val COORDINATOR_QTY_STRIP_REGEX = Regex("\\d+|x|X")

class GeminiLiveActionCoordinator(
    private val geminiLiveManager: GeminiLiveManager,
    private val intentProcessor: ActionIntentProcessor,
    private val navigationEngine: NodeNavigationEngine
) {

    private var lastNotifiedScreenName: String? = "Home"
    private var orderResetJob: kotlinx.coroutines.Job? = null
    private var stateProvider: (() -> ConciergeUiState)? = null

    /**
     * Touch-gated context update.
     * Sends context updates ONLY for manual finger touch taps to eliminate voice tool call echo loops.
     */
    fun notifyClientStateChanged(
        currentNode: DocumentNode?,
        stateSummaryDetail: String? = null,
        canScrollDown: Boolean = true,
        canScrollUp: Boolean = false
    ) {
        val nodeName = currentNode?.name ?: "Home"
        lastNotifiedScreenName = nodeName
        if (!geminiLiveManager.canSendContextUpdate()) return

        val whitelistDetails = if (currentNode?.uiTemplate == UiTemplate.SELECTION_VIEW && currentNode.children.isNotEmpty()) {
            val currentState = stateProvider?.invoke()
            val calculated = SelectionOrderCalculator.calculateOrderSummary(
                currentNode,
                currentState?.selections ?: emptyMap()
            )
            val resolvedExpanded = if (calculated.groupStates.size <= 2) {
                calculated.groupStates.map { it.index }.toSet()
            } else {
                currentState?.expandedSelectionGroups
                    ?: SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
            }
            val groupStatuses = calculated.groupStates.joinToString("; ") { groupState ->
                val status = if (groupState.index in resolvedExpanded) "OPEN" else "CLOSED"
                "${groupState.displayTitle} [$status]"
            }
            val items = currentNode.children.flatMap { group -> group.children.map { it.name } }
            " Option groups: [$groupStatuses]. Valid selectable items on this screen: [${items.joinToString(", ")}]. Use 'toggle_selection_group' to open/close groups and 'select_option' exclusively to choose items."
        } else if (currentNode?.uiTemplate == UiTemplate.ROOM_CONTROLS) {
            val currentState = stateProvider?.invoke()
            val roomSnapshot = com.nowlsantos.imperial.ui.component.room.RoomControlSyncEngine.syncRoomStates(
                currentState?.roomStates ?: emptyMap(),
                com.nowlsantos.imperial.ui.component.room.SingleRoomControlState()
            )
            val tempUnit = if (roomSnapshot.isCelsius) "°C" else "°F"
            val tempDisplay = if (roomSnapshot.isCelsius) "${roomSnapshot.targetTempC}$tempUnit" else "${((roomSnapshot.targetTempC * 9f / 5f) + 32f).toInt()}$tempUnit"
            val fanLevels = listOf("OFF", "LOW", "MID", "HIGH", "MAX")
            val fanDisplay = fanLevels.getOrElse(roomSnapshot.fanSpeedIndex) { "OFF" }
            val curtainDisplay = "Left ${(roomSnapshot.curtainRange.start * 100f).roundToInt()}% - Right ${(roomSnapshot.curtainRange.endInclusive * 100f).roundToInt()}%"
            " Room Controls state: [Room Light=${if (roomSnapshot.roomLightOn) "ON ${roomSnapshot.brightnessPercent}%" else "OFF"}, Night Light=${if (roomSnapshot.nightLightOn) "ON" else "OFF"}, Thermostat=${if (roomSnapshot.thermostatPowerOn) "ON" else "OFF"} $tempDisplay, Fan Speed=$fanDisplay, Curtains=$curtainDisplay, Valet=${if (roomSnapshot.valetOn) "ON" else "OFF"}, Privacy Please=${if (roomSnapshot.privacyPleaseOn) "ON" else "OFF"}, Make Up Room=${if (roomSnapshot.makeUpRoomOn) "ON" else "OFF"}]."
        } else if (currentNode?.uiTemplate == UiTemplate.MEDIA_HUB) {
            val currentState = stateProvider?.invoke()
            val mediaCategory = MediaCategory.from(currentNode.name)
            val activeMedia = currentState?.mediaState?.get(mediaCategory.nodeName.uppercase())
            val filterStatus = if (currentState?.isMediaFilterExpanded == true) "OPEN" else "CLOSED"
            " Media Hub '${mediaCategory.nodeName}' state: [Filter dropdown=$filterStatus, Active state=${activeMedia ?: "Filter: All"}, Available filter categories: ${mediaCategory.filterCategories.joinToString(", ")}]. Use 'update_media_state' with action='Open Filter' to open the filter dropdown, action='Filter' with value=<category> to filter channels, or action='Play' with value=<channel> to play a channel."
        } else if (currentNode?.uiTemplate == UiTemplate.DETAIL_VIEW) {
            " A detail bottom sheet popup is currently open; call 'close_modal' if the guest asks to close or dismiss it."
        } else ""

        val contextSummary = "Active Screen: '$nodeName' (Template: ${currentNode?.uiTemplate ?: "RIBBON_HUB"}).$whitelistDetails"
        geminiLiveManager.sendContextUpdate(contextSummary)
    }

    fun bindCallbacks(
        updateState: ((ConciergeUiState) -> ConciergeUiState) -> Unit,
        getState: () -> ConciergeUiState,
        getRootNode: () -> DocumentNode?,
        launchCoroutine: (suspend () -> Unit) -> kotlinx.coroutines.Job?
    ) {
        // Bind dynamic root node provider to extract master_tree.json navigation targets dynamically
        geminiLiveManager.getRootNode = getRootNode
        stateProvider = getState

        fun processIntentImmediate(intent: ActionIntent): String {
            val root = getRootNode()
            var feedback = ""

            // APPLY UI STATE UPDATE IMMEDIATELY (<1ms) FOR ZERO LATENCY!
            updateState { state ->
                val result = intentProcessor.processActionIntent(intent, state, root)
                feedback = result.feedback
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                result.newState.copy(
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow
                )
            }
            return feedback
        }

        fun handleToggleSelectionGroup(groupName: String, expanded: Boolean): String {
            val currentState = getState()
            val currentNode = currentState.currentNode
            if (currentNode?.uiTemplate == UiTemplate.MEDIA_HUB) {
                val lowerGroup = groupName.trim().lowercase()
                if (lowerGroup.contains("filter") || lowerGroup.contains("categor") || lowerGroup.contains("genre") || lowerGroup == "all") {
                    val action = if (expanded) "Open Filter" else "Close Filter"
                    return processIntentImmediate(
                        ActionIntent(
                            actionType = ActionType.MEDIA_CONTROL,
                            category = currentNode.name,
                            targetSection = "",
                            value = action
                        )
                    )
                }
            }
            if (currentNode?.uiTemplate != UiTemplate.SELECTION_VIEW || currentNode.children.isEmpty()) {
                return "Status: NOT_APPLICABLE. No selection groups are present on the current screen."
            }

            val calculated = SelectionOrderCalculator.calculateOrderSummary(currentNode, currentState.selections)
            val cleaned = groupName.trim().lowercase()
                .removePrefix("open ")
                .removePrefix("show ")
                .removePrefix("expand ")
                .removePrefix("close ")
                .removePrefix("collapse ")
                .removePrefix("the ")
                .trim()

            if (cleaned in setOf("all", "everything", "all groups", "all sections", "all options")) {
                updateState { state ->
                    val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                    val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                    val updatedExpanded = if (expanded) {
                        calculated.groupStates.map { it.index }.toSet()
                    } else {
                        emptySet()
                    }
                    state.copy(
                        expandedSelectionGroups = updatedExpanded,
                        focusedSelectionGroup = if (expanded && calculated.groupStates.isNotEmpty()) {
                            SelectionGroupFocusEvent(groupIndex = 0)
                        } else {
                            null
                        },
                        isSpeaking = isSpeakingNow,
                        isListening = isListeningNow,
                        isStreaming = false
                    )
                }
                return if (expanded) {
                    ArisFeedback.selectionGroupsExpandedAll()
                } else {
                    ArisFeedback.selectionGroupsCollapsedAll()
                }
            }

            val matchedGroup = SelectionOrderCalculator.findMatchingGroup(calculated, groupName)
                ?: return "Status: NOT_FOUND. Could not find option group '$groupName' on '${currentNode.name}'."

            updateState { state ->
                val latestCalculated = SelectionOrderCalculator.calculateOrderSummary(currentNode, state.selections)
                val baseExpanded = state.expandedSelectionGroups
                    ?: SelectionOrderCalculator.defaultExpandedGroupIndices(latestCalculated)
                val updatedExpanded = if (expanded) {
                    baseExpanded + matchedGroup.index
                } else {
                    baseExpanded - matchedGroup.index
                }
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                state.copy(
                    expandedSelectionGroups = updatedExpanded,
                    focusedSelectionGroup = if (expanded) {
                        SelectionGroupFocusEvent(groupIndex = matchedGroup.index)
                    } else {
                        state.focusedSelectionGroup
                    },
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            val options = matchedGroup.group.children.map { it.name }.filter { it.isNotBlank() }
            return ArisFeedback.selectionGroupToggled(matchedGroup.displayTitle, expanded, options)
        }

        fun tryInterceptSelectionGroup(target: String): String? {
            val currentState = getState()
            val currentNode = currentState.currentNode
            if (currentNode?.uiTemplate != UiTemplate.SELECTION_VIEW || currentNode.children.isEmpty()) return null

            val rawLower = target.trim().lowercase()
            val cleaned = rawLower
                .removePrefix("open ")
                .removePrefix("show ")
                .removePrefix("expand ")
                .removePrefix("close ")
                .removePrefix("collapse ")
                .removePrefix("the ")
                .trim()
            if (cleaned.isBlank()) return null

            val wantExpanded = !(rawLower.startsWith("close ") || rawLower.startsWith("collapse "))
            if (cleaned in setOf("all", "everything", "all groups", "all sections", "all options")) {
                return handleToggleSelectionGroup("all", wantExpanded)
            }

            val calculated = SelectionOrderCalculator.calculateOrderSummary(currentNode, currentState.selections)
            val matchedGroup: SelectionGroupState? = calculated.groupStates.firstOrNull { state ->
                val raw = state.group.name.trim().lowercase()
                val title = state.displayTitle.trim().lowercase()
                val key = state.storageKey.trim().lowercase()
                (raw.isNotBlank() && (raw == cleaned || raw.contains(cleaned) || cleaned.contains(raw))) ||
                    (title.isNotBlank() && (title == cleaned || title.contains(cleaned) || cleaned.contains(title))) ||
                    key == cleaned
            }
            return matchedGroup?.let { handleToggleSelectionGroup(target, wantExpanded) }
        }

        // DISABLE SPOKEN TEXT PARSING COMPLETELY
        geminiLiveManager.onSpokenTextReceived = null

        geminiLiveManager.onNavigate = { target ->
            val targetClean = target.lowercase().trim()
            val isStandbyTrigger = targetClean in setOf(
                "standby", "stand by", "sleep", "pause", "rest", "goodbye", "good night", "goodnight", "dismiss", "that will be all", "that is all"
            ) || targetClean.startsWith("standby") || targetClean.startsWith("stand by") ||
                targetClean.endsWith("standby") || targetClean.endsWith("stand by")

            if (isStandbyTrigger) {
                Logger.d("[STANDBY_FLOW] Gemini navigation intent intercepted keyword '$target' as system standby/sleep command. Processing via GeminiLiveActionCoordinator.", "STANDBY_FLOW")
                geminiLiveManager.requestStandbyAfterPlayback()
                ArisFeedback.enteringStandby()
            } else {
                tryInterceptSelectionGroup(target)
                    ?: processIntentImmediate(ActionIntent(ActionType.NAVIGATE, targetSection = target))
            }
        }

        geminiLiveManager.onScrollPage = { direction ->
            val dir = direction.uppercase().trim()
            val state = getState()

            val isScrollAllowed = when (dir) {
                "DOWN", "BOTTOM" -> state.canScrollDown
                "UP", "TOP" -> state.canScrollUp
                else -> true
            }

            if (isScrollAllowed) {
                val event = ScrollEvent(direction = dir)
                updateState { it.copy(scrollEvent = event) }
                "Status: SUCCESS. Scrolled $dir."
            } else {
                Logger.d("SCROLL REJECTED: Direction $dir disabled on active screen status [canScrollDown=${state.canScrollDown}, canScrollUp=${state.canScrollUp}]", "ACTION_INTENT")
                "Status: DISABLED. Cannot scroll $dir. All items in that direction are already visible or end of list reached."
            }
        }

        geminiLiveManager.onRoomControl = { category, target, value ->
            processIntentImmediate(ActionIntent(ActionType.ROOM_CONTROL, category = category, targetZone = target, value = value))
        }

        geminiLiveManager.onMediaControl = { category, action, value ->
            processIntentImmediate(ActionIntent(ActionType.MEDIA_CONTROL, category = category, targetSection = value, value = action))
        }

        geminiLiveManager.onGetServiceInfo = { topic ->
            val intercepted = tryInterceptSelectionGroup(topic)
            if (intercepted != null) {
                intercepted
            } else {
                val topicLower = topic.lowercase().trim()
                val current = getState().currentNode
                val isMediaFilterTopic = (current?.uiTemplate == UiTemplate.MEDIA_HUB &&
                    (topicLower.contains("filter") || topicLower.contains("categor") || topicLower.contains("genre"))) ||
                    ((topicLower.contains("tv") || topicLower.contains("channel")) &&
                        (topicLower.contains("filter") || topicLower.contains("categor")))
                if (isMediaFilterTopic) {
                    val action = if (topicLower.startsWith("close") || topicLower.startsWith("hide")) "Close Filter" else "Open Filter"
                    processIntentImmediate(
                        ActionIntent(
                            actionType = ActionType.MEDIA_CONTROL,
                            category = current?.takeIf { it.uiTemplate == UiTemplate.MEDIA_HUB }?.name ?: SectionNodes.TV.value,
                            targetSection = "",
                            value = action
                        )
                    )
                } else {
                    val root = getRootNode()
                    val path = root?.let { navigationEngine.findPathToNode(topic, it, current) }
                    val matchedNode = path?.last()

                    // Infallible Navigation Fail-Safe: If get_service_info is called for any browsable node, execute NAVIGATE!
                    if (matchedNode != null) {
                        Logger.d("get_service_info called for node '${matchedNode.name}'. Executing NAVIGATE for UI transition.", "ACTION_INTENT")
                        processIntentImmediate(ActionIntent(ActionType.NAVIGATE, targetSection = topic))
                    } else {
                        processIntentImmediate(ActionIntent(ActionType.SERVICE_INFO, targetSection = topic))
                    }
                }
            }
        }

        geminiLiveManager.onRequestHousekeeping = { items, urgent ->
            val isDefaultMakeup = items.isBlank()
            val requestedItems = items.ifBlank { ActionDefaultText.MAKEUP_ROOM.value }
            val lowerItems = requestedItems.lowercase()
            val marksMakeUpRoom = lowerItems.contains("make up") ||
                lowerItems.contains("makeup") ||
                lowerItems.contains("clean") ||
                lowerItems.contains("room") ||
                lowerItems.contains("housekeeping")
            updateState { state ->
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                val updatedRoomStates = if (marksMakeUpRoom) {
                    state.roomStates + ("MAKE UP ROOM-ROOM" to DevicePowerState.ON.value)
                } else state.roomStates
                val params = buildMap {
                    put(SystemStateKey.SUBTITLE.key, requestedItems)
                    if (isDefaultMakeup) {
                        put(SystemStateKey.SUBTITLE_TYPE.key, ServiceSubtitleType.HOUSEKEEPING_DEFAULT.value)
                    }
                    put(
                        SystemStateKey.STATUS.key,
                        if (urgent) ActionStatus.PRIORITY_DISPATCH.value else ActionStatus.CONFIRMED.value
                    )
                }
                state.copy(
                    roomStates = updatedRoomStates,
                    actionParams = params,
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.housekeepingDispatched(requestedItems)
        }

        geminiLiveManager.onSetDoNotDisturb = { enabled, untilTime ->
            val powerValue = if (enabled) DevicePowerState.ON.value else DevicePowerState.OFF.value
            updateState { state ->
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                state.copy(
                    roomStates = state.roomStates +
                        (SystemStateKey.DND.key to powerValue) +
                        ("PRIVACY PLEASE-ROOM" to powerValue),
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.dndUpdated(enabled, untilTime)
        }

        geminiLiveManager.onScheduleValet = { type ->
            val isDefaultType = type.isBlank()
            val requestedType = type.ifBlank { ActionDefaultText.SHOE_SHINE.value }
            updateState { state ->
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                state.copy(
                    roomStates = state.roomStates + ("VALET-ROOM" to DevicePowerState.ON.value),
                    actionParams = buildMap {
                        put(SystemStateKey.SUBTITLE.key, "${ActionDefaultText.VALET_BOX_PICKUP.value}: $requestedType")
                        put(SystemStateKey.SUBTITLE_TYPE.key, ServiceSubtitleType.VALET_BOX_PICKUP.value)
                        if (!isDefaultType) {
                            put(SystemStateKey.SUBTITLE_ARG_1.key, requestedType)
                        }
                        put(SystemStateKey.STATUS.key, ActionStatus.SCHEDULED.value)
                    },
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.valetScheduled(requestedType)
        }

        geminiLiveManager.onBookExperience = { exp, party, date ->
            val root = getRootNode()
            val current = getState().currentNode
            val path = root?.let { navigationEngine.findPathToNode(exp, it, current) } ?: root?.let { navigationEngine.findPathToNode(SectionNodes.PEN_ACADEMY.value, it, current) }
            val destinationNode = path?.last()

            updateState { state ->
                val currentName = state.currentNode?.name
                val isAlreadyOnScreen = navigationEngine.isSameViewType(currentName, destinationNode?.name, root)
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                val updatedSelections = if (!isAlreadyOnScreen) {
                    state.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                } else state.selections
                state.copy(
                    currentNode = if (isAlreadyOnScreen) state.currentNode else (destinationNode ?: state.currentNode),
                    navStack = if (isAlreadyOnScreen) state.navStack else (path ?: state.navStack),
                    selections = updatedSelections,
                    expandedSelectionGroups = if (isAlreadyOnScreen) state.expandedSelectionGroups else null,
                    focusedSelectionGroup = if (isAlreadyOnScreen) state.focusedSelectionGroup else null,
                    scrollEvent = if (isAlreadyOnScreen) state.scrollEvent else null,
                    actionParams = mapOf(
                        SystemStateKey.SUBTITLE.key to "$party Guests • $date",
                        SystemStateKey.SUBTITLE_TYPE.key to ServiceSubtitleType.GUESTS_DATETIME.value,
                        SystemStateKey.SUBTITLE_ARG_1.key to party.toString(),
                        SystemStateKey.SUBTITLE_ARG_2.key to date,
                        SystemStateKey.STATUS.key to ActionStatus.RESERVED.value
                    ),
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.experienceBooked(exp, party, date)
        }

        geminiLiveManager.onBookSpa = { treatment, party, dateTime ->
            val root = getRootNode()
            val current = getState().currentNode
            val path = root?.let { navigationEngine.findPathToNode(treatment, it, current) }
                ?: root?.let { navigationEngine.findPathToNode(SectionNodes.SPA_TREATMENTS.value, it, current) }
                ?: root?.let { navigationEngine.findPathToNode(SectionNodes.SPA_AND_WELLNESS.value, it, current) }

            val destinationNode = path?.last()

            updateState { state ->
                val currentName = state.currentNode?.name
                val isAlreadyOnScreen = navigationEngine.isSameViewType(currentName, destinationNode?.name, root)
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                val updatedSelections = if (!isAlreadyOnScreen) {
                    state.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                } else state.selections
                state.copy(
                    currentNode = if (isAlreadyOnScreen) state.currentNode else (destinationNode ?: state.currentNode),
                    navStack = if (isAlreadyOnScreen) state.navStack else (path ?: state.navStack),
                    selections = updatedSelections,
                    expandedSelectionGroups = if (isAlreadyOnScreen) state.expandedSelectionGroups else null,
                    focusedSelectionGroup = if (isAlreadyOnScreen) state.focusedSelectionGroup else null,
                    scrollEvent = if (isAlreadyOnScreen) state.scrollEvent else null,
                    actionParams = mapOf(
                        SystemStateKey.SUBTITLE.key to "$party Guests • $dateTime",
                        SystemStateKey.SUBTITLE_TYPE.key to ServiceSubtitleType.GUESTS_DATETIME.value,
                        SystemStateKey.SUBTITLE_ARG_1.key to party.toString(),
                        SystemStateKey.SUBTITLE_ARG_2.key to dateTime,
                        SystemStateKey.STATUS.key to ActionStatus.SPA_RESERVED.value
                    ),
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.spaBooked(treatment, party, dateTime)
        }

        geminiLiveManager.onRequestTransportation = { dest, time, vehicle ->
            updateState { currentState ->
                val rootNode = currentState.navStack.firstOrNull() ?: currentState.currentNode
                val path = rootNode?.let { navigationEngine.findPathToNode(SectionNodes.TRANSPORTATION.value, it, currentState.currentNode) }
                val destinationNode = path?.last()
                val currentName = currentState.currentNode?.name
                val isAlreadyOnScreen = navigationEngine.isSameViewType(currentName, destinationNode?.name, rootNode)
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                val updatedSelections = if (!isAlreadyOnScreen) {
                    currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                } else currentState.selections

                currentState.copy(
                    currentNode = if (isAlreadyOnScreen) currentState.currentNode else (destinationNode ?: currentState.currentNode),
                    navStack = if (isAlreadyOnScreen) currentState.navStack else (path ?: currentState.navStack),
                    selections = updatedSelections,
                    expandedSelectionGroups = if (isAlreadyOnScreen) currentState.expandedSelectionGroups else null,
                    focusedSelectionGroup = if (isAlreadyOnScreen) currentState.focusedSelectionGroup else null,
                    scrollEvent = if (isAlreadyOnScreen) currentState.scrollEvent else null,
                    actionParams = mapOf(
                        SystemStateKey.SUBTITLE.key to "To $dest at $time",
                        SystemStateKey.SUBTITLE_TYPE.key to ServiceSubtitleType.TRANSPORT.value,
                        SystemStateKey.SUBTITLE_ARG_1.key to dest,
                        SystemStateKey.SUBTITLE_ARG_2.key to time,
                        SystemStateKey.STATUS.key to "$vehicle ${ActionStatus.CONFIRMED.value}",
                        SystemStateKey.STATUS_VEHICLE.key to vehicle
                    ),
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.transportBooked(dest, time, vehicle)
        }

        geminiLiveManager.onReserveTable = { rest, party, time ->
            updateState { currentState ->
                val rootNode = currentState.navStack.firstOrNull() ?: currentState.currentNode
                val path = rootNode?.let { navigationEngine.findPathToNode(rest, it, currentState.currentNode) } ?: rootNode?.let { navigationEngine.findPathToNode(SectionNodes.RESTAURANTS.value, it, currentState.currentNode) }
                val destinationNode = path?.last()
                val currentName = currentState.currentNode?.name
                val isAlreadyOnScreen = navigationEngine.isSameViewType(currentName, destinationNode?.name, rootNode)
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                val updatedSelections = if (!isAlreadyOnScreen) {
                    currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                } else currentState.selections

                currentState.copy(
                    currentNode = if (isAlreadyOnScreen) currentState.currentNode else (destinationNode ?: currentState.currentNode),
                    navStack = if (isAlreadyOnScreen) currentState.navStack else (path ?: currentState.navStack),
                    selections = updatedSelections,
                    expandedSelectionGroups = if (isAlreadyOnScreen) currentState.expandedSelectionGroups else null,
                    focusedSelectionGroup = if (isAlreadyOnScreen) currentState.focusedSelectionGroup else null,
                    scrollEvent = if (isAlreadyOnScreen) currentState.scrollEvent else null,
                    actionParams = mapOf(
                        SystemStateKey.SUBTITLE.key to "$party Guests at $time",
                        SystemStateKey.SUBTITLE_TYPE.key to ServiceSubtitleType.TABLE_RESERVATION.value,
                        SystemStateKey.SUBTITLE_ARG_1.key to party.toString(),
                        SystemStateKey.SUBTITLE_ARG_2.key to time,
                        SystemStateKey.STATUS.key to ActionStatus.CONFIRMED.value
                    ),
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            ArisFeedback.tableReserved(rest, party, time)
        }

        geminiLiveManager.onSetMasterScene = { scene ->
            val sceneClean = scene.lowercase().trim()
            val isStandbyTrigger = sceneClean in setOf(
                "standby", "stand by", "sleep", "pause", "rest", "goodbye", "good night", "goodnight", "dismiss"
            ) || sceneClean.contains("standby") || sceneClean.contains("stand by")

            if (isStandbyTrigger) {
                Logger.d("onSetMasterScene intercepted standby/sleep scene '$scene'. Requesting smooth standby.", "STANDBY_FLOW")
                geminiLiveManager.requestStandbyAfterPlayback()
            }

            updateState { state ->
                val activeZone = state.roomStates.keys.reversed().firstNotNullOfOrNull { key ->
                    val parts = key.split("-")
                    if (parts.size >= 2) {
                        val z = parts[1].trim().uppercase()
                        if (z in listOf("BEDROOM", "LIVING ROOM", "SITTING ROOM")) z else null
                    } else null
                } ?: "BEDROOM"

                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening

                state.copy(
                    roomStates = state.roomStates + ("PRESET MOOD-$activeZone" to scene) + ("SCENE-$activeZone" to scene) + (SystemStateKey.SCENE.key to scene),
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }

            if (isStandbyTrigger) {
                ArisFeedback.enteringStandby()
            } else {
                ArisFeedback.sceneActivated(scene)
            }
        }

        geminiLiveManager.onStandby = {
            Logger.d("System standby requested via standby_system tool. Queueing smooth session stop AFTER farewell audio drains...", "ACTION_INTENT")
            geminiLiveManager.requestStandbyAfterPlayback()
        }

        geminiLiveManager.onSendPenChat = { recipient, _ ->
            ArisFeedback.penChatSent(recipient)
        }

        geminiLiveManager.onGetWeather = {
            ArisFeedback.weatherReport("18°C, Partly Cloudy in London")
        }

        geminiLiveManager.onCloseModal = {
            var feedback = ArisFeedback.noModalOpen()
            updateState { state ->
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                when {
                    state.activeTopBarDialog != TopBarDialogType.NONE -> {
                        feedback = ArisFeedback.modalClosed("Modal")
                        state.copy(
                            activeTopBarDialog = TopBarDialogType.NONE,
                            isSpeaking = isSpeakingNow,
                            isListening = isListeningNow,
                            isStreaming = false
                        )
                    }
                    state.isMenuOpen -> {
                        feedback = ArisFeedback.modalClosed("Menu")
                        state.copy(
                            isMenuOpen = false,
                            isSpeaking = isSpeakingNow,
                            isListening = isListeningNow,
                            isStreaming = false
                        )
                    }
                    state.isMediaFilterExpanded -> {
                        feedback = ArisFeedback.mediaFilterClosed(state.currentNode?.name ?: SectionNodes.TV.value)
                        state.copy(
                            isMediaFilterExpanded = false,
                            isSpeaking = isSpeakingNow,
                            isListening = isListeningNow,
                            isStreaming = false
                        )
                    }
                    state.currentNode?.uiTemplate == UiTemplate.DETAIL_VIEW -> {
                        val closedName = state.currentNode.name
                        if (state.navStack.size > 1) {
                            val updatedStack = state.navStack.dropLast(1)
                            val previousNode = updatedStack.last()
                            val isReturningToConfigurator = previousNode.uiTemplate == UiTemplate.SELECTION_VIEW
                            feedback = ArisFeedback.modalClosed(closedName, previousNode.name)
                            state.copy(
                                currentNode = previousNode,
                                navStack = updatedStack,
                                selections = if (isReturningToConfigurator) {
                                    state.selections
                                } else {
                                    state.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                                },
                                isOrderConfirmed = false,
                                expandedSelectionGroups = null,
                                focusedSelectionGroup = null,
                                scrollEvent = null,
                                isSpeaking = isSpeakingNow,
                                isListening = isListeningNow,
                                isStreaming = false
                            )
                        } else {
                            val rootNode = getRootNode()
                            if (rootNode != null) {
                                feedback = ArisFeedback.modalClosed(closedName, rootNode.name)
                                state.copy(
                                    currentNode = rootNode,
                                    navStack = listOf(rootNode),
                                    selections = state.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                                    isOrderConfirmed = false,
                                    expandedSelectionGroups = null,
                                    focusedSelectionGroup = null,
                                    scrollEvent = null,
                                    isSpeaking = isSpeakingNow,
                                    isListening = isListeningNow,
                                    isStreaming = false
                                )
                            } else {
                                state
                            }
                        }
                    }
                    else -> state
                }
            }
            feedback
        }

        geminiLiveManager.onToggleSelectionGroup = { groupName, expanded ->
            handleToggleSelectionGroup(groupName, expanded)
        }

        geminiLiveManager.onSelectOption = { group, option ->
            val isLanguageGroup = group.equals("Language", ignoreCase = true) || group.equals("Languages", ignoreCase = true)
            if (isLanguageGroup) {
                updateState { state ->
                    val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                    val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                    state.copy(
                        selections = state.selections + ("Language" to option),
                        activeTopBarDialog = TopBarDialogType.NONE,
                        isSpeaking = isSpeakingNow,
                        isListening = isListeningNow,
                        isStreaming = false
                    )
                }
                "Status: SUCCESS. Language set to '$option' and modal closed."
            } else {
                val current = getState().currentNode

                val groupNode = if (current?.uiTemplate == UiTemplate.SELECTION_VIEW) {
                    val qGroup = group.lowercase().trim()
                    val byGroup = if (qGroup.isNotBlank()) {
                        current.children.find { g ->
                            val gName = g.name.lowercase().trim()
                            (gName.isNotBlank() && (gName == qGroup || gName.contains(qGroup) || qGroup.contains(gName))) ||
                                g.children.any { c ->
                                    val cName = c.name.lowercase().trim()
                                    cName.isNotBlank() && (cName.contains(qGroup) || qGroup.contains(cName))
                                }
                        }
                    } else null

                    byGroup ?: run {
                        val qOpt = option.lowercase().trim()
                        if (qOpt.isNotBlank()) {
                            current.children.find { g ->
                                g.children.any { c ->
                                    val cName = c.name.lowercase().trim()
                                    cName == qOpt || (cName.isNotBlank() && (cName.contains(qOpt) || qOpt.contains(cName)))
                                }
                            }
                        } else null
                    }
                } else null

                val targetGroup = groupNode?.let {
                    val idx = current?.children?.indexOf(it) ?: -1
                    if (idx >= 0) SelectionOrderCalculator.groupStorageKey(it, idx) else it.name
                } ?: group
                val matchedGroupIndex = if (current?.uiTemplate == UiTemplate.SELECTION_VIEW && groupNode != null) {
                    current.children.indexOf(groupNode).takeIf { it >= 0 }
                } else null

                updateState { state ->
                    val existingVal = state.selections.entries.find { (k, _) ->
                        k.equals(targetGroup, ignoreCase = true) ||
                            (targetGroup.isNotBlank() && k.isNotBlank() && (k.lowercase().contains(targetGroup.lowercase()) || targetGroup.lowercase().contains(k.lowercase())))
                    }?.value

                    val mergedVal = mergeSelectionValue(groupNode, existingVal, option)
                    val updatedSelections = state.selections + (targetGroup to mergedVal)
                    val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                    val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening

                    val updatedExpanded = if (matchedGroupIndex != null && current != null) {
                        val calculated = SelectionOrderCalculator.calculateOrderSummary(current, updatedSelections)
                        val baseExpanded = state.expandedSelectionGroups
                            ?: SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
                        baseExpanded + matchedGroupIndex
                    } else {
                        state.expandedSelectionGroups
                    }
                    val updatedFocus = if (matchedGroupIndex != null) {
                        SelectionGroupFocusEvent(groupIndex = matchedGroupIndex)
                    } else {
                        state.focusedSelectionGroup
                    }

                    state.copy(
                        selections = updatedSelections,
                        expandedSelectionGroups = updatedExpanded,
                        focusedSelectionGroup = updatedFocus,
                        isSpeaking = isSpeakingNow,
                        isListening = isListeningNow,
                        isStreaming = false
                    )
                }
                val displayGroup = groupNode?.name?.takeIf { it.isNotBlank() } ?: targetGroup
                ArisFeedback.selectionSuccess(displayGroup, option)
            }
        }

        geminiLiveManager.onSubmitOrder = {
            updateState { state ->
                val currentNode = state.currentNode
                currentNode?.let { node ->
                    val summary = node.copy(name = ActionDefaultText.ORDER_SUMMARY.value, uiTemplate = UiTemplate.ORDER_SUMMARY)
                    val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                    val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                    state.copy(
                        currentNode = summary,
                        navStack = state.navStack + summary,
                        isOrderConfirmed = false,
                        isMediaFilterExpanded = false,
                        expandedSelectionGroups = null,
                        focusedSelectionGroup = null,
                        scrollEvent = null,
                        isSpeaking = isSpeakingNow,
                        isListening = isListeningNow,
                        isStreaming = false
                    )
                } ?: state
            }
            "Status: SUCCESS. Order submitted and summary displayed."
        }

        geminiLiveManager.onConfirmOrder = {
            updateState { state ->
                if (state.isOrderConfirmed) return@updateState state
                val newOrder = buildPlacedOrder(state.currentNode, state.selections, state.navStack)

                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                state.copy(
                    isOrderConfirmed = true,
                    pastOrders = state.pastOrders + newOrder,
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
            orderResetJob?.cancel()
            orderResetJob = launchCoroutine {
                kotlinx.coroutines.delay(5.seconds)
                while (getState().isOrderConfirmed &&
                    (getState().activeTopBarDialog != TopBarDialogType.NONE || getState().isMenuOpen)
                ) {
                    kotlinx.coroutines.delay(1.seconds)
                }
                updateState { state ->
                    if (state.isOrderConfirmed) {
                        state.navStack.firstOrNull()?.let { root ->
                            state.copy(
                                currentNode = root,
                                navStack = listOf(root),
                                selections = state.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                                isOrderConfirmed = false,
                                expandedSelectionGroups = null,
                                focusedSelectionGroup = null,
                                scrollEvent = null
                            )
                        } ?: state.copy(
                            selections = state.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                            isOrderConfirmed = false,
                            expandedSelectionGroups = null,
                            focusedSelectionGroup = null,
                            scrollEvent = null
                        )
                    } else state
                }
            }
            ArisFeedback.orderConfirmed()
        }

        geminiLiveManager.onCancelOrder = { orderName ->
            updateState { state ->
                val updatedOrders = state.pastOrders.map { order ->
                    if (orderName.isBlank() || order.orderName.contains(orderName, ignoreCase = true)) {
                        order.copy(state = OrderState.CANCELLED, statusText = "Cancelled by Guest")
                    } else order
                }
                state.copy(pastOrders = updatedOrders)
            }
            "Status: SUCCESS. Order successfully cancelled."
        }

        geminiLiveManager.onSetTheme = { isDark ->
            setPlatformBooleanPreference(ConciergeViewModel.THEME_PREF_KEY, isDark)
            updateState { state ->
                val isSpeakingNow = geminiLiveManager.state.value == GeminiLiveState.Speaking
                val isListeningNow = geminiLiveManager.state.value == GeminiLiveState.Listening
                state.copy(
                    isDarkMode = isDark,
                    isSpeaking = isSpeakingNow,
                    isListening = isListeningNow,
                    isStreaming = false
                )
            }
        }
    }

    fun unbindCallbacks() {
        orderResetJob?.cancel()
        orderResetJob = null
        stateProvider = null
        geminiLiveManager.getRootNode = null
        geminiLiveManager.onSpokenTextReceived = null
        geminiLiveManager.onNavigate = null
        geminiLiveManager.onScrollPage = null
        geminiLiveManager.onRoomControl = null
        geminiLiveManager.onMediaControl = null
        geminiLiveManager.onGetServiceInfo = null
        geminiLiveManager.onRequestHousekeeping = null
        geminiLiveManager.onSetDoNotDisturb = null
        geminiLiveManager.onScheduleValet = null
        geminiLiveManager.onBookExperience = null
        geminiLiveManager.onBookSpa = null
        geminiLiveManager.onRequestTransportation = null
        geminiLiveManager.onReserveTable = null
        geminiLiveManager.onSetMasterScene = null
        geminiLiveManager.onStandby = null
        geminiLiveManager.onSendPenChat = null
        geminiLiveManager.onGetWeather = null
        geminiLiveManager.onCloseModal = null
        geminiLiveManager.onSelectOption = null
        geminiLiveManager.onToggleSelectionGroup = null
        geminiLiveManager.onSubmitOrder = null
        geminiLiveManager.onConfirmOrder = null
        geminiLiveManager.onCancelOrder = null
        geminiLiveManager.onSetTheme = null
    }
}

private fun mergeSelectionValue(
    groupNode: DocumentNode?,
    existingValue: String?,
    newOption: String
): String {
    val controlType = groupNode?.control?.lowercase() ?: "radio"
    when (controlType) {
        "counter" -> {
            val countMap = mutableMapOf<String, Int>()
            val displayNameMap = mutableMapOf<String, String>()

            if (!existingValue.isNullOrBlank()) {
                existingValue.split(",").forEach { part ->
                    val trimmed = part.trim()
                    if (trimmed.isNotBlank()) {
                        if (trimmed.contains(":")) {
                            val kv = trimmed.split(":")
                            if (kv.size >= 2) {
                                val name = kv[0].trim()
                                val qty = kv[1].trim().toIntOrNull() ?: 1
                                if (qty > 0) {
                                    val key = name.lowercase()
                                    countMap[key] = qty
                                    displayNameMap[key] = name
                                }
                            }
                        } else {
                            val digits = COORDINATOR_DIGITS_REGEX.find(trimmed)?.value?.toIntOrNull() ?: 1
                            val nameOnly = trimmed.replace(COORDINATOR_QTY_STRIP_REGEX, "").trim()
                            if (nameOnly.isNotBlank()) {
                                val key = nameOnly.lowercase()
                                countMap[key] = digits
                                displayNameMap[key] = nameOnly
                            }
                        }
                    }
                }
            }

            val trimmedNew = newOption.trim()
            var reqQty = 1
            var reqName = trimmedNew

            if (trimmedNew.contains(":")) {
                val kv = trimmedNew.split(":")
                if (kv.size >= 2) {
                    reqName = kv[0].trim()
                    reqQty = kv[1].trim().toIntOrNull() ?: 1
                }
            } else {
                val digits = COORDINATOR_DIGITS_REGEX.find(trimmedNew)?.value?.toIntOrNull()
                if (digits != null) reqQty = digits
                val nameOnly = trimmedNew.replace(COORDINATOR_QTY_STRIP_REGEX, "").trim()
                if (nameOnly.isNotBlank()) reqName = nameOnly
            }

            val rLower = reqName.lowercase().trim()
            val exactChild = groupNode?.children?.find { it.name.lowercase().trim() == rLower }
            val matchedChild = exactChild ?: groupNode?.children?.find { child ->
                val cLower = child.name.lowercase().trim()
                cLower.contains(rLower) || rLower.contains(cLower)
            }
            val resolvedName = matchedChild?.name ?: reqName
            val resolvedKey = resolvedName.lowercase()

            val currentQty = countMap[resolvedKey] ?: 0
            val updatedQty = if (currentQty > 0 && !trimmedNew.contains(":")) currentQty + reqQty else reqQty

            countMap[resolvedKey] = updatedQty
            displayNameMap[resolvedKey] = resolvedName

            return countMap.entries
                .filter { it.value > 0 }
                .joinToString(", ") { (k, qty) ->
                    val disp = displayNameMap[k] ?: k
                    "$disp: $qty"
                }
        }

        "checkbox" -> {
            val existingSet = existingValue?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            val rLower = newOption.lowercase().trim()
            val exactChild = groupNode?.children?.find { it.name.lowercase().trim() == rLower }
            val matchedChild = exactChild ?: groupNode?.children?.find { child ->
                val cLower = child.name.lowercase().trim()
                cLower.contains(rLower) || rLower.contains(cLower)
            }
            val resolvedName = matchedChild?.name ?: newOption.trim()
            val maxLimit = groupNode?.maxSelections
            if (maxLimit != null && existingSet.size >= maxLimit && !existingSet.any { it.equals(resolvedName, ignoreCase = true) }) {
                return existingSet.joinToString(", ")
            }
            val updatedSet = existingSet + resolvedName
            return updatedSet.joinToString(", ")
        }

        else -> {
            val rLower = newOption.lowercase().trim()
            val exactChild = groupNode?.children?.find { it.name.lowercase().trim() == rLower }
            val matchedChild = exactChild ?: groupNode?.children?.find { child ->
                val cLower = child.name.lowercase().trim()
                cLower.contains(rLower) || rLower.contains(cLower)
            }
            return matchedChild?.name ?: newOption.trim()
        }
    }
}
