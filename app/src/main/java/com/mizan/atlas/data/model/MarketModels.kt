package com.mizan.atlas.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class MarketCategory(val code: String) {
    ALL("all"),
    INDEX("index"),
    FX("fx"),
    COMMODITY("commodity"),
    MACRO("macro"),
    ;

    companion object {
        fun fromCode(code: String?): MarketCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ALL
    }
}

data class MarketSeries(
    val symbol: String,
    val name: String,
    val category: MarketCategory,
    val price: Double,
    val changePercent: Double,
    val updatedAt: String,
    val points: List<Double>,
)

data class MarketsSnapshot(
    val updatedAt: String,
    val series: List<MarketSeries>,
)

@Serializable
data class MarketSeriesDto(
    val symbol: String,
    val name: String,
    val category: String,
    val price: Double,
    val changePercent: Double,
    val updatedAt: String,
    val points: List<Double> = emptyList(),
)

@Serializable
data class MarketsResponseDto(
    val updatedAt: String = "",
    val series: List<MarketSeriesDto> = emptyList(),
)

object MarketsParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseMarketsResponse(jsonText: String): MarketsSnapshot {
        val dto = json.decodeFromString<MarketsResponseDto>(jsonText)
        val series = dto.series.mapNotNull { item ->
            val symbol = item.symbol.trim()
            if (symbol.isEmpty()) {
                null
            } else {
                MarketSeries(
                    symbol = symbol,
                    name = item.name.trim().ifEmpty { symbol },
                    category = MarketCategory.fromCode(item.category),
                    price = item.price,
                    changePercent = item.changePercent,
                    updatedAt = item.updatedAt,
                    points = item.points.filter { it.isFinite() },
                )
            }
        }
        return MarketsSnapshot(
            updatedAt = dto.updatedAt,
            series = series,
        )
    }
}
