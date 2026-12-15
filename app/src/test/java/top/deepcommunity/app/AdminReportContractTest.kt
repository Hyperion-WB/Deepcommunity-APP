package top.deepcommunity.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.data.api.AdminReportsApi
import top.deepcommunity.app.data.model.AdminReportDto
import top.deepcommunity.app.data.model.AdminReportReceipt
import top.deepcommunity.app.data.model.ReportDecision
import top.deepcommunity.app.data.model.ReportPermission
import top.deepcommunity.app.data.model.ReportQueue
import top.deepcommunity.app.data.model.createReportDecision
import top.deepcommunity.app.data.model.moderationEffect
import top.deepcommunity.app.data.model.optionalReportNote
import top.deepcommunity.app.data.model.reportEvidenceUrl
import top.deepcommunity.app.data.model.reportPermission
import top.deepcommunity.app.data.model.reportPostId
import top.deepcommunity.app.data.model.reportReceiptStatus

class AdminReportContractTest {
    private val id = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
    private val fixture = """{"id":4,"target_type":"post","target_id":"$id","reason_type":"spam",
        "description":"example","status":"pending","created_at":"2026-12-20T00:00:00Z"}"""

    @Test fun actualRetrofitContractUsesServerPathsPaginationAndQueryDecision() = runBlocking {
        val requests = mutableListOf<Request>()
        val jsonType = "application/json".toMediaType()
        val api = Retrofit.Builder().baseUrl("https://fixture.invalid/")
            .client(OkHttpClient.Builder().addInterceptor { chain ->
                val request = chain.request()
                requests += request
                val result = when (request.url.encodedPath) {
                    "/api/admin/reports" -> "[$fixture]"
                    "/api/admin/reports/pending-count" -> """{"count":45}"""
                    "/api/admin/reports/4" -> fixture
                    "/api/admin/reports/4/resolve" -> """{"status":"rejected","idempotent":true}"""
                    else -> error("Unexpected local request")
                }
                okhttp3.Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .message("fixture").code(200).body(result.toResponseBody(jsonType)).build()
            }.build())
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory(jsonType))
            .build().create(AdminReportsApi::class.java)
        val bearer = "Bearer fixture"
        assertEquals(4L, api.page(bearer, "pending", 21, 40).body()!!.single().id)
        assertEquals(45, api.pendingCount(bearer).body()!!.count)
        assertEquals(id, api.detail(bearer, 4).body()!!.targetId)
        assertTrue(api.decide(bearer, 4, "reject", "核对 & 复检").body()!!.idempotent)
        assertTrue(requests.all { it.header("Authorization") == bearer && it.url.host == "fixture.invalid" })
        assertEquals("pending", requests.first().url.queryParameter("status"))
        assertEquals("21", requests.first().url.queryParameter("limit"))
        assertEquals("40", requests.first().url.queryParameter("offset"))
        val decision = requests.last()
        assertEquals("POST", decision.method)
        assertEquals(0L, decision.body?.contentLength())
        assertEquals("reject", decision.url.queryParameter("action"))
        assertEquals("核对 & 复检", decision.url.queryParameter("note"))
    }

    @Test fun onlyServerDecisionRolesAndPendingKnownTargetsCanPrepareConfirmation() {
        val post = Json.decodeFromString<AdminReportDto>(fixture)
        for (role in listOf("super_admin", "admin", "moderator")) {
            assertEquals(ReportPermission.Decide, reportPermission(role))
            assertEquals(4L, createReportDecision(reportPermission(role), post, ReportDecision.RemoveContent, "")?.reportId)
        }
        assertEquals(ReportPermission.Read, reportPermission("auditor"))
        assertNull(createReportDecision(reportPermission("auditor"), post, ReportDecision.Reject, ""))
        assertNull(createReportDecision(reportPermission("member"), post, ReportDecision.Reject, ""))
        assertNull(createReportDecision(ReportPermission.Decide, post.copy(status = "resolved"), ReportDecision.RemoveContent, ""))
        assertNull(createReportDecision(ReportPermission.Decide, post.copy(targetType = "user"), ReportDecision.RemoveContent, ""))
        assertTrue(moderationEffect("post", ReportDecision.RemoveContent).contains("50 经验"))
        assertFalse(moderationEffect("comment", ReportDecision.RemoveContent).contains("50 经验"))
    }

    @Test fun validatedNotesAndActualIdempotentStatusNeverInventAnotherDecision() {
        val post = Json.decodeFromString<AdminReportDto>(fixture)
        assertEquals("x", optionalReportNote("  x "))
        assertNotNull(optionalReportNote("🐟".repeat(500)))
        assertNull(optionalReportNote("🐟".repeat(501)))
        val confirm = createReportDecision(ReportPermission.Decide, post, ReportDecision.RemoveContent, "理由")!!
        assertEquals(ReportQueue.Resolved, reportReceiptStatus(confirm, AdminReportReceipt("resolved")))
        assertNull(reportReceiptStatus(confirm, AdminReportReceipt("rejected")))
        assertEquals(ReportQueue.Rejected, reportReceiptStatus(confirm, AdminReportReceipt("rejected", idempotent = true)))
        assertNull(reportReceiptStatus(confirm, AdminReportReceipt("pending", idempotent = true)))
    }

    @Test fun evidenceAndNativePostLinksUseOnlyDeclaredSiteTargets() {
        val post = Json.decodeFromString<AdminReportDto>(fixture)
        assertEquals(id, reportPostId(post))
        assertNull(reportPostId(post.copy(targetType = "comment")))
        assertNull(reportPostId(post.copy(targetId = "../escape")))
        assertEquals("https://deepcommunity.top/uploads/2026/12/example.webp", reportEvidenceUrl("/uploads/2026/12/example.webp"))
        for (url in listOf("//outside.invalid/a.png", "https://outside.invalid/a.webp", "/uploads/../a.png",
            "/uploads/a.svg", "/uploads/%2e%2e/a.png", "/uploads/a.png?token=example")) {
            assertNull(url, reportEvidenceUrl(url))
        }
    }
}
