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
import top.deepcommunity.app.data.api.AuthApi
import top.deepcommunity.app.data.api.MobileAnnouncementWrite
import top.deepcommunity.app.data.api.MobileModerationApi
import top.deepcommunity.app.data.api.RestoreCounts
import top.deepcommunity.app.ui.admin.MobileAdminError
import top.deepcommunity.app.ui.admin.MobileModerationController
import top.deepcommunity.app.ui.admin.OpsFilter
import top.deepcommunity.app.ui.admin.RecoveryAccountStatus
import top.deepcommunity.app.ui.admin.RestoreDecision
import top.deepcommunity.app.ui.admin.adminDisplayTime
import top.deepcommunity.app.ui.admin.canEnterMobileModeration
import top.deepcommunity.app.ui.admin.canUseRootModeration

class MobileModerationContractTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val media = "application/json".toMediaType()
    private val calls = arrayListOf<Request>()

    private fun controller(fixture: (Request) -> Pair<Int, String>): MobileModerationController {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            calls += req
            val (status, payload) = fixture(req)
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(status).message("offline fixture")
                .body(payload.toResponseBody(media)).build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://fixture.deepcommunity.invalid/").client(http)
            .addConverterFactory(json.asConverterFactory(media)).build()
        return MobileModerationController(retrofit, retrofit.create(AuthApi::class.java), json)
    }

    @Test fun nativeAccessIsNarrowerThanServerStaffListAndRootToolsAreExact() {
        assertTrue(canEnterMobileModeration("admin"))
        assertTrue(canEnterMobileModeration("super_admin"))
        assertTrue(canUseRootModeration("super_admin"))
        listOf("moderator", "auditor", "root", "member", null).forEach { assertFalse(canEnterMobileModeration(it)) }
        listOf("admin", "moderator", "auditor", "root", "member", null).forEach { assertFalse(canUseRootModeration(it)) }
    }

    @Test fun freshRoleIsReadFromAuthenticatedServerIdentity() = runBlocking {
        val api = controller { 200 to """{"id":"u","username":"staff","role":"auditor"}""" }
        assertEquals("auditor", api.verifiedRole())
        assertEquals("/api/auth/me", calls.single().url.encodedPath)
        assertFalse(canEnterMobileModeration(api.verifiedRole()))
    }

    @Test fun usesRealCursorLogAndOnlyModelsSafeProjection() = runBlocking {
        val api = controller {
            200 to """{"items":[{"id":"16","operator":"staff","action":"restore_user","created_at":"2026-12-13T18:01:00Z","ip_address":"private","reason":"private"}],"has_more":true,"labels":{"restore_user":"恢复账号"}}"""
        }
        val page = api.operationLog(OpsFilter("restore_user", "@staff", "2026-12-14", "2026-12-15"), before = 19)
        assertEquals("恢复账号", page.labels["restore_user"])
        assertTrue(page.hasMore)
        assertEquals("16", page.items.single().id)
        assertEquals("2026-12-14 02:01", adminDisplayTime(page.items.single().at))
        val url = calls.single().url
        assertEquals("/api/admin/operation-log", url.encodedPath)
        assertEquals("staff", url.queryParameter("operator"))
        assertEquals("restore_user", url.queryParameter("action"))
        assertEquals("2026-12-14", url.queryParameter("day_from"))
        assertEquals("2026-12-15", url.queryParameter("day_until"))
        assertEquals("19", url.queryParameter("before_id"))
        assertEquals("20", url.queryParameter("size"))
        assertFalse(page.items.single().toString().contains("private"))
    }

    @Test fun accountCandidatesUseOnlyTheRequestedDeactivationType() = runBlocking {
        val api = controller { 200 to """[{"id":"u","username":"someone","status":"deleting","email":"private@fixture.invalid"}]""" }
        val result = api.recoveryAccounts(RecoveryAccountStatus.Deleting, " someone ", 2)
        assertEquals("someone", result.single().username)
        assertFalse(result.single().toString().contains("private"))
        val url = calls.single().url
        assertEquals("/api/admin/users", url.encodedPath)
        assertEquals("deleting", url.queryParameter("status"))
        assertEquals("someone", url.queryParameter("search"))
        assertEquals("40", url.queryParameter("offset"))
    }

    @Test fun staleRestorePlanNeverSendsPost() = runBlocking {
        val api = controller { 200 to """{"published":2,"scheduled":0,"draft":5}""" }
        assertEquals(RestoreDecision.Changed(RestoreCounts(2, 0, 5)), api.confirmRestore("u", RestoreCounts(2, 1, 4)))
        assertEquals("GET", calls.single().method)
        assertTrue(calls.single().url.encodedPath.endsWith("/u/restore-preview"))
    }

    @Test fun matchingPreviewSendsRestoreAndUsesServerReportedOutcome() = runBlocking {
        val api = controller {
            if (it.method == "GET") 200 to """{"published":2,"scheduled":1,"draft":4}"""
            else 200 to """{"success":true,"counts":{"published":2,"scheduled":0,"draft":5}}"""
        }
        val result = api.confirmRestore("u", RestoreCounts(2, 1, 4))
        assertEquals(RestoreDecision.Restored(RestoreCounts(2, 0, 5)), result)
        assertEquals(listOf("GET", "POST"), calls.map { it.method })
        assertEquals("/api/admin/users/u/restore", calls.last().url.encodedPath)
    }

    @Test fun announcesInactiveDraftExplicitlyAndNeverTogglesStaleState() = runBlocking {
        val api = controller {
            val entry = """{"id":9,"title":"节日","content":"通知","level":"info","is_active":false}"""
            if (it.method == "POST") 200 to entry else 200 to "[$entry]"
        }
        val saved = api.createAnnouncement(MobileAnnouncementWrite("节日", "通知", "info", false))
        assertFalse(saved.active)
        val buffer = Buffer()
        calls.first().body!!.writeTo(buffer)
        assertTrue(buffer.readUtf8().contains("\"is_active\":false"))
        val err = runCatching { api.toggleAnnouncement(9, expected = true) }.exceptionOrNull()
        assertEquals(409, (err as? MobileAdminError)?.status)
        assertEquals(listOf("POST", "GET"), calls.map { it.method })
        assertTrue(calls.all { it.url.encodedPath == "/api/admin/announcements" })
    }

    @Test fun validatesDatesLocallyAndRefusesInvertedRanges() {
        assertNull(OpsFilter(from = "2024-02-29", until = "2024-03-01").validation())
        assertNotNull(OpsFilter(from = "2025-02-29").validation())
        assertNotNull(OpsFilter(from = "2026-12-16", until = "2026-12-15").validation())
        assertNotNull(OpsFilter(until = "0000-01-01").validation())
        assertNotNull(OpsFilter(from = "12/13/26").validation())
    }
}
