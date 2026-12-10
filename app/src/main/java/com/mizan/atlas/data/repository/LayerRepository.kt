package com.mizan.atlas.data.repository

import com.mizan.atlas.data.local.AtlasDao
import com.mizan.atlas.data.local.LayerFeatureEntity
import com.mizan.atlas.data.local.LayerMetaEntity
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.remote.AtlasApiClient
import com.mizan.atlas.data.remote.FetchLayerResult
import com.mizan.atlas.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class LayerMetaSnapshot(
    val layer: String,
    val updatedAtEpochMs: Long,
    val count: Int,
)

sealed interface RefreshResult {
    data object Success : RefreshResult
    data class Failure(val message: String) : RefreshResult
}

interface LayerRepository {
    fun observeFeatures(layers: Set<String>): Flow<List<MapFeature>>
    fun observeAllLayerMeta(): Flow<Map<String, LayerMetaSnapshot>>
    suspend fun refreshLayer(layer: String, bbox: String? = null, force: Boolean = false): RefreshResult
}

@Singleton
class DefaultLayerRepository @Inject constructor(
    private val dao: AtlasDao,
    private val apiClient: AtlasApiClient,
    private val widgetUpdater: WidgetUpdater,
) : LayerRepository {

    constructor(dao: AtlasDao, apiClient: AtlasApiClient) : this(dao, apiClient, WidgetUpdater {})

    override fun observeFeatures(layers: Set<String>): Flow<List<MapFeature>> =
        if (layers.isEmpty()) {
            flowOf(emptyList())
        } else {
            dao.observeFeaturesForLayers(layers.toList()).map { entities ->
                entities.map { it.toDomain() }
            }
        }

    override fun observeAllLayerMeta(): Flow<Map<String, LayerMetaSnapshot>> =
        dao.observeAllLayerMeta().map { list ->
            list.associate { entity ->
                entity.layer to LayerMetaSnapshot(
                    layer = entity.layer,
                    updatedAtEpochMs = entity.updatedAtEpochMs,
                    count = entity.count,
                )
            }
        }

    override suspend fun refreshLayer(layer: String, bbox: String?, force: Boolean): RefreshResult =
        withContext(Dispatchers.IO) {
            val currentMeta = dao.getLayerMeta(layer)
            val etag = if (force) null else currentMeta?.etag
            when (val result = apiClient.fetchLayer(layer = layer, etag = etag, bbox = bbox)) {
                is FetchLayerResult.Updated -> {
                    val now = System.currentTimeMillis()
                    val entities = result.features.map(LayerFeatureEntity::fromDomain)
                    dao.replaceLayerSnapshot(
                        layer = layer,
                        features = entities,
                        meta = LayerMetaEntity(
                            layer = layer,
                            updatedAtEpochMs = now,
                            etag = result.etag,
                            count = entities.size,
                        ),
                    )
                    runCatching { widgetUpdater.updateAll() }
                    RefreshResult.Success
                }
                is FetchLayerResult.NotModified -> {
                    if (currentMeta != null) {
                        dao.upsertLayerMeta(
                            currentMeta.copy(updatedAtEpochMs = System.currentTimeMillis()),
                        )
                    }
                    runCatching { widgetUpdater.updateAll() }
                    RefreshResult.Success
                }
                is FetchLayerResult.Error -> RefreshResult.Failure(result.message)
            }
        }
}
