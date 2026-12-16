package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTimelineMediaTest {
    @Test fun frameSelectedBeforeImageHasIntrinsicSize() {
        assertEquals(ChatMediaFrame.Photo, chatMediaFrame("/uploads/chat/portrait.webp", "text", true, 1))
        assertEquals(ChatMediaFrame.InlinePhoto, chatMediaFrame("/uploads/chat/portrait.webp", "text", false, 1))
        assertEquals(ChatMediaFrame.Photo, chatMediaFrame("/uploads/chat/landscape.jpg", "image", true, 2))
    }

    @Test fun queuedAndConfirmedStandaloneStickerReuseSameFrame() {
        val sticker = "/uploads/stickers/happy.webp"
        assertEquals(ChatMediaFrame.Sticker, chatMediaFrame(sticker, "text", true, 1))
        assertEquals(chatMediaFrame(sticker, "text", true, 1), chatMediaFrame(sticker, "sticker", true, 1))
        assertEquals(ChatMediaFrame.InlinePhoto, chatMediaFrame(sticker, "sticker", false, 1))
        assertEquals(ChatMediaFrame.Photo,
            chatMediaFrame("https://example.org/uploads/stickers/x.webp", "text", true, 1))
    }
}
