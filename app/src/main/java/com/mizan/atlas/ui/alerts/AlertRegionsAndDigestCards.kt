package com.mizan.atlas.ui.alerts

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mizan.atlas.R
import com.mizan.atlas.data.alerts.AlertBoundingBox
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.alerts.AlertPresetRegion
import com.mizan.atlas.ui.theme.AtlasSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlertRegionsCard(
    preferences: AlertPreferences,
    hasLastMapViewport: Boolean,
    onTogglePresetRegion: (String) -> Unit,
    onUseCurrentMapViewport: () -> Unit,
    onClearCustomRegion: () -> Unit,
    onClearAllRegions: () -> Unit,
) {
    val activeLabels = buildList {
        preferences.selectedRegionIds.forEach { id ->
            AlertPresetRegion.fromId(id)?.let { add(stringResource(presetRegionLabelRes(it))) }
        }
        preferences.customRegion?.let { box ->
            val centerLat = (box.south + box.north) * 0.5
            val centerLon = (box.west + box.east) * 0.5
            add(stringResource(R.string.alerts_regions_custom_label, centerLat, centerLon))
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alerts_regions_heading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                if (!preferences.isWorldwide()) {
                    TextButton(onClick = onClearAllRegions) {
                        Text(text = stringResource(R.string.alerts_regions_clear))
                    }
                }
            }

            val summaryText = if (activeLabels.isEmpty()) {
                stringResource(R.string.alerts_regions_worldwide)
            } else {
                stringResource(R.string.alerts_regions_active_summary, activeLabels.joinToString(", "))
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )

            RegionPresetChips(
                selectedRegionIds = preferences.selectedRegionIds,
                onTogglePresetRegion = onTogglePresetRegion,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onUseCurrentMapViewport,
                    enabled = hasLastMapViewport,
                ) {
                    Text(text = stringResource(R.string.alerts_regions_use_map_view))
                }
                if (preferences.customRegion != null) {
                    FilterChip(
                        selected = true,
                        onClick = onClearCustomRegion,
                        label = { Text(text = formatCustomChip(preferences.customRegion)) },
                    )
                }
            }
            if (!hasLastMapViewport) {
                Text(
                    text = stringResource(R.string.alerts_regions_map_view_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = stringResource(R.string.alerts_regions_excluded_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegionPresetChips(
    selectedRegionIds: Set<String>,
    onTogglePresetRegion: (String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
    ) {
        AlertPresetRegion.entries.forEach { region ->
            FilterChip(
                selected = region.id in selectedRegionIds,
                onClick = { onTogglePresetRegion(region.id) },
                label = { Text(text = stringResource(presetRegionLabelRes(region))) },
            )
        }
    }
}

@Composable
private fun formatCustomChip(box: AlertBoundingBox): String {
    val centerLat = (box.south + box.north) * 0.5
    val centerLon = (box.west + box.east) * 0.5
    return stringResource(R.string.alerts_regions_custom_label, centerLat, centerLon)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DailyDigestCard(
    preferences: AlertPreferences,
    onSetDailyDigest: (Boolean, Int, Int) -> Unit,
) {
    var pickingTime by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AtlasSpacing.md)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
                    .toggleable(value = preferences.dailyDigestEnabled, role = Role.Switch) { enabled ->
                        onSetDailyDigest(
                            enabled,
                            preferences.dailyDigestHourLocal,
                            preferences.dailyDigestMinuteLocal,
                        )
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.alerts_digest_heading),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.alerts_digest_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = preferences.dailyDigestEnabled,
                    onCheckedChange = null,
                )
            }
            if (preferences.dailyDigestEnabled) {
                Spacer(modifier = Modifier.height(AtlasSpacing.xs))
                FilledTonalButton(onClick = { pickingTime = true }) {
                    Text(
                        text = stringResource(
                            R.string.alerts_digest_time,
                            preferences.dailyDigestHourLocal,
                            preferences.dailyDigestMinuteLocal,
                        ),
                    )
                }
            }
        }
    }

    if (pickingTime) {
        val pickerState = rememberTimePickerState(
            initialHour = preferences.dailyDigestHourLocal,
            initialMinute = preferences.dailyDigestMinuteLocal,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text(text = stringResource(R.string.alerts_digest_picker_title)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetDailyDigest(true, pickerState.hour, pickerState.minute)
                        pickingTime = false
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingTime = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@StringRes
private fun presetRegionLabelRes(region: AlertPresetRegion): Int = when (region) {
    AlertPresetRegion.NORTH_AMERICA -> R.string.alerts_region_north_america
    AlertPresetRegion.SOUTH_AMERICA -> R.string.alerts_region_south_america
    AlertPresetRegion.EUROPE -> R.string.alerts_region_europe
    AlertPresetRegion.MENA -> R.string.alerts_region_mena
    AlertPresetRegion.SUB_SAHARAN_AFRICA -> R.string.alerts_region_africa
    AlertPresetRegion.SOUTH_CENTRAL_ASIA -> R.string.alerts_region_south_central_asia
    AlertPresetRegion.EAST_SE_ASIA -> R.string.alerts_region_east_se_asia
    AlertPresetRegion.OCEANIA -> R.string.alerts_region_oceania
}
