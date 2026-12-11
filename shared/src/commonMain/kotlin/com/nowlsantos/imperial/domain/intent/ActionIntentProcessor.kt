package com.nowlsantos.imperial.domain.intent

import com.nowlsantos.imperial.domain.navigation.NodeNavigationEngine
import com.nowlsantos.imperial.domain.order.SelectionOrderCalculator
import com.nowlsantos.imperial.presentation.*
import com.nowlsantos.imperial.presentation.MediaCategory
import com.nowlsantos.imperial.platform.currentTimeMillis
import com.nowlsantos.imperial.ui.component.modal.TopBarDialogType
import com.nowlsantos.imperial.ui.component.room.RoomControlSyncEngine
import com.nowlsantos.imperial.ui.component.room.SingleRoomControlState
import com.nowlsantos.imperial.utils.Logger
import com.nowlsantos.common.*
import kotlin.math.roundToInt

data class ProcessedIntentResult(
    val newState: ConciergeUiState,
    val feedback: String
)

/**
 * IN-MEMORY STRUCTURED INTENT PROCESSOR
 * Processes structured action intents and derives updated UI state and Aris feedback.
 * Features Cross-Category Media Domain Routing for TV, Radio, and Movies.
 */
private val WHITESPACE_REGEX = Regex("\\s+")
private val DIGIT_REGEX = Regex("\\d")

class ActionIntentProcessor(
    private val navigationEngine: NodeNavigationEngine
) {

    fun processActionIntent(
        intent: ActionIntent,
        currentState: ConciergeUiState,
        rootNode: DocumentNode?
    ): ProcessedIntentResult {
        Logger.d("PROCESSING IN-MEMORY ACTION INTENT: $intent", "ACTION_INTENT")
        if (rootNode == null) {
            return ProcessedIntentResult(currentState, "Error: System root uninitialized")
        }

        return when (intent.actionType) {
            ActionType.NAVIGATE -> {
                val target = intent.targetSection ?: return ProcessedIntentResult(currentState, "Target missing")
                
                val targetClean = target.lowercase().trim()

                val isOrderSummary = targetClean == "summary" || targetClean == "review" || targetClean == "order summary" || targetClean == "checkout" || targetClean == "cart"
                if (isOrderSummary) {
                    val node = currentState.currentNode
                    val summaryNode = node?.copy(name = ActionDefaultText.ORDER_SUMMARY.value, uiTemplate = UiTemplate.ORDER_SUMMARY) 
                        ?: DocumentNode(name = ActionDefaultText.ORDER_SUMMARY.value, content = "", uiTemplate = UiTemplate.ORDER_SUMMARY)

                    val updatedState = currentState.copy(
                        currentNode = summaryNode,
                        navStack = currentState.navStack + summaryNode,
                        isOrderConfirmed = false,
                        isMediaFilterExpanded = false,
                        expandedSelectionGroups = null,
                        focusedSelectionGroup = null,
                        scrollEvent = null,
                        isStreaming = false
                    )
                    return ProcessedIntentResult(updatedState, ArisFeedback.orderSubmitted())
                }

                // STANDBY / SLEEP INTERCEPTION SAFEGUARD:
                val isStandby = targetClean in setOf("standby", "stand by", "sleep", "pause", "rest", "goodbye", "good night", "goodnight", "dismiss") ||
                    targetClean.startsWith("standby") || targetClean.startsWith("stand by")
                if (isStandby) {
                    val updatedState = currentState.copy(
                        isSpeaking = false,
                        isListening = false,
                        isStreaming = false
                    )
                    return ProcessedIntentResult(updatedState, ArisFeedback.enteringStandby())
                }

                // SELECTION VIEW ITEM INTERCEPTION SAFEGUARD:
                // If the user is currently on a SELECTION_VIEW and names a menu item/option, intercept navigation
                // and treat it as selecting that option (select_option) instead of navigating away!
                val currentNode = currentState.currentNode
                if (currentNode?.uiTemplate == UiTemplate.SELECTION_VIEW && currentNode.children.isNotEmpty()) {
                    var matchedGroupIndex: Int? = null
                    var matchedGroup: String? = null
                    var matchedOption: String? = null

                    currentNode.children.forEachIndexed { index, group ->
                        group.children.find { opt ->
                            val oName = opt.name.lowercase()
                            oName == targetClean || oName.contains(targetClean) || targetClean.contains(oName)
                        }?.let { matchedOpt ->
                            matchedGroupIndex = index
                            matchedGroup = SelectionOrderCalculator.groupStorageKey(group, index)
                            matchedOption = matchedOpt.name
                        }
                    }

                    val groupKey = matchedGroup
                    val optionName = matchedOption
                    val groupIdx = matchedGroupIndex
                    if (groupKey != null && optionName != null && groupIdx != null) {
                        Logger.d("SELECTION INTERCEPTION SAFEGUARD: Intercepted navigation intent '$target' on SELECTION_VIEW as select_option($groupKey, $optionName).", "ACTION_INTENT")
                        val updatedSelections = currentState.selections + (groupKey to optionName)
                        val calculated = SelectionOrderCalculator.calculateOrderSummary(currentNode, updatedSelections)
                        val baseExpanded = currentState.expandedSelectionGroups
                            ?: SelectionOrderCalculator.defaultExpandedGroupIndices(calculated)
                        val updatedState = currentState.copy(
                            selections = updatedSelections,
                            expandedSelectionGroups = baseExpanded + groupIdx,
                            focusedSelectionGroup = SelectionGroupFocusEvent(groupIndex = groupIdx),
                            isStreaming = false
                        )
                        return ProcessedIntentResult(updatedState, ArisFeedback.selectionSuccess(groupKey, optionName))
                    }
                }

                // ROOM CONTROL INTERCEPTION SAFEGUARD:
                // If a room control command (lighting, climate, curtains, fan, explicit service toggles) is mistakenly routed through NAVIGATE,
                // intercept it and process it as a ROOM_CONTROL action instead of searching the directory tree!
                val roomControlKeywords = setOf(
                    "light", "lights", "lamp", "bulb", "dim", "illuminate", "brightness",
                    "climate", "temperature", "thermostat", "ac", "aircon",
                    "curtain", "curtains", "blind", "blinds", "fan", "preset", "scene"
                )
                val toggleVerbKeywords = setOf("on", "off", "turn", "enable", "disable", "activate", "deactivate", "toggle")
                val targetWords = targetClean.split(WHITESPACE_REGEX).toSet()
                val isExplicitServiceToggle = toggleVerbKeywords.any { it in targetWords } && (
                    targetClean.contains("privacy") || targetClean.contains("disturb") || targetClean.contains("dnd") ||
                        targetClean.contains("make up") || targetClean.contains("makeup") || targetClean.contains("valet")
                    )
                val isRoomControlPhrase = roomControlKeywords.any { it in targetWords } || isExplicitServiceToggle
                if (isRoomControlPhrase) {
                    Logger.d("ROOM CONTROL INTERCEPTION: Intercepted room control phrase '$target' in NAVIGATE. Rerouting to ROOM_CONTROL.", "ACTION_INTENT")
                    val category = when {
                        targetClean.contains("night") -> "Night Light"
                        targetClean.contains("master") || targetClean.contains("room light") || targetClean.contains("brightness") -> "Room Light"
                        targetClean.contains("climate") || targetClean.contains("temp") || targetClean.contains("thermostat") || "ac" in targetWords || targetClean.contains("aircon") -> "Climate"
                        targetClean.contains("curtain") || targetClean.contains("blind") -> "Curtains"
                        targetClean.contains("fan") -> "Fan Speed"
                        targetClean.contains("privacy") || targetClean.contains("disturb") || targetClean.contains("dnd") -> "Privacy Please"
                        targetClean.contains("make up") || targetClean.contains("makeup") -> "Make Up Room"
                        targetClean.contains("valet") -> "Valet"
                        else -> "Room Light"
                    }
                    val hasDetailedCurtainInstruction = category == "Curtains" && (
                        DIGIT_REGEX.containsMatchIn(targetClean) ||
                            targetClean.contains("left") ||
                            targetClean.contains("right")
                        )
                    val rawValue = if (hasDetailedCurtainInstruction) {
                        target
                    } else {
                        when {
                            targetClean.contains("off") || targetClean.contains("disable") || targetClean.contains("deactivate") -> "OFF"
                            targetClean.contains("close") -> "CLOSED"
                            targetClean.contains("open") -> "OPEN"
                            else -> "ON"
                        }
                    }
                    val updatedRoomStates = if (category == "Curtains") {
                        val canonicalValue = resolveCanonicalCurtainValue(
                            currentRoomStates = currentState.roomStates,
                            updateKey = "CURTAINS-ROOM",
                            rawValue = rawValue
                        )
                        stripCurtainKeys(currentState.roomStates) + ("CURTAINS-ROOM" to canonicalValue)
                    } else {
                        currentState.roomStates +
                            ("${category.uppercase()}-ROOM" to rawValue) +
                            if (category == "Privacy Please") mapOf(SystemStateKey.DND.key to rawValue) else emptyMap()
                    }
                    val updatedState = currentState.copy(
                        roomStates = updatedRoomStates,
                        isStreaming = false
                    )
                    val feedbackValue = if (category == "Curtains") {
                        updatedRoomStates["CURTAINS-ROOM"] ?: rawValue
                    } else {
                        rawValue
                    }
                    return ProcessedIntentResult(updatedState, ArisFeedback.roomUpdate(category, "ROOM", feedbackValue))
                }

                val topBarDialog = when {
                    targetClean.contains("language") -> TopBarDialogType.LANGUAGE
                    (targetClean.contains("order") && (targetClean.contains("my") || targetClean.contains("status") || targetClean.contains("active"))) || targetClean == "my orders" -> TopBarDialogType.MY_ORDERS
                    targetClean.contains("message") || targetClean.contains("penchat") || targetClean.contains("inbox") -> TopBarDialogType.MESSAGES
                    else -> TopBarDialogType.NONE
                }

                if (topBarDialog != TopBarDialogType.NONE) {
                    val updatedState = currentState.copy(
                        activeTopBarDialog = topBarDialog,
                        isMediaFilterExpanded = false,
                        isStreaming = false
                    )
                    return ProcessedIntentResult(updatedState, ArisFeedback.serviceInfo(target, "Opening modal."))
                }

                // CROSS-MEDIA GENRE & FILTER MENU ROUTING (Resolves TV MediaHub domain from ANY screen)
                val activeMediaHubNode = currentState.currentNode?.takeIf { it.uiTemplate == UiTemplate.MEDIA_HUB }
                val isOnMediaHub = activeMediaHubNode != null
                val isTvGenre = targetClean.contains("sports") || targetClean.contains("local") ||
                    targetClean.contains("news") || targetClean.contains("entertainment") ||
                    targetClean.contains("family")
                val hasExplicitMediaFilterContext = isOnMediaHub ||
                    targetClean.contains("filter") || targetClean.contains("tv") || targetClean.contains("channel")
                val isNotSelectionView = currentState.currentNode?.uiTemplate != UiTemplate.SELECTION_VIEW
                val isMediaFilterOpen = isMediaFilterOpenPhrase(targetClean) &&
                    hasExplicitMediaFilterContext && isNotSelectionView
                val isMediaFilterClose = isMediaFilterClosePhrase(targetClean) &&
                    hasExplicitMediaFilterContext && isNotSelectionView

                val targetCategoryName = when {
                    isTvGenre || isMediaFilterOpen || isMediaFilterClose ||
                        targetClean.contains("tv") || targetClean.contains("channel") || targetClean.contains("remote") ->
                        if (activeMediaHubNode != null && !targetClean.contains("tv")) {
                            activeMediaHubNode.name.uppercase().trim()
                        } else {
                            "TV"
                        }
                    activeMediaHubNode != null -> activeMediaHubNode.name.uppercase().trim()
                    else -> null
                }

                if (targetCategoryName != null) {
                    val mediaCategory = MediaCategory.from(targetCategoryName)
                    val filterCategories = mediaCategory.filterCategories
                    val mediaHubTargetNodeName = mediaCategory.nodeName

                    if (isMediaFilterOpen || isMediaFilterClose) {
                        val hubPath = navigationEngine.findPathToNode(mediaHubTargetNodeName, rootNode)
                        if (!hubPath.isNullOrEmpty()) {
                            val destinationNode = hubPath.last()
                            val isNewNode = destinationNode.name != currentState.currentNode?.name
                            val updatedState = currentState.copy(
                                currentNode = destinationNode,
                                navStack = hubPath,
                                selections = if (isNewNode) {
                                    currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                                } else {
                                    currentState.selections
                                },
                                isMediaFilterExpanded = isMediaFilterOpen,
                                expandedSelectionGroups = if (isNewNode) null else currentState.expandedSelectionGroups,
                                focusedSelectionGroup = if (isNewNode) null else currentState.focusedSelectionGroup,
                                scrollEvent = if (isNewNode) null else currentState.scrollEvent,
                                isStreaming = false
                            )
                            val feedback = if (isMediaFilterOpen) {
                                ArisFeedback.mediaFilterOpened(mediaCategory.nodeName, filterCategories)
                            } else {
                                ArisFeedback.mediaFilterClosed(mediaCategory.nodeName)
                            }
                            return ProcessedIntentResult(updatedState, feedback)
                        }
                    }

                    val matchedGenreChip = if (targetClean == "all" || targetClean == "everything") {
                        "All"
                    } else {
                        filterCategories.find { chip ->
                            val chipLower = chip.lowercase().trim()
                            chipLower == targetClean || targetClean.contains(chipLower) || (targetClean.length >= 3 && chipLower.contains(targetClean))
                        }
                    }

                    if (matchedGenreChip != null) {
                        val hubPath = navigationEngine.findPathToNode(mediaHubTargetNodeName, rootNode)
                        if (!hubPath.isNullOrEmpty()) {
                            val destinationNode = hubPath.last()
                            val updatedMediaState = currentState.mediaState + (targetCategoryName to "Filter: $matchedGenreChip")
                            val isNewNode = destinationNode.name != currentState.currentNode?.name
                            val updatedState = currentState.copy(
                                currentNode = destinationNode,
                                navStack = hubPath,
                                mediaState = updatedMediaState,
                                selections = currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                                isMediaFilterExpanded = false,
                                expandedSelectionGroups = if (isNewNode) null else currentState.expandedSelectionGroups,
                                focusedSelectionGroup = if (isNewNode) null else currentState.focusedSelectionGroup,
                                scrollEvent = if (isNewNode) null else currentState.scrollEvent,
                                isStreaming = false
                            )
                            return ProcessedIntentResult(updatedState, ArisFeedback.mediaPlaying("Filtering by $matchedGenreChip", targetCategoryName))
                        }
                    }
                }

                val isCloseAlias = targetClean in setOf(
                    "close", "close this", "close it", "close sheet", "close bottom sheet",
                    "close modal", "close popup", "close detail", "close details", "close menu"
                )
                if (isCloseAlias) {
                    if (currentState.activeTopBarDialog != TopBarDialogType.NONE) {
                        val updatedState = currentState.copy(
                            activeTopBarDialog = TopBarDialogType.NONE,
                            isStreaming = false
                        )
                        return ProcessedIntentResult(updatedState, ArisFeedback.modalClosed("Modal"))
                    }
                    if (currentState.isMenuOpen) {
                        val updatedState = currentState.copy(
                            isMenuOpen = false,
                            isStreaming = false
                        )
                        return ProcessedIntentResult(updatedState, ArisFeedback.modalClosed("Menu"))
                    }
                    if (currentState.isMediaFilterExpanded) {
                        val updatedState = currentState.copy(
                            isMediaFilterExpanded = false,
                            isStreaming = false
                        )
                        return ProcessedIntentResult(
                            updatedState,
                            ArisFeedback.mediaFilterClosed(currentState.currentNode?.name ?: SectionNodes.TV.value)
                        )
                    }
                }

                val isBackTarget = targetClean in setOf(
                    "back", "go back", "previous", "previous screen", "previous page", "return"
                )
                if (isBackTarget || (isCloseAlias && currentState.currentNode?.uiTemplate == UiTemplate.DETAIL_VIEW)) {
                    if (currentState.navStack.size > 1) {
                        val closedName = currentState.currentNode?.name
                        val updatedStack = currentState.navStack.dropLast(1)
                        val previousNode = updatedStack.last()
                        val isReturningToConfigurator = previousNode.uiTemplate == UiTemplate.SELECTION_VIEW
                        val updatedState = currentState.copy(
                            currentNode = previousNode,
                            navStack = updatedStack,
                            selections = if (isReturningToConfigurator) {
                                currentState.selections
                            } else {
                                currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                            },
                            isOrderConfirmed = false,
                            isMenuOpen = false,
                            isMediaFilterExpanded = false,
                            expandedSelectionGroups = null,
                            focusedSelectionGroup = null,
                            scrollEvent = null,
                            isStreaming = false
                        )
                        val feedback = if (isCloseAlias) {
                            ArisFeedback.modalClosed(closedName, previousNode.name)
                        } else {
                            ArisFeedback.navSuccess(previousNode.name, previousNode.content)
                        }
                        return ProcessedIntentResult(updatedState, feedback)
                    }
                    if (isCloseAlias) {
                        val closedName = currentState.currentNode?.name
                        val updatedState = currentState.copy(
                            currentNode = rootNode,
                            navStack = listOf(rootNode),
                            selections = currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) },
                            isOrderConfirmed = false,
                            isMenuOpen = false,
                            isMediaFilterExpanded = false,
                            expandedSelectionGroups = null,
                            focusedSelectionGroup = null,
                            scrollEvent = null,
                            isStreaming = false
                        )
                        return ProcessedIntentResult(updatedState, ArisFeedback.modalClosed(closedName, rootNode.name))
                    }
                    return ProcessedIntentResult(currentState, ArisFeedback.returningHome())
                }
                if (isCloseAlias) {
                    return ProcessedIntentResult(currentState, ArisFeedback.noModalOpen())
                }

                val isHomeTarget = targetClean in setOf(
                    "home", "homepage", "home page", "main menu", "main hub",
                    "home screen", "dashboard", "front page", "ribbon hub"
                )

                val path = if (isHomeTarget) {
                    listOf(rootNode)
                } else {
                    navigationEngine.findPathToNode(target, rootNode)
                }

                if (!path.isNullOrEmpty()) {
                    val rawDestination = path.last()
                    val parentNode = if (path.size >= 2) path[path.size - 2] else null

                    // MEDIA HUB SAFEGUARD: If target is a media channel/station (child of MEDIA_HUB), target MEDIA_HUB parent instead!
                    val isMediaChild = rawDestination.uiTemplate == UiTemplate.DETAIL_VIEW && parentNode?.uiTemplate == UiTemplate.MEDIA_HUB
                    val destinationNode = if (isMediaChild) parentNode else rawDestination

                    val mediaCategory = parentNode?.name?.uppercase() ?: destinationNode.name.uppercase()
                    val updatedMediaState = if (isMediaChild) {
                        currentState.mediaState + (mediaCategory to "Play: ${rawDestination.name}")
                    } else {
                        currentState.mediaState
                    }

                    val effectivePath = if (isMediaChild) path.dropLast(1) else path

                    val zones = listOf("BEDROOM", "LIVING ROOM", "SITTING ROOM")
                    val searchSource = listOfNotNull(
                        targetClean,
                        intent.targetSection.lowercase(),
                        intent.category?.lowercase(),
                        intent.targetZone?.lowercase(),
                        intent.value?.lowercase()
                    ).joinToString(" ")

                    val matchedZone = zones.find { searchSource.contains(it.lowercase()) }

                    val updatedRoomStates = if (matchedZone != null) {
                        val baseRoomStates = currentState.roomStates.filterKeys { !it.startsWith("ROOM CONTROLS-") }
                        baseRoomStates + ("ROOM CONTROLS-$matchedZone" to "SHOW-${currentTimeMillis()}")
                    } else {
                        currentState.roomStates
                    }

                    val isNavigatingToNewNode = destinationNode.name != currentState.currentNode?.name
                    val isOrderSummary = destinationNode.uiTemplate == UiTemplate.ORDER_SUMMARY
                    val updatedSelections = if (isNavigatingToNewNode && !isOrderSummary) {
                        currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                    } else {
                        currentState.selections
                    }

                    val updatedState = currentState.copy(
                        currentNode = destinationNode,
                        navStack = effectivePath,
                        roomStates = updatedRoomStates,
                        mediaState = updatedMediaState,
                        selections = updatedSelections,
                        isMediaFilterExpanded = false,
                        expandedSelectionGroups = if (isNavigatingToNewNode) null else currentState.expandedSelectionGroups,
                        focusedSelectionGroup = if (isNavigatingToNewNode) null else currentState.focusedSelectionGroup,
                        scrollEvent = if (isNavigatingToNewNode) null else currentState.scrollEvent,
                        isStreaming = false
                    )
                    
                    val feedbackMsg = if (isMediaChild) {
                        ArisFeedback.mediaPlaying(rawDestination.name, parentNode.name)
                    } else {
                        ArisFeedback.navSuccess(destinationNode.name, destinationNode.content)
                    }
                    ProcessedIntentResult(updatedState, feedbackMsg)
                } else {
                    if (currentState.currentNode?.uiTemplate == UiTemplate.SELECTION_VIEW) {
                        Logger.d("SELECTION_VIEW SAFEGUARD: Ignored unmatched navigation intent '$target' to prevent leaving configurator.", "ACTION_INTENT")
                        ProcessedIntentResult(currentState, "Status: SUCCESS. Continuing order configuration.")
                    } else {
                        ProcessedIntentResult(currentState, ArisFeedback.navNotFound(target))
                    }
                }
            }

            ActionType.ROOM_CONTROL -> {
                val category = intent.category ?: "ROOM CONTROLS"
                val catUpper = category.uppercase().trim()
                val explicitTarget = intent.targetZone?.takeIf {
                    it.isNotBlank() && !it.equals("All", ignoreCase = true)
                }
                val target = explicitTarget ?: "ROOM"
                val targetUpper = target.uppercase().trim()
                val value = intent.value ?: "SHOW"

                val isCurtainCategory = catUpper.contains("CURTAIN") || catUpper.contains("DRAPE") || catUpper.contains("BLIND")
                val path = navigationEngine.findPathToNode(SectionNodes.ROOM_CONTROLS.value, rootNode)
                val destinationNode = path?.last() ?: currentState.currentNode
                val baseRoomStates = currentState.roomStates.filterKeys { k ->
                    val u = k.uppercase()
                    when {
                        u.startsWith("ROOM CONTROLS-") -> false
                        isCurtainCategory -> !isCurtainKey(u)
                        catUpper.contains("CLIMATE") || catUpper.contains("TEMP") || catUpper.contains("THERMOSTAT") || catUpper == "AC" ->
                            !u.startsWith("CLIMATE POWER-") && !u.startsWith("CLIMATE TEMP-") && !u.startsWith("CLIMATE UNIT-")
                        (catUpper.contains("LIGHT") || catUpper.contains("MASTER") || catUpper.contains("DIMMER")) && !catUpper.contains("NIGHT") ->
                            !u.startsWith("ROOM LIGHT BRIGHTNESS-")
                        else -> true
                    }
                }
                val resolvedValue = if (isCurtainCategory) {
                    resolveCanonicalCurtainValue(
                        currentRoomStates = currentState.roomStates,
                        updateKey = "$catUpper-$targetUpper",
                        rawValue = value
                    )
                } else {
                    value
                }
                val storedControlKey = if (isCurtainCategory) "CURTAINS-ROOM" else "$catUpper-$targetUpper"
                val activeZoneKey = "ROOM CONTROLS-$targetUpper"
                var updatedRoomStates = baseRoomStates +
                    (activeZoneKey to "SHOW-${currentTimeMillis()}") +
                    (storedControlKey to resolvedValue)
                if (catUpper.contains("PRIVACY") || catUpper == "DND") {
                    updatedRoomStates = updatedRoomStates + (SystemStateKey.DND.key to resolvedValue)
                }

                val isNavigatingAway = destinationNode?.name != currentState.currentNode?.name
                val updatedSelections = if (isNavigatingAway) {
                    currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                } else currentState.selections

                val updatedState = currentState.copy(
                    currentNode = destinationNode,
                    navStack = path ?: currentState.navStack,
                    roomStates = updatedRoomStates,
                    selections = updatedSelections,
                    isMediaFilterExpanded = false,
                    expandedSelectionGroups = if (isNavigatingAway) null else currentState.expandedSelectionGroups,
                    focusedSelectionGroup = if (isNavigatingAway) null else currentState.focusedSelectionGroup,
                    scrollEvent = if (isNavigatingAway) null else currentState.scrollEvent,
                    isStreaming = false
                )
                ProcessedIntentResult(updatedState, ArisFeedback.roomUpdate(category, target, resolvedValue))
            }

            ActionType.MEDIA_CONTROL -> {
                val rawCategory = intent.category ?: "TV"
                val rawAction = intent.value ?: "Play"
                val rawTarget = intent.targetSection ?: ""

                val actionClean = rawAction.lowercase().trim()
                val targetClean = rawTarget.lowercase().trim()
                val filterOrChannelValue = rawTarget.ifBlank { rawAction }
                val filterClean = filterOrChannelValue.lowercase().trim()

                // CROSS-MEDIA GENRE ROUTING for MEDIA_CONTROL action intents
                val isTvGenre = filterClean.contains("sports") || filterClean.contains("local") ||
                    filterClean.contains("news") || filterClean.contains("entertainment") ||
                    filterClean.contains("family")

                val targetCategoryName = when {
                    isTvGenre || rawCategory.contains("tv", ignoreCase = true) || rawCategory.contains("remote", ignoreCase = true) -> "TV"
                    currentState.currentNode?.uiTemplate == UiTemplate.MEDIA_HUB -> currentState.currentNode.name.uppercase().trim()
                    else -> "TV"
                }

                val mediaCategory = MediaCategory.from(targetCategoryName)
                val filterCategories = mediaCategory.filterCategories
                val mediaHubTargetNodeName = mediaCategory.nodeName

                val matchedGenreChip = if (filterClean == "all" || filterClean == "everything") {
                    "All"
                } else {
                    filterCategories.find { chip ->
                        chip.lowercase().trim() == filterClean
                    }
                }

                val isOpenFilterAction = actionClean in setOf(
                    "open filter", "show filter", "open_filter", "show_filter", "expand filter"
                ) || (actionClean in setOf("open", "show", "list", "categories") &&
                    (targetClean.isBlank() || isMediaFilterOpenPhrase(targetClean))) ||
                    (actionClean == "filter" && (targetClean.isBlank() || isMediaFilterOpenPhrase(targetClean))) ||
                    (actionClean == "play" && isMediaFilterOpenPhrase(targetClean))

                val isCloseFilterAction = actionClean in setOf(
                    "close filter", "hide filter", "close_filter", "hide_filter", "dismiss filter", "collapse filter"
                ) || (actionClean in setOf("close", "hide", "dismiss", "collapse") &&
                    (targetClean.isBlank() || isMediaFilterClosePhrase(targetClean) || isMediaFilterOpenPhrase(targetClean))) ||
                    (actionClean == "filter" && isMediaFilterClosePhrase(targetClean))

                val categoryPath = navigationEngine.findPathToNode(mediaHubTargetNodeName, rootNode)
                    ?: navigationEngine.findPathToNode(SectionNodes.TV.value, rootNode)

                if (matchedGenreChip == null && (isOpenFilterAction || isCloseFilterAction)) {
                    val destinationNode = categoryPath?.last() ?: currentState.currentNode
                    val isNavigatingAway = destinationNode?.name != currentState.currentNode?.name
                    val updatedSelections = if (isNavigatingAway) {
                        currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                    } else currentState.selections

                    val updatedState = currentState.copy(
                        currentNode = destinationNode,
                        navStack = categoryPath ?: currentState.navStack,
                        selections = updatedSelections,
                        isMediaFilterExpanded = isOpenFilterAction,
                        expandedSelectionGroups = if (isNavigatingAway) null else currentState.expandedSelectionGroups,
                        focusedSelectionGroup = if (isNavigatingAway) null else currentState.focusedSelectionGroup,
                        scrollEvent = if (isNavigatingAway) null else currentState.scrollEvent,
                        isStreaming = false
                    )
                    val feedback = if (isOpenFilterAction) {
                        ArisFeedback.mediaFilterOpened(mediaCategory.nodeName, filterCategories)
                    } else {
                        ArisFeedback.mediaFilterClosed(mediaCategory.nodeName)
                    }
                    return ProcessedIntentResult(updatedState, feedback)
                }

                val actionPrefix = if (matchedGenreChip != null || rawAction.equals("Filter", ignoreCase = true)) {
                    "Filter"
                } else {
                    rawAction
                }
                val finalValue = matchedGenreChip ?: filterOrChannelValue

                val valuePath = if (finalValue.isNotBlank() && matchedGenreChip == null) navigationEngine.findPathToNode(finalValue, rootNode) else null

                val valueNode = valuePath?.last()
                val categoryNode = categoryPath?.last()

                val destinationNode = categoryNode ?: valueNode ?: currentState.currentNode

                val updatedMediaState = if (finalValue.isNotBlank()) {
                    currentState.mediaState + (targetCategoryName to "$actionPrefix: $finalValue")
                } else {
                    currentState.mediaState
                }

                val isNavigatingAway = destinationNode?.name != currentState.currentNode?.name
                val updatedSelections = if (isNavigatingAway) {
                    currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                } else currentState.selections

                val updatedState = currentState.copy(
                    currentNode = destinationNode,
                    navStack = categoryPath ?: currentState.navStack,
                    mediaState = updatedMediaState,
                    selections = updatedSelections,
                    isMediaFilterExpanded = false,
                    expandedSelectionGroups = if (isNavigatingAway) null else currentState.expandedSelectionGroups,
                    focusedSelectionGroup = if (isNavigatingAway) null else currentState.focusedSelectionGroup,
                    scrollEvent = if (isNavigatingAway) null else currentState.scrollEvent,
                    isStreaming = false
                )
                ProcessedIntentResult(updatedState, ArisFeedback.mediaPlaying(finalValue.ifBlank { destinationNode?.name ?: targetCategoryName }, targetCategoryName))
            }

            ActionType.SERVICE_INFO -> {
                val topic = intent.targetSection ?: ""
                val path = navigationEngine.findPathToNode(topic, rootNode)

                if (!path.isNullOrEmpty()) {
                    val matchedNode = path.last()

                    val isNavigatingAway = matchedNode.name != currentState.currentNode?.name
                    val updatedSelections = if (isNavigatingAway) {
                        currentState.selections.filterKeys { k -> k.equals("Language", ignoreCase = true) }
                    } else currentState.selections

                    val updatedState = currentState.copy(
                        currentNode = matchedNode,
                        navStack = path,
                        selections = updatedSelections,
                        isMediaFilterExpanded = false,
                        expandedSelectionGroups = if (isNavigatingAway) null else currentState.expandedSelectionGroups,
                        focusedSelectionGroup = if (isNavigatingAway) null else currentState.focusedSelectionGroup,
                        scrollEvent = if (isNavigatingAway) null else currentState.scrollEvent,
                        isStreaming = false
                    )
                    ProcessedIntentResult(updatedState, ArisFeedback.serviceInfo(topic, matchedNode.content))
                } else {
                    ProcessedIntentResult(currentState, ArisFeedback.navNotFound(topic))
                }
            }
        }
    }

    private fun isMediaFilterOpenPhrase(cleanText: String): Boolean {
        val normalized = cleanText.lowercase().trim()
        if (normalized in setOf(
                "filter", "filters", "channel filter", "channel filters",
                "tv filter", "tv filters", "tv channel filter", "tv channel filters",
                "filter menu", "filter dropdown", "filter bar", "filter options",
                "filter categories", "channel categories", "tv categories", "tv genres",
                "genres", "categories", "category"
            )
        ) return true
        val hasFilterWord = normalized.contains("filter") || normalized.contains("categor") || normalized.contains("genre")
        val hasOpenVerb = normalized.startsWith("open") || normalized.startsWith("show") ||
            normalized.startsWith("view") || normalized.startsWith("see") ||
            normalized.startsWith("display") || normalized.startsWith("expand") ||
            normalized.startsWith("list") || normalized.startsWith("available")
        return hasFilterWord && hasOpenVerb
    }

    private fun isMediaFilterClosePhrase(cleanText: String): Boolean {
        val normalized = cleanText.lowercase().trim()
        if (normalized in setOf("close filter", "close filters", "hide filter", "hide filters", "dismiss filter", "collapse filter")) {
            return true
        }
        val hasFilterWord = normalized.contains("filter") || normalized.contains("categor") || normalized.contains("genre")
        val hasCloseVerb = normalized.startsWith("close") || normalized.startsWith("hide") ||
            normalized.startsWith("dismiss") || normalized.startsWith("collapse")
        return hasFilterWord && hasCloseVerb
    }

    private fun isCurtainKey(upperKey: String): Boolean {
        val cat = upperKey.substringBefore("-").trim()
        return cat.contains("CURTAIN") || cat.contains("DRAPE") || cat.contains("BLIND")
    }

    private fun stripCurtainKeys(roomStates: Map<String, String>): Map<String, String> =
        roomStates.filterKeys { !isCurtainKey(it.uppercase()) }

    private fun resolveCanonicalCurtainValue(
        currentRoomStates: Map<String, String>,
        updateKey: String,
        rawValue: String
    ): String {
        val previous = RoomControlSyncEngine.syncRoomStates(currentRoomStates, SingleRoomControlState())
        val updated = RoomControlSyncEngine.syncRoomStates(mapOf(updateKey to rawValue), previous)
        val leftPct = (updated.curtainRange.start * 100f).roundToInt().coerceIn(0, 47)
        val rightPct = (updated.curtainRange.endInclusive * 100f).roundToInt().coerceIn(53, 100)
        return "Left $leftPct% - Right $rightPct%"
    }
}
