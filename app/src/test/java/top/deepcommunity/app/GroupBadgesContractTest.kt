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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.data.api.GrantGroupBadge
import top.deepcommunity.app.data.api.GroupBadgesApi
import top.deepcommunity.app.data.api.WearGroupBadge
import top.deepcommunity.app.ui.chat.GroupBadgeError
import top.deepcommunity.app.ui.chat.GroupBadgesController
import top.deepcommunity.app.ui.chat.canGrantOwnGroupBadge
import top.deepcommunity.app.ui.chat.canManageGroupMemberBadges
import top.deepcommunity.app.ui.chat.validGroupBadgeName

class GroupBadgesContractTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val media = "application/json".toMediaType()
    private val calls = arrayListOf<Request>()

    private fun retrofit(fixture: (Request) -> Pair<Int, String>): Retrofit {
        val client = OkHttpClient.Builder().addInterceptor { next ->
            val request = next.request()
            calls += request
            val (code, content) = fixture(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .body(content.toResponseBody(media)).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://fixture.deepcommunity.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(media)).build()
    }

    private fun body(request: Request): String = Buffer().let { request.body!!.writeTo(it); it.readUtf8() }

    @Test fun decodesOwnLevelNameSpecialNamesAndWearingState() = runBlocking {
        val api = retrofit {
            200 to """{"items":[{"id":"m1","name":"夜宵搭子","worn":true,"created_at":"2026-12-01"}],"wearing":"夜宵搭子","group_level":7,"level_badge_name":"本群常客"}"""
        }.create(GroupBadgesApi::class.java)
        val value = api.memberBadges("group", "member").body()!!
        assertEquals("/api/chat/groups/group/members/member/special-badges", calls.single().url.encodedPath)
        assertEquals(7, value.groupLevel)
        assertEquals("本群常客", value.levelBadgeName)
        assertEquals("夜宵搭子", value.wearing)
        assertEquals("m1", value.items.single().id)
        assertTrue(value.items.single().worn)
    }

    @Test fun wearIsAlwaysSelfAndResetSendsExplicitNull() = runBlocking {
        val api = retrofit {
            200 to if (body(it).contains("null"))
                """{"ok":true,"special_badge_name":null,"badge_name":"本群常客"}"""
            else """{"ok":true,"special_badge_name":"夜宵搭子","badge_name":"夜宵搭子"}"""
        }.create(GroupBadgesApi::class.java)
        assertEquals("夜宵搭子", api.wear("group", WearGroupBadge("m1")).body()!!.specialBadgeName)
        assertNull(api.wear("group", WearGroupBadge(null)).body()!!.specialBadgeName)
        assertTrue(calls.all { it.method == "PUT" && it.url.encodedPath == "/api/chat/groups/group/me/badge" })
        assertEquals("""{"special_id":"m1"}""", body(calls[0]))
        assertEquals("""{"special_id":null}""", body(calls[1]))
    }

    @Test fun grantAndRevokeUseDifferentServerPaths() = runBlocking {
        val api = retrofit {
            200 to if (it.method == "POST") """{"ok":true,"name":"夜宵搭子","created":false}""" else """{"ok":true}"""
        }.create(GroupBadgesApi::class.java)
        assertFalse(api.grant("group", "u2", GrantGroupBadge("夜宵搭子")).body()!!.created)
        assertTrue(api.revoke("group", "m2").body()!!.ok)
        assertEquals("POST", calls[0].method)
        assertEquals("DELETE", calls[1].method)
        assertEquals("/api/chat/groups/group/members/u2/special-badges", calls[0].url.encodedPath)
        assertEquals("/api/chat/groups/group/special-badges/m2", calls[1].url.encodedPath)
        assertEquals("""{"name":"夜宵搭子"}""", body(calls[0]))
    }

    @Test fun controllerSurfacesServerDeclineAndDoesNotRetryIt() = runBlocking {
        val sut = GroupBadgesController(retrofit { 403 to """{"detail":"该名牌未授予你"}""" }, json)
        val error = runCatching { sut.wear("group", "not-mine") }.exceptionOrNull()
        assertTrue(error is GroupBadgeError)
        assertEquals("该名牌未授予你", error?.message)
        assertEquals(1, calls.size)
    }

    @Test fun permissionRequiresBothReadAndWriteToManageOthers() {
        assertTrue(canManageGroupMemberBadges("owner", null))
        assertTrue(canManageGroupMemberBadges("admin", null))
        assertTrue(canManageGroupMemberBadges("member", "super_admin"))
        assertFalse(canManageGroupMemberBadges("member", "admin"))
        assertFalse(canManageGroupMemberBadges("member", "root"))
        assertFalse(canManageGroupMemberBadges("member", null))
        assertFalse(canManageGroupMemberBadges(null, null))
        assertTrue(canGrantOwnGroupBadge("member", "admin", isMember = true))
        assertFalse(canGrantOwnGroupBadge(null, "super_admin", isMember = false))
        assertFalse(canGrantOwnGroupBadge("member", null, isMember = true))
    }

    @Test fun badgeLengthCountsUnicodeCharactersAndRejectsControls() {
        assertEquals("螃蟹", validGroupBadgeName("  螃蟹  "))
        assertEquals("🦀".repeat(32), validGroupBadgeName("🦀".repeat(32)))
        assertNull(validGroupBadgeName("🦀".repeat(33)))
        assertNull(validGroupBadgeName(" "))
        assertNull(validGroupBadgeName("甲\n乙"))
    }
}
