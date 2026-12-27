package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.api.UserApi
import top.deepcommunity.app.data.repository.UserRepository

class FollowListContractTest {
    @Test fun followersAndFollowingUseUsernamePaginationEnvelopeAndNoStore() = runBlocking {
        val type = "application/json".toMediaType()
        val paths = mutableListOf<String>()
        var code = 200
        var body = """{"hidden":false,"total":23,"items":[{"id":"1baea971-4077-4f1a-a75f-7b3627d028ba","username":"fan","nickname":"Fan","avatar_url":null,"level":5,"bio":"","is_following":true,"followers_count":12,"is_online":false}]}"""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("GET", request.method)
            assertTrue(request.header("Cache-Control").orEmpty().contains("no-store"))
            assertTrue(request.header("Cache-Control").orEmpty().contains("no-cache"))
            paths.add(request.url.encodedPath + "?" + request.url.encodedQuery)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .body(body.toResponseBody(type)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://offline.invalid/").client(client)
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory(type))
            .build().create(UserApi::class.java)
        val repository = UserRepository(api)
        val page = (repository.getFollowers("richard", 2, 20).last() as Resource.Success).data
        assertEquals(23, page.total)
        assertFalse(page.hidden)
        assertEquals("fan", page.items.single().username)
        assertTrue(page.items.single().isFollowing)
        assertEquals("/api/users/richard/followers?page=2&size=20", paths.last())

        body = """{"hidden":true,"total":0,"items":[]}"""
        val hidden = (repository.getFollowing("other", 1).last() as Resource.Success).data
        assertTrue(hidden.hidden)
        assertTrue(hidden.items.isEmpty())
        assertEquals("/api/users/other/following?page=1&size=20", paths.last())

        body = """{"hidden":false,"total":0,"items":[]}"""
        val empty = (repository.getFollowers("richard").last() as Resource.Success).data
        assertFalse(empty.hidden)
        assertTrue(empty.items.isEmpty())

        code = 500
        body = """{"detail":"fixture"}"""
        assertTrue(repository.getFollowers("richard").last() is Resource.Error)
        code = 200
        body = """{"hidden":false,"total":1,"items":[{"id":"2","username":"next"}]}"""
        val retry = (repository.getFollowers("richard").last() as Resource.Success).data
        assertEquals("next", retry.items.single().username)
    }
}
