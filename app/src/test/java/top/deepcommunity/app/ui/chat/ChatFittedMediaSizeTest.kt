package top.deepcommunity.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatFittedMediaSizeTest {
    @Test fun portraitAndLandscapeFitWithoutCrop() {
        assertEquals(ChatFittedMediaSize(90f, 180f), chatFittedMediaSize(160f, 180f, .5f))
        assertEquals(ChatFittedMediaSize(160f, 80f), chatFittedMediaSize(160f, 180f, 2f))
    }
    @Test fun unknownRatioKeepsPlaceholderSize() {
        val slot = ChatFittedMediaSize(160f, 180f)
        for (ratio in listOf(null, Float.NaN, Float.POSITIVE_INFINITY, 0f, -1f)) {
            assertEquals(slot, chatFittedMediaSize(160f, 180f, ratio))
        }
    }
}
