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
import top.deepcommunity.app.data.model.ARTICLE_DEFAULT_FOLDER
import top.deepcommunity.app.data.model.ArticleCollectionFolder
import top.deepcommunity.app.data.model.ArticleCollectionPickerState
import top.deepcommunity.app.data.model.ArticleCollectionTarget
import top.deepcommunity.app.data.model.articleFolders
import top.deepcommunity.app.data.model.confirmedArticleCollection
import top.deepcommunity.app.data.model.permits
import top.deepcommunity.app.data.repository.ArticleCollectionApi
import top.deepcommunity.app.data.repository.CollectToFolder

class ArticleCollectionContractTest {
    @Test fun explicitIdempotentCollectionEndpointsAndAccountHeader() = runBlocking {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val media = "application/json".toMediaType()
        val requests = arrayListOf<Request>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request
            val reply = when (request.url.encodedPath) {
                "/api/users/me/collection-folders" -> """[{"name":"技术笔记","count":3}]"""
                "/api/users/me/collections" -> """[{"id":"post-id","group_name":"技术笔记","content_md":"not retained"}]"""
                "/api/posts/post-id/collect-to" -> """{"is_collected":true,"group_name":"技术笔记","collect_count":7}"""
                else -> """{"is_collected":false}"""
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200)
                .message("fixture").body(reply.toResponseBody(media)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://fixture.deepcommunity.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(media)).build().create(ArticleCollectionApi::class.java)
        val scoped = "Bearer test-account"
        assertEquals("技术笔记", api.folders(scoped).body()!!.single().name)
        assertEquals("技术笔记", api.collections(scoped).body()!!.single().group)
        val saved = api.collect(scoped,"post-id",CollectToFolder("技术笔记")).body()!!
        assertTrue(saved.collected)
        assertEquals("技术笔记",saved.group)
        assertFalse(api.remove(scoped,"post-id").body()!!.collected)
        assertEquals(listOf("GET","GET","POST","DELETE"), requests.map { it.method })
        assertEquals("/api/posts/post-id/collect-to", requests[2].url.encodedPath)
        assertEquals("/api/posts/post-id/collect", requests[3].url.encodedPath)
        assertTrue(requests.all { it.header("Authorization") == scoped })
        val payload = Buffer().also { requests[2].body!!.writeTo(it) }.readUtf8()
        assertEquals("""{"folder":"技术笔记"}""",payload)
    }

    @Test fun onlyVerifiedDefaultOrExistingFoldersAreSelectableAndRemovalIsExplicit() {
        val folders = articleFolders(listOf(ArticleCollectionFolder("技术笔记",3),
            ArticleCollectionFolder("技术笔记",9), ArticleCollectionFolder(" ",1),
            ArticleCollectionFolder("🍀".repeat(33),0)))
        assertEquals(listOf(ARTICLE_DEFAULT_FOLDER,"技术笔记"), folders.map { it.name })
        val empty = ArticleCollectionPickerState(folders = folders, loaded = true)
        assertTrue(empty.permits(ArticleCollectionTarget(ARTICLE_DEFAULT_FOLDER)))
        assertTrue(empty.permits(ArticleCollectionTarget("技术笔记")))
        assertFalse(empty.permits(ArticleCollectionTarget("不存在")))
        assertFalse(empty.permits(ArticleCollectionTarget(null)))
        val saved = empty.copy(currentFolder = "技术笔记")
        assertTrue(saved.permits(ArticleCollectionTarget(null)))
        assertTrue(saved.permits(ArticleCollectionTarget(ARTICLE_DEFAULT_FOLDER)))
        assertFalse(saved.permits(ArticleCollectionTarget("技术笔记")))
        assertFalse(saved.copy(saving = true).permits(ArticleCollectionTarget(null)))
        assertFalse(saved.copy(uncertain = ArticleCollectionTarget(null)).permits(ArticleCollectionTarget(null)))
        assertFalse(saved.copy(error = "refresh").permits(ArticleCollectionTarget(null)))
    }

    @Test fun statusAloneCannotConfirmAFolderMoveAfterTimeout() {
        val target = ArticleCollectionTarget("技术笔记")
        assertTrue(confirmedArticleCollection(target,true,"技术笔记"))
        assertFalse(confirmedArticleCollection(target,true,null))
        assertFalse(confirmedArticleCollection(target,true,ARTICLE_DEFAULT_FOLDER))
        assertFalse(confirmedArticleCollection(target,false,null))
        val remove = ArticleCollectionTarget(null)
        assertTrue(confirmedArticleCollection(remove,false,null))
        assertFalse(confirmedArticleCollection(remove,true,"技术笔记"))
    }
}
