package com.mizan.atlas.ui.alerts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.mizan.atlas.BuildConfig
import com.mizan.atlas.R
import com.mizan.atlas.data.model.SpaceWeatherScale
import com.mizan.atlas.data.model.SpaceWeatherStatus
import com.mizan.atlas.data.model.TsunamiStatus
import com.mizan.atlas.data.model.formatReadableIsoDateTime
import com.mizan.atlas.data.model.formatShortLocalDate
import com.mizan.atlas.ui.theme.AtlasColors
import com.mizan.atlas.ui.theme.AtlasSpacing

@Composable
internal fun SpaceWeatherCard(
    spaceWeather: SpaceWeatherStatus?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.alerts_space_weather_heading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRefresh, modifier = Modifier.size(AtlasSpacing.minTouchTarget)) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.state_retry),
                    )
                }
            }
            if (spaceWeather == null) {
                Text(
                    text = stringResource(R.string.alerts_space_weather_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val kp = spaceWeather.currentKp
                if (kp != null) {
                    Text(
                        text = stringResource(R.string.alerts_space_weather_kp, kp.value, kp.status),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AtlasSpacing.xs)) {
                    ScaleBadge(
                        label = stringResource(R.string.alerts_scale_g, spaceWeather.scales.g.scale),
                        entry = spaceWeather.scales.g,
                    )
                    ScaleBadge(
                        label = stringResource(R.string.alerts_scale_s, spaceWeather.scales.s.scale),
                        entry = spaceWeather.scales.s,
                    )
                    ScaleBadge(
                        label = stringResource(R.string.alerts_scale_r, spaceWeather.scales.r.scale),
                        entry = spaceWeather.scales.r,
                    )
                }
                val day = spaceWeather.forecast.days.firstOrNull()
                if (day != null) {
                    val dateLabel = formatShortLocalDate(day.date, includeIso = BuildConfig.DEBUG)
                    Text(
                        text = "$dateLabel: G${day.gScale} (${day.gText}) • R1–R2 ${day.rMinorProb ?: 0}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(R.string.alerts_space_weather_key),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ScaleBadge(label: String, entry: SpaceWeatherScale) {
    val level = entry.scale.coerceIn(0, 4)
    Surface(
        color = AtlasColors.severityColor(level),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = "$label · ${entry.text}",
            style = MaterialTheme.typography.labelSmall,
            color = AtlasColors.severityOnColor(level),
            modifier = Modifier.padding(horizontal = AtlasSpacing.xs, vertical = AtlasSpacing.xxs),
        )
    }
}

@Composable
internal fun TsunamiStatusCard(
    tsunami: TsunamiStatus?,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val messages = tsunami?.messages.orEmpty()
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AtlasSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AtlasSpacing.xs),
        ) {
            Text(
                text = stringResource(R.string.alerts_tsunami_heading),
                style = MaterialTheme.typography.titleMedium,
            )
            if (messages.isEmpty()) {
                Text(
                    text = stringResource(R.string.alerts_tsunami_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                messages.take(3).forEachIndexed { idx, msg ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { mod ->
                                val url = msg.url
                                if (!url.isNullOrBlank()) mod.clickable { uriHandler.openUri(url) } else mod
                            }
                            .padding(vertical = AtlasSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${msg.type} • ${msg.region}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            val formattedTime = formatReadableIsoDateTime(
                                iso = msg.time,
                                includeIso = BuildConfig.DEBUG,
                            )
                            Text(
                                text = "${msg.center} • $formattedTime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.size(AtlasSpacing.xs))
                    }
                }
            }
        }
    }
}
