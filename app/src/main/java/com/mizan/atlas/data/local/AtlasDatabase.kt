package com.mizan.atlas.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [LayerFeatureEntity::class, LayerMetaEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun atlasDao(): AtlasDao
}
