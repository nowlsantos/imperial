package com.nowlsantos.imperial

import android.app.Application
import android.util.Log
import com.nowlsantos.imperial.di.initKoin
import com.nowlsantos.imperial.platform.AndroidPlatformContext
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger

class ImperialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.i("ARIS_APP", "Starting Aris...")
        AndroidPlatformContext.applicationContext = this

        initKoin {
            androidLogger()
            androidContext(this@ImperialApplication)
        }
    }
}
