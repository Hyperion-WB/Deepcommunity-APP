package top.deepcommunity.app

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.*
import top.deepcommunity.app.ui.chat.parseChatRealtime
import top.deepcommunity.app.ui.chat.latestGroupPreview
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.model.ArtistProfileDto
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class ArtistNativeChatTest {
    private val done = """{"status":"done","revision":4,"image_url":"/uploads/qa/drawing.webp","expires_at":"2099-01-01T00:00:00Z"}"""
    @Test fun completedDrawUsesExistingImageParser() {
        val parsed=ChatContentParser.parse(done,ARTIST_MESSAGE_TYPE)
        assertEquals(listOf("https://deepcommunity.top/uploads/qa/drawing.webp"),parsed.imageUrls)
        assertTrue(parsed.drawStandaloneMedia)
        assertEquals("",parsed.pureText)
        assertEquals("[图片]",artistPreview(done))
        assertEquals("[图片]",ChatContentParser.formatReplySnippet(done,isGroup=true))
    }
    @Test fun malformedOrExternalArtworkNeverLeaksRawContent() {
        for (url in listOf("https://evil.invalid/uploads/x.webp","//evil.invalid/uploads/x.png","/uploads/../private/x.webp","/uploads/x.html")) {
            assertNull(safeArtistImage(url))
            val parsed=ChatContentParser.parse(done.replace("/uploads/qa/drawing.webp",url),ARTIST_MESSAGE_TYPE)
            assertTrue(parsed.imageUrls.isEmpty())
            assertFalse(parsed.pureText.contains(url))
        }
        assertFalse(ChatContentParser.parse("{bad JSON",ARTIST_MESSAGE_TYPE).pureText.startsWith("{"))
    }
    @Test fun revisionsAreMonotonicAndStatusEventsAreScoped() {
        val queued="""{"status":"queued","revision":1}"""
        assertEquals(done,newerArtistContent(queued,done))
        assertNull(newerArtistContent(done,queued))
        val wire=JsonObject(mapOf("type" to JsonPrimitive("artist_job_update"),"room_id" to JsonPrimitive("room-A"),
            "msg_id" to JsonPrimitive("message-A"),"msg_type" to JsonPrimitive("bot_artist"),"content" to JsonPrimitive(done))).toString()
        val decoded=parseChatRealtime(wire)!!
        assertTrue(decoded.group)
        assertEquals("room-A",decoded.conversation)
        assertEquals("message-A",decoded.artistUpdate?.id)
        assertEquals(done,decoded.artistUpdate?.content)
        assertNull(parseChatRealtime(wire.replace("bot_artist","text")))
    }
    @Test fun ordinaryGroupPreviewAndNames() {
        val row=ChatMessageDto(id="m",roomId="r",senderId="a",content=done,msgType=ARTIST_MESSAGE_TYPE,createdAt="2026-12-24T12:00:00Z")
        assertEquals("[图片]",latestGroupPreview(GroupRoomDto("r","test",lastMessage=row)))
        assertEquals("[绘图中]",artistPreview("""{"status":"queued","revision":2}"""))
        assertTrue(parseArtistMessage("""{"status":"running","revision":2,"expires_at":"2020-01-01T00:00:00Z"}""", Instant.parse("2026-12-24T00:00:00Z"))!!.expired)
        assertEquals("大狗叫",botMentionHandle(ARTIST_USERNAME,"大狗叫",true,emptyList()))
        assertEquals("D小妹",botMentionHandle(COMPANION_USERNAME,"D小妹",true,emptyList()))
        assertEquals(ARTIST_USERNAME,botMentionHandle(ARTIST_USERNAME,"大狗叫",true,listOf("大狗叫")))
        assertEquals("@大狗叫 你好 @D小妹",displayConfiguredBotMentions("@ai_artist_fdd705fd 你好 @ai_companion","大狗叫","D小妹"))
        assertFalse(Json.decodeFromString<ArtistProfileDto>("""{"enabled":false}""").enabled)
    }
}
