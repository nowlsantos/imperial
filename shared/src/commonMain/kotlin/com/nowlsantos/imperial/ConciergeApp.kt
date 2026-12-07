package com.nowlsantos.imperial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.ui.screen.ConciergeScreen
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ConciergeApp(
    viewModel: ConciergeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ImperialTheme(darkTheme = uiState.isDarkMode) {
        ConciergeScreen(viewModel = viewModel)
    }
}
