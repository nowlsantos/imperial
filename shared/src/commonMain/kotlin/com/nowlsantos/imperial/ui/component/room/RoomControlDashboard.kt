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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.nowlsantos.common.DocumentNode
import com.nowlsantos.imperial.presentation.ScrollEvent
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.room_makeup_title
import com.nowlsantos.imperial.resources.room_night_light_title
import com.nowlsantos.imperial.resources.room_privacy_title
import com.nowlsantos.imperial.resources.room_valet_title
import com.nowlsantos.imperial.utils.Logger
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun RoomControlDashboardView(
    node: DocumentNode,
    roomStates: Map<String, String> = emptyMap(),
    scrollEvent: ScrollEvent? = null,
    onScrollStatusChanged: (canScrollDown: Boolean, canScrollUp: Boolean) -> Unit = { _, _ -> },
    onRoomControlChange: (category: String, target: String, value: String) -> Unit = { _, _, _ -> }
) {
    Logger.d("RoomControlDashboardView rendering node '${node.name}'", "ROOM_DASHBOARD")

    var controlState by remember {
        mutableStateOf(RoomControlSyncEngine.syncRoomStates(roomStates, SingleRoomControlState()))
    }
    var lastSyncedRoomStates by remember { mutableStateOf(roomStates) }
    var aiPulseCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(roomStates) {
        val changedEntries = roomStates.filter { (key, value) ->
            lastSyncedRoomStates[key] != value
        }
        if (changedEntries.isNotEmpty()) {
            val synced = RoomControlSyncEngine.syncRoomStates(changedEntries, controlState)
            val changedByExternal = synced != controlState
            controlState = synced
            lastSyncedRoomStates = roomStates
            if (changedByExternal) {
                aiPulseCategory = changedEntries.keys.lastOrNull()?.uppercase()
                delay(2000L.milliseconds)
                aiPulseCategory = null
            }
        }
    }

    val listState = key(node.name) { rememberLazyListState() }
    val canScrollDown by remember(listState) { derivedStateOf { listState.canScrollForward } }
    val canScrollUp by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    var lastHandledScrollId by remember { mutableStateOf(scrollEvent?.id) }

    LaunchedEffect(canScrollDown, canScrollUp) {
        onScrollStatusChanged(canScrollDown, canScrollUp)
    }

    LaunchedEffect(scrollEvent) {
        scrollEvent?.let { event ->
            if (event.id == lastHandledScrollId) return@let
            lastHandledScrollId = event.id
            when (event.direction) {
                "DOWN" -> {
                    val target = (listState.firstVisibleItemIndex + 2).coerceAtMost(7)
                    listState.animateScrollToItem(target)
                }
                "UP" -> {
                    val target = (listState.firstVisibleItemIndex - 2).coerceAtLeast(0)
                    listState.animateScrollToItem(target)
                }
                "TOP" -> listState.animateScrollToItem(0)
                "BOTTOM" -> listState.animateScrollToItem(7)
            }
        }
    }

    val haptic = LocalHapticFeedback.current

    val pulseLight = aiPulseCategory?.let {
        (it.contains("LIGHT") && !it.contains("NIGHT")) || it.contains("DIMMER") || it.contains("BRIGHTNESS") || it.contains("MASTER")
    } == true
    val pulseNight = aiPulseCategory?.contains("NIGHT") == true
    val pulseClimate = aiPulseCategory?.let {
        it.contains("CLIMATE") || it.contains("TEMP") || it.contains("THERMOSTAT") || it.contains("AC")
    } == true
    val pulseFan = aiPulseCategory?.let {
        it.contains("FAN") || it.contains("VENTILATION")
    } == true
    val pulseCurtain = aiPulseCategory?.let {
        it.contains("CURTAIN") || it.contains("DRAPE") || it.contains("BLIND")
    } == true
    val pulseValet = aiPulseCategory?.contains("VALET") == true
    val pulsePrivacy = aiPulseCategory?.let {
        it == "DND" || it.contains("PRIVACY") || it.contains("DND")
    } == true
    val pulseMakeUp = aiPulseCategory?.let {
        it.contains("MAKE UP") || it.contains("MAKEUP") || it.contains("HOUSEKEEPING")
    } == true

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. ROOM LIGHT
        item(key = "room_light") {
            RoomLightCard(
                isOn = controlState.roomLightOn,
                brightnessPercent = controlState.brightnessPercent,
                isHighlighted = pulseLight,
                onTogglePower = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newOn = !controlState.roomLightOn
                    val newBrightness = if (newOn) controlState.lastNonZeroBrightness.coerceAtLeast(20) else 0
                    controlState = controlState.copy(
                        roomLightOn = newOn,
                        brightnessPercent = newBrightness
                    )
                    onRoomControlChange("Room Light", "ROOM", if (newOn) "ON" else "OFF")
                    onRoomControlChange("Room Light Brightness", "ROOM", "$newBrightness%")
                },
                onBrightnessChange = { newPct ->
                    val newOn = newPct > 0
                    if (newPct != controlState.brightnessPercent) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    controlState = controlState.copy(
                        brightnessPercent = newPct,
                        lastNonZeroBrightness = if (newPct > 0) newPct else controlState.lastNonZeroBrightness,
                        roomLightOn = newOn
                    )
                    onRoomControlChange("Room Light Brightness", "ROOM", "$newPct%")
                    onRoomControlChange("Room Light", "ROOM", if (newOn) "ON" else "OFF")
                }
            )
        }

        // 2. NIGHT LIGHT
        item(key = "night_light") {
            RoomToggleRowCard(
                title = stringResource(Res.string.room_night_light_title),
                isOn = controlState.nightLightOn,
                isHighlighted = pulseNight,
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newOn = !controlState.nightLightOn
                    controlState = controlState.copy(nightLightOn = newOn)
                    onRoomControlChange("Night Light", "ROOM", if (newOn) "ON" else "OFF")
                }
            )
        }

        // 3. CIRCULAR THERMOSTAT + °C/F & ON/OFF CARD
        item(key = "climate_thermostat") {
            ClimateThermostat(
                state = ThermostatState(
                    targetTempC = controlState.targetTempC,
                    isCelsius = controlState.isCelsius,
                    isPowerOn = controlState.thermostatPowerOn
                ),
                isHighlighted = pulseClimate,
                onTempChange = { newTempC ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val nextState = controlState.copy(targetTempC = newTempC, thermostatPowerOn = true)
                    controlState = nextState
                    val displayStr = if (nextState.isCelsius) {
                        "${newTempC}°C"
                    } else {
                        val tempF = ThermostatState(targetTempC = newTempC, isCelsius = false).targetTempF
                        "${tempF}°F"
                    }
                    onRoomControlChange("Climate Temp", "ROOM", displayStr)
                    onRoomControlChange("Climate Power", "ROOM", "ON")
                },
                onUnitToggle = { newIsCelsius ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    controlState = controlState.copy(isCelsius = newIsCelsius)
                    onRoomControlChange("Climate Unit", "ROOM", if (newIsCelsius) "C" else "F")
                },
                onPowerToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newPower = !controlState.thermostatPowerOn
                    controlState = controlState.copy(thermostatPowerOn = newPower)
                    onRoomControlChange("Climate Power", "ROOM", if (newPower) "ON" else "OFF")
                }
            )
        }

        // 4. ROTARY FAN (OFF / LOW / MID / HIGH / MAX)
        item(key = "rotary_fan") {
            RotaryFan(
                state = RotaryFanState(fanSpeedIndex = controlState.fanSpeedIndex),
                isHighlighted = pulseFan,
                onFanSpeedChange = { newIndex ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    controlState = controlState.copy(fanSpeedIndex = newIndex)
                    val levels = listOf("OFF", "LOW", "MID", "HIGH", "MAX")
                    onRoomControlChange("Fan Speed", "ROOM", levels[newIndex.coerceIn(0, 4)])
                }
            )
        }

        // 5. CURTAIN SLIDER (Left 0..47%, Right 53..100%)
        item(key = "curtain_slider") {
            CurtainSlider(
                state = CurtainSliderState(curtainRange = controlState.curtainRange),
                isHighlighted = pulseCurtain,
                onCurtainRangeChange = { newRange ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    controlState = controlState.copy(curtainRange = newRange)
                    val leftPct = (newRange.start * 100f).roundToInt()
                    val rightPct = (newRange.endInclusive * 100f).roundToInt()
                    onRoomControlChange("Curtains", "ROOM", "Left $leftPct% - Right $rightPct%")
                }
            )
        }

        // 6. VALET
        item(key = "valet") {
            RoomToggleRowCard(
                title = stringResource(Res.string.room_valet_title),
                isOn = controlState.valetOn,
                isHighlighted = pulseValet,
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newOn = !controlState.valetOn
                    controlState = controlState.copy(valetOn = newOn)
                    onRoomControlChange("Valet", "ROOM", if (newOn) "ON" else "OFF")
                }
            )
        }

        // 7. PRIVACY PLEASE
        item(key = "privacy") {
            RoomToggleRowCard(
                title = stringResource(Res.string.room_privacy_title),
                isOn = controlState.privacyPleaseOn,
                isHighlighted = pulsePrivacy,
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newOn = !controlState.privacyPleaseOn
                    controlState = controlState.copy(privacyPleaseOn = newOn)
                    onRoomControlChange("Privacy Please", "ROOM", if (newOn) "ON" else "OFF")
                }
            )
        }

        // 8. MAKE UP ROOM
        item(key = "makeup_room") {
            RoomToggleRowCard(
                title = stringResource(Res.string.room_makeup_title),
                isOn = controlState.makeUpRoomOn,
                isHighlighted = pulseMakeUp,
                onToggle = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val newOn = !controlState.makeUpRoomOn
                    controlState = controlState.copy(makeUpRoomOn = newOn)
                    onRoomControlChange("Make Up Room", "ROOM", if (newOn) "ON" else "OFF")
                }
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.fillMaxWidth().height(8.dp))
        }
    }
}
