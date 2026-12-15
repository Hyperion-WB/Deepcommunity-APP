package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.data.api.ChatMentionsApi
import top.deepcommunity.app.data.model.exactMentionContext

class ChatMentionsApiTest {
    @Test fun listQuotaAndExactContextUseReadOnlyWebsiteEndpoints() {
        runBlocking {
            val calls = mutableListOf<HttpUrl>()
            val roomId = "9e77aef0-673c-4cc0-bd8c-4e1a83eae7f1"
            val targetId = "68ca32ce-11e6-4d86-8fe2-648bdc3bb234"
            val mediaType = "application/json".toMediaType()
            val target = """{"id":"$targetId","content":"@示例 原消息","seq_id":7,"created_at":"2026-12-15T17:00:00Z","room_id":"$roomId","room_name":"测试群"}"""
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                val request = chain.request()
                assertEquals("GET", request.method)
                calls.add(request.url)
                val body = when {
                    request.url.encodedPath == "/api/chat/mentions" -> "[$target]"
                    request.url.encodedPath.endsWith("/mention-all-quota") ->
                        """{"limit":10,"used":10,"remaining":0,"can_use":false}"""
                    else -> "[$target]"
                }
                Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body(body.toResponseBody(mediaType)).build()
            }.build()
            val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
                .addConverterFactory(Json.asConverterFactory(mediaType)).build()
                .create(ChatMentionsApi::class.java)
            val mention = api.mentions(limit = 30, days = 30).body()!!.single()
            assertEquals(targetId, mention.id)
            assertFalse(api.allQuota(roomId).body()!!.canUse)
            val context = exactMentionContext(roomId, targetId, api.context(roomId, mention.id).body()!!)
            assertEquals(0, context?.anchorIndex)
            assertEquals("/api/chat/mentions", calls[0].encodedPath)
            assertEquals("limit=30&days=30", calls[0].encodedQuery)
            assertEquals("/api/chat/groups/$roomId/mention-all-quota", calls[1].encodedPath)
            assertEquals("/api/chat/groups/$roomId/messages/search", calls[2].encodedPath)
            assertEquals("around_id=$targetId", calls[2].encodedQuery)
        }
    }
}
