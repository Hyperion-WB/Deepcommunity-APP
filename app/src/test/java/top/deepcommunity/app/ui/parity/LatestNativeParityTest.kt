package top.deepcommunity.app.ui.parity

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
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
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.api.PostApi
import top.deepcommunity.app.ui.blessings.*
import top.deepcommunity.app.ui.home.*
import top.deepcommunity.app.ui.travel.*
import java.time.Instant
import java.time.ZoneOffset

class LatestNativeParityTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    @Test fun recentReplyTimeHandlesOffsetsOldDatesAndMissingData() {
        val now = Instant.parse("2026-12-30T07:00:00Z")
        assertEquals("最近回复 · 5分钟前", replyTime("2026-12-30T14:55:00+08:00", now, ZoneOffset.UTC)?.label)
        assertEquals("最近回复 · 2026-12-30 06:55", replyTime("2026-12-30T14:55:00+08:00", now, ZoneOffset.UTC)?.exact)
        assertNull(replyTime(null, now))
        assertNull(replyTime("bad", now))
        assertEquals("recent_replies", HomeFeedCriteria.of("following", null, "recent_replies", "").sort)
    }
    @Test fun recentFeedWireSendsCompactCursorAndDecodesLastReply() = runBlocking {
        val calls = mutableListOf<okhttp3.HttpUrl>()
        val media = "application/json".toMediaType()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            calls.add(chain.request().url)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .header("X-Next-Cursor", "server-anchor").header("X-Has-More", "1")
                .body("""[{"id":"p","title":"动态","created_at":"2026-12-20T00:00:00Z","last_reply_at":"2026-12-30T06:00:00Z"}]""".toResponseBody(media)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client).addConverterFactory(json.asConverterFactory(media)).build().create(PostApi::class.java)
        val page = api.getPosts(sortBy = "recent_replies", compact = true, cursor = "server-anchor")
        assertEquals("2026-12-30T06:00:00Z", page.body()!!.single().lastReplyAt)
        assertEquals("true", calls[0].queryParameter("compact"))
        assertEquals("server-anchor", calls[0].queryParameter("cursor"))
        api.getFollowingFeed(sortBy = "recent_replies")
        assertEquals("/api/posts/feed/following", calls[1].encodedPath)
        assertEquals("recent_replies", calls[1].queryParameter("sort_by"))
    }
    @Test fun travelActionUsesServerVersionAndClosedRouteRules() {
        val city = TravelCity("beijing","北京","来信","胡同","糖葫芦","邮票","兔子","近郊","故事")
        val office = TravelOfficeState(9, 100, 800, 80, mapOf(city.id to city), mapOf(city.id to ""), mapOf("meal" to 20))
        assertTrue(canTravel(office, city.id))
        assertFalse(canTravel(office.copy(routes = mapOf(city.id to "还需 2 枚不同邮戳")), city.id))
        assertFalse(canTravel(office.copy(routes = mapOf(city.id to "重游券")), city.id))
        assertTrue(canTravel(office.copy(tickets = 1, routes = mapOf(city.id to "重游券")), city.id))
        val wire = json.encodeToString(TravelAction("go", 9, city.id, 4, setOf("meal"), listOf(city.id)))
        assertTrue(wire.contains("\"version\":9")); assertTrue(wire.contains("\"hours\":4"))
        assertNull(travelArt("../private"))
    }
    @Test fun travelSharedPostcardOmitsWalletRewardAndItinerary() {
        val city = TravelCity("beijing","北京","来信","胡同","糖葫芦","邮票","兔子","近郊","故事")
        val story = TravelLetter("beijing", 1, 2, 2, 1, "好天气", rare = 1, gift = 2, coins = 800)
        val share = publicTravelMessage(city, story, "/uploads/a.webp")
        assertTrue(share.contains("好天气")); assertTrue(share.contains("/uploads/a.webp"))
        assertFalse(share.contains("800")); assertFalse(share.contains("金币")); assertFalse(share.contains("行程"))
    }
    @Test fun blessingValidatesDurationHidesModeratedHistoryAndStableRequestIds() {
        assertTrue(blessingPeriod("2026-12-30 08:00", "2026-12-30 08:01"))
        assertFalse(blessingPeriod("2026-02-30 08:00", "2026-03-02 09:00"))
        assertFalse(blessingPeriod("2026-12-30 08:00", "2026-12-30 08:00"))
        assertFalse(blessingPeriod("2026-12-30 08:00", "2027-04-01 08:00"))
        val row = BlessingWish(1, "新年快乐", "居民", "2026-12-30T00:00:00Z")
        assertEquals(listOf(row), visibleWishes(listOf(row, row, row.copy(id = 2, hidden = true))))
        assertEquals(listOf("平安", "喜乐"), quickBlessings("平安；喜乐\n平安"))
        val uuid = "a11fbe6a-d1c3-49da-ac65-b1e6bd5d5e89"
        assertEquals("""{"request_id":"$uuid"}""", json.encodeToString(BlessingQuickWish(uuid)))
    }
}
