package com.mizan.atlas.data.remote

import com.mizan.atlas.BuildConfig
import com.mizan.atlas.data.model.AtlasGeoJsonParser
import com.mizan.atlas.data.model.FlightFeedParser
import com.mizan.atlas.data.model.FlightsFetchResult
import com.mizan.atlas.data.model.M9TelemetryParser
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.model.MarketsParser
import com.mizan.atlas.data.model.MarketsSnapshot
import com.mizan.atlas.data.model.NewsPage
import com.mizan.atlas.data.model.NewsParser
import com.mizan.atlas.data.model.PointWeather
import com.mizan.atlas.data.model.SpaceWeatherStatus
import com.mizan.atlas.data.model.TsunamiStatus
import com.mizan.atlas.data.settings.UnitsPreference
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface FetchLayerResult {
    data class Updated(val features: List<MapFeature>, val etag: String?) : FetchLayerResult
    data object NotModified : FetchLayerResult
    data class Error(val message: String) : FetchLayerResult
}

sealed interface FetchNewsResult {
    data class Updated(val page: NewsPage, val etag: String?) : FetchNewsResult
    data object NotModified : FetchNewsResult
    data class Error(val message: String) : FetchNewsResult
}

sealed interface FetchMarketsResult {
    data class Updated(val snapshot: MarketsSnapshot, val etag: String?) : FetchMarketsResult
    data object NotModified : FetchMarketsResult
    data class Error(val message: String) : FetchMarketsResult
}

@Singleton
class AtlasApiClient @Inject constructor(
    private val httpClient: HttpClient,
) {
    suspend fun fetchLayer(
        layer: String,
        etag: String? = null,
        sinceIso: String? = null,
        bbox: String? = null,
    ): FetchLayerResult {
        return runCatching {
            val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/layers/$layer") {
                if (!etag.isNullOrBlank()) {
                    header(HttpHeaders.IfNoneMatch, etag)
                }
                if (!sinceIso.isNullOrBlank()) {
                    parameter("since", sinceIso)
                }
                if (!bbox.isNullOrBlank()) {
                    parameter("bbox", bbox)
                }
            }
            when (response.status) {
                HttpStatusCode.NotModified -> FetchLayerResult.NotModified
                HttpStatusCode.OK -> {
                    val body = response.bodyAsText()
                    val features = AtlasGeoJsonParser.parseAtlasFeatureCollection(body)
                    val nextEtag = response.headers[HttpHeaders.ETag]
                    FetchLayerResult.Updated(features = features, etag = nextEtag)
                }
                else -> FetchLayerResult.Error("Atlas API returned ${response.status.value}")
            }
        }.getOrElse { throwable ->
            FetchLayerResult.Error(throwable.message ?: "Network request failed")
        }
    }

    suspend fun fetchNews(
        region: String? = null,
        limit: Int = 30,
        cursor: String? = null,
        etag: String? = null,
    ): FetchNewsResult {
        return runCatching {
            val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/news") {
                if (!etag.isNullOrBlank()) {
                    header(HttpHeaders.IfNoneMatch, etag)
                }
                if (!region.isNullOrBlank()) {
                    parameter("region", region)
                }
                parameter("limit", limit)
                if (!cursor.isNullOrBlank()) {
                    parameter("cursor", cursor)
                }
            }
            when (response.status) {
                HttpStatusCode.NotModified -> FetchNewsResult.NotModified
                HttpStatusCode.OK -> {
                    val body = response.bodyAsText()
                    val page = NewsParser.parseNewsResponse(body)
                    val nextEtag = response.headers[HttpHeaders.ETag]
                    FetchNewsResult.Updated(page = page, etag = nextEtag)
                }
                else -> FetchNewsResult.Error("Atlas API returned ${response.status.value}")
            }
        }.getOrElse { throwable ->
            FetchNewsResult.Error(throwable.message ?: "Network request failed")
        }
    }

    suspend fun fetchMarkets(etag: String? = null): FetchMarketsResult {
        return runCatching {
            val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/markets") {
                if (!etag.isNullOrBlank()) {
                    header(HttpHeaders.IfNoneMatch, etag)
                }
            }
            when (response.status) {
                HttpStatusCode.NotModified -> FetchMarketsResult.NotModified
                HttpStatusCode.OK -> {
                    val body = response.bodyAsText()
                    val snapshot = MarketsParser.parseMarketsResponse(body)
                    val nextEtag = response.headers[HttpHeaders.ETag]
                    FetchMarketsResult.Updated(snapshot = snapshot, etag = nextEtag)
                }
                else -> FetchMarketsResult.Error("Atlas API returned ${response.status.value}")
            }
        }.getOrElse { throwable ->
            FetchMarketsResult.Error(throwable.message ?: "Network request failed")
        }
    }

    suspend fun fetchSpaceWeather(): Result<SpaceWeatherStatus> = runCatching {
        val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/space-weather")
        if (response.status != HttpStatusCode.OK) {
            error("Atlas API returned ${response.status.value}")
        }
        M9TelemetryParser.parseSpaceWeather(response.bodyAsText())
            ?: error("Malformed space weather response")
    }

    suspend fun fetchTsunami(): Result<TsunamiStatus> = runCatching {
        val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/tsunami")
        if (response.status != HttpStatusCode.OK) {
            error("Atlas API returned ${response.status.value}")
        }
        M9TelemetryParser.parseTsunami(response.bodyAsText())
            ?: error("Malformed tsunami response")
    }

    suspend fun fetchPointWeather(
        lat: Double,
        lon: Double,
        units: UnitsPreference,
    ): Result<PointWeather> = runCatching {
        val unitParam = if (units == UnitsPreference.IMPERIAL) "imperial" else "metric"
        val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/weather/point") {
            parameter("lat", lat)
            parameter("lon", lon)
            parameter("units", unitParam)
        }
        if (response.status != HttpStatusCode.OK) {
            error("Atlas API returned ${response.status.value}")
        }
        M9TelemetryParser.parsePointWeather(response.bodyAsText())
            ?: error("Malformed point weather response")
    }

    suspend fun fetchFlights(
        lat: Double,
        lon: Double,
        radiusNm: Int = 100,
    ): FlightsFetchResult = try {
        val response = httpClient.get("${BuildConfig.ATLAS_API_BASE_URL}/v1/flights") {
            parameter("lat", lat)
            parameter("lon", lon)
            parameter("radiusNm", radiusNm)
        }
        val bodyText = response.bodyAsText()
        when (response.status) {
            HttpStatusCode.OK -> {
                FlightFeedParser.parseSuccess(bodyText)
                    ?: FlightsFetchResult.Error("Malformed flights response", isOffline = false)
            }
            HttpStatusCode.TooManyRequests -> {
                val headerSecs = response.headers[HttpHeaders.RetryAfter]?.toIntOrNull()
                FlightsFetchResult.RateLimited(
                    retryAfterSeconds = FlightFeedParser.parseRetryAfterSeconds(bodyText, headerSecs),
                    message = "Flights paused (limit reached)",
                )
            }
            HttpStatusCode.ServiceUnavailable -> {
                FlightsFetchResult.Unavailable("Flights unavailable")
            }
            else -> {
                FlightsFetchResult.Error("Atlas API returned ${response.status.value}", isOffline = false)
            }
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (io: IOException) {
        FlightsFetchResult.Error(io.message ?: "Offline", isOffline = true)
    }
}
