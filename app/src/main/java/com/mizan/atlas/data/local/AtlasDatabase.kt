package com.mizan.atlas.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LayerFeatureEntity::class,
        LayerMetaEntity::class,
        NewsEntity::class,
        AlertHistoryEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun atlasDao(): AtlasDao
    abstract fun alertHistoryDao(): AlertHistoryDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `alert_history` (
                        `id` TEXT NOT NULL,
                        `layer` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `severity` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `triggeredAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_alert_history_triggeredAtEpochMs` " +
                        "ON `alert_history` (`triggeredAtEpochMs`)",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `layer_features` ADD COLUMN `datasetVersion` TEXT")
            }
        }
    }
}
