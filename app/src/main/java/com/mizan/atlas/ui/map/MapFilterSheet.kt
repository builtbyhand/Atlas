package com.mizan.atlas.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mizan.atlas.R
import com.mizan.atlas.data.map.MapFilterPreferences
import com.mizan.atlas.data.map.MapTimeWindow
import com.mizan.atlas.ui.theme.AtlasSpacing
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapCompactFilterSheet(
    prefs: MapFilterPreferences,
    onSetEqWindow: (MapTimeWindow) -> Unit,
    onSetEqMinMag: (Double) -> Unit,
    onSetFireWindow: (MapTimeWindow) -> Unit,
    onSetDisasterWindow: (MapTimeWindow) -> Unit,
    onSetEonetWindow: (MapTimeWindow) -> Unit = {},
    onSetConflictWindow: (MapTimeWindow) -> Unit = {},
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        FilterSheetContent(
            prefs = prefs,
            onSetEqWindow = onSetEqWindow,
            onSetEqMinMag = onSetEqMinMag,
            onSetFireWindow = onSetFireWindow,
            onSetDisasterWindow = onSetDisasterWindow,
            onSetEonetWindow = onSetEonetWindow,
            onSetConflictWindow = onSetConflictWindow,
            onReset = onReset,
            onClose = onClose,
        )
    }
}

@Composable
internal fun FilterSheetContent(
    prefs: MapFilterPreferences,
    onSetEqWindow: (MapTimeWindow) -> Unit,
    onSetEqMinMag: (Double) -> Unit,
    onSetFireWindow: (MapTimeWindow) -> Unit,
    onSetDisasterWindow: (MapTimeWindow) -> Unit,
    onSetEonetWindow: (MapTimeWindow) -> Unit = {},
    onSetConflictWindow: (MapTimeWindow) -> Unit = {},
    onReset: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Text(
                text = stringResource(R.string.map_filters_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (prefs.hasActiveFilters) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.defaultMinSize(minHeight = AtlasSpacing.minTouchTarget),
                ) {
                    Text(stringResource(R.string.map_filters_reset))
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        }
        HorizontalDivider()
        TimeWindowSelector(
            label = stringResource(R.string.map_filters_eq_window),
            selected = prefs.earthquakeTimeWindow,
            onSelect = onSetEqWindow,
        )
        MagnitudeSelector(
            label = stringResource(R.string.map_filters_eq_magnitude),
            selected = prefs.earthquakeMinMagnitude,
            onSelect = onSetEqMinMag,
        )
        TimeWindowSelector(
            label = stringResource(R.string.map_filters_fire_window),
            selected = prefs.wildfireTimeWindow,
            onSelect = onSetFireWindow,
        )
        TimeWindowSelector(
            label = stringResource(R.string.map_filters_disaster_window),
            selected = prefs.disasterTimeWindow,
            onSelect = onSetDisasterWindow,
        )
        TimeWindowSelector(
            label = stringResource(R.string.map_filters_eonet_window),
            selected = prefs.eonetTimeWindow,
            onSelect = onSetEonetWindow,
        )
        TimeWindowSelector(
            label = stringResource(R.string.map_filters_conflict_window),
            selected = prefs.conflictTimeWindow,
            onSelect = onSetConflictWindow,
        )
    }
}

@Composable
private fun TimeWindowSelector(
    label: String,
    selected: MapTimeWindow,
    onSelect: (MapTimeWindow) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            MapTimeWindow.entries.forEachIndexed { index, window ->
                val text = when (window) {
                    MapTimeWindow.LAST_HOUR -> stringResource(R.string.map_window_1h)
                    MapTimeWindow.LAST_DAY -> stringResource(R.string.map_window_24h)
                    MapTimeWindow.LAST_WEEK -> stringResource(R.string.map_window_7d)
                    MapTimeWindow.ALL -> stringResource(R.string.map_window_all)
                }
                SegmentedButton(
                    selected = selected == window,
                    onClick = { onSelect(window) },
                    shape = SegmentedButtonDefaults.itemShape(index, MapTimeWindow.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = { Text(text) },
                )
            }
        }
    }
}

@Composable
private fun MagnitudeSelector(
    label: String,
    selected: Double,
    onSelect: (Double) -> Unit,
) {
    val options = MapFilterPreferences.MAGNITUDE_OPTIONS
    Column(verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, mag ->
                val text = if (mag <= 0.0) {
                    stringResource(R.string.map_mag_all)
                } else {
                    String.format(Locale.US, "M%.1f+", mag)
                }
                SegmentedButton(
                    selected = selected == mag,
                    onClick = { onSelect(mag) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = { Text(text) },
                )
            }
        }
    }
}
