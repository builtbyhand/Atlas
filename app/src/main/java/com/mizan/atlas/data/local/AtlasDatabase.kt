package com.mizan.atlas.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LayerFeatureEntity::class, LayerMetaEntity::class, NewsEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun atlasDao(): AtlasDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `news_items` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `region` TEXT NOT NULL,
                        `publishedAtEpochMs` INTEGER NOT NULL,
                        `publishedAtIso` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `imageUrl` TEXT,
                        `summary` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_news_items_publishedAtEpochMs` " +
                        "ON `news_items` (`publishedAtEpochMs`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_news_items_region` " +
                        "ON `news_items` (`region`)",
                )
            }
        }
    }
}
