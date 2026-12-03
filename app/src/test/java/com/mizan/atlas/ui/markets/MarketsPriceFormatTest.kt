package com.mizan.atlas.ui.markets

import com.mizan.atlas.data.model.MarketCategory
import com.mizan.atlas.data.model.MarketSeries
import org.junit.Assert.assertEquals
import org.junit.Test

class MarketsPriceFormatTest {

    @Test
    fun formatMarketPrice_uses4DecimalsForFx_2ForJpy_and2ForOtherCategories() {
        val eur = MarketSeries(
            symbol = "USD/EUR",
            name = "USD / Euro",
            category = MarketCategory.FX,
            price = 0.92115,
            changePercent = 0.1,
            updatedAt = "2026-12-03T00:00:00Z",
            points = listOf(0.91, 0.92115),
        )
        val jpy = eur.copy(symbol = "USD/JPY", name = "USD / Japanese Yen", price = 161.36)
        val sp500 = eur.copy(symbol = "SP500", name = "S&P 500", category = MarketCategory.INDEX, price = 7401.26)

        assertEquals("0.9212", formatMarketPrice(eur))
        assertEquals("161.36", formatMarketPrice(jpy))
        assertEquals("7401.26", formatMarketPrice(sp500))
    }
}
