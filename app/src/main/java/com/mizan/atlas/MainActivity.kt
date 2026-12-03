package com.mizan.atlas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.data.settings.ThemePreference
import com.mizan.atlas.ui.AtlasApp
import com.mizan.atlas.ui.theme.AtlasTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )
            val darkTheme = when (settings.theme) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
            }
            AtlasTheme(darkTheme = darkTheme) {
                AtlasApp(
                    showDebugOverlay = BuildConfig.DEBUG && settings.debugOverlayEnabled,
                )
            }
        }
    }
}
