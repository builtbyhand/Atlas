package com.mizan.atlas.ui.markets

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.data.model.MarketCategory
import com.mizan.atlas.data.model.MarketSeries
import com.mizan.atlas.data.model.formatShortLocalDate
import com.mizan.atlas.ui.components.AtlasTopBar
import com.mizan.atlas.ui.components.StateHost
import com.mizan.atlas.ui.components.UiState
import com.mizan.atlas.ui.components.atlasListContentPadding
import com.mizan.atlas.ui.theme.AtlasColors
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.ui.theme.LocalIsDarkTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import java.util.Locale

@Composable
fun MarketsScreen(
    modifier: Modifier = Modifier,
    viewModel: MarketsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MarketsContent(
        state = state,
        onCategorySelected = viewModel::selectCategory,
        onRefresh = viewModel::refresh,
        onDismissError = viewModel::dismissError,
        modifier = modifier,
    )
}

@Composable
fun MarketsContent(
    state: MarketsUiState,
    onCategorySelected: (MarketCategory) -> Unit,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val retryLabel = stringResource(R.string.state_retry)
    LaunchedEffect(state.bannerError) {
        val error = state.bannerError ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = error,
            actionLabel = retryLabel,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onRefresh()
        } else {
            onDismissError()
        }
    }

    val displayState = when (val content = state.contentState) {
        is UiState.Empty -> UiState.Empty(
            reason = stringResource(R.string.markets_empty),
            actionLabel = stringResource(R.string.state_retry),
        )
        else -> content
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AtlasTopBar(titleRes = R.string.nav_markets)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                DelayedNoticeBanner(updatedAt = state.updatedAt)
                CategoryFilterRow(
                    selectedCategory = state.selectedCategory,
                    onCategorySelected = onCategorySelected,
                )
                StateHost(
                    state = displayState,
                    onRetry = onRefresh,
                    onEmptyAction = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { items ->
                    MarketsSeriesList(
                        items = items,
                        isRefreshing = state.isRefreshing,
                        onRefresh = onRefresh,
                    )
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun DelayedNoticeBanner(updatedAt: String?) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.markets_delayed_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (!updatedAt.isNullOrBlank()) {
                Text(
                    text = formatShortLocalDate(updatedAt, includeIso = BuildConfig.DEBUG),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: MarketCategory,
    onCategorySelected: (MarketCategory) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
    ) {
        items(MarketCategory.entries, key = { it.code }) { category ->
            FilterChip(
                selected = category == selectedCategory,
                onClick = { onCategorySelected(category) },
                label = { Text(stringResource(categoryLabelRes(category))) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarketsSeriesList(
    items: List<MarketSeries>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .widthIn(max = AtlasSpacing.maxReadableWidth)
                .fillMaxSize(),
        ) {
            LazyColumn(
                contentPadding = atlasListContentPadding(),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { it.symbol }) { item ->
                    MarketSeriesCard(item = item)
                }
            }
        }
    }
}

@Composable
private fun MarketSeriesCard(item: MarketSeries) {
    val changeColor = AtlasColors.marketChangeColor(
        isPositive = item.changePercent >= 0.0,
        isDark = LocalIsDarkTheme.current,
    )
    val changePrefix = if (item.changePercent >= 0.0) "+" else ""

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(),
    ) {
        Column(modifier = Modifier.padding(AtlasSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.symbol,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatMarketPrice(item),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = String.format(Locale.US, "%s%.2f%%", changePrefix, item.changePercent),
                        style = MaterialTheme.typography.labelMedium,
                        color = changeColor,
                    )
                }
            }
            if (item.points.size >= 2) {
                Spacer(modifier = Modifier.height(AtlasSpacing.xs))
                MarketSparkline(points = item.points)
            }
        }
    }
}

@Composable
private fun MarketSparkline(points: List<Double>) {
    val modelProducer = remember(points) { CartesianChartModelProducer() }
    LaunchedEffect(points) {
        modelProducer.runTransaction {
            lineSeries {
                series(points)
            }
        }
    }
    val rangeProvider = remember { CartesianLayerRangeProvider.auto() }
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(rangeProvider = rangeProvider),
        ),
        modelProducer = modelProducer,
        modifier = Modifier
            .fillMaxWidth()
            .height(AtlasSpacing.marketChartHeight),
    )
}

internal fun formatMarketPrice(item: MarketSeries): String {
    val decimals = when {
        item.category != MarketCategory.FX -> 2
        item.symbol.contains("JPY", ignoreCase = true) -> 2
        else -> 4
    }
    return String.format(Locale.US, "%.${decimals}f", item.price)
}

@StringRes
private fun categoryLabelRes(category: MarketCategory): Int = when (category) {
    MarketCategory.ALL -> R.string.markets_category_all
    MarketCategory.FX -> R.string.markets_category_fx
    MarketCategory.INDEX -> R.string.markets_category_index
    MarketCategory.COMMODITY -> R.string.markets_category_commodity
    MarketCategory.MACRO -> R.string.markets_category_macro
}

private fun previewSampleMarketsState(): MarketsUiState = MarketsUiState(
    selectedCategory = MarketCategory.ALL,
    updatedAt = "2026-12-02T15:05:00.000Z",
    contentState = UiState.Ready(
        listOf(
            MarketSeries(
                symbol = "USD/EUR",
                name = "USD / Euro",
                category = MarketCategory.FX,
                price = 0.9212,
                changePercent = 0.45,
                updatedAt = "2026-12-02T16:00:00.000Z",
                points = listOf(0.910, 0.914, 0.918, 0.917, 0.921),
            ),
            MarketSeries(
                symbol = "SP500",
                name = "S&P 500 Index",
                category = MarketCategory.INDEX,
                price = 7811.54,
                changePercent = -0.32,
                updatedAt = "2026-12-02T00:00:00.000Z",
                points = listOf(7840.0, 7825.0, 7836.0, 7811.54),
            ),
        ),
    ),
)

@Preview(name = "Markets Simulated Insets Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun MarketsSimulatedInsetsDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            MarketsContent(
                state = previewSampleMarketsState(),
                onCategorySelected = {},
                onRefresh = {},
                modifier = Modifier.padding(top = 28.dp, bottom = 56.dp),
            )
        }
    }
}

@Preview(name = "Markets Compact Light", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun MarketsCompactLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            MarketsContent(
                state = previewSampleMarketsState(),
                onCategorySelected = {},
                onRefresh = {},
            )
        }
    }
}

@Preview(name = "Markets Compact Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun MarketsCompactDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            MarketsContent(
                state = previewSampleMarketsState(),
                onCategorySelected = {},
                onRefresh = {},
            )
        }
    }
}

@Preview(name = "Markets Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun MarketsMediumLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            MarketsContent(
                state = previewSampleMarketsState(),
                onCategorySelected = {},
                onRefresh = {},
            )
        }
    }
}

@Preview(name = "Markets Expanded Dark", widthDp = 1100, heightDp = 700, showBackground = true)
@Composable
private fun MarketsExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            MarketsContent(
                state = previewSampleMarketsState(),
                onCategorySelected = {},
                onRefresh = {},
            )
        }
    }
}
