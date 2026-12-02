package com.mizan.atlas.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "alert_history",
    indices = [Index(value = ["triggeredAtEpochMs"])],
)
data class AlertHistoryEntity(
    @PrimaryKey val id: String,
    val layer: String,
    val title: String,
    val severity: Int,
    val source: String,
    val triggeredAtEpochMs: Long,
)
