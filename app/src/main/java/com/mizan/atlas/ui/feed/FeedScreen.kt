package com.mizan.atlas.ui.feed

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.formatReadableIsoDateTime
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.ui.components.AtlasTopBar
import com.mizan.atlas.ui.components.StateHost
import com.mizan.atlas.ui.components.UiState
import com.mizan.atlas.ui.components.atlasListContentPadding
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.ui.theme.Motion
import com.mizan.atlas.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

@Composable
fun FeedScreen(
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    FeedContent(
        state = state,
        onRegionSelected = viewModel::selectRegion,
        onSearchQueryChanged = viewModel::updateSearchQuery,
        onRefresh = { viewModel.refresh() },
        onLoadMore = viewModel::loadMore,
        onArticleSelected = viewModel::selectArticle,
        onOpenArticle = { url -> openInCustomTab(context, url) },
        onDismissError = viewModel::dismissError,
        modifier = modifier,
    )
}

@Composable
fun FeedContent(
    state: FeedUiState,
    onRegionSelected: (NewsRegion) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onArticleSelected: (String?) -> Unit,
    onOpenArticle: (String) -> Unit,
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
            reason = stringResource(R.string.feed_empty_title),
            actionLabel = stringResource(R.string.state_retry),
        )
        else -> content
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AtlasTopBar(titleRes = R.string.nav_feed)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                FeedSearchHeader(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChanged,
                )
                RegionFilterRow(
                    selectedRegion = state.selectedRegion,
                    onRegionSelected = onRegionSelected,
                )
                StateHost(
                    state = displayState,
                    onRetry = onRefresh,
                    onEmptyAction = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { items ->
                    FeedListDetailBody(
                        items = items,
                        isRefreshing = state.isRefreshing,
                        hasMore = state.hasMore,
                        selectedArticleId = state.selectedArticleId,
                        onRefresh = onRefresh,
                        onLoadMore = onLoadMore,
                        onArticleSelected = onArticleSelected,
                        onOpenArticle = onOpenArticle,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedSearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = { keyboard?.hide() },
                expanded = false,
                onExpandedChange = {},
                placeholder = { Text(stringResource(R.string.feed_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.size(AtlasSpacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.feed_clear_search),
                            )
                        }
                    }
                },
            )
        },
        expanded = false,
        onExpandedChange = {},
        windowInsets = WindowInsets(0),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
        content = {},
    )
}

@Composable
private fun RegionFilterRow(
    selectedRegion: NewsRegion,
    onRegionSelected: (NewsRegion) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AtlasSpacing.md, vertical = AtlasSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
    ) {
        items(NewsRegion.entries, key = { it.code }) { region ->
            FilterChip(
                selected = region == selectedRegion,
                onClick = { onRegionSelected(region) },
                label = { Text(stringResource(regionLabelRes(region))) },
            )
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3AdaptiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
private fun FeedListDetailBody(
    items: List<NewsItem>,
    isRefreshing: Boolean,
    hasMore: Boolean,
    selectedArticleId: String?,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onArticleSelected: (String?) -> Unit,
    onOpenArticle: (String) -> Unit,
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val isDualPane =
        navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded &&
            navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Expanded

    val activeId = navigator.currentDestination?.contentKey ?: selectedArticleId
    val selectedItem = items.firstOrNull { it.id == activeId }
        ?: if (isDualPane) items.firstOrNull() else null

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        NavigableListDetailPaneScaffold(
            navigator = navigator,
            listPane = {
                AnimatedPane {
                    FeedArticleListPane(
                        items = items,
                        isRefreshing = isRefreshing,
                        hasMore = hasMore,
                        selectedId = selectedItem?.id,
                        useSharedElement = !isDualPane,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedPane,
                        onRefresh = onRefresh,
                        onLoadMore = onLoadMore,
                        onSelectArticle = { item ->
                            onArticleSelected(item.id)
                            scope.launch {
                                navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, item.id)
                            }
                        },
                    )
                }
            },
            detailPane = {
                AnimatedPane {
                    NewsDetailPane(
                        item = selectedItem,
                        showBackButton = !isDualPane,
                        useSharedElement = !isDualPane,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this@AnimatedPane,
                        onBack = { scope.launch { navigator.navigateBack() } },
                        onOpenArticle = onOpenArticle,
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun FeedArticleListPane(
    items: List<NewsItem>,
    isRefreshing: Boolean,
    hasMore: Boolean,
    selectedId: String?,
    useSharedElement: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelectArticle: (NewsItem) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = atlasListContentPadding(),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items, key = { it.id }) { item ->
                val itemModifier = Modifier.animateItem(
                    fadeInSpec = Motion.standardSpec(reducedMotion),
                    placementSpec = Motion.standardSpec(reducedMotion),
                )
                NewsItemCard(
                    item = item,
                    selected = item.id == selectedId,
                    useSharedElement = useSharedElement,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onClick = { onSelectArticle(item) },
                    modifier = itemModifier,
                )
            }
            if (hasMore) {
                item(key = "load_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AtlasSpacing.sm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Button(onClick = onLoadMore) {
                            Text(stringResource(R.string.state_retry))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun NewsItemCard(
    item: NewsItem,
    selected: Boolean,
    useSharedElement: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AtlasSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.source,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(AtlasSpacing.xxs))
                val titleModifier = if (useSharedElement) {
                    with(sharedTransitionScope) {
                        Modifier.sharedElement(
                            sharedContentState = rememberSharedContentState(key = "title_${item.id}"),
                            animatedVisibilityScope = animatedVisibilityScope,
                        )
                    }
                } else {
                    Modifier
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = titleModifier,
                )
                Spacer(modifier = Modifier.height(AtlasSpacing.xs))
                Text(
                    text = formatReadableIsoDateTime(item.publishedAtIso, includeIso = BuildConfig.DEBUG),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!item.imageUrl.isNullOrBlank()) {
                val imageModifier = Modifier
                    .size(AtlasSpacing.newsThumbnail)
                    .clip(MaterialTheme.shapes.small)
                val sharedImageModifier = if (useSharedElement) {
                    with(sharedTransitionScope) {
                        imageModifier.sharedElement(
                            sharedContentState = rememberSharedContentState(key = "image_${item.id}"),
                            animatedVisibilityScope = animatedVisibilityScope,
                        )
                    }
                } else {
                    imageModifier
                }
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = stringResource(R.string.feed_thumbnail_cd, item.title),
                    contentScale = ContentScale.Crop,
                    modifier = sharedImageModifier,
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun NewsDetailPane(
    item: NewsItem?,
    showBackButton: Boolean,
    useSharedElement: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onOpenArticle: (String) -> Unit,
) {
    if (item == null) {
        NewsDetailEmpty()
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AtlasSpacing.lg),
    ) {
        Column(modifier = Modifier.widthIn(max = AtlasSpacing.maxReadableWidth)) {
            if (showBackButton) {
                IconButton(onClick = onBack, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.feed_back))
                }
                Spacer(modifier = Modifier.height(AtlasSpacing.xs))
            }
            if (!item.imageUrl.isNullOrBlank()) {
                NewsDetailHeroImage(
                    item = item,
                    useSharedElement = useSharedElement,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                )
                Spacer(modifier = Modifier.height(AtlasSpacing.md))
            }
            Text(
                text = item.source,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(AtlasSpacing.xs))
            val titleModifier = if (useSharedElement) {
                with(sharedTransitionScope) {
                    Modifier
                        .semantics { heading() }
                        .sharedElement(
                            sharedContentState = rememberSharedContentState(key = "title_${item.id}"),
                            animatedVisibilityScope = animatedVisibilityScope,
                        )
                }
            } else {
                Modifier.semantics { heading() }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = titleModifier,
            )
            Spacer(modifier = Modifier.height(AtlasSpacing.xs))
            Text(
                text = formatReadableIsoDateTime(item.publishedAtIso, includeIso = BuildConfig.DEBUG),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!item.summary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(AtlasSpacing.md))
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(modifier = Modifier.height(AtlasSpacing.lg))
            Button(onClick = { onOpenArticle(item.url) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(AtlasSpacing.iconSmall),
                )
                Spacer(modifier = Modifier.width(AtlasSpacing.xs))
                Text(stringResource(R.string.feed_read_source, item.source))
            }
        }
    }
}

@Composable
private fun NewsDetailEmpty() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(AtlasSpacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.feed_select_article),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun NewsDetailHeroImage(
    item: NewsItem,
    useSharedElement: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val heroModifier = Modifier
        .fillMaxWidth()
        .height(AtlasSpacing.newsHeroImageHeight)
        .clip(MaterialTheme.shapes.medium)
    val sharedHeroModifier = if (useSharedElement) {
        with(sharedTransitionScope) {
            heroModifier.sharedElement(
                sharedContentState = rememberSharedContentState(key = "image_${item.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        heroModifier
    }
    AsyncImage(
        model = item.imageUrl,
        contentDescription = stringResource(R.string.feed_thumbnail_cd, item.title),
        contentScale = ContentScale.Crop,
        modifier = sharedHeroModifier,
    )
}

@StringRes
private fun regionLabelRes(region: NewsRegion): Int = when (region) {
    NewsRegion.GLOBAL -> R.string.feed_region_global
    NewsRegion.EUROPE -> R.string.feed_region_europe
    NewsRegion.MENA -> R.string.feed_region_mena
    NewsRegion.AFRICA -> R.string.feed_region_africa
    NewsRegion.ASIA -> R.string.feed_region_asia
    NewsRegion.OCEANIA -> R.string.feed_region_oceania
    NewsRegion.LATAM -> R.string.feed_region_latam
    NewsRegion.NORTH_AMERICA -> R.string.feed_region_north_america
}

private fun openInCustomTab(context: Context, url: String) {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return
    val customTabsIntent = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .build()
    runCatching {
        customTabsIntent.launchUrl(context, parsed)
    }.onFailure {
        val fallback = Intent(Intent.ACTION_VIEW, parsed)
        runCatching { context.startActivity(fallback) }
    }
}

private fun previewSampleFeedState(): FeedUiState = FeedUiState(
    selectedRegion = NewsRegion.GLOBAL,
    contentState = UiState.Ready(
        listOf(
            NewsItem(
                id = "news:1",
                title = "Subsea cable repair vessel dispatched after Atlantic fault",
                source = "BBC News",
                region = "europe",
                publishedAtEpochMs = 1_764_672_000_000L,
                publishedAtIso = "2026-12-02T10:40:00.000Z",
                url = "https://www.bbc.com/news/world",
                summary = "Operators rerouted traffic across northern corridors while survey teams inspect the break.",
            ),
            NewsItem(
                id = "news:2",
                title = "Regional grid operators expand reserve capacity ahead of winter storm",
                source = "NPR",
                region = "north_america",
                publishedAtEpochMs = 1_764_668_400_000L,
                publishedAtIso = "2026-12-02T09:40:00.000Z",
                url = "https://www.npr.org",
                summary = "Emergency generation units were placed on standby across coastal substations.",
            ),
        ),
    ),
)

@Preview(name = "Feed Simulated Insets Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun FeedSimulatedInsetsDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            FeedContent(
                state = previewSampleFeedState(),
                onRegionSelected = {},
                onSearchQueryChanged = {},
                onRefresh = {},
                onLoadMore = {},
                onArticleSelected = {},
                onOpenArticle = {},
                modifier = Modifier.padding(top = 28.dp, bottom = 56.dp),
            )
        }
    }
}

@Preview(name = "Feed Compact Light", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun FeedCompactLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            FeedContent(
                state = previewSampleFeedState(),
                onRegionSelected = {},
                onSearchQueryChanged = {},
                onRefresh = {},
                onLoadMore = {},
                onArticleSelected = {},
                onOpenArticle = {},
            )
        }
    }
}

@Preview(name = "Feed Compact Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun FeedCompactDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            FeedContent(
                state = previewSampleFeedState(),
                onRegionSelected = {},
                onSearchQueryChanged = {},
                onRefresh = {},
                onLoadMore = {},
                onArticleSelected = {},
                onOpenArticle = {},
            )
        }
    }
}

@Preview(name = "Feed Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun FeedMediumLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            FeedContent(
                state = previewSampleFeedState(),
                onRegionSelected = {},
                onSearchQueryChanged = {},
                onRefresh = {},
                onLoadMore = {},
                onArticleSelected = {},
                onOpenArticle = {},
            )
        }
    }
}

@Preview(name = "Feed Expanded Dark", widthDp = 1100, heightDp = 700, showBackground = true)
@Composable
private fun FeedExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            FeedContent(
                state = previewSampleFeedState(),
                onRegionSelected = {},
                onSearchQueryChanged = {},
                onRefresh = {},
                onLoadMore = {},
                onArticleSelected = {},
                onOpenArticle = {},
            )
        }
    }
}
