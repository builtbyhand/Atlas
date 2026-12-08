package com.mizan.atlas.ui.map

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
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
    val onResetFilters: () -> Unit = {},
)

internal fun LazyListScope.mapActionChips(
    uiState: MapUiState,
    onOpenLayerSheet: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenEventList: () -> Unit,
    onShareSnapshot: () -> Unit,
) {
    item(key = "layers-sheet") {
        FilterChip(
            selected = uiState.isLayerSheetOpen,
            onClick = onOpenLayerSheet,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    modifier = Modifier.size(AtlasSpacing.iconSmall),
                )
            },
            label = { Text(text = stringResource(R.string.map_layers_button)) },
        )
    }
    item(key = "filters-sheet") {
        FilterChip(
            selected = uiState.isFilterSheetOpen || uiState.hasActiveFilters,
            onClick = onOpenFilterSheet,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.FilterList,
                    contentDescription = null,
                    modifier = Modifier.size(AtlasSpacing.iconSmall),
                )
            },
            label = { Text(text = stringResource(R.string.map_filters_button)) },
        )
    }
    item(key = "events-list") {
        FilterChip(
            selected = uiState.isEventListOpen,
            onClick = onOpenEventList,
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    contentDescription = null,
                    modifier = Modifier.size(AtlasSpacing.iconSmall),
                )
            },
            label = {
                Text(text = "${stringResource(R.string.map_events_button)} (${uiState.eventListItems.size})")
            },
        )
    }
    item(key = "share-snapshot") {
        FilterChip(
            selected = false,
            onClick = onShareSnapshot,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(AtlasSpacing.iconSmall),
                )
            },
            label = { Text(text = stringResource(R.string.map_share_snapshot)) },
        )
    }
}

internal fun handleMapKeyEvent(
    event: KeyEvent,
    isLayerSheetOpen: Boolean,
    onToggleLayer: (MapLayer) -> Unit,
    onOpenLayerSheet: () -> Unit,
    onCloseLayerSheet: () -> Unit,
    onToggleLegend: () -> Unit,
    onRefresh: () -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyUp) return false
    return when (event.key) {
        Key.One -> { onToggleLayer(MapLayer.EARTHQUAKES); true }
        Key.Two -> { onToggleLayer(MapLayer.WILDFIRES); true }
        Key.Three -> { onToggleLayer(MapLayer.DISASTERS); true }
        Key.Four -> { onToggleLayer(MapLayer.WEATHER_ALERTS); true }
        Key.L -> {
            if (isLayerSheetOpen) onCloseLayerSheet() else onOpenLayerSheet()
            true
        }
        Key.G -> { onToggleLegend(); true }
        Key.R -> { onRefresh(); true }
        else -> false
    }
}
