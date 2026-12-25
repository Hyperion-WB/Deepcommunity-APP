package top.deepcommunity.app

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.*
import top.deepcommunity.app.ui.chat.parseChatRealtime
import top.deepcommunity.app.ui.chat.latestGroupPreview
import top.deepcommunity.app.ui.chat.timelineMediaUrl
import top.deepcommunity.app.ui.chat.galleryThumbnail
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
    @Test fun deliveredArtworkMentionsExactRequesterAndOriginalHasNoBrokenImage() {
        val origin="11111111-aaaa-4444-8888-111111111111"
        val result="22222222-bbbb-4444-8888-222222222222"
        val requester="33333333-cccc-4444-8888-333333333333"
        val completed="""{"status":"done","revision":5,"image_url":null,"result_message_id":"$result","text":"画作已发送到群聊最新消息。"}"""
        val card="""{"status":"done","revision":1,"image_url":"/uploads/qa/drawing.webp","result_of":"$origin","requester_name":"小甲","requester_id":"$requester"}"""
        val original=ChatContentParser.parse(completed,ARTIST_MESSAGE_TYPE)
        assertEquals("画作已发送到群聊最新消息。",original.pureText)
        assertTrue(original.imageUrls.isEmpty())
        assertEquals("[绘图完成]",artistPreview(completed))
        val parsed=ChatContentParser.parse(card,ARTIST_MESSAGE_TYPE)
        assertEquals("@小甲",parsed.pureText)
        assertEquals(listOf("https://deepcommunity.top/uploads/qa/drawing.webp"),parsed.imageUrls)
        assertFalse(parsed.drawStandaloneMedia)
        assertEquals("[图片]",artistPreview(card))
    }
    @Test fun firstPartyTimelineUsesSharedThumbButAnimationsKeepOriginal() {
        val original="https://deepcommunity.top/uploads/qa/drawing.webp"
        assertEquals(galleryThumbnail("/uploads/qa/drawing.webp"),timelineMediaUrl(original))
        assertEquals("https://deepcommunity.top/uploads/qa/a.gif",timelineMediaUrl("https://deepcommunity.top/uploads/qa/a.gif"))
        assertEquals("https://deepcommunity.top/uploads/stickers/a.webp",timelineMediaUrl("https://deepcommunity.top/uploads/stickers/a.webp"))
        assertEquals(original,timelineMediaUrl(original,true))
        assertEquals("https://evil.invalid/uploads/qa/drawing.webp",timelineMediaUrl("https://evil.invalid/uploads/qa/drawing.webp"))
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
