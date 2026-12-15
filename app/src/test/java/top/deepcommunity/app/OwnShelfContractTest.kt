package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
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
import top.deepcommunity.app.data.api.CollectionGroup
import top.deepcommunity.app.data.api.FolderMerge
import top.deepcommunity.app.data.api.FolderName
import top.deepcommunity.app.data.api.OwnShelfApi
import top.deepcommunity.app.data.api.SeriesChapterId
import top.deepcommunity.app.data.api.SeriesName
import top.deepcommunity.app.data.api.SeriesOrder
import top.deepcommunity.app.ui.profile.DEFAULT_COLLECTION_FOLDER
import top.deepcommunity.app.ui.profile.normalizedNewFolderName
import top.deepcommunity.app.ui.profile.normalizedSeriesTitle
import top.deepcommunity.app.ui.profile.reorderedChapter

class OwnShelfContractTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mediaType = "application/json".toMediaType()
    private val requests = arrayListOf<Request>()

    private fun api(result: (Request) -> String): OwnShelfApi {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200)
                .message("fixture").body(result(request).toResponseBody(mediaType)).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://fixture.deepcommunity.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(mediaType)).build().create(OwnShelfApi::class.java)
    }

    private fun payload(request: Request) = Buffer().let { buffer ->
        request.body!!.writeTo(buffer)
        json.parseToJsonElement(buffer.readUtf8()).jsonObject
    }

    @Test fun collectionListsDecodeFolderMetadataAndMissingGroups() = runBlocking {
        val api = api {
            if (it.url.encodedPath.endsWith("collection-folders")) """[{"name":"默认收藏","count":1},{"name":"空目录","count":0}]"""
            else """[{"id":"a","title":"A","created_at":"2024-01-01","group_name":"默认收藏"},{"id":"b","title":"B","created_at":"2024-01-01"}]"""
        }
        val folder = api.folders().body()!!
        assertEquals(0, folder.last().count)
        val posts = api.collections().body()!!
        assertEquals(DEFAULT_COLLECTION_FOLDER, posts.first().collectionGroupName)
        assertNull(posts.last().collectionGroupName)
        assertEquals(listOf("/api/users/me/collection-folders", "/api/users/me/collections"), requests.map { it.url.encodedPath })
        assertTrue(requests.none { it.url.query != null })
    }

    @Test fun collectionMutationsSendCorrectPathsAndWrappedFields() = runBlocking {
        val api = api { """{"ok":true,"name":"技术笔记","count":0,"group_name":"技术笔记"}""" }
        api.createFolder(FolderName("技术笔记"))
        api.renameFolder("技术 #?", FolderName("另一个"))
        api.moveCollection("post-id", CollectionGroup("技术笔记"))
        api.deleteFolder("技术 #?")
        api.mergeFolders(FolderMerge("技术笔记", DEFAULT_COLLECTION_FOLDER))
        assertEquals(listOf("POST", "PUT", "PUT", "DELETE", "POST"), requests.map { it.method })
        assertEquals("技术 #?", requests[1].url.pathSegments.last())
        assertEquals("技术 #?", requests[3].url.pathSegments.last())
        assertEquals("/api/users/me/collections/post-id/group", requests[2].url.encodedPath)
        assertEquals("/api/users/me/collection-folders/merge", requests[4].url.encodedPath)
        assertEquals("""{"name":"技术笔记"}""", payload(requests[0]).toString())
        assertEquals("""{"group_name":"技术笔记"}""", payload(requests[2]).toString())
        assertEquals("""{"source":"技术笔记","target":"默认收藏"}""", payload(requests[4]).toString())
    }

    @Test fun onlyOwnSeriesAndPublishedPostsAreQueried() = runBlocking {
        val api = api {
            if (it.url.encodedPath == "/api/posts/series/mine")
                """[{"id":"s","title":"我的专栏","author_id":"a","items":[{"id":4,"post_id":"p","post_title":"章节","sort_order":0}]}]"""
            else """[{"id":"p","title":"章节","created_at":"2024-01-01","status":"published"}]"""
        }
        assertEquals("p", api.mySeries(2, 20).body()!!.single().items.single().postId)
        assertEquals("p", api.publishedPosts().body()!!.single().id)
        assertEquals("2", requests[0].url.queryParameter("page"))
        assertEquals("20", requests[0].url.queryParameter("size"))
        assertEquals("published", requests[1].url.queryParameter("status"))
        assertNull(requests[1].url.queryParameter("page"))
    }

    @Test fun editingSeriesAndRemovingChaptersNeverDeletePosts() = runBlocking {
        val api = api { """{"id":"s","ok":true}""" }
        val details = SeriesName("标题", "简介")
        assertEquals("s", api.createSeries(details).body()!!.id)
        api.editSeries("series-id", details)
        api.addChapter("series-id", SeriesChapterId("post-id"))
        api.reorderChapters("series-id", SeriesOrder(listOf("b", "a"), listOf("a", "b")))
        api.removeChapter("series-id", "post-id")
        api.deleteSeries("series-id")
        assertEquals(listOf("POST", "PUT", "POST", "PUT", "DELETE", "DELETE"), requests.map { it.method })
        assertEquals("/api/posts/series/series-id/items/post-id", requests[4].url.encodedPath)
        assertEquals("/api/posts/series/series-id", requests[5].url.encodedPath)
        assertEquals("""{"title":"标题","description":"简介"}""", payload(requests[1]).toString())
        assertEquals("""{"post_id":"post-id"}""", payload(requests[2]).toString())
        assertEquals("""{"post_ids":["b","a"],"expected_post_ids":["a","b"]}""", payload(requests[3]).toString())
        assertFalse(requests.any { it.url.encodedPath == "/api/posts/post-id" })
    }

    @Test fun folderNamesRejectPathAliasesAndCountCodePointsRatherThanSurrogates() {
        assertEquals("中文 🔖", normalizedNewFolderName("  中文 🔖   "))
        assertEquals("🍀".repeat(32), normalizedNewFolderName("🍀".repeat(32)))
        listOf("", "  ", "x/y", "x\\y", ".", "..", "x<y", "x\u0000y", DEFAULT_COLLECTION_FOLDER, "🍀".repeat(33))
            .forEach { assertNull(it, normalizedNewFolderName(it)) }
    }

    @Test fun chapterOrderChangesDoNotMutateTheServerSnapshot() {
        val before = listOf("a", "b", "c")
        assertEquals(listOf("b", "c", "a"), reorderedChapter(before, 0, 2))
        assertEquals(listOf("c", "a", "b"), reorderedChapter(before, 2, 0))
        assertEquals(listOf("a", "b", "c"), before)
        assertNull(reorderedChapter(before, 0, 0))
        assertNull(reorderedChapter(before, -1, 0))
        assertNull(reorderedChapter(before, 2, 3))
        assertNull(reorderedChapter(List(5_001) { it }, 0, 1))
        assertEquals("专栏", normalizedSeriesTitle("  专栏  "))
        assertNull(normalizedSeriesTitle("🐟"))
    }
}
