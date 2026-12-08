package com.mizan.atlas.ui.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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
    val onSetEonetWindow: (MapTimeWindow) -> Unit = {},
    val onSetConflictWindow: (MapTimeWindow) -> Unit = {},
    val onResetFilters: () -> Unit = {},
    val onMapLongClick: (Double, Double) -> Unit = { _, _ -> },
    val onRetryPointWeather: () -> Unit = {},
    val onClosePointWeather: () -> Unit = {},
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
        Key.Five -> { onToggleLayer(MapLayer.CONFLICT); true }
        Key.Six -> { onToggleLayer(MapLayer.OUTAGES); true }
        Key.Seven -> { onToggleLayer(MapLayer.EONET); true }
        Key.L -> {
            if (isLayerSheetOpen) onCloseLayerSheet() else onOpenLayerSheet()
            true
        }
        Key.G -> { onToggleLegend(); true }
        Key.R -> { onRefresh(); true }
        else -> false
    }
}
