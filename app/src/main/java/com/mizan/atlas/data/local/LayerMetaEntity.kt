package com.mizan.atlas.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "layer_meta")
data class LayerMetaEntity(
    @PrimaryKey val layer: String,
    val updatedAtEpochMs: Long,
    val etag: String?,
    val count: Int,
)
