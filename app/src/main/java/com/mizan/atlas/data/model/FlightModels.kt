package com.mizan.atlas.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant

data class CompactFlight(
    val id: String,
    val lat: Double,
    val lon: Double,
    val heading: Double? = null,
    val speedKt: Double? = null,
    val altitudeFt: Int? = null,
    val callsign: String? = null,
)

sealed interface FlightsFetchResult {
    data class Success(
        val updatedAt: String,
        val attribution: String,
        val flights: List<CompactFlight>,
        val truncated: Boolean,
    ) : FlightsFetchResult

    data class RateLimited(
        val retryAfterSeconds: Int,
        val message: String,
    ) : FlightsFetchResult

    data class Unavailable(val message: String) : FlightsFetchResult

    data class Error(
        val message: String,
        val isOffline: Boolean,
    ) : FlightsFetchResult
}

sealed interface FlightsLayerStatus {
    data object Hidden : FlightsLayerStatus
    data object ZoomInRequired : FlightsLayerStatus
    data object Loading : FlightsLayerStatus
    data class Active(val count: Int) : FlightsLayerStatus
    data class PausedLimitReached(val retryAfterSeconds: Int? = null) : FlightsLayerStatus
    data object Unavailable : FlightsLayerStatus
}

object FlightFeedParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseSuccess(rawJson: String): FlightsFetchResult.Success? = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val updatedAt = root["updatedAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val attribution = root["attribution"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val truncated = root["truncated"]?.jsonPrimitive?.booleanOrNull ?: false
        val flightsArray = root["flights"]?.jsonArray ?: return null
        val flights = flightsArray.mapNotNull { elem ->
            val obj = elem.jsonObject
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = obj["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            if (!isValidFlightCoordinate(lat, lon)) {
                return@mapNotNull null
            }
            CompactFlight(
                id = id,
                lat = lat,
                lon = lon,
                heading = obj["heading"]?.jsonPrimitive?.doubleOrNull?.takeIf { it.isFinite() },
                speedKt = obj["speedKt"]?.jsonPrimitive?.doubleOrNull?.takeIf { it.isFinite() },
                altitudeFt = obj["altitudeFt"]?.jsonPrimitive?.intOrNull,
                callsign = obj["callsign"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() },
            )
        }
        FlightsFetchResult.Success(
            updatedAt = updatedAt,
            attribution = attribution,
            flights = flights,
            truncated = truncated,
        )
    }.getOrNull()

    fun parseRetryAfterSeconds(rawJson: String, headerSeconds: Int?): Int {
        val bodySecs = runCatching {
            val root = json.parseToJsonElement(rawJson).jsonObject
            root["retryAfterSeconds"]?.jsonPrimitive?.intOrNull
        }.getOrNull()
        return (headerSeconds ?: bodySecs ?: DEFAULT_COOLDOWN_SECONDS).coerceIn(5, 86_400)
    }

    private const val DEFAULT_COOLDOWN_SECONDS = 60

    private fun isValidFlightCoordinate(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
}

class FlightSessionBudget(
    private val hourlyLimit: Int = DEFAULT_HOURLY_LIMIT,
    private val dailyLimit: Int = DEFAULT_DAILY_LIMIT,
) {
    private val requestTimestamps = ArrayDeque<Long>()
    private var cooldownUntilMs: Long = 0L

    @Synchronized
    fun canRequest(nowMs: Long): Boolean {
        prune(nowMs)
        return nowMs >= cooldownUntilMs &&
            countWithin(nowMs, ONE_HOUR_MS) < hourlyLimit &&
            requestTimestamps.size < dailyLimit
    }

    @Synchronized
    fun recordRequest(nowMs: Long) {
        prune(nowMs)
        requestTimestamps.addLast(nowMs)
    }

    @Synchronized
    fun recordRateLimit(retryAfterSeconds: Int, nowMs: Long) {
        val until = nowMs + retryAfterSeconds.coerceAtLeast(5) * 1000L
        if (until > cooldownUntilMs) {
            cooldownUntilMs = until
        }
    }

    @Synchronized
    fun remainingCooldownSeconds(nowMs: Long): Int? {
        if (nowMs >= cooldownUntilMs) return null
        return ((cooldownUntilMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    @Synchronized
    fun clearCooldown() {
        cooldownUntilMs = 0L
    }

    private fun prune(nowMs: Long) {
        val dayCutoff = nowMs - ONE_DAY_MS
        while (requestTimestamps.isNotEmpty() && requestTimestamps.first() < dayCutoff) {
            requestTimestamps.removeFirst()
        }
    }

    private fun countWithin(nowMs: Long, windowMs: Long): Int {
        val cutoff = nowMs - windowMs
        return requestTimestamps.count { it >= cutoff }
    }

    companion object {
        const val MIN_ZOOM_LEVEL = 5.0
        const val DEFAULT_POLL_INTERVAL_MS = 60_000L
        const val VIEWPORT_DEBOUNCE_MS = 500L
        const val DEFAULT_HOURLY_LIMIT = 60
        const val DEFAULT_DAILY_LIMIT = 240
        private const val ONE_HOUR_MS = 3_600_000L
        private const val ONE_DAY_MS = 86_400_000L
    }
}

fun CompactFlight.toDetailFeature(updatedAtIso: String): MapFeature {
    val epochMs = runCatching { Instant.parse(updatedAtIso).toEpochMilli() }.getOrElse { 0L }
    val title = callsign ?: id.uppercase()
    val metaParts = buildList {
        altitudeFt?.let { add("${it} ft") }
        speedKt?.let { add("${it.toInt()} kt") }
        heading?.let { add("${it.toInt()}°") }
    }
    return MapFeature(
        id = "flight:$id",
        layer = "flights",
        title = title,
        severity = 0,
        timeIso = updatedAtIso,
        timeEpochMs = epochMs,
        source = "adsb.lol (ODbL)",
        url = "https://www.adsb.lol/",
        lat = lat,
        lon = lon,
        magnitude = null,
        depthKm = null,
        tsunami = false,
        place = metaParts.takeIf { it.isNotEmpty() }?.joinToString(" • "),
    )
}
