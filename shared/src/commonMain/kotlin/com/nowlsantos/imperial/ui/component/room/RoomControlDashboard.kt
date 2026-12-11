package com.nowlsantos.imperial.ui.component.room

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.presentation.SystemStateKey
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_makeup_title
import com.nowlsantos.imperial.resources.room_night_light_title
import com.nowlsantos.imperial.resources.room_privacy_title
import com.nowlsantos.imperial.resources.room_valet_title
import com.nowlsantos.imperial.utils.Logger
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val ROOM_TARGET = "ROOM"
private const val STATE_ON = "ON"
private const val STATE_OFF = "OFF"
private const val LAST_CONTROL_ITEM_INDEX = 7
private const val VOICE_SCROLL_STEP = 2
private val AI_PULSE_DURATION = 2000L.milliseconds

private const val CONTENT_TYPE_LIGHT_SLIDER = "light_slider"
private const val CONTENT_TYPE_TOGGLE_ROW = "toggle_row"
private const val CONTENT_TYPE_THERMOSTAT = "thermostat"
private const val CONTENT_TYPE_ROTARY_FAN = "rotary_fan"
private const val CONTENT_TYPE_CURTAIN_SLIDER = "curtain_slider"
private const val CONTENT_TYPE_SPACER = "spacer"

private val FAN_SPEED_LEVELS = arrayOf("OFF", "LOW", "MID", "HIGH", "MAX")

private data class AiPulseEvent(
    val category: String,
    val sequence: Int
)

private data class AiPulseFlags(
    val light: Boolean = false,
    val night: Boolean = false,
    val climate: Boolean = false,
    val fan: Boolean = false,
    val curtain: Boolean = false,
    val valet: Boolean = false,
    val privacy: Boolean = false,
    val makeUp: Boolean = false
) {
    companion object {
        val NONE = AiPulseFlags()
    }
}

private fun resolveAiPulseFlags(category: String?): AiPulseFlags {
    if (category.isNullOrEmpty()) return AiPulseFlags.NONE
    return AiPulseFlags(
        light = (category.contains("LIGHT") && !category.contains("NIGHT")) ||
            category.contains("DIMMER") ||
            category.contains("BRIGHTNESS") ||
            category.contains("MASTER"),
        night = category.contains("NIGHT"),
        climate = category.contains("CLIMATE") ||
            category.contains("TEMP") ||
            category.contains("THERMOSTAT") ||
            category.contains("AC"),
        fan = category.contains("FAN") || category.contains("VENTILATION"),
        curtain = category.contains("CURTAIN") ||
            category.contains("DRAPE") ||
            category.contains("BLIND"),
        valet = category.contains("VALET"),
        privacy = category.contains("PRIVACY") || category.contains("DND"),
        makeUp = category.contains("MAKE UP") ||
            category.contains("MAKEUP") ||
            category.contains("HOUSEKEEPING")
    )
}

private fun celsiusToFahrenheit(tempC: Int): Int =
    ((tempC * 9f / 5f) + 32f).roundToInt()

/**
 * Non-snapshot tracker for logging, scroll deduplication, and room-state sync bookkeeping.
 * Keeping these fields out of Compose snapshot state prevents redundant recompositions and
 * avoids false external-sync pulses when UI echoes return through `roomStates`.
 */
private class RoomDashboardTracker(
    initialRoomStates: Map<String, String>,
    var lastHandledScrollId: Long?
) {
    var lastLoggedNode: DocumentNode? = null
    var lastCanScrollDown: Boolean? = null
    var lastCanScrollUp: Boolean? = null
    var pulseSequence: Int = 0

    private val lastSyncedValues = HashMap<String, String>(initialRoomStates.size + 8).apply {
        putAll(initialRoomStates)
    }

    fun recordLocalEmission(category: String, target: String, value: String) {
        val catUpper = category.uppercase().trim()
        val targetUpper = target.uppercase().trim()
        lastSyncedValues["$catUpper-$targetUpper"] = value
        if (catUpper.contains("PRIVACY") || catUpper == "DND") {
            lastSyncedValues[SystemStateKey.DND.key] = value
        }
    }

    fun collectExternalChanges(roomStates: Map<String, String>): Map<String, String>? {
        var diff: LinkedHashMap<String, String>? = null
        for ((key, value) in roomStates) {
            if (lastSyncedValues[key] != value) {
                val targetDiff = diff ?: LinkedHashMap<String, String>(4).also { diff = it }
                targetDiff[key] = value
                lastSyncedValues[key] = value
            }
        }
        if (lastSyncedValues.size > roomStates.size) {
            val iterator = lastSyncedValues.keys.iterator()
            while (iterator.hasNext()) {
                if (!roomStates.containsKey(iterator.next())) {
                    iterator.remove()
                }
            }
        }
        return diff
    }
}

@Composable
fun RoomControlDashboardView(
    node: DocumentNode,
    roomStates: Map<String, String> = emptyMap(),
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onRoomControlChange: (category: String, target: String, value: String) -> Unit = { _, _, _ -> }
) {
    val tracker = remember(node.name) {
        RoomDashboardTracker(
            initialRoomStates = roomStates,
            lastHandledScrollId = scrollEvent?.id
        )
    }

    SideEffect {
        if (tracker.lastLoggedNode !== node) {
            tracker.lastLoggedNode = node
            Logger.d("RoomControlDashboardView rendering node '${node.name}'", "ROOM_DASHBOARD")
        }
    }

    val controlStateState = remember(node.name) {
        mutableStateOf(RoomControlSyncEngine.syncRoomStates(roomStates, SingleRoomControlState()))
    }
    var aiPulseEvent by remember(node.name) { mutableStateOf<AiPulseEvent?>(null) }

    LaunchedEffect(node.name, roomStates) {
        val changedEntries = tracker.collectExternalChanges(roomStates)
        if (!changedEntries.isNullOrEmpty()) {
            val current = controlStateState.value
            val synced = RoomControlSyncEngine.syncRoomStates(changedEntries, current)
            if (synced != current) {
                controlStateState.value = synced
                val lastChangedKey = changedEntries.keys.lastOrNull()?.uppercase()
                if (lastChangedKey != null) {
                    aiPulseEvent = AiPulseEvent(
                        category = lastChangedKey,
                        sequence = ++tracker.pulseSequence
                    )
                }
            }
        }
    }

    if (aiPulseEvent != null) {
        LaunchedEffect(aiPulseEvent) {
            delay(AI_PULSE_DURATION)
            aiPulseEvent = null
        }
    }

    val listState = key(node.name) { rememberLazyListState() }
    val canScrollDown by remember(listState) { derivedStateOf { listState.canScrollForward } }
    val canScrollUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val latestOnScrollStatusChanged by rememberUpdatedState(onScrollStatusChanged)

    SideEffect {
        if (tracker.lastCanScrollDown != canScrollDown || tracker.lastCanScrollUp != canScrollUp) {
            tracker.lastCanScrollDown = canScrollDown
            tracker.lastCanScrollUp = canScrollUp
            latestOnScrollStatusChanged(canScrollDown, canScrollUp)
        }
    }

    if (scrollEvent != null) {
        LaunchedEffect(scrollEvent.id) {
            if (scrollEvent.id == tracker.lastHandledScrollId) return@LaunchedEffect
            tracker.lastHandledScrollId = scrollEvent.id
            when (scrollEvent.direction) {
                "DOWN" -> {
                    val target = (listState.firstVisibleItemIndex + VOICE_SCROLL_STEP)
                        .coerceAtMost(LAST_CONTROL_ITEM_INDEX)
                    listState.animateScrollToItem(target)
                }
                "UP" -> {
                    val target = (listState.firstVisibleItemIndex - VOICE_SCROLL_STEP)
                        .coerceAtLeast(0)
                    listState.animateScrollToItem(target)
                }
                "TOP" -> listState.animateScrollToItem(0)
                "BOTTOM" -> listState.animateScrollToItem(LAST_CONTROL_ITEM_INDEX)
            }
        }
    }

    val haptic = LocalHapticFeedback.current
    val latestOnRoomControlChange by rememberUpdatedState(onRoomControlChange)

    val emitRoomControl = remember(tracker) {
        { category: String, target: String, value: String ->
            tracker.recordLocalEmission(category, target, value)
            latestOnRoomControlChange(category, target, value)
        }
    }

    // Derived per-card state slices so interacting with one control only recomposes that single card.
    val roomLightOnState = remember(controlStateState) {
        derivedStateOf { controlStateState.value.roomLightOn }
    }
    val brightnessPercentState = remember(controlStateState) {
        derivedStateOf { controlStateState.value.brightnessPercent }
    }
    val nightLightOnState = remember(controlStateState) {
        derivedStateOf { controlStateState.value.nightLightOn }
    }
    val thermostatState = remember(controlStateState) {
        derivedStateOf {
            val s = controlStateState.value
            ThermostatState(
                targetTempC = s.targetTempC,
                isCelsius = s.isCelsius,
                isPowerOn = s.thermostatPowerOn
            )
        }
    }
    val rotaryFanState = remember(controlStateState) {
        derivedStateOf { RotaryFanState(fanSpeedIndex = controlStateState.value.fanSpeedIndex) }
    }
    val curtainSliderState = remember(controlStateState) {
        derivedStateOf { CurtainSliderState(curtainRange = controlStateState.value.curtainRange) }
    }
    val valetOnState = remember(controlStateState) {
        derivedStateOf { controlStateState.value.valetOn }
    }
    val privacyOnState = remember(controlStateState) {
        derivedStateOf { controlStateState.value.privacyPleaseOn }
    }
    val makeUpOnState = remember(controlStateState) {
        derivedStateOf { controlStateState.value.makeUpRoomOn }
    }

    // Stable, remembered callbacks reading/mutating controlStateState without top-level snapshot subscription.
    val onToggleLightPower = remember(controlStateState, haptic, emitRoomControl) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = controlStateState.value
            val newOn = !prev.roomLightOn
            val newBrightness = if (newOn) prev.lastNonZeroBrightness.coerceAtLeast(20) else 0
            controlStateState.value = prev.copy(
                roomLightOn = newOn,
                brightnessPercent = newBrightness
            )
            emitRoomControl("Room Light", ROOM_TARGET, if (newOn) STATE_ON else STATE_OFF)
            emitRoomControl("Room Light Brightness", ROOM_TARGET, "$newBrightness%")
        }
    }

    val onLightBrightnessChange = remember(controlStateState, haptic, emitRoomControl) {
        { newPct: Int ->
            val prev = controlStateState.value
            if (newPct != prev.brightnessPercent) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val newOn = newPct > 0
                controlStateState.value = prev.copy(
                    brightnessPercent = newPct,
                    lastNonZeroBrightness = if (newPct > 0) newPct else prev.lastNonZeroBrightness,
                    roomLightOn = newOn
                )
                emitRoomControl("Room Light Brightness", ROOM_TARGET, "$newPct%")
                if (newOn != prev.roomLightOn) {
                    emitRoomControl("Room Light", ROOM_TARGET, if (newOn) STATE_ON else STATE_OFF)
                }
            }
        }
    }

    val onToggleNightLight = remember(controlStateState, haptic, emitRoomControl) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = controlStateState.value
            val newOn = !prev.nightLightOn
            controlStateState.value = prev.copy(nightLightOn = newOn)
            emitRoomControl("Night Light", ROOM_TARGET, if (newOn) STATE_ON else STATE_OFF)
        }
    }

    val onTempChange = remember(controlStateState, haptic, emitRoomControl) {
        { newTempC: Int ->
            val prev = controlStateState.value
            if (newTempC != prev.targetTempC || !prev.thermostatPowerOn) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val wasOff = !prev.thermostatPowerOn
                controlStateState.value = prev.copy(
                    targetTempC = newTempC,
                    thermostatPowerOn = true
                )
                val displayStr = if (prev.isCelsius) {
                    "${newTempC}°C"
                } else {
                    "${celsiusToFahrenheit(newTempC)}°F"
                }
                emitRoomControl("Climate Temp", ROOM_TARGET, displayStr)
                if (wasOff) {
                    emitRoomControl("Climate Power", ROOM_TARGET, STATE_ON)
                }
            }
        }
    }

    val onUnitToggle = remember(controlStateState, haptic, emitRoomControl) {
        { newIsCelsius: Boolean ->
            val prev = controlStateState.value
            if (newIsCelsius != prev.isCelsius) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                controlStateState.value = prev.copy(isCelsius = newIsCelsius)
                emitRoomControl("Climate Unit", ROOM_TARGET, if (newIsCelsius) "C" else "F")
            }
        }
    }

    val onThermostatPowerToggle = remember(controlStateState, haptic, emitRoomControl) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = controlStateState.value
            val newPower = !prev.thermostatPowerOn
            controlStateState.value = prev.copy(thermostatPowerOn = newPower)
            emitRoomControl("Climate Power", ROOM_TARGET, if (newPower) STATE_ON else STATE_OFF)
        }
    }

    val onFanSpeedChange = remember(controlStateState, haptic, emitRoomControl) {
        { newIndex: Int ->
            val clamped = newIndex.coerceIn(0, FAN_SPEED_LEVELS.lastIndex)
            val prev = controlStateState.value
            if (clamped != prev.fanSpeedIndex) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                controlStateState.value = prev.copy(fanSpeedIndex = clamped)
                emitRoomControl("Fan Speed", ROOM_TARGET, FAN_SPEED_LEVELS[clamped])
            }
        }
    }

    val onCurtainRangeChange = remember(controlStateState, haptic, emitRoomControl) {
        { newRange: ClosedFloatingPointRange<Float> ->
            val prev = controlStateState.value
            if (newRange != prev.curtainRange) {
                val prevLeftPct = (prev.curtainRange.start * 100f).roundToInt()
                val prevRightPct = (prev.curtainRange.endInclusive * 100f).roundToInt()
                val leftPct = (newRange.start * 100f).roundToInt()
                val rightPct = (newRange.endInclusive * 100f).roundToInt()
                controlStateState.value = prev.copy(curtainRange = newRange)
                if (leftPct != prevLeftPct || rightPct != prevRightPct) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    emitRoomControl("Curtains", ROOM_TARGET, "Left $leftPct% - Right $rightPct%")
                }
            }
        }
    }

    val onToggleValet = remember(controlStateState, haptic, emitRoomControl) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = controlStateState.value
            val newOn = !prev.valetOn
            controlStateState.value = prev.copy(valetOn = newOn)
            emitRoomControl("Valet", ROOM_TARGET, if (newOn) STATE_ON else STATE_OFF)
        }
    }

    val onTogglePrivacy = remember(controlStateState, haptic, emitRoomControl) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = controlStateState.value
            val newOn = !prev.privacyPleaseOn
            controlStateState.value = prev.copy(privacyPleaseOn = newOn)
            emitRoomControl("Privacy Please", ROOM_TARGET, if (newOn) STATE_ON else STATE_OFF)
        }
    }

    val onToggleMakeUp = remember(controlStateState, haptic, emitRoomControl) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val prev = controlStateState.value
            val newOn = !prev.makeUpRoomOn
            controlStateState.value = prev.copy(makeUpRoomOn = newOn)
            emitRoomControl("Make Up Room", ROOM_TARGET, if (newOn) STATE_ON else STATE_OFF)
        }
    }

    val pulseCategory = aiPulseEvent?.category
    val pulseFlags = remember(pulseCategory) { resolveAiPulseFlags(pulseCategory) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. ROOM LIGHT
        item(key = "room_light", contentType = CONTENT_TYPE_LIGHT_SLIDER) {
            RoomLightDashboardItem(
                isOnState = roomLightOnState,
                brightnessPercentState = brightnessPercentState,
                isHighlighted = pulseFlags.light,
                onTogglePower = onToggleLightPower,
                onBrightnessChange = onLightBrightnessChange
            )
        }

        // 2. NIGHT LIGHT
        item(key = "night_light", contentType = CONTENT_TYPE_TOGGLE_ROW) {
            RoomToggleDashboardItem(
                titleRes = Res.string.room_night_light_title,
                isOnState = nightLightOnState,
                isHighlighted = pulseFlags.night,
                onToggle = onToggleNightLight
            )
        }

        // 3. CIRCULAR THERMOSTAT + °C/F & ON/OFF CARD
        item(key = "climate_thermostat", contentType = CONTENT_TYPE_THERMOSTAT) {
            ClimateThermostatDashboardItem(
                thermostatState = thermostatState,
                isHighlighted = pulseFlags.climate,
                onTempChange = onTempChange,
                onUnitToggle = onUnitToggle,
                onPowerToggle = onThermostatPowerToggle
            )
        }

        // 4. ROTARY FAN (OFF / LOW / MID / HIGH / MAX)
        item(key = "rotary_fan", contentType = CONTENT_TYPE_ROTARY_FAN) {
            RotaryFanDashboardItem(
                rotaryFanState = rotaryFanState,
                isHighlighted = pulseFlags.fan,
                onFanSpeedChange = onFanSpeedChange
            )
        }

        // 5. CURTAIN SLIDER (Left 0..47%, Right 53..100%)
        item(key = "curtain_slider", contentType = CONTENT_TYPE_CURTAIN_SLIDER) {
            CurtainSliderDashboardItem(
                curtainSliderState = curtainSliderState,
                isHighlighted = pulseFlags.curtain,
                onCurtainRangeChange = onCurtainRangeChange
            )
        }

        // 6. VALET
        item(key = "valet", contentType = CONTENT_TYPE_TOGGLE_ROW) {
            RoomToggleDashboardItem(
                titleRes = Res.string.room_valet_title,
                isOnState = valetOnState,
                isHighlighted = pulseFlags.valet,
                onToggle = onToggleValet
            )
        }

        // 7. PRIVACY PLEASE
        item(key = "privacy", contentType = CONTENT_TYPE_TOGGLE_ROW) {
            RoomToggleDashboardItem(
                titleRes = Res.string.room_privacy_title,
                isOnState = privacyOnState,
                isHighlighted = pulseFlags.privacy,
                onToggle = onTogglePrivacy
            )
        }

        // 8. MAKE UP ROOM
        item(key = "makeup_room", contentType = CONTENT_TYPE_TOGGLE_ROW) {
            RoomToggleDashboardItem(
                titleRes = Res.string.room_makeup_title,
                isOnState = makeUpOnState,
                isHighlighted = pulseFlags.makeUp,
                onToggle = onToggleMakeUp
            )
        }

        item(key = "bottom_spacer", contentType = CONTENT_TYPE_SPACER) {
            Spacer(modifier = Modifier.fillMaxWidth().height(8.dp))
        }
    }
}

@Composable
private fun RoomLightDashboardItem(
    isOnState: State<Boolean>,
    brightnessPercentState: State<Int>,
    isHighlighted: Boolean,
    onTogglePower: () -> Unit,
    onBrightnessChange: (Int) -> Unit
) {
    RoomLightCard(
        isOn = isOnState.value,
        brightnessPercent = brightnessPercentState.value,
        isHighlighted = isHighlighted,
        onTogglePower = onTogglePower,
        onBrightnessChange = onBrightnessChange
    )
}

@Composable
private fun RoomToggleDashboardItem(
    titleRes: StringResource,
    isOnState: State<Boolean>,
    isHighlighted: Boolean,
    onToggle: () -> Unit
) {
    RoomToggleRowCard(
        title = stringResource(titleRes),
        isOn = isOnState.value,
        isHighlighted = isHighlighted,
        onToggle = onToggle
    )
}

@Composable
private fun ClimateThermostatDashboardItem(
    thermostatState: State<ThermostatState>,
    isHighlighted: Boolean,
    onTempChange: (Int) -> Unit,
    onUnitToggle: (Boolean) -> Unit,
    onPowerToggle: () -> Unit
) {
    ClimateThermostat(
        state = thermostatState.value,
        isHighlighted = isHighlighted,
        onTempChange = onTempChange,
        onUnitToggle = onUnitToggle,
        onPowerToggle = onPowerToggle
    )
}

@Composable
private fun RotaryFanDashboardItem(
    rotaryFanState: State<RotaryFanState>,
    isHighlighted: Boolean,
    onFanSpeedChange: (Int) -> Unit
) {
    RotaryFan(
        state = rotaryFanState.value,
        isHighlighted = isHighlighted,
        onFanSpeedChange = onFanSpeedChange
    )
}

@Composable
private fun CurtainSliderDashboardItem(
    curtainSliderState: State<CurtainSliderState>,
    isHighlighted: Boolean,
    onCurtainRangeChange: (ClosedFloatingPointRange<Float>) -> Unit
) {
    CurtainSlider(
        state = curtainSliderState.value,
        isHighlighted = isHighlighted,
        onCurtainRangeChange = onCurtainRangeChange
    )
}
