package top.deepcommunity.app

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.CreateCommentRequest
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.data.model.commentImagePath
import top.deepcommunity.app.data.model.uploadedPhotoPath
import top.deepcommunity.app.data.model.validationError
import top.deepcommunity.app.data.repository.OfficialStickerCache
import java.util.concurrent.TimeUnit

class CommentStickerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val image = "/uploads/stickers/cat.webp"
    private val catalog = json.decodeFromString<OfficialStickerCatalog>("""{
        "can_manage":true, "series":[
          {"id":"empty","name":"empty","items":[]},
          {"id":"cats","name":"Cats","items":[
            {"id":"animated","url":"$image","thumb_url":"/uploads/stickers/thumb.webp","is_animated":true},
            {"id":"animated","url":"$image"},
            {"id":"bad","url":"https://other.invalid/upload.webp"},
            {"id":"static","url":"/uploads/stickers/static.webp","thumb_url":"file:///secret"}]}
        ]
    }""")

    @Test fun officialPickerLoadsOnceAndSendsOriginalNotThumbnail() = runBlocking {
        var clock = 0L
        var requests = 0
        val cache = OfficialStickerCache { clock }
        suspend fun read() = cache.load {
            requests++
            yield()
            Resource.Success(catalog)
        }
        val replies = List(8) { async { read() } }.awaitAll()
        val pack = (replies.first() as Resource.Success).data.series.single()
        assertEquals("cats", pack.id)
        assertEquals(2, pack.items.size)
        assertTrue(pack.items.first().isAnimated)
        assertEquals(Constants.BASE_URL + "uploads/stickers/thumb.webp", pack.items.first().finalThumbUrl)
        assertEquals(pack.items.last().finalUrl, pack.items.last().finalThumbUrl)
        val request = CreateCommentRequest("post", "", parentId = "reply", imageUrl = pack.items.first().url, imageKind = "sticker")
        assertNull(request.validationError())
        val body = json.parseToJsonElement(json.encodeToString(request)).jsonObject
        assertEquals("", body.getValue("content").jsonPrimitive.content)
        assertEquals(image, body.getValue("image_url").jsonPrimitive.content)
        assertEquals("sticker", body.getValue("image_kind").jsonPrimitive.content)
        assertEquals("reply", body.getValue("parent_id").jsonPrimitive.content)
        val dto = json.decodeFromString<CommentDto>("""{"id":"comment","post_id":"post","content":"","image_url":"$image","image_kind":"sticker"}""")
        assertEquals("sticker", dto.imageKind)
        assertEquals(image, dto.imageUrl)
        assertEquals(1, requests)
        clock += TimeUnit.MINUTES.toNanos(5)
        read()
        assertEquals(2, requests)
    }

    @Test fun retryAfterFailureButDoNotRepeatedlyLoadEmptyPacks() = runBlocking {
        val cache = OfficialStickerCache()
        assertTrue(cache.load { Resource.Error("offline") } is Resource.Error)
        val empty = cache.load { Resource.Success(OfficialStickerCatalog()) }
        assertEquals(Resource.Success(OfficialStickerCatalog()), empty)
        assertSame(empty, cache.load { error("empty is already loaded") })
    }

    @Test fun attachmentsCannotRedirectEscapeOrHideOversizedText() {
        val body = "❤️ 好\n原文"
        val draft = CreateCommentRequest("p", body, imageUrl = image, imageKind = "sticker")
        assertNull(draft.validationError())
        assertEquals(body, json.decodeFromString<CreateCommentRequest>(json.encodeToString(draft)).content)
        assertNull(draft.copy(content = "😀".repeat(2000)).validationError())
        assertNotNull(draft.copy(content = "😀".repeat(2001)).validationError())
        assertNotNull(CreateCommentRequest("p", " ").validationError())
        assertNotNull(draft.copy(imageKind = "html").validationError())
        listOf("//elsewhere.invalid/x.webp", "file:///uploads/x.webp", "/uploads/../private/x.webp",
            "/uploads/%2e%2e/x.webp", "/uploads/stickers/x.webp?y=1", "/uploads/<script>.png",
            "https://deepcommunity.top.example.net/uploads/x.webp", "/uploads/" + "a".repeat(500) + ".webp"
        ).forEach {
            assertNull(it, it.commentImagePath())
            assertNotNull(it, draft.copy(imageUrl = it).validationError())
        }
        assertEquals(image, ("https://deepcommunity.top" + image).commentImagePath())
        val photo = "/uploads/2026/12/snow.jpg"
        assertEquals(photo, ("https://cdn.example.invalid" + photo).uploadedPhotoPath())
        assertNull(draft.copy(imageUrl = photo, imageKind = "photo").validationError())
    }
}
