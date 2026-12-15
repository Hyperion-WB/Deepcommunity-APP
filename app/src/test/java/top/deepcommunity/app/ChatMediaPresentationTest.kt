package top.deepcommunity.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.common.ChatContentParser

class ChatMediaPresentationTest {
    @Test fun imagesAndStickersCanStandAloneEvenWhenTransportSendsText() {
        assertTrue(ChatContentParser.parse("/uploads/photo.webp", "image").drawStandaloneMedia)
        assertTrue(ChatContentParser.parse("https://deepcommunity.top/uploads/sticker.gif", "sticker").drawStandaloneMedia)
        assertTrue(ChatContentParser.parse("/uploads/one.webp\n/uploads/two.png", "text").drawStandaloneMedia)
    }

    @Test fun textCaptionsAndNonMediaCardsKeepTheirPresentation() {
        assertFalse(ChatContentParser.parse("这是说明 /uploads/photo.webp", "image").drawStandaloneMedia)
        assertFalse(ChatContentParser.parse("这是一句话").drawStandaloneMedia)
        assertFalse(ChatContentParser.parse("{\"points\": 2}", "dice").drawStandaloneMedia)
        assertFalse(ChatContentParser.parse("", "image").drawStandaloneMedia)
    }
}
