package com.mizan.atlas.ui.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.atlas.R
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.local.AlertHistoryEntity
import com.mizan.atlas.ui.components.AtlasTopBar
import com.mizan.atlas.ui.components.atlasListContentPadding
import com.mizan.atlas.ui.theme.AtlasColors
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme
import com.mizan.atlas.workers.AlertNotificationHelper
import com.mizan.atlas.workers.AlertScheduler

@Composable
fun AlertsScreen(
    modifier: Modifier = Modifier,
    viewModel: AlertsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(AlertNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
    }

    AlertsContent(
        state = state,
        hasNotificationPermission = hasPermission,
        onRequestPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onToggleBackgroundChecks = { enabled ->
            viewModel.setBackgroundChecksEnabled(enabled)
            AlertScheduler.ensurePeriodicChecks(context, enabled)
        },
        onCheckNow = { AlertScheduler.triggerImmediateCheck(context) },
        onSetThreshold = viewModel::setLayerThreshold,
        onSetQuietHours = viewModel::setQuietHours,
        onTogglePresetRegion = viewModel::togglePresetRegion,
        onUseCurrentMapViewport = viewModel::useCurrentMapViewport,
        onClearCustomRegion = viewModel::clearCustomRegion,
        onClearAllRegions = viewModel::clearAllRegions,
        onSetDailyDigest = { enabled, hour, minute ->
            viewModel.setDailyDigest(enabled, hour, minute)
            AlertScheduler.ensureDailyDigest(context, enabled, hour, minute)
        },
        onClearHistory = viewModel::clearHistory,
        onRefreshTelemetry = viewModel::refreshTelemetry,
        modifier = modifier,
    )
}

@Composable
fun AlertsContent(
    state: AlertsUiState,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggleBackgroundChecks: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onSetThreshold: (AlertLayer, Int) -> Unit,
    onSetQuietHours: (Boolean, Int, Int) -> Unit,
    onTogglePresetRegion: (String) -> Unit = {},
    onUseCurrentMapViewport: () -> Unit = {},
    onClearCustomRegion: () -> Unit = {},
    onClearAllRegions: () -> Unit = {},
    onSetDailyDigest: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    onClearHistory: () -> Unit,
    onRefreshTelemetry: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        AtlasTopBar(titleRes = R.string.nav_alerts)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                contentPadding = atlasListContentPadding(),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.md),
                modifier = Modifier
                    .widthIn(max = AtlasSpacing.maxReadableWidth)
                    .fillMaxSize(),
            ) {
            if (!hasNotificationPermission) {
                item(key = "permission_banner") { PermissionCard(onRequestPermission = onRequestPermission) }
            }
            item(key = "space_weather") {
                SpaceWeatherCard(spaceWeather = state.spaceWeather, onRefresh = onRefreshTelemetry)
            }
            item(key = "tsunami_status") { TsunamiStatusCard(tsunami = state.tsunami) }
            item(key = "monitoring") {
                MonitoringCard(
                    enabled = state.preferences.backgroundChecksEnabled,
                    onToggle = onToggleBackgroundChecks,
                    onCheckNow = onCheckNow,
                )
            }
            item(key = "regions") {
                AlertRegionsCard(
                    preferences = state.preferences,
                    hasLastMapViewport = state.lastMapViewport != null,
                    onTogglePresetRegion = onTogglePresetRegion,
                    onUseCurrentMapViewport = onUseCurrentMapViewport,
                    onClearCustomRegion = onClearCustomRegion,
                    onClearAllRegions = onClearAllRegions,
                )
            }
            item(key = "thresholds") {
                ThresholdsCard(preferences = state.preferences, onSetThreshold = onSetThreshold)
            }
            item(key = "daily_digest") {
                DailyDigestCard(preferences = state.preferences, onSetDailyDigest = onSetDailyDigest)
            }
            item(key = "quiet_hours") {
                QuietHoursCard(preferences = state.preferences, onSetQuietHours = onSetQuietHours)
            }
            item(key = "history_header") {
                HistoryHeaderRow(hasHistory = state.history.isNotEmpty(), onClearHistory = onClearHistory)
            }
            if (state.history.isEmpty()) {
                item(key = "history_empty") {
                    Text(
                        text = stringResource(R.string.alerts_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(state.history, key = { it.id }) { item -> AlertHistoryRow(item = item) }
            }
        }
        }
    }
}

@Composable
private fun PermissionCard(onRequestPermission: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(AtlasSpacing.md)) {
            Text(
                text = stringResource(R.string.alerts_permission_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(AtlasSpacing.xxs))
            Text(
                text = stringResource(R.string.alerts_permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(AtlasSpacing.sm))
            Button(onClick = onRequestPermission) {
                Text(stringResource(R.string.alerts_permission_grant))
            }
        }
    }
}

@Composable
private fun MonitoringCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(AtlasSpacing.md)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
                    .toggleable(
                        value = enabled,
                        role = Role.Switch,
                        onValueChange = onToggle,
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alerts_enabled_label),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = enabled, onCheckedChange = null)
            }
            Spacer(modifier = Modifier.height(AtlasSpacing.xs))
            FilledTonalButton(onClick = onCheckNow) {
                Text(stringResource(R.string.alerts_check_now))
            }
        }
    }
}

@Composable
private fun ThresholdsCard(
    preferences: AlertPreferences,
    onSetThreshold: (AlertLayer, Int) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
        ) {
            Text(
                text = stringResource(R.string.alerts_thresholds_heading),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            for (layer in AlertLayer.entries) {
                val current = preferences.thresholdFor(layer)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(layerLabelRes(layer)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.alerts_threshold_value, current),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    val levels = (AlertPreferences.MIN_THRESHOLD..AlertPreferences.MAX_THRESHOLD).toList()
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        levels.forEachIndexed { index, sev ->
                            SegmentedButton(
                                selected = current == sev,
                                onClick = { onSetThreshold(layer, sev) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = levels.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                label = { Text("S$sev+") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietHoursCard(
    preferences: AlertPreferences,
    onSetQuietHours: (Boolean, Int, Int) -> Unit,
) {
    var editingStart by remember { mutableStateOf<Boolean?>(null) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.alerts_quiet_hours_heading),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
                    .toggleable(
                        value = preferences.quietHoursEnabled,
                        role = Role.Switch,
                        onValueChange = {
                            onSetQuietHours(
                                it,
                                preferences.quietStartHourLocal,
                                preferences.quietEndHourLocal,
                            )
                        },
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alerts_quiet_hours_enabled),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = preferences.quietHoursEnabled,
                    onCheckedChange = null,
                )
            }
            QuietHourPickerRow(
                label = stringResource(R.string.alerts_quiet_start, preferences.quietStartHourLocal),
                onEdit = { editingStart = true },
            )
            QuietHourPickerRow(
                label = stringResource(R.string.alerts_quiet_end, preferences.quietEndHourLocal),
                onEdit = { editingStart = false },
            )
        }
    }

    editingStart?.let { isStart ->
        QuietHourTimePickerDialog(
            initialHour = if (isStart) preferences.quietStartHourLocal else preferences.quietEndHourLocal,
            onDismiss = { editingStart = null },
            onConfirm = { hour ->
                editingStart = null
                if (isStart) {
                    onSetQuietHours(preferences.quietHoursEnabled, hour, preferences.quietEndHourLocal)
                } else {
                    onSetQuietHours(preferences.quietHoursEnabled, preferences.quietStartHourLocal, hour)
                }
            },
        )
    }
}

@Composable
private fun QuietHourPickerRow(
    label: String,
    onEdit: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        FilledTonalButton(
            onClick = onEdit,
            modifier = Modifier.defaultMinSize(minHeight = AtlasSpacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.alerts_quiet_change))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietHourTimePickerDialog(
    initialHour: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = 0,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alerts_quiet_picker_title)) },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour) }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun HistoryHeaderRow(
    hasHistory: Boolean,
    onClearHistory: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.alerts_history_heading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        if (hasHistory) {
            TextButton(onClick = onClearHistory) {
                Text(stringResource(R.string.alerts_clear_history))
            }
        }
    }
}

@Composable
private fun AlertHistoryRow(item: AlertHistoryEntity) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AtlasSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(AtlasSpacing.statusDot)
                    .clip(CircleShape)
                    .background(AtlasColors.severityColor(item.severity)),
            )
            Spacer(modifier = Modifier.width(AtlasSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "${item.source} (S${item.severity})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@StringRes
private fun layerLabelRes(layer: AlertLayer): Int = when (layer) {
    AlertLayer.EARTHQUAKES -> R.string.layer_earthquakes
    AlertLayer.WILDFIRES -> R.string.layer_wildfires
    AlertLayer.DISASTERS -> R.string.layer_disasters
    AlertLayer.WEATHER_ALERTS -> R.string.layer_weather_alerts
    AlertLayer.CONFLICT -> R.string.alerts_conflict_digest_only
    AlertLayer.EONET -> R.string.layer_eonet
}

private fun previewAlertsState(): AlertsUiState = AlertsUiState(
    preferences = AlertPreferences(
        backgroundChecksEnabled = true,
        quietHoursEnabled = true,
        quietStartHourLocal = 22,
        quietEndHourLocal = 6,
    ),
    history = listOf(
        AlertHistoryEntity(
            id = "usgs:1",
            layer = "earthquakes",
            title = "M 6.1 - Kermadec Islands region",
            severity = 3,
            source = "USGS",
            triggeredAtEpochMs = 1_764_672_000_000L,
        ),
    ),
)

@Preview(name = "Alerts Compact Light", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun AlertsCompactLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            AlertsContent(
                state = previewAlertsState(),
                hasNotificationPermission = false,
                onRequestPermission = {},
                onToggleBackgroundChecks = {},
                onCheckNow = {},
                onSetThreshold = { _, _ -> },
                onSetQuietHours = { _, _, _ -> },
                onClearHistory = {},
            )
        }
    }
}

@Preview(name = "Alerts Compact Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun AlertsCompactDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            AlertsContent(
                state = previewAlertsState(),
                hasNotificationPermission = true,
                onRequestPermission = {},
                onToggleBackgroundChecks = {},
                onCheckNow = {},
                onSetThreshold = { _, _ -> },
                onSetQuietHours = { _, _, _ -> },
                onClearHistory = {},
            )
        }
    }
}

@Preview(name = "Alerts Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun AlertsMediumLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            AlertsContent(
                state = previewAlertsState(),
                hasNotificationPermission = true,
                onRequestPermission = {},
                onToggleBackgroundChecks = {},
                onCheckNow = {},
                onSetThreshold = { _, _ -> },
                onSetQuietHours = { _, _, _ -> },
                onClearHistory = {},
            )
        }
    }
}

@Preview(name = "Alerts Simulated Insets Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun AlertsSimulatedInsetsDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            AlertsContent(
                state = previewAlertsState(),
                hasNotificationPermission = true,
                onRequestPermission = {},
                onToggleBackgroundChecks = {},
                onCheckNow = {},
                onSetThreshold = { _, _ -> },
                onSetQuietHours = { _, _, _ -> },
                onClearHistory = {},
                modifier = Modifier.padding(top = 28.dp, bottom = 56.dp),
            )
        }
    }
}

@Preview(name = "Alerts Expanded Dark", widthDp = 1100, heightDp = 700, showBackground = true)
@Composable
private fun AlertsExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            AlertsContent(
                state = previewAlertsState(),
                hasNotificationPermission = true,
                onRequestPermission = {},
                onToggleBackgroundChecks = {},
                onCheckNow = {},
                onSetThreshold = { _, _ -> },
                onSetQuietHours = { _, _, _ -> },
                onClearHistory = {},
            )
        }
    }
}
