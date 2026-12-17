package top.deepcommunity.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.data.model.FarmMarketPoint
import top.deepcommunity.app.data.model.FarmMarketQuote
import top.deepcommunity.app.data.model.marketTimeline

class FarmMarketTrendTest {
    @Test fun seriesKeepsServerPricesAndBeijingSlots() {
        val quote = Json { ignoreUnknownKeys = true }.decodeFromString<FarmMarketQuote>("""
            {"price":14,"series":[{"hour":0,"minute":0,"price":16},{"hour":0,"minute":20,"price":14}],
            "sellers":6,"seasonal":true,"floor":10,"ceiling":30,"side":"buy","season_bonus_percent":-5,
            "weather_percent":0,"quote_version":3010000,"next_at":1797438600}
        """.trimIndent())
        assertEquals("buy", quote.side)
        assertEquals(-5, quote.seasonPercent)
        assertEquals(1797438600L, quote.nextAt)
        assertEquals(listOf("00:00", "00:20"), quote.series.marketTimeline().map { it.timeText })
        assertEquals(listOf(16, 14), quote.series.marketTimeline().map { it.price })
    }

    @Test fun timelineRejectsInvalidTicksAndKeepsTheLastObservationPerSlot() {
        val input = listOf(
            FarmMarketPoint(22, 10, 101), FarmMarketPoint(4, 40, 87), FarmMarketPoint(22, 10, 99),
            FarmMarketPoint(24, 0, 95), FarmMarketPoint(8, -1, 95), FarmMarketPoint(23, 60, 95),
            FarmMarketPoint(1, 0, 0), FarmMarketPoint(-1, 0, 95),
        )
        assertEquals(listOf(FarmMarketPoint(4, 40, 87), FarmMarketPoint(22, 10, 99)), input.marketTimeline())
    }

    @Test fun optionalLegacyMinuteDefaultsToZeroWithoutSynthesizingHistory() {
        val legacy = Json.decodeFromString<FarmMarketQuote>("""{"price":25,"series":[{"hour":2,"price":25}]}""")
        val quoteOnly = Json.decodeFromString<FarmMarketQuote>("""{"price":25}""")
        assertEquals("02:00", legacy.series.marketTimeline().single().timeText)
        assertTrue(quoteOnly.series.marketTimeline().isEmpty())
    }
}
