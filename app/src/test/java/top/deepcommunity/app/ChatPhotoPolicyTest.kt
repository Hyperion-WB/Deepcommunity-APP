package top.deepcommunity.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.ui.chat.chatPhotoConsumesComposer
import top.deepcommunity.app.ui.chat.chatPhotoMessage
import top.deepcommunity.app.ui.chat.photoCaptionLength
import top.deepcommunity.app.ui.chat.uploadChatPhotoPath

class ChatPhotoPolicyTest {
    @Test fun wireFormatSeparatesCaptionAndUsesExistingTextAttachmentContract() {
        val file = "/uploads/2026/12/123.webp"
        assertEquals(file, chatPhotoMessage(" ", file))
        assertEquals("今晚\n明天\n$file", chatPhotoMessage(" 今晚\n明天  ", file))
        val cdn = "https://cdn.example.org/bucket/uploads/2026/12/123.gif"
        assertEquals("说明\n$cdn", chatPhotoMessage("说明", cdn))
    }

    @Test fun onlyUnambiguousUploadImageReferencesMayBeQueued() {
        for (value in listOf(
            "", "file:///uploads/photo.webp", "content://x/uploads/photo.webp",
            "//example.org/uploads/photo.webp", "/uploads/../secret.png",
            "/uploads/photo.pdf", "/uploads/photo.webp\n伪造说明",
            "https://u@cdn.example.org/uploads/a.webp", "https://cdn.example.org/uploads/a.gif?fake",
            "https://cdn.example.org/uploads/a.webp#fragment"
        )) assertNull(value, uploadChatPhotoPath(value))
    }

    @Test fun actualArrangedMessageCountsUnicodeAndTheAssetReference() {
        val path = "/uploads/2026/12/a.webp"
        val max = 5_000 - path.length - 1
        assertEquals(max, photoCaptionLength("😺".repeat(max)))
        assertEquals("😺".repeat(max) + "\n" + path, chatPhotoMessage("😺".repeat(max), path))
        assertNull(chatPhotoMessage("😺".repeat(max + 1), path))
    }

    @Test fun adjustedPhotoCaptionDoesNotEraseTheDraftNeverIncludedInSentPhoto() {
        assertTrue(chatPhotoConsumesComposer(" 漂亮的树 ", "漂亮的树"))
        assertFalse(chatPhotoConsumesComposer("那是一幅画", "我还要回复这条草稿"))
        assertFalse(chatPhotoConsumesComposer("", "我还要回复这条草稿"))
    }
}
