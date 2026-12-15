package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.data.model.CollectStickerRequest
import top.deepcommunity.app.data.model.StickerItemDto
import top.deepcommunity.app.data.model.StickerListResponse
import top.deepcommunity.app.data.model.commentImagePath
import top.deepcommunity.app.data.repository.*
import top.deepcommunity.app.ui.stickers.ShelfState
import top.deepcommunity.app.ui.stickers.stickerHeight

class PersonalStickerTest {
    private val original = "/uploads/stickers/fish.webp"
    private val sticker = StickerItemDto("fish", original, "/uploads/stickers/poster.webp", isAnimated = true)

    @Test fun multipartAndCollectionHitOnlyPersonalStickerEndpoints() = runBlocking {
        val calls = arrayListOf<Request>()
        val json = "application/json".toMediaType()
        val item = """{"id":"fish","url":"$original","thumb_url":"/uploads/stickers/thumb.webp","is_animated":true,"source":"upload"}"""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            calls += request
            val body = when (request.url.encodedPath) {
                "/api/stickers/mine" -> """{"items":[$item],"used":1,"limit":60}"""
                "/api/stickers/fish" -> """{"message":"已删除"}"""
                else -> item
            }
            Response.Builder().protocol(Protocol.HTTP_1_1).code(200).request(request)
                .message("fixture").body(body.toResponseBody(json)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://offline.invalid/").client(client)
            .addConverterFactory(Json.asConverterFactory(json)).build().create(PersonalStickerApi::class.java)
        val header = "Bearer fixture"
        val payload = "GIF89a-original-byte-sequence".toByteArray()
        assertEquals(60, api.mine(header).body()!!.limit)
        assertTrue(api.upload(header, stickerPart(payload, "image/gif")).body()!!.isAnimated)
        assertEquals(original, api.collect(header, CollectStickerRequest(
            ("https://deepcommunity.top" + original).commentImagePath()!!)).body()!!.url)
        assertEquals("已删除", api.remove(header, sticker.id).body()!!.message)
        assertTrue(calls.all { it.header("Authorization") == header })
        assertEquals(listOf("GET /api/stickers/mine", "POST /api/stickers/upload",
            "POST /api/stickers/collect", "DELETE /api/stickers/fish"),
            calls.map { it.method + " " + it.url.encodedPath })
        val multipart = Buffer().also { calls[1].body!!.writeTo(it) }.readUtf8()
        assertTrue(multipart.contains("name=\"file\"; filename=\"sticker.gif\""))
        assertTrue(multipart.contains("Content-Type: image/gif"))
        assertTrue(multipart.contains(payload.decodeToString()))
        assertEquals("""{"url":"$original"}""", Buffer().also { calls[2].body!!.writeTo(it) }.readUtf8())
    }

    @Test fun inputIsSizeBoundedWithoutTrustingThePhotoProvider() {
        assertEquals(MAX_STICKER_BYTES, readStickerBytes(ByteArray(MAX_STICKER_BYTES).inputStream()).size)
        val excess = ByteArray(MAX_STICKER_BYTES + 101).inputStream()
        assertThrows(InvalidSticker::class.java) { readStickerBytes(excess) }
        assertEquals(100, excess.available())
        assertThrows(InvalidSticker::class.java) { readStickerBytes(byteArrayOf().inputStream()) }
        assertThrows(InvalidSticker::class.java) { stickerPart(byteArrayOf(1), "text/html") }
        assertThrows(InvalidSticker::class.java) { stickerPart(byteArrayOf(), "image/gif") }
    }

    @Test fun serverQuotaAndIdsDriveAddAndRemoveWithoutDoubleCounting() {
        val empty = ShelfState(StickerListResponse(limit = 1))
        val filled = empty.added(sticker)
        assertTrue(filled.full)
        assertEquals(original, filled.catalog!!.items.single().url)
        assertEquals(1, filled.added(sticker).catalog!!.used)
        assertEquals(1, filled.removed("not-present").catalog!!.used)
        assertFalse(filled.removed(sticker.id).full)
        assertTrue(filled.removed(sticker.id).catalog!!.items.isEmpty())
        assertFalse(filled.copy(stale = true).canManage)
        assertFalse(filled.copy(pending = "正在处理").canManage)
        assertFalse(ShelfState().canManage)
    }

    @Test fun staleOrUnsafeSuccessNeedsRefreshAndNeverSubstitutesAForeignUrl() {
        val state = ShelfState(StickerListResponse(items = listOf(sticker), used = 1, limit = 60))
        val result = state.added(sticker.copy(id = "bad", url = "https://untrusted.invalid/other.gif"))
        assertEquals(state.catalog, result.catalog)
        assertTrue(result.stale)
        assertFalse(result.canManage)
        val safe = state.added(sticker.copy(id = "new", thumbUrl = "file:///other"))
        assertEquals(listOf("new", "fish"), safe.catalog!!.items.map { it.id })
        assertNull(safe.catalog!!.items.first().thumbUrl)
    }

    @Test fun regularPhoneFitsAtLeastFourStickerRowsAndEditorKeepsSpace() {
        for ((width, height) in listOf(360 to 760, 390 to 844, 412 to 915)) {
            val compact = stickerHeight(height.toFloat(), 274f, false)
            val expanded = stickerHeight(height.toFloat(), 274f, true)
            val span = ((width - 42 + 4) / (58 + 4))
            val row = (width - 42 + 4).toFloat() / span
            assertTrue(compact - 112 >= row * 4)
            assertTrue(expanded > compact)
            assertTrue(expanded + 274 <= height)
        }
        assertTrue(stickerHeight(350f, 274f, true) < 180f)
        assertTrue(stickerHeight(1000f, 140f, true) <= 620f)
    }
}
