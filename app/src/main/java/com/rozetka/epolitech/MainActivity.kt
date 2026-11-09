package com.rozetka.epolitech

import android.content.Intent
import androidx.compose.runtime.mutableStateOf
import android.Manifest
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.rozetka.data.SecureStorage
import com.rozetka.epolitech.weights.MessagePollingWorker
import com.rozetka.localdata.SettingsData
import com.rozetka.presentation.theme.EPolitechTheme
import com.rozetka.presentation.ui.AppRoot
import com.rozetka.presentation.util.ThemeObject
import com.rozetka.presentation.util.ThemeObject.showSplashScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val scheduleRequest = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_OPEN_WIDGET_SCHEDULE) scheduleRequest.value = true
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent.action == ACTION_OPEN_WIDGET_SCHEDULE) scheduleRequest.value = true
        setupMessagePolling()

        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition {
            showSplashScreen.value
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { resources ->
                val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                ThemeObject.themeConfig.isDark(nightMode == Configuration.UI_MODE_NIGHT_YES)
            }
        )

        val settingsData = SettingsData(this)
        val secureStorage = SecureStorage(this)
        lifecycleScope.launch {
            ThemeObject.DarkThemeState.value = settingsData.getThemeState(this@MainActivity)
            ThemeObject.DynamicColorState.value = settingsData.getMonetState(this@MainActivity)
            ThemeObject.ColorThemeState.value = settingsData.getMonetStaticColor(this@MainActivity)
            ThemeObject.NavBarType.value = secureStorage.getNavBarState()
        }

        setContent {
            EPolitechTheme(
                themeConfig = ThemeObject.themeConfig,
                colorConfig = ThemeObject.colorConfig
            ) {
                AppRoot(
                    windowSizeClass = calculateWindowSizeClass(this),
                    openWidgetSchedule = scheduleRequest.value,
                    onWidgetScheduleOpened = {
                        scheduleRequest.value = false
                        intent.action = null
                    }
                )
            }
        }
    }

    private fun setupMessagePolling() {
        val secureStorage = SecureStorage(this)
        if (!secureStorage.getChatNotificationState()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        MessagePollingWorker.schedule(this)
    }
}
