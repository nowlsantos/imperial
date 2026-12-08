package com.nowlsantos.imperial.ui.component

import com.nowlsantos.imperial.ui.component.room.RoomControlSyncEngine
import com.nowlsantos.imperial.ui.component.room.SingleRoomControlState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoomControlSyncEngineTest {

    @Test
    fun roomLight_onOff_and_brightness_percentage_sync_cleanly() {
        var state = SingleRoomControlState()

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf("ROOM LIGHT-ROOM" to "ON"),
            currentState = state
        )
        assertTrue(state.roomLightOn)
        assertEquals(80, state.brightnessPercent)

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf("ROOM LIGHT-ROOM" to "45%"),
            currentState = state
        )
        assertTrue(state.roomLightOn)
        assertEquals(45, state.brightnessPercent)

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf("ROOM LIGHT-ROOM" to "OFF"),
            currentState = state
        )
        assertFalse(state.roomLightOn)
        assertEquals(0, state.brightnessPercent)
    }

    @Test
    fun thermostat_temperature_unit_and_power_sync_cleanly() {
        var state = SingleRoomControlState()
        assertEquals(23, state.targetTempC)

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf("CLIMATE-ROOM" to "25°C"),
            currentState = state
        )
        assertEquals(25, state.targetTempC)
        assertTrue(state.thermostatPowerOn)

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf("CLIMATE-ROOM" to "Fahrenheit"),
            currentState = state
        )
        assertFalse(state.isCelsius)

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf("CLIMATE-ROOM" to "OFF"),
            currentState = state
        )
        assertFalse(state.thermostatPowerOn)
        assertEquals(25, state.targetTempC)
    }

    @Test
    fun rotaryFan_curtainSlider_and_guest_service_toggles_sync_cleanly() {
        var state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf(
                "NIGHT LIGHT-ROOM" to "ON",
                "FAN SPEED-ROOM" to "MAX",
                "CURTAINS-ROOM" to "CLOSED",
                "VALET-ROOM" to "ON",
                "dnd" to "ON",
                "MAKE UP ROOM-ROOM" to "ON"
            ),
            currentState = SingleRoomControlState()
        )

        assertTrue(state.nightLightOn)
        assertEquals(4, state.fanSpeedIndex)
        assertEquals(0.47f..0.53f, state.curtainRange)
        assertTrue(state.valetOn)
        assertTrue(state.privacyPleaseOn)
        assertTrue(state.makeUpRoomOn)

        state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf(
                "FAN SPEED-ROOM" to "MID",
                "CURTAINS-ROOM" to "Left 15% - Right 85%"
            ),
            currentState = state
        )
        assertEquals(2, state.fanSpeedIndex)
        assertEquals(0.15f..0.85f, state.curtainRange)
    }

    @Test
    fun climate_power_off_subkey_overrides_climate_temp_on_remount() {
        val state = RoomControlSyncEngine.syncRoomStates(
            entries = mapOf(
                "CLIMATE TEMP-ROOM" to "21°C",
                "CLIMATE POWER-ROOM" to "OFF"
            ),
            currentState = SingleRoomControlState()
        )

        assertEquals(21, state.targetTempC)
        assertFalse(state.thermostatPowerOn)
    }
}
