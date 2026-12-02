package com.mizan.atlas.ui.markets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mizan.atlas.data.model.MarketCategory
import com.mizan.atlas.data.model.MarketSeries
import com.mizan.atlas.ui.components.UiState
import com.mizan.atlas.ui.theme.AtlasTheme
import org.junit.Rule
import org.junit.Test

class MarketsScreenResponsiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun marketsContent_displaysDelayedBadgeAndSeries() {
        val state = MarketsUiState(
            selectedCategory = MarketCategory.ALL,
            updatedAt = "2026-12-02T15:05:00.000Z",
            contentState = UiState.Ready(
                listOf(
                    MarketSeries(
                        symbol = "USD/EUR",
                        name = "USD / Euro",
                        category = MarketCategory.FX,
                        price = 0.92,
                        changePercent = 0.45,
                        updatedAt = "2026-12-02T16:00:00.000Z",
                        points = listOf(0.91, 0.92),
                    ),
                ),
            ),
        )

        composeRule.setContent {
            AtlasTheme {
                MarketsContent(
                    state = state,
                    onCategorySelected = {},
                    onRefresh = {},
                )
            }
        }

        composeRule.onNodeWithText("Delayed data (daily / EOD reference)").assertIsDisplayed()
        composeRule.onNodeWithText("USD/EUR").assertIsDisplayed()
    }
}
