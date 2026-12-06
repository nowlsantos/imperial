package com.nowlsantos.imperial.platform

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitSecond
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSString
import platform.Foundation.NSTimeZone
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.currentLocale
import platform.Foundation.decomposedStringWithCanonicalMapping
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneWithName

actual fun currentTimeMillis(): Long =
    (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun nanoTime(): Long =
    (NSDate().timeIntervalSince1970 * 1_000_000_000.0).toLong()

@Suppress("CAST_NEVER_SUCCEEDS")
actual fun normalizeDiacritics(input: String): String =
    (input as NSString).decomposedStringWithCanonicalMapping.replace(Regex("[\\u0300-\\u036F]"), "")

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

actual class PlatformLock actual constructor() {
    internal val lock = NSRecursiveLock()
}

actual fun <T> platformSynchronized(lock: PlatformLock, block: () -> T): T {
    lock.lock.lock()
    return try {
        block()
    } finally {
        lock.lock.unlock()
    }
}

actual fun createPlatformHttpClientEngine(): HttpClientEngine = Darwin.create()

actual fun platformLog(level: String, tag: String, message: String, throwable: Throwable?) {
    val suffix = throwable?.let { " | ${it.message}\n${it.stackTraceToString()}" }.orEmpty()
    println("[$level/$tag] $message$suffix")
}

actual fun getCurrentLocalTimeFormatted(): String {
    val formatter = NSDateFormatter().apply {
        dateFormat = "h:mm a"
        locale = NSLocale.currentLocale
    }
    return formatter.stringFromDate(NSDate())
}

actual fun getCurrentLocalDateFormatted(): String {
    val formatter = NSDateFormatter().apply {
        dateFormat = "EEEE, MMMM dd, yyyy"
        locale = NSLocale.currentLocale
    }
    return formatter.stringFromDate(NSDate())
}

actual fun getLondonWallClockTime(): WallClockTime {
    val calendar = NSCalendar.currentCalendar.apply {
        NSTimeZone.timeZoneWithName("Europe/London")?.let { timeZone = it }
    }
    val components = calendar.components(
        NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitSecond,
        fromDate = NSDate()
    )
    return WallClockTime(
        hour = components.hour.toInt(),
        minute = components.minute.toInt(),
        second = components.second.toInt()
    )
}

actual fun showPlatformToast(message: String) {
    println("[TOAST] $message")
}

actual fun exitPlatformApp() {
    // iOS Human Interface Guidelines forbid programmatic app termination.
}

actual fun getPlatformBooleanPreference(key: String, defaultValue: Boolean): Boolean {
    val defaults = NSUserDefaults.standardUserDefaults
    return if (defaults.objectForKey(key) == null) {
        defaultValue
    } else {
        defaults.boolForKey(key)
    }
}

actual fun setPlatformBooleanPreference(key: String, value: Boolean) {
    NSUserDefaults.standardUserDefaults.setBool(value, forKey = key)
}
