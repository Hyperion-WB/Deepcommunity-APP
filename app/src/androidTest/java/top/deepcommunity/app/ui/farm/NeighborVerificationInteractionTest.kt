package top.deepcommunity.app.ui.farm

import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

class NeighborVerificationInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val tickets = AtomicInteger()
    private val thefts = AtomicInteger()
    private val proof = "1745555555." + "a".repeat(32) + "." + "b".repeat(64)
    private val challenges = AtomicInteger()
    private val verifications = AtomicInteger()

    private fun arrange(challengeRequired: Boolean, oldServer: Boolean = false, challengeAtTicket: Boolean = false) {
        val mime = "application/json".toMediaType()
        val json = Json { ignoreUnknownKeys = true }
        val image = Bitmap.createBitmap(128, 42, Bitmap.Config.ARGB_8888).let { bitmap ->
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
        }
        val garden = """{"id":"friend","name":"模拟菜园","visitor_mode":"classic","plots":[{"plot_id":0,"crop_id":"carrot","progress":100,"can_steal":true}]}"""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            var status = 200
            var verificationHeader = false
            val body = when {
                path.endsWith("/neighbors") -> """{"neighbors":[$garden]}"""
                path.endsWith("/open") -> garden
                path.endsWith("/ticket") && request.method == "POST" -> {
                    val count = tickets.incrementAndGet()
                    val payload = json.parseToJsonElement(Buffer().apply { request.body!!.writeTo(this) }.readUtf8()).jsonObject
                    assertEquals("steal", payload["action"]?.jsonPrimitive?.content)
                    assertEquals("0", payload["plot_id"]?.jsonPrimitive?.content)
                    assertEquals(null, payload["ticket"])
                    when {
                        oldServer -> { status = 404; """{"detail":"Not found"}""" }
                        challengeAtTicket && count == 1 -> {
                            status = 429
                            verificationHeader = challengeRequired
                            """{"detail":"${if (challengeRequired) "请验证" else "普通限流，请稍后重试"}"}"""
                        }
                        else -> """{"ticket":"$proof"}"""
                    }
                }
                path.endsWith("/interact") -> {
                    val payload = json.parseToJsonElement(Buffer().apply { request.body!!.writeTo(this) }.readUtf8()).jsonObject
                    assertEquals(if (oldServer) null else proof, payload["ticket"]?.jsonPrimitive?.content)
                    val count = thefts.incrementAndGet()
                    if (!challengeAtTicket && count == 1) {
                        status = 429
                        verificationHeader = challengeRequired
                        """{"detail":"${if (challengeRequired) "请验证" else "普通限流，请稍后重试"}"}"""
                    } else """{"message":"模拟收获完成"}"""
                }
                path.endsWith("/script-verification") && request.method == "GET" -> {
                    challenges.incrementAndGet()
                    """{"challenge_id":"${"a".repeat(43)}","image":"data:image/png;base64,$image","expires_in":60,"attempts_remaining":3}"""
                }
                path.endsWith("/script-verification") && request.method == "POST" -> {
                    verifications.incrementAndGet()
                    """{"verified":true}"""
                }
                else -> error("Unexpected mock request: ${request.method} $path")
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("Fixture").code(status)
                .apply { if (verificationHeader) header("X-Farm-Challenge-Required", "1") }
                .body(body.toResponseBody(mime)).build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(mime)).build()
        val vm = NativeFarmNeighborsViewModel(retrofit)
        compose.setContent { DeepCommunityTheme { FarmNeighbors({}, { it }, {}, false, {}, vm) } }
        await("串门").performClick()
        await("偷菜").performClick()
        await("确认").performClick()
    }

    private fun await(text: String): SemanticsNodeInteraction {
        compose.waitUntil(30000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithText(text)
    }

    @Test fun challengeRequiresManualVerificationAndDoesNotReplayTheft() {
        arrange(true)
        await("菜园防脚本验证")
        compose.waitUntil(30000) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasSetTextAction()).performTextInput("ABCDE") // synthetic fixture only
        await("验证").performClick()
        await("验证成功，请手动重新尝试偷菜。")
        assertEquals(1, tickets.get())
        assertEquals(1, thefts.get())
        assertEquals(1, challenges.get())
        assertEquals(1, verifications.get())
        await("偷菜").performClick()
        await("确认").performClick()
        compose.waitUntil(30000) { thefts.get() == 2 }
        assertEquals(2, tickets.get())
    }

    @Test fun ordinaryRateLimitDoesNotOpenVerification() {
        arrange(false)
        await("普通限流，请稍后重试")
        compose.onNodeWithText("菜园防脚本验证").assertDoesNotExist()
        assertEquals(1, tickets.get())
        assertEquals(1, thefts.get())
        assertEquals(0, challenges.get())
        assertEquals(0, verifications.get())
    }
    @Test fun ticketChallengeDoesNotSubmitOrReplayUntilManualRetry() {
        arrange(true, challengeAtTicket = true)
        await("菜园防脚本验证")
        compose.waitUntil(30000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction()).performTextInput("ABCDE")
        await("验证").performClick()
        await("验证成功，请手动重新尝试偷菜。")
        assertEquals(1, tickets.get())
        assertEquals(0, thefts.get())
        assertEquals(1, challenges.get())
        assertEquals(1, verifications.get())
        await("偷菜").performClick()
        await("确认").performClick()
        compose.waitUntil(30000) { thefts.get() == 1 }
        assertEquals(2, tickets.get())
    }

    @Test fun ticketOrdinaryRateLimitDoesNotSubmitOrChallenge() {
        arrange(false, challengeAtTicket = true)
        await("普通限流，请稍后重试")
        compose.onNodeWithText("菜园防脚本验证").assertDoesNotExist()
        assertEquals(1, tickets.get())
        assertEquals(0, thefts.get())
        assertEquals(0, challenges.get())
        assertEquals(0, verifications.get())
    }

    @Test fun oldServerFallbackKeepsManualVerification() {
        arrange(true, oldServer = true)
        await("菜园防脚本验证")
        compose.waitUntil(30000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, tickets.get())
        assertEquals(1, thefts.get())
        assertEquals(1, challenges.get())
        assertEquals(0, verifications.get())
    }
}
