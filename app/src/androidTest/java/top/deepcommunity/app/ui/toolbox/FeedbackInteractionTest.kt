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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.api.CommunityApi
import top.deepcommunity.app.data.model.FeedbackCreateRequest
import top.deepcommunity.app.data.model.FeedbackItemDto
import top.deepcommunity.app.data.repository.CommunityRepository

class FeedbackInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val release = CountDownLatch(1)
    private val started = CountDownLatch(1)
    private val createRequests = CopyOnWriteArrayList<FeedbackCreateRequest>()
    private val acceptedFeedback = AtomicReference<FeedbackItemDto?>(null)
    private val acceptedRefreshQueries = CopyOnWriteArrayList<Pair<String?, String?>>()

    private fun step(label: String) {
        android.util.Log.i("FeedbackQA", label)
    }

    private val rotation = InstrumentationRegistry.getArguments().getString("feedbackRotation")?.toIntOrNull() ?: 0

    private fun launchScreen(delayFirst: Boolean = false, failFirstCreate: Boolean = false) {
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
            var status = 200
            val response = when {
                request.method == "POST" && path.endsWith("/api/feedbacks") -> {
                    val body = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
                    val submitted = json.decodeFromString(FeedbackCreateRequest.serializer(), body)
                    createRequests.add(submitted)
                    if (failFirstCreate && createRequests.size == 1) {
                        started.countDown()
                        check(release.await(60, TimeUnit.SECONDS))
                        status = 422
                        """{"detail":"synthetic validation failure"}"""
                    } else {
                        status = 201
                        val created = FeedbackItemDto(
                            id = "created-feedback",
                            title = submitted.title,
                            content = submitted.content,
                            feedbackType = submitted.feedbackType
                        )
                        acceptedFeedback.set(created)
                        json.encodeToString(FeedbackItemDto.serializer(), created)
                    }
                }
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
                else -> {
                    val baseline = """[{"id":"a","title":"Alpha","content":"Example A"},{"id":"b","title":"Beta","content":"Example B"}]"""
                    val created = acceptedFeedback.get()
                    if (created == null) baseline else {
                        acceptedRefreshQueries.add(request.url.queryParameter("sort_by") to page)
                        "[" + json.encodeToString(FeedbackItemDto.serializer(), created) + "," + baseline.drop(1)
                    }
                }
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status).message(if (status < 400) "OK" else "Invalid")
                .body(response.toResponseBody(mime)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(json.asConverterFactory(mime)).build().create(CommunityApi::class.java)
        val vm = ToolboxViewModel(CommunityRepository(api, json))
        step("mount")
        compose.setContent { DeepCommunityTheme { FeedbackScreen({}, vm) } }
        awaitText("Alpha")
    }

    private fun launch(delayFirst: Boolean = false) {
        launchScreen(delayFirst)
        awaitText("Alpha").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        if (!delayFirst) awaitText("first")
    }

    private fun openCreateDialog() {
        step("open feedback +")
        compose.onNodeWithContentDescription("提交反馈").performClick()
        awaitText("提交反馈或建议").assertExists()
        compose.onNodeWithText("提交").assertIsNotEnabled()
    }

    private fun createField(name: String): SemanticsNodeInteraction =
        compose.onNodeWithTag("feedback-create-" + name).performScrollTo()

    private fun awaitText(value: String): SemanticsNodeInteraction {
        step("waiting for " + value)
        compose.waitUntil(30000) { compose.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNodeWithText(value)
    }

    private fun screenshot(name: String = "feedback.png") {
        step("screenshot")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        compose.waitForIdle()
        val file = File(instrumentation.targetContext.filesDir, name)
        val screen = instrumentation.uiAutomation.takeScreenshot()
        if (rotation != 0) check(screen.width > screen.height)
        step("capture " + screen.width + "x" + screen.height + " rotation=" + rotation)
        file.outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Mounting the actual + dialog catches any nested vertical scroll crash. */
    @Test fun createDialogOpensFromToolbarAndCanBeDismissedAndReopened() {
        launchScreen()
        openCreateDialog()
        screenshot("feedback-create.png")
        createField("title").performTextReplacement("未提交的标题")
        createField("content").performTextReplacement("未提交的反馈详细说明")
        compose.onNodeWithText("取消").performClick()
        compose.waitUntil(30000) {
            compose.onAllNodesWithText("提交反馈或建议").fetchSemanticsNodes().isEmpty()
        }
        assertEquals(0, createRequests.size)
        openCreateDialog()
        compose.onNodeWithText("未提交的标题").assertDoesNotExist()
        compose.onNodeWithText("提交").assertIsNotEnabled()
        compose.onNodeWithText("取消").performClick()
        awaitText("Alpha")
    }

    @Test fun createFeedbackKeepsDraftOnFailureThenSubmitsAndRefreshes() {
        launchScreen(failFirstCreate = true)
        // Exercise insertion into the existing latest list rather than relying
        // on sort changes to reset its stable-key scroll position.
        compose.onNodeWithText("最新发布").performClick()
        awaitText("Alpha")
        compose.onNodeWithTag("feedback-list").performScrollToIndex(1)
        awaitText("Beta")
        openCreateDialog()
        compose.onNode(hasText("Bug 反馈") and hasAnyAncestor(hasTestTag("feedback-create-form")))
            .performScrollTo().performClick()
        val title = "测试新增反馈"
        val body = "这是用于回归的反馈详细说明"
        createField("title").performTextReplacement(title)
        compose.onNodeWithText("提交").assertIsNotEnabled()
        createField("content").performTextReplacement(body)
        try {
            compose.onNodeWithText("提交").assertIsEnabled().performClick()
            compose.waitUntil(30000) { started.count == 0L }
            awaitText("提交中…").assertIsNotEnabled()
            step("busy submit disabled")
            compose.onNodeWithText("取消").assertIsNotEnabled()
            step("busy cancel disabled")
            assertEquals(1, createRequests.size)
        } catch (failure: Throwable) {
            // Preserve the original assertion/exception before ActivityScenario
            // closes, since a separate runtime teardown failure can obscure it.
            android.util.Log.e("FeedbackQA", "first submit before release", failure)
            throw failure
        } finally {
            release.countDown()
        }
        step("first response released")
        compose.waitUntil(30000) {
            compose.onAllNodes(hasText("提交") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        awaitText("synthetic validation failure").performScrollTo().assertIsDisplayed()
        step("validation shown")
        createField("title").assertTextContains(title)
        createField("content").assertTextContains(body)
        step("draft retained; retry submit")
        compose.onNodeWithText("提交").assertIsEnabled().performClick()
        compose.waitUntil(30000) {
            compose.onAllNodesWithText("提交反馈或建议").fetchSemanticsNodes().isEmpty()
        }
        // Require an actual refreshed first page, not just a local success
        // receipt. The new card must first be composed automatically despite
        // the old scroll anchor, then the lazy list can scroll to it for a
        // visible assertion on the shortest landscape viewport.
        compose.waitUntil(30000) { acceptedRefreshQueries.any { it == ("latest" to "1") } }
        step("authoritative refresh received")
        awaitText(title).assertExists()
        compose.onNodeWithTag("feedback-list").performScrollToIndex(0)
        awaitText(title).performScrollTo().assertIsDisplayed()
        val expected = FeedbackCreateRequest("bug", title, body)
        assertEquals(listOf(expected, expected), createRequests.toList())
        step("submission and both request payload assertions passed; settling activity")
        // Leave exactly the same real screen mounted for ActivityScenario's
        // destruction; never suppress teardown failures or skip the lifecycle.
        compose.waitForIdle()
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
