package com.nowlsantos.imperial.platform

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.lang.ref.WeakReference
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Calendar
import java.util.Locale

object AndroidPlatformContext {
    @Volatile
    var applicationContext: Context? = null

    @Volatile
    private var currentActivityRef: WeakReference<Activity>? = null

    fun setCurrentActivity(activity: Activity?) {
        currentActivityRef = activity?.let { WeakReference(it) }
    }

    fun getCurrentActivity(): Activity? = currentActivityRef?.get()
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun nanoTime(): Long = System.nanoTime()

actual fun normalizeDiacritics(input: String): String =
    Normalizer.normalize(input, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

actual class PlatformLock actual constructor()

actual fun <T> platformSynchronized(lock: PlatformLock, block: () -> T): T =
    synchronized(lock, block)

actual fun createPlatformHttpClientEngine(): HttpClientEngine = OkHttp.create()

actual fun platformLog(level: String, tag: String, message: String, throwable: Throwable?) {
    runCatching {
        when (level) {
            "D" -> Log.d(tag, message)
            "I" -> Log.i(tag, message)
            "W" -> Log.w(tag, message)
            "E" -> Log.e(tag, message, throwable)
            else -> Log.d(tag, message)
        }
    }.onFailure {
        val suffix = throwable?.let { " | ${it.message}" }.orEmpty()
        println("[$level/$tag] $message$suffix")
    }
}

actual fun getCurrentLocalTimeFormatted(): String {
    val formatter = SimpleDateFormat("h:mm a", Locale.getDefault())
    return formatter.format(Calendar.getInstance().time)
}

actual fun getCurrentLocalDateFormatted(): String {
    val formatter = SimpleDateFormat("EEEE, MMMM dd, yyyy", Locale.getDefault())
    return formatter.format(Calendar.getInstance().time)
}

actual fun getLondonWallClockTime(): WallClockTime {
    val now = ZonedDateTime.now(ZoneId.of("Europe/London"))
    return WallClockTime(
        hour = now.hour,
        minute = now.minute,
        second = now.second
    )
}

actual fun showPlatformToast(message: String) {
    val ctx = AndroidPlatformContext.applicationContext ?: return
    val show = { Toast.makeText(ctx, message, Toast.LENGTH_LONG).show() }
    if (Looper.myLooper() == Looper.getMainLooper()) {
        show()
    } else {
        Handler(Looper.getMainLooper()).post(show)
    }
}

actual fun exitPlatformApp() {
    AndroidPlatformContext.getCurrentActivity()?.finishAndRemoveTask()
}

private const val PREFS_NAME = "imperial_prefs"

actual fun getPlatformBooleanPreference(key: String, defaultValue: Boolean): Boolean {
    val ctx = AndroidPlatformContext.applicationContext ?: return defaultValue
    return runCatching {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(key, defaultValue)
    }.getOrDefault(defaultValue)
}

actual fun setPlatformBooleanPreference(key: String, value: Boolean) {
    val ctx = AndroidPlatformContext.applicationContext ?: return
    runCatching {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(key, value)
            .apply()
    }
}
