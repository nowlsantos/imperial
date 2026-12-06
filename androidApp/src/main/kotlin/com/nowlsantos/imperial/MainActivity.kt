package com.nowlsantos.imperial

import android.Manifest
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowlsantos.imperial.platform.AndroidPlatformContext
import com.nowlsantos.imperial.presentation.ConciergeUiEvent
import com.nowlsantos.imperial.presentation.ConciergeViewModel
import com.nowlsantos.imperial.ui.component.widget.ShowExitDialog
import com.nowlsantos.imperial.ui.screen.ConciergeScreen
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.utils.Logger
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ConciergeViewModel by viewModel()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Logger.w("RECORD_AUDIO permission denied by user.", "ARIS_PERMISSION")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Initialize Android 12+ Splash Screen API and dismiss instantly without zoom-out distortion!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val splashScreen = installSplashScreen()
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }

        enableEdgeToEdge()
        Logger.i("MainActivity created. Setting up EdgeToEdge light system bar icons.")

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        hideSystemNavigationBar()

        super.onCreate(savedInstanceState)
        AndroidPlatformContext.setCurrentActivity(this)

        checkAudioPermission()
        setupStationaryMode()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var showExitDialog by remember { mutableStateOf(false) }

            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !uiState.isDarkMode
                    isAppearanceLightNavigationBars = !uiState.isDarkMode
                }
            }

            BackHandler {
                showExitDialog = true
            }

            ImperialTheme(darkTheme = uiState.isDarkMode) {
                ConciergeScreen(viewModel = viewModel)

                if (showExitDialog) {
                    ShowExitDialog(
                        onDismiss = { showExitDialog = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AndroidPlatformContext.setCurrentActivity(this)
        hideSystemNavigationBar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemNavigationBar()
        }
    }

    private fun hideSystemNavigationBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    override fun onDestroy() {
        if (AndroidPlatformContext.getCurrentActivity() === this) {
            AndroidPlatformContext.setCurrentActivity(null)
        }
        super.onDestroy()
    }

    private var lastKeyActionTimeMs = 0L

    private val powerConnectionReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            updateStationaryWindowFlag()
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(powerConnectionReceiver, filter)
        updateStationaryWindowFlag()
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(powerConnectionReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver already unregistered
        }
    }

    /**
     * STATIONARY MODE: Keeps the screen on if the device is plugged in.
     * This turns Aris into a permanent hotel fixture when docked.
     */
    private fun setupStationaryMode() {
        updateStationaryWindowFlag()
    }

    private fun updateStationaryWindowFlag() {
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus: Intent? = registerReceiver(null, intentFilter)

        val status: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging: Boolean = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

        if (isCharging) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    /**
     * SUMMON BUTTON: Hardware key listener for Bluetooth buttons.
     * Most smart buttons send a MEDIA_PLAY_PAUSE signal.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> {
                if (event?.repeatCount == 0) {
                    val now = System.currentTimeMillis()
                    if (now - lastKeyActionTimeMs >= 500L) {
                        lastKeyActionTimeMs = now
                        viewModel.onEvent(ConciergeUiEvent.OnMicClicked)
                    }
                }
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun checkAudioPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
