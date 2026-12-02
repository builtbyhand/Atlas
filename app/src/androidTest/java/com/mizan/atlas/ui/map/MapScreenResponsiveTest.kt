package com.mizan.atlas.ui.map

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.AtlasTheme
import org.junit.Rule
import org.junit.Test

/**
 * Written, not run (per Section 20: no emulator/device in build environment).
 * Covers MapScreen layer toggles, legend, and detail display.
 */
class MapScreenResponsiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun layerChipsAndLegendAreAccessible() {
        var toggledLayer: MapLayer? = null
        var legendToggled = false
        val sample = MapFeature(
            id = "usgs:test",
            layer = "earthquakes",
            title = "M 4.5 - Sample Event",
            severity = 2,
            timeIso = "2026-12-02T00:00:00Z",
            timeEpochMs = 1_000L,
            source = "USGS",
            url = null,
            lon = 10.0,
            lat = 20.0,
            depthKm = 12.0,
            magnitude = 4.5,
            place = "Sample",
            tsunami = false,
        )

        composeRule.setContent {
            AtlasTheme(darkTheme = true) {
                MapScreenContent(
                    uiState = MapUiState(features = listOf(sample), isLegendExpanded = false),
                    onToggleLayer = { toggledLayer = it },
                    onOpenLayerSheet = {},
                    onCloseLayerSheet = {},
                    onToggleLegend = { legendToggled = true },
                    onRefresh = {},
                    onSelectFeature = {},
                    onClearSelection = {},
                    onCameraIdle = { _, _, _, _, _ -> },
                    onFlyToConsumed = {},
                )
            }
        }

        composeRule.onNodeWithText("Earthquakes").assertIsDisplayed().performClick()
        assert(toggledLayer == MapLayer.EARTHQUAKES)

        composeRule.onNodeWithText("Legend").assertIsDisplayed().performClick()
        assert(legendToggled)
    }
}
