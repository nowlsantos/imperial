package com.nowlsantos.imperial.platform

import android.app.Activity
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.lang.ref.WeakReference
import java.text.Normalizer

private val DIACRITICS_REGEX = Regex("\\p{M}+")

object AndroidPlatformContext {
    @Volatile
    var applicationContext: Context? = null

    @Volatile
    private var currentActivityRef: WeakReference<Activity>? = null

    @Volatile
    private var recordPermissionRequester: (((Boolean) -> Unit) -> Unit)? = null

    fun setCurrentActivity(activity: Activity?) {
        currentActivityRef = activity?.let { WeakReference(it) }
    }

    fun getCurrentActivity(): Activity? = currentActivityRef?.get()

    fun setRecordPermissionRequester(requester: (((Boolean) -> Unit) -> Unit)?) {
        recordPermissionRequester = requester
    }

    fun requestRecordPermission(onResult: (Boolean) -> Unit) {
        val requester = recordPermissionRequester
        if (requester != null) {
            requester(onResult)
        } else {
            onResult(false)
        }
    }
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun nanoTime(): Long = System.nanoTime()

actual fun normalizeDiacritics(input: String): String {
    if (input.all { it.code < 128 }) return input
    return Normalizer.normalize(input, Normalizer.Form.NFD).replace(DIACRITICS_REGEX, "")
}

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

actual fun showPlatformToast(message: String) {
    val ctx = AndroidPlatformContext.applicationContext ?: return
    val show = { Toast.makeText(ctx, message, Toast.LENGTH_LONG).show() }
    if (Looper.myLooper() == Looper.getMainLooper()) {
        show()
    } else {
        Handler(Looper.getMainLooper()).post(show)
    }
}

actual fun requestRecordAudioPermission(onResult: (Boolean) -> Unit) {
    val invoke = { AndroidPlatformContext.requestRecordPermission(onResult) }
    if (Looper.myLooper() == Looper.getMainLooper()) {
        invoke()
    } else {
        Handler(Looper.getMainLooper()).post(invoke)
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

actual fun decodeSampledImageBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val rawMax = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        if (maxDimensionPx > 0 && rawMax > maxDimensionPx) {
            while ((rawMax / (sampleSize * 2)) >= maxDimensionPx) {
                sampleSize *= 2
            }
        }
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)?.asImageBitmap()
    }.getOrNull()
}
