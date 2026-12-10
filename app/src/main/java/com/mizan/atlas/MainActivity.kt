package com.mizan.atlas

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.data.settings.ThemePreference
import com.mizan.atlas.ui.AtlasApp
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.widget.AtlasWidget
import com.mizan.atlas.workers.AlertNotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private var openEventsOnStart by mutableStateOf(false)
    private var openFeatureIdOnStart by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openEventsOnStart = intent?.getBooleanExtra(AlertNotificationHelper.EXTRA_OPEN_EVENTS, false) == true
        openFeatureIdOnStart = intent?.getStringExtra(AtlasWidget.EXTRA_OPEN_FEATURE_ID)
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
                    openEventsOnStart = openEventsOnStart,
                    onOpenEventsConsumed = { openEventsOnStart = false },
                    openFeatureIdOnStart = openFeatureIdOnStart,
                    onOpenFeatureConsumed = { openFeatureIdOnStart = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(AlertNotificationHelper.EXTRA_OPEN_EVENTS, false)) {
            openEventsOnStart = true
        }
        intent.getStringExtra(AtlasWidget.EXTRA_OPEN_FEATURE_ID)?.let { featureId ->
            openFeatureIdOnStart = featureId
        }
    }
}
