package com.mizan.atlas.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import com.mizan.atlas.data.model.FlightsLayerStatus
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import com.mizan.atlas.R
import com.mizan.atlas.data.map.EventSortOrder
import com.mizan.atlas.data.map.MapTimeWindow
import com.mizan.atlas.ui.theme.AtlasSpacing

data class MapPanelActions(
    val onOpenFilterSheet: () -> Unit = {},
    val onCloseFilterSheet: () -> Unit = {},
    val onOpenEventList: () -> Unit = {},
    val onCloseEventList: () -> Unit = {},
    val onEventSearchChange: (String) -> Unit = {},
    val onEventSortChange: (EventSortOrder) -> Unit = {},
    val onSetEarthquakeWindow: (MapTimeWindow) -> Unit = {},
    val onSetEarthquakeMinMag: (Double) -> Unit = {},
    val onSetWildfireWindow: (MapTimeWindow) -> Unit = {},
    val onSetDisasterWindow: (MapTimeWindow) -> Unit = {},
    val onSetEonetWindow: (MapTimeWindow) -> Unit = {},
    val onSetConflictWindow: (MapTimeWindow) -> Unit = {},
    val onResetFilters: () -> Unit = {},
    val onMapLongClick: (Double, Double) -> Unit = { _, _ -> },
    val onRetryPointWeather: () -> Unit = {},
    val onClosePointWeather: () -> Unit = {},
    val onRetryFlights: () -> Unit = {},
    val onVisibleBoundsIdle: (com.mizan.atlas.data.alerts.AlertBoundingBox?) -> Unit = {},
)

@Composable
internal fun MapActionsButton(
    uiState: MapUiState,
    onOpenLayerSheet: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenEventList: () -> Unit,
    onShareSnapshot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val containerColor = if (uiState.hasActiveFilters || uiState.hasOpenPanel) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (uiState.hasActiveFilters || uiState.hasOpenPanel) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            if (uiState.hasActiveFilters) {
                FiltersOnPill(onClick = { expanded = true })
            }
            FilledTonalIconButton(
                onClick = { expanded = true },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                ),
                modifier = Modifier.size(AtlasSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.map_actions_button),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.map_layers_button)) },
                leadingIcon = { Icon(Icons.Outlined.Layers, contentDescription = null) },
                onClick = {
                    expanded = false
                    onOpenLayerSheet()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.map_filters_button)) },
                leadingIcon = { Icon(Icons.Outlined.FilterList, contentDescription = null) },
                onClick = {
                    expanded = false
                    onOpenFilterSheet()
                },
            )
            DropdownMenuItem(
                text = {
                    Text("${stringResource(R.string.map_events_button)} (${uiState.eventListItems.size})")
                },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, contentDescription = null)
                },
                onClick = {
                    expanded = false
                    onOpenEventList()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.map_share_snapshot)) },
                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                onClick = {
                    expanded = false
                    onShareSnapshot()
                },
            )
        }
    }
}

private val KEY_TO_LAYER: Map<Key, MapLayer> = mapOf(
    Key.One to MapLayer.EARTHQUAKES,
    Key.Two to MapLayer.WILDFIRES,
    Key.Three to MapLayer.DISASTERS,
    Key.Four to MapLayer.WEATHER_ALERTS,
    Key.Five to MapLayer.CONFLICT,
    Key.Six to MapLayer.OUTAGES,
    Key.Seven to MapLayer.EONET,
    Key.Eight to MapLayer.FLIGHTS,
)

fun handleMapKeyEvent(
    event: KeyEvent,
    isLayerSheetOpen: Boolean,
    onToggleLayer: (MapLayer) -> Unit,
    onOpenLayerSheet: () -> Unit,
    onCloseLayerSheet: () -> Unit,
    onToggleLegend: () -> Unit,
    onRefresh: () -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyUp) return false
    val mappedLayer = KEY_TO_LAYER[event.key]
    return when {
        mappedLayer != null -> {
            onToggleLayer(mappedLayer)
            true
        }
        event.key == Key.L -> {
            if (isLayerSheetOpen) onCloseLayerSheet() else onOpenLayerSheet()
            true
        }
        event.key == Key.G -> { onToggleLegend(); true }
        event.key == Key.R -> { onRefresh(); true }
        else -> false
    }
}

@Composable
private fun FiltersOnPill(onClick: () -> Unit) {
    val filtersOnDesc = stringResource(R.string.map_filters_on_desc)
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .defaultMinSize(minWidth = AtlasSpacing.minTouchTarget, minHeight = AtlasSpacing.minTouchTarget)
            .semantics { contentDescription = filtersOnDesc },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.map_filters_on),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
internal fun MapStatusBanners(
    uiState: MapUiState,
    onRetryFlights: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val conflictAwaitingAccess = MapLayer.CONFLICT in uiState.enabledLayers &&
        uiState.features.none { it.layer == MapLayer.CONFLICT.id }
    val flightsStatus = uiState.flightsStatus
    val flightsBannerText = when (flightsStatus) {
        FlightsLayerStatus.ZoomInRequired -> stringResource(R.string.map_flights_zoom_in)
        is FlightsLayerStatus.PausedLimitReached -> stringResource(R.string.map_flights_paused)
        FlightsLayerStatus.Unavailable -> stringResource(R.string.map_flights_unavailable)
        else -> null
    }
    val showFlightsRetry = flightsStatus is FlightsLayerStatus.PausedLimitReached ||
        flightsStatus is FlightsLayerStatus.Unavailable
    if (!conflictAwaitingAccess && flightsBannerText == null) return

    Column(
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        modifier = modifier,
    ) {
        if (flightsBannerText != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
            ) {
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
                    modifier = Modifier.padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xxs),
                ) {
                    Text(
                        text = flightsBannerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (showFlightsRetry) {
                        TextButton(onClick = onRetryFlights) {
                            Text(text = stringResource(R.string.map_flights_retry))
                        }
                    }
                }
            }
        }
        if (conflictAwaitingAccess) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = stringResource(R.string.map_conflict_awaiting_access),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xs),
                )
            }
        }
    }
}
