package com.nowlsantos.imperial.di

import com.nowlsantos.imperial.hardware.capture.AudioCaptureEngine
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single { AudioCaptureEngine(context = androidContext()) }
}
