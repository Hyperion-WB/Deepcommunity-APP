package top.deepcommunity.app.ui.chat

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
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.model.GroupMemberDto

class GroupManagementPanelTest {
    @Test fun avatarAuthorizationIsNarrowerThanEditingAndNeverAllowsNonmember() {
        val admin = DiscoverGroup("g", "群", member = true, myRole = "admin")
        assertTrue(GroupLifecyclePolicy.canEdit(admin, "user"))
        assertFalse(GroupLifecyclePolicy.canChangeAvatar(admin, "user"))
        assertTrue(GroupLifecyclePolicy.canChangeAvatar(admin.copy(myRole = "owner"), "user"))
        assertTrue(GroupLifecyclePolicy.canChangeAvatar(admin, "admin"))
        assertFalse(GroupLifecyclePolicy.canChangeAvatar(admin.copy(member = false), "super_admin"))
        assertTrue(groupManagementActions("member", "user").isEmpty())
        assertFalse(GroupManagementAction.Avatar in groupManagementActions("admin", "user"))
        assertTrue(GroupManagementAction.Avatar in groupManagementActions("owner", "user"))
    }

    @Test fun memberSearchDeduplicatesAndKeepsOwnerFirst() {
        val owner = GroupMemberDto("a", "leader", "群主", role = "owner")
        val admin = GroupMemberDto("b", "moderator", "管理员", role = "admin")
        val member = GroupMemberDto("c", "finder", "查找者")
        val rows = listOf(member, owner, admin, member)
        assertEquals(listOf(owner, admin, member), matchingGroupMembers(rows, ""))
        assertEquals(listOf(member), matchingGroupMembers(rows, "@FINDER"))
        assertEquals(listOf(member), matchingGroupMembers(rows, "查找"))
    }

    @Test fun uploadedAvatarMustBeOwnedSitePathAndNeverExternalOrLocalUri() {
        assertTrue(safeUploadedGroupAvatar("/uploads/images/a.webp"))
        assertTrue(safeUploadedGroupAvatar(Constants.BASE_URL.trimEnd('/') + "/uploads/images/a.webp"))
        assertFalse(safeUploadedGroupAvatar("https://evil.invalid/uploads/a.webp"))
        assertFalse(safeUploadedGroupAvatar("//evil.invalid/uploads/a.webp"))
        assertFalse(safeUploadedGroupAvatar("content://local/photos/123"))
        assertFalse(safeUploadedGroupAvatar("/uploads/../private"))
        assertFalse(safeUploadedGroupAvatar("/uploads/a.webp?token=secret"))
    }

    @Test fun nativeUpdateUsesExactServerEndpointAvatarFieldAndBoundSession() = runBlocking {
        var captured: okhttp3.Request? = null
        var sent = ""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            captured = chain.request()
            val buffer = Buffer(); chain.request().body!!.writeTo(buffer); sent = buffer.readUtf8()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"id":"g","name":"群","is_member":true,"avatar_url":"/uploads/a.webp"}"""
                    .toResponseBody("application/json".toMediaType())).build()
        }.build()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(GroupLifecycleApi::class.java)
        val owner = EditorSession(42)
        val updated = api.updateDetails(owner, "g", GroupDetailsPatch(avatarUrl = "/uploads/a.webp"))
        assertEquals("/api/chat/groups/g", captured!!.url.encodedPath)
        assertEquals("PUT", captured!!.method)
        assertEquals(owner, captured!!.tag(EditorSession::class.java))
        assertTrue(sent.contains("\"avatar_url\":\"/uploads/a.webp\""))
        assertEquals("/uploads/a.webp", updated.body()?.avatarUrl)
    }
}
