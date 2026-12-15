package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.model.memberConversationRooms
import top.deepcommunity.app.ui.admin.*

class AdminGroupDirectoryTest {
    private val auth = AdminMemberSession("account-a", 12, "Bearer local-fixture")
    private val json = Json { ignoreUnknownKeys = true }
    private val media = "application/json".toMediaType()
    private fun api(handler: (Request) -> Pair<Int, String>): AdminGroupDirectoryApi {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals(auth.authorization, request.header("Authorization"))
            assertEquals("GET", request.method)
            val (status, body) = handler(request)
            okhttp3.Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(status).message("Fixture").body(body.toResponseBody(media)).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(media)).build().create(AdminGroupDirectoryApi::class.java)
    }

    private fun identity(role: String, user: String = auth.owner, mustChange: Boolean = false) =
        """{"id":"$user","role":"$role","must_change_password":$mustChange}"""

    @Test fun exactVerifiedSuperAdminReceivesDirectoryWithoutSensitiveFieldsOrNonmemberAction() = runBlocking {
        val requested = mutableListOf<String>()
        val api = api { request ->
            requested.add(request.url.encodedPath)
            when (request.url.encodedPath) {
                "/api/auth/me" -> 200 to identity("super_admin")
                "/api/chat/groups" -> 200 to """[
                    {"id":"1","name":"公开群","is_public":true,"is_member":true,"member_count":8,"announcement":"fixture-secret"},
                    {"id":"2","name":"非成员私密群","is_public":false,"is_member":false,"last_message_preview":"fixture-secret","creator_username":"fixture-secret"},
                    {"id":"2","name":"重复","is_public":false,"is_member":false}
                ]"""
                else -> error("Unexpected route")
            }
        }
        val result = loadAdminGroupDirectory(api, auth) { true } as AdminGroupDirectoryLoad.Ready
        assertEquals(listOf("/api/auth/me", "/api/chat/groups"), requested)
        assertEquals(listOf("1", "2"), result.rooms.map { it.id })
        assertTrue(result.rooms[0].canOpenConversation)
        assertFalse(result.rooms[1].canOpenConversation)
        assertFalse(json.encodeToString(result.rooms).contains("fixture-secret"))
    }

    @Test fun adminAndOtherRolesNeverRequestTheAllGroupEndpoint() = runBlocking {
        for ((role, owner, reset) in listOf(
            Triple("admin", auth.owner, false), Triple("moderator", auth.owner, false),
            Triple("auditor", auth.owner, false), Triple("user", auth.owner, false),
            Triple("super_admin", "other-owner", false), Triple("super_admin", auth.owner, true),
        )) {
            var reads = 0
            val api = api { request ->
                assertEquals("/api/auth/me", request.url.encodedPath)
                reads++
                200 to identity(role, owner, reset)
            }
            assertEquals(AdminGroupDirectoryLoad.Denied, loadAdminGroupDirectory(api, auth) { true })
            assertEquals(1, reads)
        }
    }

    @Test fun revokedScopeAndLateAccountChangeDiscardDirectoryRatherThanReuseRows() = runBlocking {
        var valid = true
        val provider = api { request ->
            if (request.url.encodedPath == "/api/auth/me") 200 to identity("super_admin")
            else {
                valid = false
                200 to """[{"id":"1","name":"fixture","is_public":false,"is_member":false}]"""
            }
        }
        assertEquals(AdminGroupDirectoryLoad.Denied, loadAdminGroupDirectory(provider, auth) { valid })
        val revoked = api { request ->
            if (request.url.encodedPath == "/api/auth/me") 200 to identity("super_admin")
            else 403 to "{}"
        }
        assertEquals(AdminGroupDirectoryLoad.Denied, loadAdminGroupDirectory(revoked, auth) { true })
    }

    @Test fun ordinaryConversationStateDoesNotRetainUnjoinedPublicOrPrivateMessagePreviews() {
        val own = GroupRoomDto("mine", "参与群", isMember = true, lastMessagePreview = "allowed")
        val other = GroupRoomDto("else", "非成员私密群", isPublic = false, isMember = false, lastMessagePreview = "hidden")
        val public = GroupRoomDto("public", "未加入公开群", isPublic = true, isMember = false, lastMessagePreview = "hidden")
        assertEquals(listOf(own), memberConversationRooms(listOf(own, other, public)))
    }
}
