package com.nowlsantos.imperial

import androidx.compose.ui.window.ComposeUIViewController
import com.nowlsantos.imperial.di.initKoin

fun MainViewController() = ComposeUIViewController(
    configure = {
        initKoin()
    }
) {
    ConciergeApp()
}
