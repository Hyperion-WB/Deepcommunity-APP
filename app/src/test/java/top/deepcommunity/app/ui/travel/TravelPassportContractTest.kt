package top.deepcommunity.app.ui.travel

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.EditorSession

class TravelPassportContractTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val oldCity = TravelCity("beijing", "北京", "旧卡", "故宫", "豌豆黄", "书签", "小熊猫", "城市", "旧故事")
    private val newCity = oldCity.copy(story = null, second = "长城上的书签")
    private val state = TravelOfficeState(2, 100, 800, 80,
        mapOf(newCity.id to newCity), mapOf(newCity.id to ""), mapOf("meal" to 20),
        stamps = mapOf("beijing" to TravelStamp(2, second = true, marks = listOf("夏 · 日间"))))
    private val letter = TravelLetter("beijing", 1, 2, 2, 1, "故事", art = "beijing-return", postmark = "夏 · 日间")

    @Test fun oldStrictRequestNeverEncodesPassportOnlyFieldsAndNewCatalogOmitsStory() {
        val old = state.copy(cities = mapOf(oldCity.id to oldCity))
        val oldPayload = json.encodeToString(old.payload(TravelAction("go", item = "beijing", companion = "小熊猫")))
        assertFalse(oldPayload.contains("has_catalog"))
        assertFalse(oldPayload.contains("companion"))
        val decoded = json.decodeFromString<TravelCity>("""{"id":"beijing","name":"北京","title":"借一片荷叶","place":"故宫","gift":"豌豆黄","rare":"书签","animal":"小熊猫","region":"城市","second":"长城上的书签"}""")
        assertNull(decoded.story)
        assertEquals("长城上的书签", decoded.second)
        val newPayload = json.encodeToString(state.payload(TravelAction("go", item = "beijing", companion = "小熊猫")))
        assertTrue(newPayload.contains("\"has_catalog\":true"))
        assertTrue(newPayload.contains("\"companion\":\"小熊猫\""))
        assertFalse(json.encodeToString(state.payload(TravelAction("sync"))).contains("has_catalog"))
        assertFalse(json.encodeToString(state.payload(TravelAction("go", companion = "陌生人"))).contains("companion"))
    }

    @Test fun omittedCatalogRetainsOnlyMatchingServerRouteIdsAndAcceptsExplicitRollback() {
        val omitted = state.copy(cities = emptyMap())
        assertEquals(state.cities, omitted.withCatalog(state).cities)
        assertTrue(omitted.copy(routes = mapOf("hangzhou" to "")).withCatalog(state).cities.isEmpty())
        val rollback = state.copy(cities = mapOf(oldCity.id to oldCity))
        assertFalse(rollback.withCatalog(state).passportAvailable())
    }

    @Test fun variantsAndOriginalsAreCollectedOnlyAndShareCorrectArtworkTitle() {
        assertEquals("beijing-return", letterArt(newCity, letter))
        assertEquals("beijing", letterArt(newCity, letter.copy(art = "../forbidden")))
        assertEquals("beijing", letterArt(oldCity, letter))
        assertTrue(publicTravelMessage(newCity, letter, "/uploads/example.webp").contains("长城上的书签"))
        assertTrue(state.canDownload("beijing"))
        assertTrue(state.canDownload("beijing-return"))
        assertFalse(state.copy(stamps = mapOf("beijing" to TravelStamp(visits = 1))).canDownload("beijing-return"))
        assertFalse(state.copy(stamps = emptyMap()).canDownload("beijing"))
        assertFalse(state.copy(cities = mapOf(oldCity.id to oldCity)).canDownload("beijing"))
        assertFalse(state.canDownload("../private"))
        assertNull(travelPreview("../private"))
        assertTrue(travelPreview("beijing-return")!!.endsWith("beijing-return-preview.webp"))
    }

    @Test fun passportSearchAndProgressMatchServerProjection() {
        assertEquals(listOf(newCity), passportSearch(state.cities.values, "故宫 小熊猫"))
        assertEquals(listOf(newCity), passportSearch(state.cities.values, "长城"))
        assertTrue(passportSearch(state.cities.values, "长城", "远方").isEmpty())
        assertEquals(2, passportCards(state))
        assertEquals(2, collectedCards(state))
        assertEquals("百城邮差", passportTitle(100))
        assertEquals("见习邮差", passportTitle(5))
        val other = oldCity.copy(id = "xian", name = "西安")
        val expanded = state.copy(cities = state.cities + (other.id to other), routes = state.routes + (other.id to ""))
        assertEquals(listOf(other), nextTravelCandidates(expanded))
    }

    @Test fun originalExplicitEndpointHasNoStoreAndSessionTagAndChecksPngSignature() = runBlocking {
        val seen = mutableListOf<okhttp3.Request>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            seen += chain.request()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
                    .toResponseBody("image/png".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(TravelApi::class.java)
        val owner = EditorSession(42)
        val body = api.original(owner, "beijing-return").body()!!
        assertTrue(body.use { isTravelPng(it.bytes()) })
        assertEquals("/api/travel/original/beijing-return", seen.single().url.encodedPath)
        assertEquals("no-store", seen.single().header("Cache-Control"))
        assertEquals(owner, seen.single().tag(EditorSession::class.java))
        assertFalse(isTravelPng("<html>".toByteArray()))
        api.preview(owner, "beijing-return").body()?.close()
        assertEquals("/assets/travel/beijing-return-preview.webp", seen.last().url.encodedPath)
    }
}
