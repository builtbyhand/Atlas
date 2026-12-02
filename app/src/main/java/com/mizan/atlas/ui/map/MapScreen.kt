package com.mizan.atlas.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.mizan.atlas.R
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.ui.theme.AtlasColors
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.ui.theme.LocalIsDarkTheme

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MapScreenContent(
        uiState = uiState,
        onToggleEarthquakes = viewModel::toggleEarthquakesLayer,
        onRefresh = { viewModel.refresh(force = true) },
        onSelectFeature = viewModel::selectFeature,
        onClearSelection = viewModel::clearSelection,
        onCameraIdle = viewModel::onCameraIdle,
        onFlyToConsumed = viewModel::consumeFlyTo,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreenContent(
    uiState: MapUiState,
    onToggleEarthquakes: () -> Unit,
    onRefresh: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onClearSelection: () -> Unit,
    onCameraIdle: (Double, Double, Double, Double, Double) -> Unit,
    onFlyToConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val useSidePane = adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )
    var resetNorthToken by remember { mutableIntStateOf(0) }
    val darkTheme = LocalIsDarkTheme.current

    Row(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            MapLibreView(
                features = uiState.features,
                selectedFeature = uiState.selectedFeature,
                initialCamera = uiState.cameraState,
                flyToTarget = uiState.flyToTarget,
                resetNorthToken = resetNorthToken,
                darkTheme = darkTheme,
                onFeatureClick = onSelectFeature,
                onEmptyMapClick = onClearSelection,
                onCameraIdle = onCameraIdle,
                onFlyToConsumed = onFlyToConsumed,
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(top = AtlasSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
            ) {
                LayerChipBar(
                    earthquakesEnabled = uiState.earthquakesEnabled,
                    featureCount = uiState.features.size,
                    updatedAtEpochMs = uiState.updatedAtEpochMs,
                    isRefreshing = uiState.isRefreshing,
                    onToggleEarthquakes = onToggleEarthquakes,
                    onRefresh = onRefresh,
                )

                val error = uiState.errorMessage
                if (error != null) {
                    MapErrorBanner(error = error, onRefresh = onRefresh)
                }
            }

            SmallFloatingActionButton(
                onClick = { resetNorthToken++ },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .safeDrawingPadding()
                    .padding(AtlasSpacing.md)
                    .size(AtlasSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Explore,
                    contentDescription = stringResource(R.string.map_reset_north),
                )
            }
        }

        if (useSidePane && uiState.selectedFeature != null) {
            MapSideDetailPane(feature = uiState.selectedFeature, onClose = onClearSelection)
        }
    }

    if (!useSidePane && uiState.selectedFeature != null) {
        MapCompactDetailSheet(feature = uiState.selectedFeature, onClose = onClearSelection)
    }
}

@Composable
private fun MapErrorBanner(error: String, onRefresh: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.padding(horizontal = AtlasSpacing.md),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(
                text = error,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedButton(onClick = onRefresh) {
                Text(text = stringResource(R.string.state_retry))
            }
        }
    }
}

@Composable
private fun MapSideDetailPane(feature: MapFeature, onClose: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = AtlasSpacing.paneTonalElevation,
        modifier = Modifier
            .width(AtlasSpacing.sidePaneWidth)
            .fillMaxHeight(),
    ) {
        EarthquakeDetailContent(
            feature = feature,
            onClose = onClose,
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapCompactDetailSheet(feature: MapFeature, onClose: () -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        EarthquakeDetailContent(
            feature = feature,
            onClose = onClose,
        )
    }
}

@Composable
private fun LayerChipBar(
    earthquakesEnabled: Boolean,
    featureCount: Int,
    updatedAtEpochMs: Long?,
    isRefreshing: Boolean,
    onToggleEarthquakes: () -> Unit,
    onRefresh: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AtlasSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
    ) {
        item(key = "earthquakes") {
            val label = if (earthquakesEnabled && featureCount > 0) {
                "${stringResource(R.string.layer_earthquakes)} ($featureCount)"
            } else {
                stringResource(R.string.layer_earthquakes)
            }
            FilterChip(
                selected = earthquakesEnabled,
                onClick = onToggleEarthquakes,
                label = { Text(text = label) },
            )
        }
        item(key = "freshness") {
            val freshnessText = when {
                isRefreshing -> stringResource(R.string.map_refreshing)
                updatedAtEpochMs != null -> localizedFreshnessLabel(updatedAtEpochMs)
                else -> stringResource(R.string.map_not_synced)
            }
            FilterChip(
                selected = false,
                onClick = onRefresh,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(AtlasSpacing.iconSmall),
                    )
                },
                label = { Text(text = freshnessText) },
            )
        }
    }
}

@Composable
fun EarthquakeDetailContent(
    feature: MapFeature,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val unknown = stringResource(R.string.detail_unknown)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AtlasSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SeverityBadge(severity = feature.severity)
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        }

        Text(text = feature.title, style = MaterialTheme.typography.headlineSmall)

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        DetailRow(
            label = stringResource(R.string.detail_magnitude),
            value = feature.magnitude?.let { stringResource(R.string.detail_magnitude_format, it) } ?: unknown,
        )
        DetailRow(
            label = stringResource(R.string.detail_depth),
            value = feature.depthKm?.let { stringResource(R.string.detail_depth_format, it) } ?: unknown,
        )
        DetailRow(
            label = stringResource(R.string.detail_coordinates),
            value = stringResource(R.string.detail_coordinates_format, feature.lat, feature.lon),
        )
        DetailRow(
            label = stringResource(R.string.detail_time_utc),
            value = feature.timeIso.ifBlank { unknown },
        )
        DetailRow(label = stringResource(R.string.detail_source), value = feature.source)

        val url = feature.url
        if (!url.isNullOrBlank()) {
            Button(
                onClick = { uriHandler.openUri(url) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.map_open_source))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun SeverityBadge(severity: Int, modifier: Modifier = Modifier) {
    val label = when (severity.coerceIn(0, 4)) {
        0 -> stringResource(R.string.severity_0)
        1 -> stringResource(R.string.severity_1)
        2 -> stringResource(R.string.severity_2)
        3 -> stringResource(R.string.severity_3)
        else -> stringResource(R.string.severity_4)
    }
    val cd = stringResource(R.string.severity_cd, label)
    val dotColor = AtlasColors.severityColor(severity)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.semantics { contentDescription = cd },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AtlasSpacing.xs, vertical = AtlasSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
        ) {
            Box(
                modifier = Modifier
                    .size(AtlasSpacing.statusDot)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun localizedFreshnessLabel(updatedAtEpochMs: Long): String {
    val diffMinutes = ((System.currentTimeMillis() - updatedAtEpochMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMinutes < 1L -> stringResource(R.string.freshness_just_now)
        diffMinutes < 60L -> stringResource(R.string.freshness_minutes_ago, diffMinutes)
        else -> stringResource(R.string.freshness_hours_ago, diffMinutes / 60L)
    }
}

internal fun formatFreshnessLabel(updatedAtEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
    val diffMinutes = ((nowEpochMs - updatedAtEpochMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMinutes < 1L -> "Updated just now"
        diffMinutes < 60L -> "Updated $diffMinutes min ago"
        else -> "Updated ${diffMinutes / 60L}h ago"
    }
}

private val previewFeature = MapFeature(
    id = "usgs:us6000uetj",
    layer = "earthquakes",
    title = "M 4.8 - 179 km WSW of Gorontalo, Indonesia",
    severity = 2,
    timeIso = "2026-12-01T12:11:37Z",
    timeEpochMs = 1796127097376L,
    source = "USGS",
    url = "https://earthquake.usgs.gov/earthquakes/eventpage/us6000uetj",
    lon = 121.4886,
    lat = 0.1998,
    depthKm = 186.3,
    magnitude = 4.8,
    place = "179 km WSW of Gorontalo, Indonesia",
    tsunami = false,
)

@Preview(name = "Map Compact Dark", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
private fun MapCompactDarkPreview() {
    AtlasTheme(darkTheme = true) {
        MapScreenContent(
            uiState = MapUiState(features = listOf(previewFeature), updatedAtEpochMs = System.currentTimeMillis()),
            onToggleEarthquakes = {},
            onRefresh = {},
            onSelectFeature = {},
            onClearSelection = {},
            onCameraIdle = { _, _, _, _, _ -> },
            onFlyToConsumed = {},
        )
    }
}

@Preview(name = "Map Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun MapMediumLightPreview() {
    AtlasTheme(darkTheme = false) {
        MapScreenContent(
            uiState = MapUiState(features = listOf(previewFeature), selectedFeature = previewFeature),
            onToggleEarthquakes = {},
            onRefresh = {},
            onSelectFeature = {},
            onClearSelection = {},
            onCameraIdle = { _, _, _, _, _ -> },
            onFlyToConsumed = {},
        )
    }
}

@Preview(name = "Map Expanded Dark", widthDp = 1200, heightDp = 800, showBackground = true)
@Composable
private fun MapExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) {
        MapScreenContent(
            uiState = MapUiState(features = listOf(previewFeature), selectedFeature = previewFeature),
            onToggleEarthquakes = {},
            onRefresh = {},
            onSelectFeature = {},
            onClearSelection = {},
            onCameraIdle = { _, _, _, _, _ -> },
            onFlyToConsumed = {},
        )
    }
}
