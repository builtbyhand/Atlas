package com.mizan.atlas.ui.alerts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.local.AlertHistoryEntity
import com.mizan.atlas.ui.theme.AtlasTheme
import org.junit.Rule
import org.junit.Test

class AlertsScreenResponsiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun alertsContent_displaysThresholdsAndHistory() {
        val state = AlertsUiState(
            preferences = AlertPreferences(),
            history = listOf(
                AlertHistoryEntity(
                    id = "usgs:1",
                    layer = "earthquakes",
                    title = "M 6.2 - Pacific Ring",
                    severity = 3,
                    source = "USGS",
                    triggeredAtEpochMs = 1_764_672_000_000L,
                ),
            ),
        )

        composeRule.setContent {
            AtlasTheme {
                AlertsContent(
                    state = state,
                    hasNotificationPermission = true,
                    onRequestPermission = {},
                    onToggleBackgroundChecks = {},
                    onCheckNow = {},
                    onSetThreshold = { _, _ -> },
                    onSetQuietHours = { _, _, _ -> },
                    onClearHistory = {},
                )
            }
        }

        composeRule.onNodeWithText("Severity thresholds").assertIsDisplayed()
        composeRule.onNodeWithText("M 6.2 - Pacific Ring").assertIsDisplayed()
    }
}
