package com.mizan.atlas.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AtlasDao {
    @Query("SELECT * FROM layer_features WHERE layer = :layer ORDER BY timeEpochMs DESC")
    fun observeFeatures(layer: String): Flow<List<LayerFeatureEntity>>

    @Query("SELECT * FROM layer_meta WHERE layer = :layer LIMIT 1")
    fun observeLayerMeta(layer: String): Flow<LayerMetaEntity?>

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
}
