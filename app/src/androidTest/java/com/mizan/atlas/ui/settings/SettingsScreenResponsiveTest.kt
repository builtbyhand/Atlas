package com.mizan.atlas.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.ui.theme.AtlasTheme
import org.junit.Rule
import org.junit.Test

class SettingsScreenResponsiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsContent_displaysPreferencesAndAttributions() {
        composeRule.setContent {
            AtlasTheme {
                SettingsContent(
                    state = AppSettings(),
                    isDebugBuild = true,
                    versionName = "0.1.0",
                    onThemeSelected = {},
                    onUnitsSelected = {},
                    onDataSaverChanged = {},
                    onDebugOverlayChanged = {},
                )
            }
        }

        composeRule.onNodeWithText("Theme").assertIsDisplayed()
        composeRule.onNodeWithText("About & attributions").assertIsDisplayed()
    }
}
