package com.mizan.atlas.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.data.settings.ThemePreference
import com.mizan.atlas.data.settings.UnitsPreference
import com.mizan.atlas.ui.components.AtlasTopBar
import com.mizan.atlas.ui.components.atlasListContentPadding
import com.mizan.atlas.ui.theme.AtlasSpacing
import com.mizan.atlas.ui.theme.AtlasTheme

private val attributionStringIds = listOf(
    R.string.about_source_openfreemap,
    R.string.about_source_usgs,
    R.string.about_source_firms,
    R.string.about_source_gdacs,
    R.string.about_source_nws,
    R.string.about_source_ioda,
    R.string.about_source_ucdp,
    R.string.about_source_gdelt,
    R.string.about_source_frankfurter,
    R.string.about_source_fred,
    R.string.about_source_eonet,
    R.string.about_source_noaa_space_tsunami,
    R.string.about_source_open_meteo,
    R.string.about_source_adsb_lol,
)

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsContent(
        state = state,
        isDebugBuild = BuildConfig.DEBUG,
        versionName = BuildConfig.VERSION_NAME,
        onThemeSelected = viewModel::setTheme,
        onUnitsSelected = viewModel::setUnits,
        onDataSaverChanged = viewModel::setDataSaverEnabled,
        onDebugOverlayChanged = viewModel::setDebugOverlayEnabled,
        modifier = modifier,
    )
}

@Composable
fun SettingsContent(
    state: AppSettings,
    isDebugBuild: Boolean,
    versionName: String,
    onThemeSelected: (ThemePreference) -> Unit,
    onUnitsSelected: (UnitsPreference) -> Unit,
    onDataSaverChanged: (Boolean) -> Unit,
    onDebugOverlayChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        AtlasTopBar(titleRes = R.string.nav_settings)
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
                item(key = "preferences") {
                    PreferencesCard(
                        state = state,
                        isDebugBuild = isDebugBuild,
                        onThemeSelected = onThemeSelected,
                        onUnitsSelected = onUnitsSelected,
                        onDataSaverChanged = onDataSaverChanged,
                        onDebugOverlayChanged = onDebugOverlayChanged,
                    )
                }
                item(key = "about") {
                    AboutAttributionsCard(versionName = versionName)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferencesCard(
    state: AppSettings,
    isDebugBuild: Boolean,
    onThemeSelected: (ThemePreference) -> Unit,
    onUnitsSelected: (UnitsPreference) -> Unit,
    onDataSaverChanged: (Boolean) -> Unit,
    onDebugOverlayChanged: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
        ) {
            Text(
                text = stringResource(R.string.settings_appearance_heading),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
            ) {
                for (option in ThemePreference.entries) {
                    FilterChip(
                        selected = state.theme == option,
                        onClick = { onThemeSelected(option) },
                        label = { Text(stringResource(themeLabelRes(option))) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_units_title),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xxs),
            ) {
                for (option in UnitsPreference.entries) {
                    FilterChip(
                        selected = state.units == option,
                        onClick = { onUnitsSelected(option) },
                        label = { Text(stringResource(unitsLabelRes(option))) },
                    )
                }
            }
            HorizontalDivider()
            SettingsToggleRow(
                title = stringResource(R.string.settings_data_saver_title),
                subtitle = stringResource(R.string.settings_data_saver_subtitle),
                checked = state.dataSaverEnabled,
                onCheckedChange = onDataSaverChanged,
            )
            if (isDebugBuild) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_debug_overlay_title),
                    subtitle = stringResource(R.string.settings_debug_overlay_subtitle),
                    checked = state.debugOverlayEnabled,
                    onCheckedChange = onDebugOverlayChanged,
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun AboutAttributionsCard(versionName: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.settings_about_heading),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.settings_about_version, versionName),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(AtlasSpacing.xxs))
            for (resId in attributionStringIds) {
                Text(
                    text = stringResource(resId),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@StringRes
private fun themeLabelRes(theme: ThemePreference): Int = when (theme) {
    ThemePreference.SYSTEM -> R.string.settings_theme_system
    ThemePreference.DARK -> R.string.settings_theme_dark
    ThemePreference.LIGHT -> R.string.settings_theme_light
}

@StringRes
private fun unitsLabelRes(units: UnitsPreference): Int = when (units) {
    UnitsPreference.METRIC -> R.string.settings_units_metric
    UnitsPreference.IMPERIAL -> R.string.settings_units_imperial
}

@Preview(name = "Settings Simulated Insets Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun SettingsSimulatedInsetsDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            SettingsContent(
                state = AppSettings(),
                isDebugBuild = true,
                versionName = "0.1.0",
                onThemeSelected = {},
                onUnitsSelected = {},
                onDataSaverChanged = {},
                onDebugOverlayChanged = {},
                modifier = Modifier.padding(top = 28.dp, bottom = 56.dp),
            )
        }
    }
}

@Preview(name = "Settings Compact Light", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun SettingsCompactLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            SettingsContent(
                state = AppSettings(theme = ThemePreference.LIGHT),
                isDebugBuild = true,
                versionName = "0.1.0",
                onThemeSelected = {},
                onUnitsSelected = {},
                onDataSaverChanged = {},
                onDebugOverlayChanged = {},
            )
        }
    }
}

@Preview(name = "Settings Compact Dark", widthDp = 360, heightDp = 720, showBackground = true)
@Composable
private fun SettingsCompactDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            SettingsContent(
                state = AppSettings(theme = ThemePreference.DARK),
                isDebugBuild = true,
                versionName = "0.1.0",
                onThemeSelected = {},
                onUnitsSelected = {},
                onDataSaverChanged = {},
                onDebugOverlayChanged = {},
            )
        }
    }
}

@Preview(name = "Settings Medium Light", widthDp = 700, heightDp = 840, showBackground = true)
@Composable
private fun SettingsMediumLightPreview() {
    AtlasTheme(darkTheme = false) {
        Surface {
            SettingsContent(
                state = AppSettings(),
                isDebugBuild = false,
                versionName = "0.1.0",
                onThemeSelected = {},
                onUnitsSelected = {},
                onDataSaverChanged = {},
                onDebugOverlayChanged = {},
            )
        }
    }
}

@Preview(name = "Settings Expanded Dark", widthDp = 1100, heightDp = 700, showBackground = true)
@Preview(name = "Settings Compact 1.0x", widthDp = 360, heightDp = 780, fontScale = 1.0f, showBackground = true)
@Preview(name = "Settings Compact 1.5x", widthDp = 360, heightDp = 780, fontScale = 1.5f, showBackground = true)
@Preview(name = "Settings Compact 2.0x", widthDp = 360, heightDp = 780, fontScale = 2.0f, showBackground = true)
@Composable
private fun SettingsExpandedDarkPreview() {
    AtlasTheme(darkTheme = true) {
        Surface {
            SettingsContent(
                state = AppSettings(dataSaverEnabled = true),
                isDebugBuild = true,
                versionName = "0.1.0",
                onThemeSelected = {},
                onUnitsSelected = {},
                onDataSaverChanged = {},
                onDebugOverlayChanged = {},
            )
        }
    }
}
