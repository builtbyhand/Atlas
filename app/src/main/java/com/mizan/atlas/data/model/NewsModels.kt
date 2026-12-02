package com.mizan.atlas.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

enum class NewsRegion(val code: String) {
    GLOBAL("global"),
    EUROPE("europe"),
    MENA("mena"),
    AFRICA("africa"),
    ASIA("asia"),
    OCEANIA("oceania"),
    LATAM("latam"),
    NORTH_AMERICA("north_america"),
    ;

    companion object {
        fun fromCode(code: String?): NewsRegion =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: GLOBAL
    }
}

data class NewsItem(
    val id: String,
    val title: String,
    val source: String,
    val region: String,
    val publishedAtEpochMs: Long,
    val publishedAtIso: String,
    val url: String,
    val imageUrl: String? = null,
    val summary: String? = null,
)

data class NewsPage(
    val items: List<NewsItem>,
    val nextCursor: String? = null,
)

@Serializable
data class NewsItemDto(
    val id: String,
    val title: String,
    val source: String,
    val region: String,
    val publishedAt: String,
    val url: String,
    val imageUrl: String? = null,
    val summary: String? = null,
)

@Serializable
data class NewsResponseDto(
    val items: List<NewsItemDto> = emptyList(),
    val nextCursor: String? = null,
)

object NewsParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseNewsResponse(jsonText: String): NewsPage {
        val dto = json.decodeFromString<NewsResponseDto>(jsonText)
        val items = dto.items.mapNotNull { item ->
            val title = item.title.trim()
            val url = item.url.trim()
            if (title.isEmpty() || url.isEmpty()) {
                null
            } else {
                NewsItem(
                    id = item.id,
                    title = title,
                    source = item.source.trim().ifEmpty { "Atlas" },
                    region = item.region.trim().lowercase().ifEmpty { NewsRegion.GLOBAL.code },
                    publishedAtEpochMs = parseEpochMs(item.publishedAt),
                    publishedAtIso = item.publishedAt,
                    url = url,
                    imageUrl = item.imageUrl?.trim()?.takeIf { it.isNotEmpty() },
                    summary = item.summary?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
        }
        return NewsPage(
            items = items,
            nextCursor = dto.nextCursor?.takeIf { it.isNotBlank() },
        )
    }

    private fun parseEpochMs(iso: String): Long =
        runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)
}
