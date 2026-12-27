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
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.ui.post.CreatePostUiState

/** Run the real Retrofit declarations and repository against an in-memory HTTP interceptor. */
class PostFlowContractTest {
    @Test fun restoresShortMultipleChoiceDraftWithoutLosingText() {
        for (options in listOf(emptyList(), listOf("保留"), listOf("A", "B"), List(8) { it.toString() })) {
            val poll = top.deepcommunity.app.data.model.PollDraft(
                enabled = true, isMultiple = true, options = options, maxChoices = 9
            )
            val state = CreatePostUiState().restore(DraftItemDto("short", pollDraft = poll))
            assertEquals(options, state.pollOptions.take(options.size))
            assertEquals(maxOf(2, options.size), state.pollOptions.size)
            assertEquals(state.pollOptions.size, state.pollMaxChoices)
            assertEquals(state.pollOptions, state.draftRequest().pollDraft.options)
        }
    }

    @Test fun repeatedLikesQueueOnlyTheFinalChangeAndNeverReplayUnknownWrites() {
        val likes = top.deepcommunity.app.ui.post.PostLikeQueue()
        assertTrue(likes.start("a"))
        assertFalse(likes.start("a"))
        assertTrue(likes.start("b"))
        assertTrue(likes.finish("a", true))
        assertTrue(likes.start("a"))
        assertFalse(likes.start("a"))
        assertFalse(likes.start("a"))
        assertFalse(likes.finish("a", true))
        assertFalse(likes.start("b"))
        assertFalse(likes.finish("b", false))
        assertTrue(likes.start("b"))
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val contentType = "application/json".toMediaType()

    private fun repository(answer: (Request) -> String): PostRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            Response.Builder().request(request).code(200).message("OK").protocol(Protocol.HTTP_1_1)
                .header("X-Comments-Has-More", "1").header("X-Comments-Total", "51")
                .header("X-Total-Count", "40")
                .body(answer(request).toResponseBody(contentType)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(contentType)).build().create(PostApi::class.java)
        return PostRepository(api, json)
    }

    private fun Request.payload() = json.parseToJsonElement(Buffer().also { body!!.writeTo(it) }.readUtf8()).jsonObject
    private fun <T> Resource<T>.success(): T = (this as Resource.Success<T>).data

    @Test fun draftRestoresAllFieldsAndPublishesWithOneInlinePoll() = runBlocking {
        val draft = json.decodeFromString<DraftItemDto>("""{
          "id":"draft-a", "title":"讨论", "content_md":"正文", "category_id":8,
          "image_urls":["/uploads/image.jpg"], "tags":["甲","乙"], "declaration":"original",
          "poll_draft":{"enabled":true,"options":[" 左 ", "", "右"],"is_multiple":true,"max_choices":3,"duration_days":14}
        }""")
        val editor = CreatePostUiState(imageUrls = listOf("other")).restore(draft)
        assertEquals(listOf("/uploads/image.jpg"), editor.imageUrls)
        assertEquals(listOf("甲", "乙"), editor.draftRequest().tags)
        assertEquals(draft.pollDraft, editor.draftRequest().pollDraft)
        assertNull(editor.validationError(true))
        assertEquals(listOf("左", "右"), editor.publishRequest().poll!!.options)
        assertEquals(2, editor.publishRequest().poll!!.maxChoices)
        val paths = mutableListOf<String>()
        val repo = repository { req ->
            paths.add(req.method + " " + req.url.encodedPath)
            val payload = req.payload()
            assertEquals("original", payload.getValue("declaration").jsonPrimitive.content)
            if (req.method == "POST") {
                assertEquals("draft-a", payload.getValue("draft_id").jsonPrimitive.content)
                """{"draft_id":"draft-a","message":"ok"}"""
            } else {
                assertEquals("14", payload.getValue("poll").jsonObject.getValue("duration_days").jsonPrimitive.content)
                """{"id":"draft-a","title":"讨论","created_at":"today"}"""
            }
        }
        val saved = repo.saveDraft(editor.draftRequest()).last().success()
        repo.createPost(editor.publishRequest(), saved.draftId).last().success()
        assertEquals(listOf("POST /api/posts/draft/save", "PUT /api/posts/draft-a"), paths)
    }

    @Test fun incompletePollCanBeSavedButCannotBePublished() {
        val editor = CreatePostUiState(title = "标题", content = "正文", attachPoll = true)
        assertNull(editor.validationError(false))
        assertNotNull(editor.validationError(true))
        val clean = editor.restore(DraftItemDto("fresh"))
        assertFalse(clean.attachPoll)
        assertNull(clean.publishRequest().poll)
    }

    @Test fun voteUsesReturnedReceiptAndReportUsesServerFields() = runBlocking {
        val repo = repository { req ->
            when (req.url.encodedPath) {
                "/api/polls/p/vote" -> """{"already_voted":true,"message":"保留原选择","poll":{"id":"p","title":"标题","has_voted":true}}"""
                "/api/admin/reports" -> {
                    val payload = req.payload()
                    assertTrue("description" in payload)
                    assertFalse("detail" in payload)
                    """{"message":"ok"}"""
                }
                else -> error("Unexpected endpoint")
            }
        }
        val receipt = repo.votePoll("p", listOf(1)).last().success()
        assertTrue(receipt.poll.hasVoted)
        assertEquals("保留原选择", receipt.message)
        assertEquals("ok", repo.createReport("post", "x", "spam", "这是一个详细的举报原因").last().success())
    }

    @Test fun pagesRespectWebsiteHeadersAndSearchParameters() = runBlocking {
        val repo = repository { req ->
            when (req.url.encodedPath) {
                "/api/comments/post/p" -> """[{"id":"root","post_id":"p","content":"正文","reply_total":8}]"""
                "/api/comments/root/replies" -> """[{"id":"reply","post_id":"p","content":"回复"}]"""
                "/api/posts" -> {
                    assertEquals("2", req.url.queryParameter("page"))
                    assertEquals("week", req.url.queryParameter("time_range"))
                    assertEquals("hot", req.url.queryParameter("sort_by"))
                    assertEquals("中文", req.url.queryParameter("q"))
                    """[{"id":"p","title":"标题","created_at":"today","match_snippet":"中文"}]"""
                }
                else -> error("Unexpected endpoint")
            }
        }
        val comments = repo.getComments("p").last().success()
        assertTrue(comments.hasMore)
        assertEquals(51, comments.total)
        assertEquals(8, comments.items.single().replyTotal)
        assertEquals("回复", repo.getReplies("root").last().success().single().content)
        val posts = repo.discover(2, 8, "中文", "hot", "week").last().success()
        assertFalse(posts.hasMore)
        assertEquals("中文", posts.items.single().matchSnippet)
    }
}
