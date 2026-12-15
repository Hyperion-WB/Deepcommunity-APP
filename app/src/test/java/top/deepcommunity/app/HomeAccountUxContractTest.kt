package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Instant
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.api.PostApi
import top.deepcommunity.app.data.api.UserApi
import top.deepcommunity.app.data.repository.PostRepository
import top.deepcommunity.app.data.repository.UserRepository
import top.deepcommunity.app.ui.common.announcementDismissalKey
import top.deepcommunity.app.ui.home.HomeShortcut
import top.deepcommunity.app.ui.home.homeShortcutLayout
import top.deepcommunity.app.ui.profile.DailyCheckinDisplay
import top.deepcommunity.app.ui.profile.ProfileUiState
import top.deepcommunity.app.ui.profile.dailyCheckinDisplay
import top.deepcommunity.app.ui.profile.duplicateDailyCheckin
import top.deepcommunity.app.ui.profile.siteCheckinDay
import top.deepcommunity.app.ui.profile.siteMidnightDelay
import top.deepcommunity.app.ui.profile.verifiedCheckinDay
import top.deepcommunity.app.ui.stickers.stickerPage

class HomeAccountUxContractTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val contentType = "application/json".toMediaType()

    private fun client(reply: (Request) -> Pair<Int, String>): Retrofit {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val (code, payload) = reply(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
                .body(payload.toResponseBody(contentType)).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://offline.invalid/").client(http)
            .addConverterFactory(json.asConverterFactory(contentType)).build()
    }

    @Test fun announcementParsesRealIntegerIdAndTreatsLiteralNullAsNoBanner() = runBlocking {
        var wire = """{"id":89,"title":"停机通知","content":"## 明天维护","is_active":true,"created_at":"2026-12-15T06:00:00","level":"info"}"""
        val repo = PostRepository(client {
            assertEquals("GET", it.method)
            assertEquals("/api/admin/announcement/current", it.url.encodedPath)
            200 to wire
        }.create(PostApi::class.java), json)
        val item = (repo.getCurrentAnnouncement().last() as Resource.Success).data!!
        assertEquals("89", item.id)
        assertEquals("停机通知", item.title)
        assertEquals("## 明天维护", item.content)
        wire = """{"id":"legacy","content":"旧格式"}"""
        assertEquals("legacy", (repo.getCurrentAnnouncement().last() as Resource.Success).data?.id)
        wire = "null"
        assertEquals(Resource.Success(null), repo.getCurrentAnnouncement().last())
        wire = """["invalid"]"""
        assertIsError(repo.getCurrentAnnouncement().last())
    }

    @Test fun announcementDismissalIsAccountAndChannelSpecificAndTreatsRepostAsNew() {
        val key = announcementDismissalKey("uA", "site", "90", "2026-12-15", "轻松读", "同一段话")
        assertNotNull(key)
        assertEquals(64, key!!.length)
        assertEquals(key, announcementDismissalKey("uA", "site", "90", "2026-12-15", "轻松读", "同一段话"))
        assertNotEquals(key, announcementDismissalKey("uB", "site", "90", "2026-12-15", "轻松读", "同一段话"))
        assertNotEquals(key, announcementDismissalKey("uA", "group:g", "90", "2026-12-15", "轻松读", "同一段话"))
        assertNotEquals(key, announcementDismissalKey("uA", "site", "91", "2026-12-15", "轻松读", "同一段话"))
        assertEquals(key, announcementDismissalKey("uA", "site", "90", "2026-12-15", "轻松读", "公告已更正"))
        assertEquals(
            announcementDismissalKey("uA", "site", null, "2026-12-15", null, "原文"),
            announcementDismissalKey("uA", "site", null, "2026-12-15", null, "改字")
        )
        assertNotEquals(
            announcementDismissalKey("uA", "site", null, null, null, "旧公告"),
            announcementDismissalKey("uA", "site", null, null, null, "新公告")
        )
        assertNull(announcementDismissalKey(null, "site", "90", null, "轻松读", "同一段话"))
        assertNull(announcementDismissalKey("uA", "site", "90", null, " ", "\n"))
    }

    @Test fun checkinStatusUsesWebReceiptAndOnlyKnownDuplicateConfirmsAttendance() = runBlocking {
        var code = 200
        var body = """{"success":true,"continuous_days":4,"exp_gained":5,"current_level":2}"""
        val repo = UserRepository(client {
            when (it.url.encodedPath) {
                "/api/users/checkin" -> {
                    assertEquals("POST", it.method)
                    code to body
                }
                "/api/users/checkin/status" -> {
                    assertEquals("GET", it.method)
                    200 to """{"today":"2026-12-16","checked_today":true,"streak":4,"best_streak":5}"""
                }
                else -> error("unexpected route")
            }
        }.create(UserApi::class.java))
        val status = (repo.getCheckinStatus().last() as Resource.Success).data
        assertTrue(status.checkedToday)
        assertEquals("2026-12-16", verifiedCheckinDay(status.today, "2026-12-15"))
        assertEquals(Resource.Success("签到成功 · 经验 +5"), repo.checkIn().last())
        code = 400
        body = """{"detail":"今日已经完成签到打卡"}"""
        val already = repo.checkIn().last() as Resource.Error
        assertTrue(duplicateDailyCheckin(already.code, already.message))
        code = 500
        val notConfirmed = repo.checkIn().last() as Resource.Error
        assertFalse(duplicateDailyCheckin(notConfirmed.code, notConfirmed.message))
        code = 200
        body = """{"success":false}"""
        assertIsError(repo.checkIn().last())
        assertFalse(duplicateDailyCheckin(400, "请先完成个人信息"))
    }

    @Test fun checkinDoesNotFlashAnEnabledButtonWhenStatusIsUnknown() {
        val base = ProfileUiState()
        assertEquals(DailyCheckinDisplay.Reading, base.dailyCheckinDisplay())
        assertEquals(DailyCheckinDisplay.Retry, base.copy(checkinError = true).dailyCheckinDisplay())
        assertEquals(DailyCheckinDisplay.Available, base.copy(checkinKnown = true).dailyCheckinDisplay())
        assertEquals(DailyCheckinDisplay.Checking, base.copy(checkinKnown = true, isCheckingIn = true).dailyCheckinDisplay())
        assertEquals(DailyCheckinDisplay.Signed,
            base.copy(checkinKnown = true, isCheckedIn = true, checkinError = true).dailyCheckinDisplay())
    }

    @Test fun layoutAndMidnightBoundariesAreDeterministic() {
        val justBefore = Instant.parse("2026-12-31T15:59:58Z")
        assertEquals("2026-12-31", siteCheckinDay(justBefore))
        assertEquals(2000L, siteMidnightDelay(justBefore))
        assertEquals("2027-01-01", siteCheckinDay(justBefore.plusSeconds(2)))
        assertEquals(HomeShortcut.entries.toList(), homeShortcutLayout(360f, 76f).visible)
        val small = homeShortcutLayout(320f, 84f)
        assertEquals(listOf(HomeShortcut.Scan, HomeShortcut.Search), small.visible)
        assertEquals(listOf(HomeShortcut.Discover, HomeShortcut.Leaderboards), small.overflow)
        val largeText = homeShortcutLayout(360f, 146f)
        assertEquals(HomeShortcut.Scan, largeText.visible.single())
        assertEquals(HomeShortcut.entries.toSet(), (largeText.visible + largeText.overflow).toSet())
        assertEquals(listOf(0, 0, 1, 2, 2), listOf(-1, 0, 1, 2, 3).map(::stickerPage))
    }

    private fun assertIsError(value: Resource<*>) = assertTrue(value is Resource.Error)
}
