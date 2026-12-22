package top.deepcommunity.app.ui.chat

import org.junit.Assert.*
import org.junit.Test

class BotInfoCardDataTest {
    @Test fun weatherRetainsUnitsAndTimestamp() {
        val card = parseBotInfoCard("bot_weather", "上海天气\r\n24 ℃ · 阴\r\n体感：26 ℃\r\n更新：2026-12-22 17:00 · UAPI")!!
        assertEquals(BotInfoKind.Weather, card.kind)
        assertEquals("24 ℃ · 阴", card.value)
        assertEquals(listOf("体感：26 ℃"), card.details)
        assertEquals("2026-12-22 17:00", card.updatedAt)
    }

    @Test fun calendarAndHistoryRemainMultilinePlainText() {
        val calendar = parseBotInfoCard("bot_calendar", "放假倒计时\n还有 12 天\n下一节日：国庆节")!!
        assertEquals("还有 12 天", calendar.value)
        val history = parseBotInfoCard("bot_history", "历史上的今天\n9 月 19 日\n1990 年 • 事件一\n2001 年 • 事件二\n来源：资料库")!!
        assertEquals(2, history.details.size)
        assertEquals(3, INITIAL_BOT_DETAILS)
        assertNull(history.updatedAt)
        assertFalse(history.details.any { it.contains("资料库") })
    }

    @Test fun legacyAndMalformedCardsUseExistingFallback() {
        assertNull(parseBotInfoCard("text", "标题\n正文"))
        assertNull(parseBotInfoCard("bot_weather", null))
        assertNull(parseBotInfoCard("bot_calendar", "只有标题"))
        assertNull(parseBotInfoCard("bot_history", "x".repeat(4_097)))
    }

    @Test fun normalizesInvisibleControlCharacters() {
        assertEquals("12 ℃", parseBotInfoCard("bot_weather", "天气\n\n\u202e12 ℃")?.value)
    }
}
