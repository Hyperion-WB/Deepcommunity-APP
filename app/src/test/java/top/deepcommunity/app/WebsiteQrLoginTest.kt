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
import top.deepcommunity.app.data.api.WebsiteQrApi
import top.deepcommunity.app.data.api.WebsiteQrScanRequest
import top.deepcommunity.app.data.api.WebsiteQrSessionRequest
import top.deepcommunity.app.ui.webauth.WebsiteQrFailure
import top.deepcommunity.app.ui.webauth.cleanQrDisplayName
import top.deepcommunity.app.ui.webauth.matchesWebsiteQrReview
import top.deepcommunity.app.ui.webauth.parseWebsiteQr
import top.deepcommunity.app.ui.webauth.validWebsiteQrSession
import top.deepcommunity.app.ui.webauth.websiteQrHttpFailure

class WebsiteQrLoginTest {
    private val token = "a".repeat(42) + "A"
    private val id = "A".repeat(22)
    private val valid = "https://deepcommunity.top/?qr_login=$token"

    @Test fun onlyExactDesktopWebsiteLoginUrlIsAccepted() {
        val code = parseWebsiteQr(valid)
        assertEquals(token, code?.scanToken)
        assertFalse(code.toString().contains(token))
        listOf("", token, valid.replace("https:", "http:"), valid.replace("https:", "file:"),
            valid.replace(".top/", ".com/"), valid.replace(".top/", ".top.evil.test/"),
            valid.replace("deepcommunity.top/", "deepcommunity.top@attacker.test/"),
            valid.replace("deepcommunity.top/", "attacker.test@deepcommunity.top/"),
            valid.replace(".top/", ".top:445/"), valid.replace("/?", "//?"),
            valid.replace("/?", "/redirect?"), valid + "#x", valid + "&redirect=evil.test",
            valid + "&qr_login=$token", valid.dropLast(1),
            valid.replace(token, "%61" + token.drop(1)), "$valid\n"
        ).forEach { assertNull(it, parseWebsiteQr(it)) }
    }

    @Test fun reviewMustMatchTheReturnedChallengeAndCurrentUser() {
        assertTrue(matchesWebsiteQrReview(id, "me", id, "me"))
        assertFalse(matchesWebsiteQrReview(id, "me", "B".repeat(22), "me"))
        assertFalse(matchesWebsiteQrReview(id, "me", id, "someone"))
        assertFalse(matchesWebsiteQrReview(id, "", id, ""))
        assertFalse(validWebsiteQrSession("session\n"))
        assertEquals("账号", cleanQrDisplayName("\u202E账号\r\n"))
    }

    @Test fun expiryPermissionAndRaceErrorsAreDistinct() {
        assertEquals(WebsiteQrFailure.SignedOut, websiteQrHttpFailure(401))
        assertEquals(WebsiteQrFailure.Denied, websiteQrHttpFailure(403))
        assertEquals(WebsiteQrFailure.Conflict, websiteQrHttpFailure(409))
        assertEquals(WebsiteQrFailure.Expired, websiteQrHttpFailure(410))
        assertEquals(WebsiteQrFailure.Unavailable, websiteQrHttpFailure(503))
    }

    @Test fun transportUsesOnlyTheThreePhoneEndpointsAndExactResponseFields() = runBlocking {
        val calls = mutableListOf<Request>()
        val json = "application/json".toMediaType()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request().also { calls.add(it) }
            val body = when (request.url.encodedPath) {
                "/api/auth/qr/scan" -> """{"session_id":"$id"}"""
                "/api/auth/qr/scan-info" -> """{"session_id":"$id","username":"me","nickname":"我"}"""
                "/api/auth/qr/confirm" -> """{"status":"confirmed"}"""
                else -> error("The phone must not invoke browser-side exchange/cancel.")
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(body.toResponseBody(json)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(Json.asConverterFactory(json)).build().create(WebsiteQrApi::class.java)
        val bearer = "Bearer synthetic-test-only"
        val scan = api.scan(bearer, WebsiteQrScanRequest(token)).body()!!
        assertEquals(id, scan.sessionId)
        val review = api.review(bearer, scan.sessionId).body()!!
        assertEquals("me", review.username)
        assertEquals("我", review.nickname)
        assertEquals(2, calls.size)
        assertEquals("confirmed", api.confirm(bearer, WebsiteQrSessionRequest(scan.sessionId)).body()?.status)
        assertEquals(listOf("POST", "GET", "POST"), calls.map { it.method })
        assertEquals(listOf(bearer, bearer, bearer), calls.map { it.header("Authorization") })
        assertEquals("""{"scan_token":"$token"}""", body(calls[0]))
        assertEquals("session_id=$id", calls[1].url.encodedQuery)
        assertEquals("""{"session_id":"$id"}""", body(calls[2]))
    }

    private fun body(request: Request): String = Buffer().apply { request.body!!.writeTo(this) }.readUtf8()
}
