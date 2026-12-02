package com.mizan.atlas.ui.feed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.ui.components.UiState
import com.mizan.atlas.ui.theme.AtlasTheme
import org.junit.Rule
import org.junit.Test

class FeedScreenResponsiveTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun feedContent_displaysRegionChipsAndStories() {
        val state = FeedUiState(
            selectedRegion = NewsRegion.GLOBAL,
            contentState = UiState.Ready(
                listOf(
                    NewsItem(
                        id = "news:1",
                        title = "Test Breaking Headline",
                        source = "BBC News",
                        region = "europe",
                        publishedAtEpochMs = 1_764_672_000_000L,
                        publishedAtIso = "2026-12-02T10:00:00.000Z",
                        url = "https://example.com/1",
                        summary = "Summary text",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            AtlasTheme {
                FeedContent(
                    state = state,
                    onRegionSelected = {},
                    onSearchQueryChanged = {},
                    onRefresh = {},
                    onLoadMore = {},
                    onArticleSelected = {},
                    onOpenArticle = {},
                )
            }
        }

        composeRule.onNodeWithText("Global").assertIsDisplayed()
        composeRule.onNodeWithText("Test Breaking Headline").assertIsDisplayed()
    }
}
