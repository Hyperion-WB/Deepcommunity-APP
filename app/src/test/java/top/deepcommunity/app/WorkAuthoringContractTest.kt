package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.api.PostApi
import top.deepcommunity.app.data.model.AuthorSerialDto
import top.deepcommunity.app.data.model.BookWritingDraft
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.model.SerialStatusUpdate
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.WorkAuthoringApi
import top.deepcommunity.app.ui.post.CreatePostUiState
import top.deepcommunity.app.ui.post.ShareImportPlan

class WorkAuthoringContractTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = true }
    private val contentType = "application/json".toMediaType()
    private val key = "fad30ef1-ae11-46d7-9811-ef04abd11fb2"
    private val serial = AuthorSerialDto("serial", "自己的故事", nextChapter = 12)

    private fun client(answer: (Request) -> String): Retrofit {
        val http = OkHttpClient.Builder().addInterceptor { call ->
            val request = call.request()
            Response.Builder().request(request).code(200).message("OK")
                .protocol(Protocol.HTTP_1_1).body(answer(request).toResponseBody(contentType)).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://example.invalid/").client(http)
            .addConverterFactory(json.asConverterFactory(contentType)).build()
    }

    private fun Request.payload() =
        json.parseToJsonElement(Buffer().also { body!!.writeTo(it) }.readUtf8()).jsonObject

    private fun editor(work: BookWritingDraft?) = CreatePostUiState(
        title = "故事", content = "第一行\n\n**第二行**", categoryId = 3, shareCategoryId = 8, bookDraft = work
    )

    @Test fun workDraftPublishesViaCreateWithStableDedupAndSourceConsent() = runBlocking {
        val calls = mutableListOf<String>()
        val work = BookWritingDraft("long", title = "  星河 ", sourceType = "repost", sourceNote = " 作者授权 ",
            sourceAck = true, requestId = key, coverImage = "/uploads/fake.webp")
        val repo = PostRepository(client { request ->
            calls.add(request.method + " " + request.url.encodedPath)
            val payload = request.payload()
            assertEquals("8", payload.getValue("category_id").jsonPrimitive.content)
            val book = payload.getValue("book").jsonObject
            assertEquals(key, book.getValue("request_id").jsonPrimitive.content)
            assertEquals("星河", book.getValue("title").jsonPrimitive.content)
            assertEquals("/uploads/fake.webp", book.getValue("cover_image").jsonPrimitive.content)
            if (request.url.encodedPath.endsWith("/save")) {
                assertFalse("source_ack" in payload)
                """{"draft_id":"draft","message":"ok"}"""
            } else {
                assertEquals("draft", payload.getValue("draft_id").jsonPrimitive.content)
                assertEquals("repost", payload.getValue("source_type").jsonPrimitive.content)
                assertEquals("作者授权", payload.getValue("source_note").jsonPrimitive.content)
                assertEquals("true", payload.getValue("source_ack").jsonPrimitive.content)
                """{"id":"published","title":"故事","created_at":"today"}"""
            }
        }.create(PostApi::class.java), json)
        val state = editor(work)
        assertNull(state.validationError(false))
        assertNull(state.validationError(true))
        val draft = (repo.saveDraft(state.draftRequest()).last() as Resource.Success).data.draftId
        val publishState = state.copy(currentDraftId = draft)
        repeat(2) {
            assertTrue(repo.createPost(publishState.publishRequest(), draft).last() is Resource.Success)
        }
        assertEquals(listOf("POST /api/posts/draft/save", "POST /api/posts", "POST /api/posts"), calls)
    }

    @Test fun ordinaryDraftKeepsPutAndOmitsAllWorkFields() = runBlocking {
        val state = editor(null).copy(currentDraftId = "ordinary")
        val repo = PostRepository(client { request ->
            assertEquals("PUT", request.method)
            assertEquals("/api/posts/ordinary", request.url.encodedPath)
            val payload = request.payload()
            assertEquals("3", payload.getValue("category_id").jsonPrimitive.content)
            assertTrue(setOf("book", "source_type", "source_note", "source_ack", "draft_id").none { it in payload })
            """{"id":"ordinary","title":"故事","created_at":"today"}"""
        }.create(PostApi::class.java), json)
        assertTrue(repo.createPost(state.publishRequest(), "ordinary").last() is Resource.Success)
    }

    @Test fun onlyVerifiedActiveSerialCanPublishAndCoverNeverChangesOnAppend() {
        val work = BookWritingDraft("chapter", bookId = serial.id, title = "残留", description = "残留",
            coverImage = "/uploads/not-for-append.webp", sourceType = "original", sourceAck = true)
        val start = editor(work)
        assertNotNull(start.validationError(true))
        val live = start.copy(serialsLoaded = true, authorSerials = listOf(serial))
        assertNull(live.validationError(true))
        assertEquals(serial.id, live.publishRequest().book!!.bookId)
        assertNull(live.publishRequest().book!!.coverImage)
        assertEquals("", live.publishRequest().book!!.title)
        assertNotNull(live.copy(authorSerials = listOf(serial.copy(completed = true))).validationError(true))
        assertNotNull(live.copy(authorSerials = listOf(serial.copy(id = "another"))).validationError(true))
        assertNotNull(live.copy(serialsError = "offline").validationError(true))
    }

    @Test fun restoreBookCloudDraftAndKeepSourceConsentAndGeneralDraftRules() {
        val draft = json.decodeFromString<DraftItemDto>("""{
          "id":"$key", "title":"章节", "content_md":"正文", "category_id":8,
          "book":{"kind":"long","title":"书名","source_type":"repost","source_note":"短","source_ack":false},
          "poll_draft":{"enabled":false}
        }""")
        val state = editor(null).restore(draft)
        assertEquals(key, state.bookDraft!!.requestId)
        assertNull(state.validationError(false))
        assertNotNull(state.validationError(true))
        assertEquals(ShareImportPlan.WAIT, state.sharedTextPlan("外部分享"))
        val confirm = state.copy(bookDraft = state.bookDraft.copy(sourceNote = "已授权", sourceAck = true))
        assertNull(confirm.validationError(true))
        assertEquals("书名", confirm.draftRequest().book!!.title)
        assertNotNull(confirm.copy(shareCategoryId = null).validationError(false))
        assertNull(confirm.restore(DraftItemDto("general")).bookDraft)
    }

    @Test fun ownershipSelectorAndFinishResumeUseExistingWireMethods() = runBlocking {
        val calls = mutableListOf<String>()
        val api = client { request ->
            calls.add(request.method + " " + request.url.encodedPath)
            if (request.method == "GET") {
                """[{"id":"serial","title":"自己的故事","next_chapter":12,"completed":false}]"""
            } else {
                val fields = request.payload()
                assertEquals(setOf("completed"), fields.keys)
                assertEquals((calls.size == 2).toString(), fields.getValue("completed").jsonPrimitive.content)
                """{"ok":true}"""
            }
        }.create(WorkAuthoringApi::class.java)
        assertEquals(serial, api.mySerials().body()?.single())
        assertTrue(api.setCompleted(serial.id, SerialStatusUpdate(true)).body()!!.ok)
        assertTrue(api.setCompleted(serial.id, SerialStatusUpdate(false)).body()!!.ok)
        assertEquals(listOf("GET /api/books/mine", "PATCH /api/books/serial", "PATCH /api/books/serial"), calls)
    }
}
