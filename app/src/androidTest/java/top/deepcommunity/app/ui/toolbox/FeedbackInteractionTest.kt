package top.deepcommunity.app.ui.toolbox

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.api.CommunityApi
import top.deepcommunity.app.data.repository.CommunityRepository

class FeedbackInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val release = CountDownLatch(1)
    private val started = CountDownLatch(1)

    private fun step(label: String) {
        android.util.Log.i("FeedbackQA", label)
    }

    private val rotation = InstrumentationRegistry.getArguments().getString("feedbackRotation")?.toIntOrNull() ?: 0

    private fun launch(delayFirst: Boolean = false) {
        if (rotation != 0) {
            compose.runOnUiThread {
                compose.activity.requestedOrientation = if (rotation == 1) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
            compose.waitUntil(20000) {
                compose.activity.window.decorView.display?.rotation == rotation &&
                    compose.activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            }
        }
        val json = Json { ignoreUnknownKeys = true }
        val mime = "application/json".toMediaType()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val path = request.url.encodedPath
            val page = request.url.queryParameter("page")
            step(request.method + " " + path)
            if (delayFirst && path.endsWith("/a/comments")) {
                started.countDown()
                release.await(60, TimeUnit.SECONDS)
            }
            val response = when {
                request.method == "POST" -> {
                    started.countDown()
                    check(release.await(60, TimeUnit.SECONDS))
                    """{"id":"new","content":"sent","username":"test"}"""
                }
                path.endsWith("/b/comments") -> """{"items":[{"id":"b1","content":"only B"}]}"""
                path.endsWith("/a/comments") && page == "2" ->
                    """{"items":[{"id":"a1","content":"first"},{"id":"a2","content":"second"}]}"""
                path.endsWith("/a/comments") ->
                    """{"items":[{"id":"a1","content":"first"}],"has_more":true}"""
                else -> """[{"id":"a","title":"Alpha","content":"Example A"},{"id":"b","title":"Beta","content":"Example B"}]"""
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(response.toResponseBody(mime)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(mime)).build().create(CommunityApi::class.java)
        val vm = ToolboxViewModel(CommunityRepository(api, json))
        step("mount")
        compose.setContent { DeepCommunityTheme { FeedbackScreen({}, vm) } }
        awaitText("Alpha").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        if (!delayFirst) awaitText("first")
    }

    private fun awaitText(value: String): SemanticsNodeInteraction {
        step("waiting for " + value)
        compose.waitUntil(30000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithText(value)
    }

    private fun screenshot() {
        step("screenshot")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.waitForIdle()
        val file = File(instrumentation.targetContext.filesDir, "feedback.png")
        val screen = instrumentation.uiAutomation.takeScreenshot()
        if (rotation != 0) check(screen.width > screen.height)
        step("capture " + screen.width + "x" + screen.height + " rotation=" + rotation)
        file.outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun dismissingASlowDiscussionCannotPopulateAnotherOne() {
        launch(delayFirst = true)
        try {
            compose.waitUntil(30000) { started.count == 0L }
            compose.waitForIdle()
            step("closing")
            compose.onNodeWithContentDescription("关闭讨论").performClick()
            compose.waitUntil(20000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
            // A short landscape viewport may not compose the next card until scrolled.
            compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("Alpha")))
                .performScrollToIndex(1)
            awaitText("Beta").performScrollTo().performClick()
            awaitText("only B")
        } finally {
            release.countDown()
        }
        compose.waitForIdle()
        compose.onNodeWithText("first").assertDoesNotExist()
        compose.onNodeWithText("only B").assertExists()
    }

    @Test fun pagesAndRetainsEditsDuringSend() {
        launch()
        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("first")))
            .performScrollToIndex(2)
        awaitText("加载更多").performScrollTo().performClick()
        awaitText("second").performScrollTo()
        compose.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("second"))).performScrollToIndex(2)
        compose.onAllNodesWithText("first").assertCountEquals(1)
        screenshot()
        val input = compose.onNode(hasSetTextAction())
        step("editing")
        input.performTextReplacement("one")
        compose.onNodeWithContentDescription("发送评论").performClick()
        try {
            compose.waitUntil(30000) { started.count == 0L }
            input.performTextReplacement("two")
        } finally {
            release.countDown()
        }
        compose.onNodeWithContentDescription("发送评论").let { send ->
            compose.waitUntil(30000) { compose.onAllNodes(hasContentDescription("发送评论") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            send.assertIsEnabled()
        }
        input.assertTextContains("two")
    }
}
