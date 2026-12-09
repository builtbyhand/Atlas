package com.mizan.atlas.data.model

import androidx.annotation.StringRes
import com.mizan.atlas.R
import com.mizan.atlas.data.settings.UnitsPreference
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class SpaceWeatherScale(
    val scale: Int = 0,
    val text: String = "none",
)

@Serializable
data class SpaceWeatherKp(
    val value: Double = 0.0,
    val timeTag: String = "",
    val status: String = "",
)

@Serializable
data class SpaceWeatherKpForecast(
    val timeTag: String = "",
    val kp: Double = 0.0,
)

@Serializable
data class SpaceWeatherDay(
    val date: String = "",
    val gScale: Int = 0,
    val gText: String = "none",
    val rMinorProb: Int? = null,
    val rMajorProb: Int? = null,
    val sProb: Int? = null,
)

@Serializable
data class SpaceWeatherScales(
    val g: SpaceWeatherScale = SpaceWeatherScale(),
    val s: SpaceWeatherScale = SpaceWeatherScale(),
    val r: SpaceWeatherScale = SpaceWeatherScale(),
)

@Serializable
data class SpaceWeatherForecast(
    val kpNext: List<SpaceWeatherKpForecast> = emptyList(),
    val days: List<SpaceWeatherDay> = emptyList(),
)

@Serializable
data class SpaceWeatherStatus(
    val updatedAt: String = "",
    val sourceTime: String? = null,
    val source: String = "NOAA SWPC",
    val currentKp: SpaceWeatherKp? = null,
    val scales: SpaceWeatherScales = SpaceWeatherScales(),
    val forecast: SpaceWeatherForecast = SpaceWeatherForecast(),
)

@Serializable
data class TsunamiMessageItem(
    val id: String = "",
    val type: String = "",
    val level: String = "information",
    val region: String = "",
    val time: String = "",
    val center: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val url: String? = null,
)

@Serializable
data class TsunamiStatus(
    val updatedAt: String = "",
    val source: String = "NOAA Tsunami Warning Centers",
    val informationalCount: Int = 0,
    val messages: List<TsunamiMessageItem> = emptyList(),
)

@Serializable
data class PointWeatherCurrent(
    val time: String = "",
    val temperature: Double = 0.0,
    val apparentTemperature: Double = 0.0,
    val humidity: Double = 0.0,
    val windSpeed: Double = 0.0,
    val weatherCode: Int = 0,
    val temperatureUnit: String = "°C",
    val windSpeedUnit: String = "km/h",
)

@Serializable
data class PointWeatherDay(
    val date: String = "",
    val tempMax: Double = 0.0,
    val tempMin: Double = 0.0,
    val precipProbMax: Int? = null,
    val weatherCode: Int = 0,
)

@Serializable
data class PointWeather(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val units: String = "metric",
    val source: String = "Open-Meteo",
    val attribution: String = "Weather data by Open-Meteo.com (CC BY 4.0)",
    val current: PointWeatherCurrent = PointWeatherCurrent(),
    val daily: List<PointWeatherDay> = emptyList(),
)

object M9TelemetryParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseSpaceWeather(rawJson: String): SpaceWeatherStatus? =
        runCatching { json.decodeFromString(SpaceWeatherStatus.serializer(), rawJson) }.getOrNull()

    fun parseTsunami(rawJson: String): TsunamiStatus? =
        runCatching { json.decodeFromString(TsunamiStatus.serializer(), rawJson) }.getOrNull()

    fun parsePointWeather(rawJson: String): PointWeather? =
        runCatching { json.decodeFromString(PointWeather.serializer(), rawJson) }.getOrNull()
}

data class MapLongPressTarget(
    val lat: Double,
    val lon: Double,
)

fun classifyMapLongPress(lat: Double, lon: Double): MapLongPressTarget? {
    val validLat = lat.isFinite() && lat in -90.0..90.0
    val validLon = lon.isFinite() && lon in -180.0..180.0
    return if (validLat && validLon) MapLongPressTarget(lat = lat, lon = lon) else null
}

fun formatPointTemperature(value: Double, units: UnitsPreference): String {
    val suffix = if (units == UnitsPreference.IMPERIAL) "°F" else "°C"
    return String.format(Locale.US, "%.1f %s", value, suffix)
}

fun formatPointWindSpeed(value: Double, units: UnitsPreference): String {
    val suffix = if (units == UnitsPreference.IMPERIAL) "mph" else "km/h"
    return String.format(Locale.US, "%.1f %s", value, suffix)
}

@StringRes
fun weatherCodeLabelRes(code: Int): Int = when (code) {
    0 -> R.string.weather_code_clear
    1, 2, 3 -> R.string.weather_code_partly_cloudy
    45, 48 -> R.string.weather_code_fog
    51, 53, 55, 56, 57 -> R.string.weather_code_drizzle
    61, 63, 65, 66, 67, 80, 81, 82 -> R.string.weather_code_rain
    71, 73, 75, 77, 85, 86 -> R.string.weather_code_snow
    95, 96, 99 -> R.string.weather_code_thunderstorm
    else -> R.string.weather_code_cloudy
}

fun formatShortLocalDate(
    isoDate: String,
    locale: Locale = Locale.getDefault(),
    includeIso: Boolean = false,
): String {
    val datePart = isoDate.take(10)
    val formatted = runCatching {
        val date = LocalDate.parse(datePart)
        DateTimeFormatter.ofPattern("EEE d MMM", locale).format(date)
    }.getOrNull() ?: return isoDate
    return if (includeIso) "$formatted ($datePart)" else formatted
}

fun formatReadableIsoDateTime(
    iso: String,
    locale: Locale = Locale.getDefault(),
    includeIso: Boolean = false,
): String {
    val formatted = runCatching {
        val instant = Instant.parse(iso)
        DateTimeFormatter.ofPattern("EEE d MMM, HH:mm 'UTC'", locale)
            .withZone(ZoneOffset.UTC)
            .format(instant)
    }.getOrNull() ?: return formatShortLocalDate(iso, locale, includeIso)
    return if (includeIso) "$formatted ($iso)" else formatted
}
