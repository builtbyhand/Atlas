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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.atlas.R
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.local.AlertHistoryEntity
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
        onClearHistory = viewModel::clearHistory,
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
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.md),
            modifier = Modifier
                .widthIn(max = AtlasSpacing.maxReadableWidth)
                .fillMaxSize(),
        ) {
            if (!hasNotificationPermission) {
                item(key = "permission_banner") {
                    PermissionCard(onRequestPermission = onRequestPermission)
                }
            }
            item(key = "monitoring") {
                MonitoringCard(
                    enabled = state.preferences.backgroundChecksEnabled,
                    onToggle = onToggleBackgroundChecks,
                    onCheckNow = onCheckNow,
                )
            }
            item(key = "thresholds") {
                ThresholdsCard(
                    preferences = state.preferences,
                    onSetThreshold = onSetThreshold,
                )
            }
            item(key = "quiet_hours") {
                QuietHoursCard(
                    preferences = state.preferences,
                    onSetQuietHours = onSetQuietHours,
                )
            }
            item(key = "history_header") {
                HistoryHeaderRow(
                    hasHistory = state.history.isNotEmpty(),
                    onClearHistory = onClearHistory,
                )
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
                items(state.history, key = { it.id }) { item ->
                    AlertHistoryRow(item = item)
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alerts_enabled_label),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            Spacer(modifier = Modifier.height(AtlasSpacing.xs))
            OutlinedButton(onClick = onCheckNow) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs)) {
                        for (sev in AlertPreferences.MIN_THRESHOLD..AlertPreferences.MAX_THRESHOLD) {
                            FilterChip(
                                selected = current == sev,
                                onClick = { onSetThreshold(layer, sev) },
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
                modifier = Modifier.fillMaxWidth(),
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
                    onCheckedChange = {
                        onSetQuietHours(
                            it,
                            preferences.quietStartHourLocal,
                            preferences.quietEndHourLocal,
                        )
                    },
                )
            }
            QuietHourStepperRow(
                label = stringResource(R.string.alerts_quiet_start, preferences.quietStartHourLocal),
                onMinus = {
                    onSetQuietHours(
                        preferences.quietHoursEnabled,
                        preferences.quietStartHourLocal - 1,
                        preferences.quietEndHourLocal,
                    )
                },
                onPlus = {
                    onSetQuietHours(
                        preferences.quietHoursEnabled,
                        preferences.quietStartHourLocal + 1,
                        preferences.quietEndHourLocal,
                    )
                },
            )
            QuietHourStepperRow(
                label = stringResource(R.string.alerts_quiet_end, preferences.quietEndHourLocal),
                onMinus = {
                    onSetQuietHours(
                        preferences.quietHoursEnabled,
                        preferences.quietStartHourLocal,
                        preferences.quietEndHourLocal - 1,
                    )
                },
                onPlus = {
                    onSetQuietHours(
                        preferences.quietHoursEnabled,
                        preferences.quietStartHourLocal,
                        preferences.quietEndHourLocal + 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun QuietHourStepperRow(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs)) {
            OutlinedButton(onClick = onMinus) {
                Text(stringResource(R.string.alerts_quiet_minus))
            }
            OutlinedButton(onClick = onPlus) {
                Text(stringResource(R.string.alerts_quiet_plus))
            }
        }
    }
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
