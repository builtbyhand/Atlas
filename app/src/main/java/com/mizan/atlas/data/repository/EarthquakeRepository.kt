package com.mizan.atlas.data.repository

import com.mizan.atlas.data.local.AtlasDao
import com.mizan.atlas.data.local.LayerFeatureEntity
import com.mizan.atlas.data.local.LayerMetaEntity
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.remote.AtlasApiClient
import com.mizan.atlas.data.remote.FetchLayerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class LayerSnapshot(
    val features: List<MapFeature>,
    val updatedAtEpochMs: Long?,
)

sealed interface RefreshResult {
    data object Success : RefreshResult
    data class Failure(val message: String) : RefreshResult
}

interface EarthquakeRepository {
    fun observeEarthquakes(): Flow<List<MapFeature>>
    fun observeUpdatedAtEpochMs(): Flow<Long?>
    suspend fun refresh(bbox: String? = null, force: Boolean = false): RefreshResult
}

@Singleton
class DefaultEarthquakeRepository @Inject constructor(
    private val dao: AtlasDao,
    private val apiClient: AtlasApiClient,
) : EarthquakeRepository {

    override fun observeEarthquakes(): Flow<List<MapFeature>> =
        dao.observeFeatures(LAYER_ID).map { entities ->
            entities.map { it.toDomain() }
        }

    override fun observeUpdatedAtEpochMs(): Flow<Long?> =
        dao.observeLayerMeta(LAYER_ID).map { it?.updatedAtEpochMs }

    override suspend fun refresh(bbox: String?, force: Boolean): RefreshResult =
        withContext(Dispatchers.IO) {
            val currentMeta = dao.getLayerMeta(LAYER_ID)
            val etag = if (force) null else currentMeta?.etag
            when (val result = apiClient.fetchLayer(layer = LAYER_ID, etag = etag, bbox = bbox)) {
                is FetchLayerResult.Updated -> {
                    val now = System.currentTimeMillis()
                    val entities = result.features.map(LayerFeatureEntity::fromDomain)
                    dao.replaceLayerSnapshot(
                        layer = LAYER_ID,
                        features = entities,
                        meta = LayerMetaEntity(
                            layer = LAYER_ID,
                            updatedAtEpochMs = now,
                            etag = result.etag,
                            count = entities.size,
                        ),
                    )
                    RefreshResult.Success
                }
                is FetchLayerResult.NotModified -> {
                    if (currentMeta != null) {
                        dao.upsertLayerMeta(
                            currentMeta.copy(updatedAtEpochMs = System.currentTimeMillis()),
                        )
                    }
                    RefreshResult.Success
                }
                is FetchLayerResult.Error -> RefreshResult.Failure(result.message)
            }
        }

    private companion object {
        const val LAYER_ID = "earthquakes"
    }
}
