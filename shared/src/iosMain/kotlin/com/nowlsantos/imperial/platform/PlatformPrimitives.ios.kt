package com.nowlsantos.imperial.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.AVFAudio.AVAudioSession
import platform.Foundation.NSDate
import platform.Foundation.NSRecursiveLock
import platform.Foundation.NSString
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.decomposedStringWithCanonicalMapping
import platform.Foundation.timeIntervalSince1970
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual fun currentTimeMillis(): Long =
    (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun nanoTime(): Long =
    (NSDate().timeIntervalSince1970 * 1_000_000_000.0).toLong()

private val IOS_DIACRITICS_REGEX = Regex("[\\u0300-\\u036F]")

@Suppress("CAST_NEVER_SUCCEEDS")
actual fun normalizeDiacritics(input: String): String {
    if (input.all { it.code < 128 }) return input
    return (input as NSString).decomposedStringWithCanonicalMapping.replace(IOS_DIACRITICS_REGEX, "")
}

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

actual fun showPlatformToast(message: String) {
    println("[TOAST] $message")
}

actual fun requestRecordAudioPermission(onResult: (Boolean) -> Unit) {
    AVAudioSession.sharedInstance().requestRecordPermission { granted ->
        dispatch_async(dispatch_get_main_queue()) {
            onResult(granted)
        }
    }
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

actual fun decodeSampledImageBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? =
    runCatching { bytes.decodeToImageBitmap() }.getOrNull()
