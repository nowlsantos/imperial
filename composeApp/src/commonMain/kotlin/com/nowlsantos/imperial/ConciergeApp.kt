package com.nowlsantos.imperial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.ui.screen.ConciergeScreen
import com.nowlsantos.imperial.ui.theme.PeninsulaTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ConciergeApp(
    viewModel: ConciergeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PeninsulaTheme(darkTheme = uiState.isDarkMode) {
        ConciergeScreen(viewModel = viewModel)
    }
}
