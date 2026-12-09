package com.mizan.atlas.data.repository

import com.mizan.atlas.data.model.FlightsFetchResult
import com.mizan.atlas.data.model.PointWeather
import com.mizan.atlas.data.model.SpaceWeatherStatus
import com.mizan.atlas.data.model.TsunamiStatus
import com.mizan.atlas.data.remote.AtlasApiClient
import com.mizan.atlas.data.settings.UnitsPreference
import javax.inject.Inject
import javax.inject.Singleton

interface TelemetryStatusRepository {
    suspend fun fetchSpaceWeather(): Result<SpaceWeatherStatus>
    suspend fun fetchTsunami(): Result<TsunamiStatus>
    suspend fun fetchPointWeather(
        lat: Double,
        lon: Double,
        units: UnitsPreference,
    ): Result<PointWeather>
    suspend fun fetchFlights(
        lat: Double,
        lon: Double,
        radiusNm: Int = 100,
    ): FlightsFetchResult
}

@Singleton
class DefaultTelemetryStatusRepository @Inject constructor(
    private val apiClient: AtlasApiClient,
) : TelemetryStatusRepository {
    override suspend fun fetchSpaceWeather(): Result<SpaceWeatherStatus> =
        apiClient.fetchSpaceWeather()

    override suspend fun fetchTsunami(): Result<TsunamiStatus> =
        apiClient.fetchTsunami()

    override suspend fun fetchPointWeather(
        lat: Double,
        lon: Double,
        units: UnitsPreference,
    ): Result<PointWeather> = apiClient.fetchPointWeather(lat, lon, units)

    override suspend fun fetchFlights(
        lat: Double,
        lon: Double,
        radiusNm: Int,
    ): FlightsFetchResult = apiClient.fetchFlights(lat, lon, radiusNm)
}
