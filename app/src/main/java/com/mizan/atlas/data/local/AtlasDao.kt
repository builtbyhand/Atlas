package com.mizan.atlas.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AtlasDao {
    @Query("SELECT * FROM layer_features WHERE layer IN (:layers) ORDER BY timeEpochMs DESC")
    fun observeFeaturesForLayers(layers: List<String>): Flow<List<LayerFeatureEntity>>

    @Query("SELECT * FROM layer_meta")
    fun observeAllLayerMeta(): Flow<List<LayerMetaEntity>>

    @Query("SELECT * FROM layer_meta WHERE layer = :layer LIMIT 1")
    suspend fun getLayerMeta(layer: String): LayerMetaEntity?

    @Query("DELETE FROM layer_features WHERE layer = :layer")
    suspend fun deleteLayerFeatures(layer: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeatures(features: List<LayerFeatureEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLayerMeta(meta: LayerMetaEntity)

    @Transaction
    suspend fun replaceLayerSnapshot(
        layer: String,
        features: List<LayerFeatureEntity>,
        meta: LayerMetaEntity,
    ) {
        deleteLayerFeatures(layer)
        insertFeatures(features)
        upsertLayerMeta(meta)
    }

    @Query("SELECT * FROM news_items ORDER BY publishedAtEpochMs DESC")
    fun observeAllNews(): Flow<List<NewsEntity>>

    @Query("SELECT * FROM news_items WHERE region = :region ORDER BY publishedAtEpochMs DESC")
    fun observeNewsByRegion(region: String): Flow<List<NewsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNews(items: List<NewsEntity>)

    @Query("DELETE FROM news_items")
    suspend fun clearNews()

    @Query("DELETE FROM news_items WHERE region = :region")
    suspend fun deleteNewsByRegion(region: String)

    @Transaction
    suspend fun replaceNews(region: String?, items: List<NewsEntity>) {
        if (region.isNullOrBlank() || region == "global") {
            clearNews()
        } else {
            deleteNewsByRegion(region)
        }
        upsertNews(items)
    }
}
