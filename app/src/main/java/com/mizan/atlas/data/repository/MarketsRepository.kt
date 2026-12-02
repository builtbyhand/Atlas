package com.mizan.atlas.data.repository

import com.mizan.atlas.data.model.MarketsSnapshot
import com.mizan.atlas.data.remote.AtlasApiClient
import com.mizan.atlas.data.remote.FetchMarketsResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

interface MarketsRepository {
    val snapshot: Flow<MarketsSnapshot?>
    suspend fun refresh(): RefreshResult
}

@Singleton
class DefaultMarketsRepository @Inject constructor(
    private val apiClient: AtlasApiClient,
) : MarketsRepository {

    private val _snapshot = MutableStateFlow<MarketsSnapshot?>(null)
    override val snapshot: Flow<MarketsSnapshot?> = _snapshot.asStateFlow()

    @Volatile
    private var lastEtag: String? = null

    override suspend fun refresh(): RefreshResult {
        return when (val result = apiClient.fetchMarkets(etag = lastEtag)) {
            is FetchMarketsResult.NotModified -> RefreshResult.Success
            is FetchMarketsResult.Updated -> {
                lastEtag = result.etag
                _snapshot.value = result.snapshot
                RefreshResult.Success
            }
            is FetchMarketsResult.Error -> RefreshResult.Failure(result.message)
        }
    }
}
