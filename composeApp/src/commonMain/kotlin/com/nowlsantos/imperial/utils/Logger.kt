package com.nowlsantos.imperial.utils

import com.nowlsantos.imperial.platform.platformLog

object Logger {
    private const val DEFAULT_TAG = "AppLog"

    fun d(message: String, tag: String? = null) {
        platformLog("D", tag ?: DEFAULT_TAG, message)
    }

    fun i(message: String, tag: String? = null) {
        platformLog("I", tag ?: DEFAULT_TAG, message)
    }

    fun w(message: String, tag: String? = null) {
        platformLog("W", tag ?: DEFAULT_TAG, message)
    }

    fun e(message: String, throwable: Throwable? = null, tag: String? = null) {
        platformLog("E", tag ?: DEFAULT_TAG, message, throwable)
    }
}
