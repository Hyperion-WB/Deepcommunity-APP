package top.deepcommunity.app.data.repository

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.core.network.withSingleDispatchEditorBody
import top.deepcommunity.app.data.model.CreatePostRequest
import top.deepcommunity.app.data.model.SaveDraftRequest
import java.io.IOException

/** Exercises the same Retrofit entry points as the editor without contacting a server. */
class EditorWriteTransportTest {
    private val id = "67bf5d81-5208-4edb-a4e6-97ac534f3284"
    private val session = EditorSession(12)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mime = "application/json".toMediaType()
    private fun fixture(handle: (okhttp3.Request) -> Pair<Int,String>): EditorWriteRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val r = chain.request().withSingleDispatchEditorBody()
            assertEquals(session, r.tag(EditorSession::class.java))
            val (code, data) = handle(r)
            Response.Builder().request(r).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .body(data.toResponseBody(mime)).build()
        }.build()
        return EditorWriteRepository(Retrofit.Builder().baseUrl("https://test.invalid/")
            .client(client).addConverterFactory(json.asConverterFactory(mime)).build(), json)
    }

    @Test fun ackLostThenReadReceiptWithoutASecondPublish() = runBlocking {
        val verbs = mutableListOf<String>()
        val repo = fixture { req ->
            verbs += req.method
            when (req.url.encodedPath) {
                "/api/posts/action-receipt-capability" -> 200 to """{"supported":true}"""
                "/api/posts" -> {
                    val body = requireNotNull(req.body)
                    assertTrue(body.isOneShot())
                    val data = Buffer().also(body::writeTo).readUtf8()
                    assertTrue(data.contains(id))
                    throw IOException("simulated dropped acknowledgment")
                }
                "/api/posts/action-receipt/$id" -> 200 to """{"id":"$id","status":"published","updated_at":null}"""
                else -> error("unexpected route")
            }
        }
        assertTrue(repo.supports(session))
        assertTrue(repo.publish(CreatePostRequest("title","body",requestId=id), null, session) is Resource.Error)
        assertEquals("published", repo.receipt(id,session).second?.status)
        assertEquals(listOf("GET","POST","GET"), verbs)
    }

    @Test fun draftSendsSameWireIdAndBooksDoNotInheritAnOrdinaryReceipt() = runBlocking {
        val bodies = mutableListOf<String>()
        val repo = fixture { r ->
            val body = requireNotNull(r.body)
            assertTrue(body.isOneShot())
            bodies += Buffer().also(body::writeTo).readUtf8()
            200 to if (r.url.encodedPath.endsWith("save")) """{"draft_id":"$id"}"""
                else """{"id":"$id","title":"t","created_at":"2026-12-26T00:00:00Z"}"""
        }
        val draft = SaveDraftRequest(title="t",contentMd="b",requestId=id)
        assertTrue(repo.save(draft,session) is Resource.Success)
        assertTrue(repo.save(draft,session) is Resource.Success)
        assertEquals(bodies[0],bodies[1])
        assertTrue(bodies[0].contains("\"request_id\":\"$id\""))
        assertTrue(repo.publish(CreatePostRequest("t","b"), id, session) is Resource.Success)
        assertFalse(bodies.last().contains("request_id"))
    }
}
