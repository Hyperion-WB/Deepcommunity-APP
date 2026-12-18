package top.deepcommunity.app.ui.chat

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatBubbleThemeTest {
    @Test fun receivedNeutralBubblesKeepTheirReadableBlueAcrossThemes() {
        assertEquals(Color(0xFF1D5285), chatMentionInk(Color(0xFFF7F7F7), Color.Black))
        assertEquals(Color(0xFFADD4FF), chatMentionInk(Color(0xFF232323), Color.White))
        assertEquals(Color(0xFFADD4FF), chatMentionInk(Color(0xFF070707), Color.White))
    }

    @Test fun brightCitrusAndMidtoneOutgoingBubblesDoNotUseUnreadableMentions() {
        assertEquals(Color(0xFF1D5285), chatMentionInk(Color(0xFFB4D400), Color.Black))
        assertEquals(Color.Black, chatMentionInk(Color(0xFF777777), Color.Black))
    }
}
