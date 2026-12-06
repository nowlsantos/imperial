package com.nowlsantos.imperial.platform

import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.uuid.Uuid

data class WallClockTime(
    val hour: Int,
    val minute: Int,
    val second: Int
)

expect fun currentTimeMillis(): Long

expect fun nanoTime(): Long

expect fun normalizeDiacritics(input: String): String

expect val ioDispatcher: CoroutineDispatcher

expect class PlatformLock()

expect fun <T> platformSynchronized(lock: PlatformLock, block: () -> T): T

expect fun createPlatformHttpClientEngine(): HttpClientEngine

expect fun platformLog(level: String, tag: String, message: String, throwable: Throwable? = null)

expect fun getCurrentLocalTimeFormatted(): String

expect fun getCurrentLocalDateFormatted(): String

expect fun getLondonWallClockTime(): WallClockTime

expect fun showPlatformToast(message: String)

expect fun exitPlatformApp()

expect fun getPlatformBooleanPreference(key: String, defaultValue: Boolean): Boolean

expect fun setPlatformBooleanPreference(key: String, value: Boolean)

fun randomUuid(): String = Uuid.random().toString()

fun formatDecimal2(value: Double): String {
    val scaled = (value * 100.0).roundToLong()
    val sign = if (scaled < 0) "-" else ""
    val absScaled = abs(scaled)
    val whole = absScaled / 100
    val frac = absScaled % 100
    val fracStr = if (frac < 10) "0$frac" else "$frac"
    return "$sign$whole.$fracStr"
}
