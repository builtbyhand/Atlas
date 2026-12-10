package com.mizan.atlas.data.repository

import com.mizan.atlas.data.local.AtlasDao
import com.mizan.atlas.data.local.LayerFeatureEntity
import com.mizan.atlas.data.local.LayerMetaEntity
import com.mizan.atlas.data.local.NewsEntity
import com.mizan.atlas.data.remote.AtlasApiClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLayerRepositoryTest {

    @Test
    fun refreshLayer200StoresFeaturesAnd304PreservesThem() = runTest {
        val sampleGeoJson = """
            {
              "type": "FeatureCollection",
              "maxFeatures": 5000,
              "truncated": false,
              "features": [
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [121.4, 0.2, 10.0] },
                  "properties": {
                    "id": "usgs:1",
                    "layer": "earthquakes",
                    "title": "M 4.8 - Test",
                    "severity": 2,
                    "time": "2026-12-01T12:00:00Z",
                    "source": "USGS"
                  }
                }
              ]
            }
        """.trimIndent()

        var callCount = 0
        val engine = MockEngine { request ->
            callCount++
            if (callCount == 1) {
                respond(
                    content = sampleGeoJson,
                    status = HttpStatusCode.OK,
                    headers = headersOf(
                        HttpHeaders.ContentType to listOf("application/geo+json"),
                        HttpHeaders.ETag to listOf("W/\"eq-1\""),
                    ),
                )
            } else {
                assertEquals("W/\"eq-1\"", request.headers[HttpHeaders.IfNoneMatch])
                respond(content = "", status = HttpStatusCode.NotModified)
            }
        }

        val dao = FakeAtlasDao()
        var widgetUpdates = 0
        val repo = DefaultLayerRepository(dao, AtlasApiClient(HttpClient(engine))) {
            widgetUpdates++
        }

        val r1 = repo.refreshLayer("earthquakes")
        assertTrue(r1 is RefreshResult.Success)
        assertEquals(1, repo.observeFeatures(setOf("earthquakes")).first().size)
        assertEquals("W/\"eq-1\"", dao.getLayerMeta("earthquakes")?.etag)
        assertEquals(1, widgetUpdates)

        val r2 = repo.refreshLayer("earthquakes")
        assertTrue(r2 is RefreshResult.Success)
        assertEquals(1, repo.observeFeatures(setOf("earthquakes")).first().size)
        assertEquals(2, widgetUpdates)
    }

    @Test
    fun refreshErrorPreservesCachedFeaturesAndEmptySetEmitsEmpty() = runTest {
        val engine = MockEngine {
            respond(content = "Server error", status = HttpStatusCode.InternalServerError)
        }
        val dao = FakeAtlasDao()
        val repo = DefaultLayerRepository(dao, AtlasApiClient(HttpClient(engine)))

        assertTrue(repo.observeFeatures(emptySet()).first().isEmpty())

        val res = repo.refreshLayer("disasters")
        assertTrue(res is RefreshResult.Failure)
        assertTrue((res as RefreshResult.Failure).message.contains("500"))
    }

    private class FakeAtlasDao : AtlasDao {
        private val features = MutableStateFlow<List<LayerFeatureEntity>>(emptyList())
        private val metas = MutableStateFlow<Map<String, LayerMetaEntity>>(emptyMap())

        override fun observeFeaturesForLayers(layers: List<String>): Flow<List<LayerFeatureEntity>> =
            features.map { list -> list.filter { it.layer in layers } }

        override fun observeAllLayerMeta(): Flow<List<LayerMetaEntity>> =
            metas.map { it.values.toList() }

        override suspend fun getLayerMeta(layer: String): LayerMetaEntity? = metas.value[layer]

        override suspend fun deleteLayerFeatures(layer: String) {
            features.value = features.value.filterNot { it.layer == layer }
        }

        override suspend fun insertFeatures(features: List<LayerFeatureEntity>) {
            val ids = features.map { it.id }.toSet()
            this.features.value = this.features.value.filterNot { it.id in ids } + features
        }

        override suspend fun upsertLayerMeta(meta: LayerMetaEntity) {
            metas.value = metas.value + (meta.layer to meta)
        }

        private val news = MutableStateFlow<List<NewsEntity>>(emptyList())

        override fun observeAllNews(): Flow<List<NewsEntity>> = news

        override fun observeNewsByRegion(region: String): Flow<List<NewsEntity>> =
            news.map { list -> list.filter { it.region == region } }

        override suspend fun upsertNews(items: List<NewsEntity>) {
            val ids = items.map { it.id }.toSet()
            news.value = news.value.filterNot { it.id in ids } + items
        }

        override suspend fun clearNews() {
            news.value = emptyList()
        }

        override suspend fun deleteNewsByRegion(region: String) {
            news.value = news.value.filterNot { it.region == region }
        }
    }
}
