package com.mizan.atlas.data.repository

import com.mizan.atlas.data.local.AtlasDao
import com.mizan.atlas.data.local.toDomain
import com.mizan.atlas.data.local.toEntity
import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.data.remote.AtlasApiClient
import com.mizan.atlas.data.remote.FetchNewsResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

sealed interface NewsRefreshResult {
    data class Success(val nextCursor: String?) : NewsRefreshResult
    data class Error(val message: String) : NewsRefreshResult
}

interface NewsRepository {
    fun observeNews(region: NewsRegion): Flow<List<NewsItem>>
    suspend fun refresh(region: NewsRegion, limit: Int = 30): NewsRefreshResult
    suspend fun loadMore(region: NewsRegion, cursor: String, limit: Int = 30): NewsRefreshResult
}

@Singleton
class DefaultNewsRepository @Inject constructor(
    private val dao: AtlasDao,
    private val apiClient: AtlasApiClient,
) : NewsRepository {

    private val etagsByRegion = ConcurrentHashMap<NewsRegion, String>()

    override fun observeNews(region: NewsRegion): Flow<List<NewsItem>> {
        val sourceFlow = if (region == NewsRegion.GLOBAL) {
            dao.observeAllNews()
        } else {
            dao.observeNewsByRegion(region.code)
        }
        return sourceFlow.map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun refresh(region: NewsRegion, limit: Int): NewsRefreshResult {
        val result = apiClient.fetchNews(
            region = region.code,
            limit = limit,
            cursor = null,
            etag = etagsByRegion[region],
        )
        return when (result) {
            is FetchNewsResult.NotModified -> NewsRefreshResult.Success(nextCursor = null)
            is FetchNewsResult.Updated -> {
                result.etag?.let { etagsByRegion[region] = it }
                dao.replaceNews(
                    region = region.code,
                    items = result.page.items.map { it.toEntity() },
                )
                NewsRefreshResult.Success(nextCursor = result.page.nextCursor)
            }
            is FetchNewsResult.Error -> NewsRefreshResult.Error(result.message)
        }
    }

    override suspend fun loadMore(
        region: NewsRegion,
        cursor: String,
        limit: Int,
    ): NewsRefreshResult {
        val result = apiClient.fetchNews(
            region = region.code,
            limit = limit,
            cursor = cursor,
            etag = null,
        )
        return when (result) {
            is FetchNewsResult.NotModified -> NewsRefreshResult.Success(nextCursor = null)
            is FetchNewsResult.Updated -> {
                dao.upsertNews(result.page.items.map { it.toEntity() })
                NewsRefreshResult.Success(nextCursor = result.page.nextCursor)
            }
            is FetchNewsResult.Error -> NewsRefreshResult.Error(result.message)
        }
    }
}
