package com.nowlsantos.imperial.ui.component.room

/**
 * Unified single-page Room Control state mirroring every card in RoomControlDashboardView.
 */
data class SingleRoomControlState(
    val roomLightOn: Boolean = false,
    val brightnessPercent: Int = 0,
    val lastNonZeroBrightness: Int = 80,
    val nightLightOn: Boolean = false,
    val targetTempC: Int = 23,
    val isCelsius: Boolean = true,
    val thermostatPowerOn: Boolean = false,
    val fanSpeedIndex: Int = 0, // 0: OFF, 1: LOW, 2: MID, 3: HIGH, 4: MAX
    val curtainRange: ClosedFloatingPointRange<Float> = 0f..1f,
    val valetOn: Boolean = false,
    val privacyPleaseOn: Boolean = false,
    val makeUpRoomOn: Boolean = false,
)

/**
 * ROOM CONTROL SYNC ENGINE
 * Parses incoming roomStates key-value pairs from both UI actions and Aris voice tool calls
 * (update_room_control, set_do_not_disturb, schedule_valet_pickup, request_housekeeping_service)
 * into a unified SingleRoomControlState.
 */
object RoomControlSyncEngine {

    private val DIGITS_REGEX = Regex("\\d+")
    private val SIDE_FIRST_REGEX = mapOf(
        "left" to Regex("\\bleft\\b[^\\d\\n]{0,20}(\\d+)"),
        "right" to Regex("\\bright\\b[^\\d\\n]{0,20}(\\d+)")
    )
    private val NUMBER_FIRST_REGEX = mapOf(
        "left" to Regex("(\\d+)\\s*(?:%|percent)?(?:\\s+(?:on|of|the|side|curtain|curtains)){0,4}\\s+\\bleft\\b"),
        "right" to Regex("(\\d+)\\s*(?:%|percent)?(?:\\s+(?:on|of|the|side|curtain|curtains)){0,4}\\s+\\bright\\b")
    )

    fun syncRoomStates(
        entries: Map<String, String>,
        currentState: SingleRoomControlState
    ): SingleRoomControlState {
        if (entries.isEmpty()) return currentState

        // Process presets first, general voice keys second, and explicit UI sub-keys last
        val presetEntries = entries.filter { (k, _) ->
            val u = k.uppercase()
            u.contains("MOOD") || u.contains("PRESET") || u.contains("SCENE")
        }
        val specificSubKeys = entries.filter { (k, _) ->
            val u = k.uppercase()
            val cat = u.substringBefore("-").trim()
            val suffix = u.substringAfter("-", "").trim()
            (
                u.startsWith("CLIMATE TEMP") ||
                    u.startsWith("CLIMATE UNIT") ||
                    u.startsWith("CLIMATE POWER") ||
                    u.startsWith("ROOM LIGHT BRIGHTNESS") ||
                    u == "DND" ||
                    ((cat.contains("CURTAIN") || cat.contains("DRAPE") || cat.contains("BLIND")) &&
                        (suffix.contains("LEFT") || suffix.contains("RIGHT")))
                )
        }
        val generalEntries = entries.filter { (k, _) ->
            k !in presetEntries.keys && k !in specificSubKeys.keys
        }

        var next = currentState

        (presetEntries.entries + generalEntries.entries + specificSubKeys.entries).forEach { (key, rawValue) ->
            val keyUpper = key.trim().uppercase()
            val category = keyUpper.substringBefore("-").trim()
            val targetSuffix = keyUpper.substringAfter("-", "").trim()
            val cleanValue = rawValue.substringBefore("-").trim()
            val valLower = cleanValue.lowercase()

            when {
                keyUpper == "DND" ||
                    category.contains("PRIVACY") ||
                    category.contains("DND") ||
                    category.contains("DISTURB") -> {
                    val isOn = parseOnOff(valLower, defaultOn = next.privacyPleaseOn)
                    next = next.copy(privacyPleaseOn = isOn)
                }

                category.contains("VALET") -> {
                    val isOn = when {
                        valLower.contains("off") || valLower.contains("cancel") || valLower.contains("disable") -> false
                        valLower.contains("on") || valLower.contains("schedule") || valLower.contains("request") -> true
                        else -> next.valetOn
                    }
                    next = next.copy(valetOn = isOn)
                }

                category.contains("MAKE UP") ||
                    category.contains("MAKEUP") ||
                    category.contains("HOUSEKEEPING") -> {
                    val isOn = when {
                        valLower.contains("off") || valLower.contains("cancel") || valLower.contains("disable") -> false
                        valLower.contains("on") || valLower.contains("confirm") || valLower.contains("request") || valLower.contains("dispatch") -> true
                        else -> next.makeUpRoomOn
                    }
                    next = next.copy(makeUpRoomOn = isOn)
                }

                category.contains("NIGHT") || keyUpper.contains("NIGHT") -> {
                    val isOn = parseOnOff(valLower, defaultOn = next.nightLightOn)
                    next = next.copy(nightLightOn = isOn)
                }

                category == "CLIMATE UNIT" || (category.contains("UNIT") && (valLower.contains("c") || valLower.contains("f"))) -> {
                    val isCelsius = when {
                        valLower.contains("f") -> false
                        valLower.contains("c") -> true
                        else -> next.isCelsius
                    }
                    next = next.copy(isCelsius = isCelsius)
                }

                category == "CLIMATE POWER" || category.contains("THERMOSTAT POWER") || category.contains("AC POWER") -> {
                    val isOn = parseOnOff(valLower, defaultOn = next.thermostatPowerOn)
                    next = next.copy(thermostatPowerOn = isOn)
                }

                category == "CLIMATE TEMP" -> {
                    DIGITS_REGEX.find(cleanValue)?.value?.toIntOrNull()?.let { tempNumber ->
                        val tempC = if (cleanValue.contains("F", ignoreCase = true)) {
                            ((tempNumber - 32) * 5 / 9)
                        } else {
                            tempNumber
                        }.coerceIn(16, 30)
                        next = next.copy(targetTempC = tempC)
                    }
                }

                category.contains("CLIMATE") ||
                    category.contains("TEMP") ||
                    category.contains("THERMOSTAT") ||
                    category == "AC" ||
                    category.contains("AIRCON") -> {
                    val tempNumber = DIGITS_REGEX.find(cleanValue)?.value?.toIntOrNull()
                    val wantsOff = valLower == "off" || valLower.contains("turn off") || valLower.contains("disable")
                    val wantsOn = !wantsOff && (valLower == "on" || valLower.contains("turn on") || valLower.contains("enable"))
                    val wantsFahrenheit = tempNumber == null && (valLower.contains("fahrenheit") || valLower == "f" || valLower == "°f")
                    val wantsCelsius = tempNumber == null && (valLower.contains("celsius") || valLower == "c" || valLower == "°c")

                    next = when {
                        wantsOff -> next.copy(thermostatPowerOn = false)
                        wantsFahrenheit -> next.copy(isCelsius = false)
                        wantsCelsius -> next.copy(isCelsius = true)
                        tempNumber != null -> {
                            val isF = cleanValue.contains("F", ignoreCase = true)
                            val tempC = if (isF) ((tempNumber - 32) * 5 / 9) else tempNumber
                            next.copy(
                                targetTempC = tempC.coerceIn(16, 30),
                                thermostatPowerOn = true
                            )
                        }
                        valLower.contains("warm") || valLower.contains("raise") || valLower.contains("up") || valLower.contains("increase") -> {
                            next.copy(
                                targetTempC = (next.targetTempC + 2).coerceIn(16, 30),
                                thermostatPowerOn = true
                            )
                        }
                        valLower.contains("cool") || valLower.contains("lower") || valLower.contains("down") || valLower.contains("decrease") -> {
                            next.copy(
                                targetTempC = (next.targetTempC - 2).coerceIn(16, 30),
                                thermostatPowerOn = true
                            )
                        }
                        wantsOn -> next.copy(thermostatPowerOn = true)
                        else -> next
                    }
                }

                category == "ROOM LIGHT BRIGHTNESS" -> {
                    DIGITS_REGEX.find(cleanValue)?.value?.toIntOrNull()?.coerceIn(0, 100)?.let { pct ->
                        next = next.copy(
                            brightnessPercent = pct,
                            lastNonZeroBrightness = if (pct > 0) pct else next.lastNonZeroBrightness,
                            roomLightOn = pct > 0
                        )
                    }
                }

                category.contains("LIGHT") ||
                    category.contains("DIMMER") ||
                    category.contains("ILLUMINATION") ||
                    category.contains("BRIGHTNESS") ||
                    category.contains("MASTER") -> {
                    val wantsOff = valLower == "off" || valLower.contains("turn off") || valLower.contains("disable") || valLower.contains("deactivate")
                    val hasPercent = cleanValue.contains("%")
                    val hasLevelWord = valLower.contains("level")
                    val numericVal = DIGITS_REGEX.find(cleanValue)?.value?.toIntOrNull()

                    when {
                        wantsOff -> {
                            next = next.copy(
                                roomLightOn = false,
                                brightnessPercent = 0
                            )
                        }
                        numericVal != null -> {
                            val pct = if (!hasPercent && (hasLevelWord || numericVal in 0..5)) {
                                (numericVal.coerceIn(0, 5) * 20)
                            } else {
                                numericVal.coerceIn(0, 100)
                            }
                            next = next.copy(
                                brightnessPercent = pct,
                                lastNonZeroBrightness = if (pct > 0) pct else next.lastNonZeroBrightness,
                                roomLightOn = pct > 0
                            )
                        }
                        valLower.contains("dim") || valLower.contains("lower") || valLower.contains("down") || valLower.contains("soft") || valLower.contains("less") -> {
                            val base = if (next.brightnessPercent == 0) next.lastNonZeroBrightness else next.brightnessPercent
                            val pct = (base - 20).coerceAtLeast(10)
                            next = next.copy(
                                brightnessPercent = pct,
                                lastNonZeroBrightness = pct,
                                roomLightOn = true
                            )
                        }
                        valLower.contains("illuminate") || valLower.contains("bright") || valLower.contains("increase") || valLower.contains("up") || valLower.contains("more") || valLower.contains("higher") -> {
                            val base = if (next.brightnessPercent == 0) 60 else next.brightnessPercent
                            val pct = (base + 20).coerceAtMost(100)
                            next = next.copy(
                                brightnessPercent = pct,
                                lastNonZeroBrightness = pct,
                                roomLightOn = true
                            )
                        }
                        valLower.contains("on") || valLower.contains("enable") || valLower.contains("activate") -> {
                            val pct = if (next.brightnessPercent > 0) next.brightnessPercent else next.lastNonZeroBrightness.coerceAtLeast(20)
                            next = next.copy(
                                roomLightOn = true,
                                brightnessPercent = pct,
                                lastNonZeroBrightness = pct
                            )
                        }
                    }
                }

                category.contains("FAN") || category.contains("VENTILATION") || category.contains("BLOWER") -> {
                    val speedIndex = when {
                        valLower.contains("off") || valLower == "0" -> 0
                        valLower.contains("low") || valLower == "1" || valLower == "on" -> 1
                        valLower.contains("mid") || valLower.contains("medium") || valLower == "2" -> 2
                        valLower.contains("high") || valLower == "3" -> 3
                        valLower.contains("max") || valLower == "4" -> 4
                        else -> DIGITS_REGEX.find(cleanValue)?.value?.toIntOrNull()?.coerceIn(0, 4) ?: next.fanSpeedIndex
                    }
                    next = next.copy(fanSpeedIndex = speedIndex)
                }

                category.contains("CURTAIN") || category.contains("DRAPE") || category.contains("BLIND") -> {
                    next = next.copy(
                        curtainRange = parseCurtainRange(
                            targetSuffix = targetSuffix,
                            rawValue = rawValue,
                            currentRange = next.curtainRange
                        )
                    )
                }

                category.contains("MOOD") || category.contains("PRESET") || category.contains("SCENE") -> {
                    next = when {
                        valLower.contains("relax") -> next.copy(
                            roomLightOn = true,
                            brightnessPercent = 40,
                            lastNonZeroBrightness = 40,
                            curtainRange = 0.47f..0.53f,
                            fanSpeedIndex = 1,
                            targetTempC = 21,
                            thermostatPowerOn = true
                        )
                        valLower.contains("cinema") -> next.copy(
                            roomLightOn = true,
                            brightnessPercent = 20,
                            lastNonZeroBrightness = 20,
                            curtainRange = 0.47f..0.53f,
                            fanSpeedIndex = 2,
                            targetTempC = 20,
                            thermostatPowerOn = true
                        )
                        valLower.contains("daylight") -> next.copy(
                            roomLightOn = true,
                            brightnessPercent = 100,
                            lastNonZeroBrightness = 100,
                            curtainRange = 0f..1f,
                            fanSpeedIndex = 1,
                            targetTempC = 20,
                            thermostatPowerOn = true
                        )
                        valLower.contains("lounge") -> next.copy(
                            roomLightOn = true,
                            brightnessPercent = 60,
                            lastNonZeroBrightness = 60,
                            curtainRange = 0f..1f,
                            fanSpeedIndex = 2,
                            targetTempC = 22,
                            thermostatPowerOn = true
                        )
                        else -> next
                    }
                }
            }
        }

        return next
    }

    private fun parseCurtainRange(
        targetSuffix: String,
        rawValue: String,
        currentRange: ClosedFloatingPointRange<Float>
    ): ClosedFloatingPointRange<Float> {
        val currentStart = currentRange.start.coerceIn(0f, 0.47f)
        val currentEnd = currentRange.endInclusive.coerceIn(0.53f, 1f)
        val rawLower = rawValue.trim().lowercase()
        val targetIsLeft = targetSuffix.contains("LEFT")
        val targetIsRight = targetSuffix.contains("RIGHT")

        val explicitLeft = extractSidePercent(rawLower, "left")
        val explicitRight = extractSidePercent(rawLower, "right")
        if (explicitLeft != null || explicitRight != null) {
            val s = (explicitLeft ?: currentStart).coerceIn(0f, 0.47f)
            val e = (explicitRight ?: currentEnd).coerceIn(0.53f, 1f)
            return s..e
        }

        val numbers = DIGITS_REGEX.findAll(rawValue)
            .mapNotNull { it.value.toFloatOrNull()?.div(100f) }
            .toList()

        if (numbers.size >= 2) {
            val s = numbers[0].coerceIn(0f, 0.47f)
            val e = numbers[1].coerceIn(0.53f, 1f)
            return s..e
        }

        if (numbers.size == 1) {
            val v = numbers[0]
            val mentionsLeft = targetIsLeft || (rawLower.contains("left") && !rawLower.contains("right"))
            val mentionsRight = targetIsRight || (rawLower.contains("right") && !rawLower.contains("left"))
            return when {
                mentionsLeft && !mentionsRight -> v.coerceIn(0f, 0.47f)..currentEnd
                mentionsRight && !mentionsLeft -> currentStart..v.coerceIn(0.53f, 1f)
                else -> {
                    val isClosedVerb = rawLower.contains("close") || rawLower.contains("shut")
                    val openness = if (isClosedVerb) 1f - v.coerceIn(0f, 1f) else v.coerceIn(0f, 1f)
                    val offset = 0.47f * (1f - openness)
                    offset.coerceIn(0f, 0.47f)..(1f - offset).coerceIn(0.53f, 1f)
                }
            }
        }

        val isClosed = rawLower.contains("close") || rawLower.contains("shut") || rawLower == "off"
        val isOpen = rawLower.contains("open") || rawLower == "on"
        val mentionsLeft = targetIsLeft || (rawLower.contains("left") && !rawLower.contains("right"))
        val mentionsRight = targetIsRight || (rawLower.contains("right") && !rawLower.contains("left"))

        return when {
            mentionsLeft && !mentionsRight -> when {
                isClosed -> 0.47f..currentEnd
                isOpen -> 0f..currentEnd
                else -> currentRange
            }
            mentionsRight && !mentionsLeft -> when {
                isClosed -> currentStart..0.53f
                isOpen -> currentStart..1f
                else -> currentRange
            }
            isClosed -> 0.47f..0.53f
            isOpen -> 0f..1f
            else -> currentRange
        }
    }

    private fun extractSidePercent(rawLower: String, side: String): Float? {
        val sideFirst = SIDE_FIRST_REGEX[side]
            ?.find(rawLower)
            ?.groupValues
            ?.getOrNull(1)
            ?.toFloatOrNull()
        if (sideFirst != null) return sideFirst / 100f

        val numberFirst = NUMBER_FIRST_REGEX[side]
            ?.find(rawLower)
            ?.groupValues
            ?.getOrNull(1)
            ?.toFloatOrNull()
        return numberFirst?.div(100f)
    }

    private fun parseOnOff(valLower: String, defaultOn: Boolean): Boolean {
        val isOff = valLower == "off" || valLower.contains("turn off") || valLower.contains("disable") || valLower.contains("deactivate") || valLower == "false"
        val isOn = valLower == "on" || valLower.contains("turn on") || valLower.contains("enable") || valLower.contains("activate") || valLower == "true"
        return when {
            isOff -> false
            isOn -> true
            else -> defaultOn
        }
    }
}
