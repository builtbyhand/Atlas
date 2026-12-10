package com.mizan.atlas.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.data.model.PointWeather
import com.mizan.atlas.data.model.TsunamiMessageItem
import com.mizan.atlas.data.model.formatPointTemperature
import com.mizan.atlas.data.model.formatPointWindSpeed
import com.mizan.atlas.data.model.formatReadableIsoDateTime
import com.mizan.atlas.data.model.formatShortLocalDate
import com.mizan.atlas.data.model.weatherCodeLabelRes
import com.mizan.atlas.data.settings.UnitsPreference
import com.mizan.atlas.ui.theme.AtlasSpacing
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface PointWeatherUiState {
    data object Hidden : PointWeatherUiState
    data class Loading(val lat: Double, val lon: Double) : PointWeatherUiState
    data class Success(val weather: PointWeather, val units: UnitsPreference) : PointWeatherUiState
    data class Error(
        val lat: Double,
        val lon: Double,
        val message: String,
        val isOffline: Boolean,
    ) : PointWeatherUiState
}

sealed interface PointWeatherAction {
    data class Load(val lat: Double, val lon: Double) : PointWeatherAction
    data object Retry : PointWeatherAction
    data object Dismiss : PointWeatherAction
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapCompactPointWeatherSheet(
    state: PointWeatherUiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        PointWeatherContent(
            state = state,
            onRetry = onRetry,
            onClose = onClose,
        )
    }
}

@Composable
internal fun PointWeatherContent(
    state: PointWeatherUiState,
    onRetry: () -> Unit,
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
                text = stringResource(R.string.weather_point_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        when (state) {
            PointWeatherUiState.Hidden -> Unit
            is PointWeatherUiState.Loading -> PointWeatherLoadingBody(state.lat, state.lon)
            is PointWeatherUiState.Error -> PointWeatherErrorBody(state, onRetry)
            is PointWeatherUiState.Success -> PointWeatherSuccessBody(state.weather, state.units)
        }
    }
}

@Composable
private fun PointWeatherLoadingBody(lat: Double, lon: Double) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AtlasSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(AtlasSpacing.lg))
        Column {
            Text(
                text = stringResource(R.string.weather_point_loading),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.detail_coordinates_format, lat, lon),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PointWeatherErrorBody(state: PointWeatherUiState.Error, onRetry: () -> Unit) {
    val label = if (state.isOffline) {
        stringResource(R.string.weather_point_offline)
    } else {
        "${stringResource(R.string.weather_point_error)}: ${state.message}"
    }
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
    Text(
        text = stringResource(R.string.detail_coordinates_format, state.lat, state.lon),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(
        onClick = onRetry,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget),
    ) {
        Text(stringResource(R.string.state_retry))
    }
}

@Composable
private fun PointWeatherSuccessBody(weather: PointWeather, units: UnitsPreference) {
    val pinDesc = stringResource(R.string.weather_point_pin_desc, weather.latitude, weather.longitude)
    Text(
        text = stringResource(R.string.detail_coordinates_format, weather.latitude, weather.longitude),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { contentDescription = pinDesc },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatPointTemperature(weather.current.temperature, units),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(weatherCodeLabelRes(weather.current.weatherCode)),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Text(
        text = stringResource(
            R.string.weather_point_feels_like,
            formatPointTemperature(weather.current.apparentTemperature, units),
        ) + " • " + stringResource(
            R.string.weather_point_humidity,
            weather.current.humidity.toInt(),
        ) + " • " + stringResource(
            R.string.weather_point_wind,
            formatPointWindSpeed(weather.current.windSpeed, units),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    for (day in weather.daily) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatShortLocalDate(day.date, includeIso = BuildConfig.DEBUG),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(weatherCodeLabelRes(day.weatherCode)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = AtlasSpacing.sm),
            )
            Text(
                text = "${formatPointTemperature(day.tempMin, units)} / ${formatPointTemperature(day.tempMax, units)}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Text(
        text = stringResource(R.string.weather_point_attribution),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun TsunamiAlertBanner(
    message: TsunamiMessageItem,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AtlasSpacing.minTouchTarget)
            .padding(horizontal = AtlasSpacing.md)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .let { mod ->
                val url = message.url
                if (!url.isNullOrBlank()) mod.clickable(role = Role.Button) { uriHandler.openUri(url) } else mod
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AtlasSpacing.sm, vertical = AtlasSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(AtlasSpacing.iconSmall),
            )
            Text(
                text = stringResource(R.string.alerts_tsunami_banner, message.type, message.region),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun FeatureLayerMetadataRows(
    feature: com.mizan.atlas.data.model.MapFeature,
    renderRow: @Composable (String, String) -> Unit,
) {
    if (feature.layer == MapLayer.EONET.id) {
        if (!feature.place.isNullOrBlank()) {
            renderRow(stringResource(R.string.detail_category), feature.place)
        }
        val lastNasaUpdate = formatReadableIsoDateTime(
            feature.timeIso,
            includeIso = BuildConfig.DEBUG,
        )
        if (lastNasaUpdate.isNotBlank()) {
            renderRow(stringResource(R.string.detail_last_nasa_update), lastNasaUpdate)
        }
    }
    if (feature.layer == MapLayer.CONFLICT.id) {
        val cadenceText = if (!feature.datasetVersion.isNullOrBlank()) {
            stringResource(R.string.map_conflict_monthly_version_note, feature.datasetVersion)
        } else {
            stringResource(R.string.map_conflict_monthly_note)
        }
        renderRow(stringResource(R.string.detail_cadence), cadenceText)
        val releaseLabel = formatUcdpReleaseMonthYear(feature.datasetVersion)
        val coverageText = if (releaseLabel != null) {
            stringResource(R.string.map_conflict_coverage_release_note, releaseLabel)
        } else {
            stringResource(R.string.map_conflict_coverage_note)
        }
        renderRow(stringResource(R.string.detail_coverage), coverageText)
        if (!feature.place.isNullOrBlank()) {
            renderRow(stringResource(R.string.detail_source_headline), feature.place)
        }
    }
}

internal fun formatUcdpReleaseMonthYear(
    datasetVersion: String?,
    locale: Locale = Locale.getDefault(),
): String? {
    val match = Regex("""^(\d{2})\.0\.(\d{1,2})$""").matchEntire(datasetVersion?.trim().orEmpty())
    val year = match?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { 2000 + it }
    val month = match?.groupValues?.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..12 }
    return if (year != null && month != null) {
        YearMonth.of(year, month).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
    } else {
        null
    }
}
