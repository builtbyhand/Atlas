package com.mizan.atlas.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mizan.atlas.data.model.NewsItem

@Entity(
    tableName = "news_items",
    indices = [
        Index(value = ["publishedAtEpochMs"]),
        Index(value = ["region"]),
    ],
)
data class NewsEntity(
    @PrimaryKey val id: String,
    val title: String,
    val source: String,
    val region: String,
    val publishedAtEpochMs: Long,
    val publishedAtIso: String,
    val url: String,
    val imageUrl: String?,
    val summary: String?,
)

fun NewsEntity.toDomain(): NewsItem = NewsItem(
    id = id,
    title = title,
    source = source,
    region = region,
    publishedAtEpochMs = publishedAtEpochMs,
    publishedAtIso = publishedAtIso,
    url = url,
    imageUrl = imageUrl,
    summary = summary,
)

fun NewsItem.toEntity(): NewsEntity = NewsEntity(
    id = id,
    title = title,
    source = source,
    region = region,
    publishedAtEpochMs = publishedAtEpochMs,
    publishedAtIso = publishedAtIso,
    url = url,
    imageUrl = imageUrl,
    summary = summary,
)
