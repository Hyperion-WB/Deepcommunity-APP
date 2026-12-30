package top.deepcommunity.app.core.designsystem.component

import android.graphics.Bitmap
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.SavedStateHandle
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.api.ScratchApi
import top.deepcommunity.app.ui.farm.*
import retrofit2.Response
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.ui.chat.GroupActionChip
import top.deepcommunity.app.ui.chat.GroupControl
import top.deepcommunity.app.ui.chat.groupComposerIconOnly

class DockProjectionUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun stage(message: String) { Log.i("DockQA", message) }

    private fun checkDisplay() {
        val args = InstrumentationRegistry.getArguments()
        val width = args.getString("dockWidth")?.toInt() ?: return
        val rotation = args.getString("feedbackRotation")!!.toInt()
        val height = if (width == 960) 640 else 860
        // The fixture Activity has no fixed orientation. Match the existing
        // FeedbackInteractionTest: request the explicit rotation and wait for
        // the real display to settle before asserting its geometry.
        if (rotation != 0) {
            compose.runOnUiThread {
                compose.activity.requestedOrientation = if (rotation == 1)
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            }
            compose.waitUntil(20000) {
                compose.activity.window.decorView.display?.rotation == rotation &&
                    compose.activity.resources.configuration.orientation ==
                    android.content.res.Configuration.ORIENTATION_LANDSCAPE
            }
        }
        compose.runOnIdle {
            val activity = compose.activity
            val display = requireNotNull(activity.window.decorView.display)
            val pixels = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getRealSize(pixels)
            val config = activity.resources.configuration
            val night = config.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            stage("display=$pixels rotation=${display.rotation} density=${config.densityDpi} font=${config.fontScale} night=$night")
            assertEquals(rotation, display.rotation)
            assertEquals(if (rotation == 0) width else height, pixels.x)
            assertEquals(if (rotation == 0) height else width, pixels.y)
            assertEquals(160, config.densityDpi)
            assertEquals(args.getString("dockFont")!!.toFloat(), config.fontScale, .01f)
            assertEquals(args.getString("dockNight") == "yes", night == android.content.res.Configuration.UI_MODE_NIGHT_YES)
            assertTrue(activity.window.decorView.isHardwareAccelerated)
        }
    }

    // Request only the rendered window region. Never capture the entire display
    // and crop a second bitmap. Each request completes before the next mutation.
    private fun capture(name: String, node: SemanticsNodeInteraction): Bitmap {
        stage("$name waiting for idle")
        compose.waitForIdle()
        val bounds = node.fetchSemanticsNode().boundsInWindow
        val rect = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        if (name == "expanded") {
            // Match the 428dp cap on the centred shell, even on the tablet.
            val maxWidth = (428 * compose.density.density).roundToInt()
            if (rect.width() > maxWidth) {
                rect.left = rect.centerX() - maxWidth / 2
                rect.right = rect.left + maxWidth
            }
        }
        stage("$name source=$rect")
        val bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        val committed = CountDownLatch(1)
        val window = compose.activity.window
        compose.runOnUiThread {
            val view = window.decorView
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                view.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
                view.invalidate()
            } else view.postOnAnimation { committed.countDown() }
        }
        check(committed.await(10, TimeUnit.SECONDS)) { "$name frame commit timed out" }
        stage("$name copying")
        val copied = CountDownLatch(1)
        var status = -1
        PixelCopy.request(window, rect, bitmap, { result ->
            status = result
            copied.countDown()
        }, Handler(Looper.getMainLooper()))
        check(copied.await(10, TimeUnit.SECONDS)) { "$name PixelCopy timed out" }
        assertEquals("$name PixelCopy", PixelCopy.SUCCESS, status)
        InstrumentationRegistry.getInstrumentation().targetContext.openFileOutput("$name.png", 0).use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        stage("$name saved ${bitmap.width}x${bitmap.height}")
        return bitmap
    }

    @Test fun scratchRequiresConfirmationAndRevealsTheServerReceipt() {
        checkDisplay()
        var purchases = 0
        var reveals = 0
        var pending: ScratchTicket? = null
        val visible = mutableStateOf(true)
        lateinit var controllerRef: ScratchController
        val snapshot = ScratchStatus(1, listOf(ScratchTier(200, 12, 6000, 9000)),
            1200, emptyMap(), 0, 20000, 3, 350)
        val fixture = ScratchTicket("ticket", 200, listOf(1, 2, 21, 22, 23),
            List(12) { ScratchCell(0, 0) }, 0, 0, false)
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?) = Response.success(snapshot.copy(pending = pending))
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> {
                purchases++
                pending = fixture.copy(id = request.request_id)
                return Response.success(snapshot.copy(pending = pending))
            }
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> {
                reveals++
                assertEquals(pending?.id, id)
                if (reveals == 1) throw java.io.IOException("weak network")
                pending = null
                return Response.success(snapshot.copy(ticket = fixture.copy(id = id, revealed = true,
                    cells = (1..12).map { ScratchCell(it, 100) }, net = 200, matches = 2)))
            }
            override suspend fun scratchCells(session: EditorSession, id: String, request: ScratchCells): Response<ScratchCellReply> {
                val old = checkNotNull(pending)
                assertEquals(id, old.id)
                val marks = (old.scratched + request.indices).distinct().sorted()
                val confirmed = old.copy(scratched = marks, cells = old.cells.mapIndexed { i, cell ->
                    if (i in marks) ScratchCell(i + 1, 100) else cell
                })
                pending = confirmed
                return Response.success(ScratchCellReply(confirmed))
            }
            override suspend fun scratchRevealBatch(session: EditorSession, id: String): Response<ScratchStatus> = error("unexpected")
            override suspend fun scratchGroups(session: EditorSession): Response<List<top.deepcommunity.app.data.model.GroupRoomDto>> =
                error("unexpected")
            override suspend fun scratchShare(session: EditorSession, id: String, request: ScratchShare): Response<ScratchShareResult> =
                error("unexpected")
        }
        compose.setContent {
            DeepCommunityTheme {
                val scope = rememberCoroutineScope()
                val controller = remember { ScratchController(api, SavedStateHandle(),
                    { EditorSession(1) }, { "fixture" }, scope, {}) }
                androidx.compose.runtime.SideEffect { controllerRef = controller }
                androidx.compose.material3.Surface { if (visible.value) ScratchPanel(controller) }
            }
        }
        compose.onNodeWithText("购买一张", substring = true).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0, purchases) }
        compose.onNodeWithText("确认购买").performClick()
        val grid = compose.onNodeWithTag("scratch-grid")
        grid.performScrollTo().performTouchInput { swipeLeft() }
        lateinit var before: LongArray
        compose.runOnIdle {
            before = controllerRef.masksFor(checkNotNull(pending))
            assertTrue(before.any { it != 0L })
        }
        compose.onNodeWithText("一键刮开", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("连接中断，刮开结果尚未确认，可重试").assertExists()
        compose.runOnIdle {
            assertEquals(1, reveals)
            visible.value = false
        }
        compose.waitForIdle()
        compose.runOnIdle { visible.value = true }
        compose.waitForIdle()
        compose.runOnIdle {
            assertArrayEquals(before, controllerRef.masksFor(checkNotNull(pending)))
            assertEquals(1, reveals) // Reopening does not replay any write.
        }
        compose.onNodeWithText("一键刮开", substring = true).performScrollTo().performClick()
        compose.onNodeWithText("命中 2 格 · 已入账 200 金币").assertExists()
        grid.performScrollTo()
        capture("scratch", grid).recycle()
        compose.runOnIdle { assertEquals(1, purchases); assertEquals(2, reveals) }
    }

    @Test fun homeActionsKeepOneAlignedTouchRow() {
        checkDisplay()
        var settings = 0
        var shortcuts = 0
        compose.setContent {
            DeepCommunityTheme {
                Box(Modifier.fillMaxWidth().background(androidx.compose.material3.MaterialTheme.colorScheme.background)
                    .testTag("home-toolbar")) {
                    top.deepcommunity.app.ui.home.HomeChrome(
                        searching = false, openSettings = { settings++ }, settingsOpen = false, reload = {},
                        scan = { shortcuts++ }, discover = {}, search = {}, leaderboards = {}
                    )
                }
            }
        }
        val left = compose.onNodeWithContentDescription("打开设置")
        left.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        val scan = hasContentDescription("扫码登录网站")
        val direct = compose.onAllNodes(scan).fetchSemanticsNodes().isNotEmpty()
        val right = if (direct) compose.onNode(scan) else compose.onNodeWithContentDescription("更多首页快捷操作")
        right.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        assertEquals(left.fetchSemanticsNode().boundsInRoot.center.y,
            right.fetchSemanticsNode().boundsInRoot.center.y, 1f)
        capture("home-toolbar", compose.onNodeWithTag("home-toolbar")).recycle()
        left.performClick()
        right.performClick()
        if (!direct) compose.onNodeWithText("扫码登录网站").performClick()
        compose.runOnIdle { assertEquals(1, settings); assertEquals(1, shortcuts) }
    }

    @Test fun leftSampleFollowsScrollAndExpandDoesNotNavigate() {
        checkDisplay()
        stage("composing")
        val shifted = mutableStateOf(false)
        val mask = mutableStateOf(false)
        var navigations = 0
        var toolTaps = 0
        var sampling = false
        compose.setContent {
            DeepCommunityTheme {
                val scene = rememberDockBackdrop()
                val visibility = rememberDockVisibility(MainTab.HOME)
                androidx.compose.runtime.SideEffect { sampling = scene != null }
                Box(Modifier.fillMaxSize().testTag("window")) {
                    Box(Modifier.matchParentSize().nestedScroll(visibility).dockSource(scene)
                        .background(Color(0xff344456)).drawBehind {
                            val x = if (shifted.value) size.width - 96.dp.toPx() else 0f
                            drawRect(Color(0xffff8235), Offset(x, 0f), Size(96.dp.toPx(), size.height))
                        }.verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.fillMaxWidth().height(2600.dp))
                    }
                    // Block direct transmission. Only the sampled layer can now
                    // respond to the stripe moving away from the left edge.
                    if (mask.value) Box(Modifier.matchParentSize().background(Color.Gray))
                    DockVisibilityFrame(visibility, Modifier.align(Alignment.BottomCenter).testTag("dock")) {
                        GlassFloatingNavigationBar(MainTab.HOME, visibility, { navigations++ }, backdrop = scene)
                    }
                    androidx.compose.runtime.CompositionLocalProvider(LocalChromeScene provides scene) {
                        GlassIconButton(onClick = { toolTaps++ }, modifier = Modifier.align(Alignment.TopStart)
                            .testTag("glass-tool"), liveGlass = true) {
                            androidx.compose.material3.Text("＋")
                        }
                    }
                }
            }
        }
        val window = compose.onNodeWithTag("window")
        capture("expanded", compose.onNodeWithTag("dock")).recycle()
        compose.runOnIdle { assertTrue("GPU sampling unavailable", sampling) }
        stage("swipe")
        window.performTouchInput {
            // Exercise nested scrolling without a screen-height-dependent fling.
            swipe(start = center, end = center - Offset(0f, 96.dp.toPx()), durationMillis = 480L)
        }
        stage("settling")
        val ball = compose.onNodeWithContentDescription("首页")
        ball.assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp)
        capture("collapsed", ball).recycle()
        val bounds = ball.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.left < bounds.width)
        compose.runOnIdle { mask.value = true }
        val before = capture("stripe-left", ball)
        val tool = compose.onNodeWithTag("glass-tool").assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        val toolBounds = tool.fetchSemanticsNode().boundsInRoot
        val beforeTool = capture("tool-left", tool)
        compose.runOnIdle { shifted.value = true }
        val after = capture("stripe-right", ball)
        val afterTool = capture("tool-right", tool)
        var toolChanged = 0
        for (dx in -10..10) for (dy in -10..10) {
            val x = beforeTool.width / 2 + dx
            val y = beforeTool.height / 2 + dy
            val delta = android.graphics.Color.red(beforeTool.getPixel(x, y)) - android.graphics.Color.red(afterTool.getPixel(x, y))
            if (delta > 3) toolChanged++
        }
        beforeTool.recycle()
        afterTool.recycle()
        stage("tool changed=$toolChanged of 441")
        assertTrue("fixed button did not reflect its scene", toolChanged > 30)
        assertEquals(toolBounds, tool.fetchSemanticsNode().boundsInRoot)
        tool.performClick()
        compose.runOnIdle { assertEquals(1, toolTaps) }
        var changed = 0
        for (dx in -16..16) for (dy in -16..16) {
            val x = before.width / 2 + dx
            val y = before.height / 2 + dy
            val delta = android.graphics.Color.red(before.getPixel(x, y)) - android.graphics.Color.red(after.getPixel(x, y))
            if (delta > 8) changed++
        }
        before.recycle()
        after.recycle()
        stage("changed=$changed of 1089")
        assertTrue("left stripe changed only $changed pixels", changed > 150)
        assertEquals(bounds, ball.fetchSemanticsNode().boundsInRoot)
        ball.performClick()
        compose.waitForIdle()
        compose.onNodeWithText("会话").assertHasClickAction()
        compose.runOnIdle { assertEquals(0, navigations) }
    }

    @Test fun searchAndSegmentShouldersTransmitSceneAndKeepForegroundGeometry() {
        checkDisplay()
        val alternate = mutableStateOf(false)
        val selection = mutableStateOf(0)
        var sampling = false
        compose.setContent {
            DeepCommunityTheme {
                val scene = rememberDockBackdrop()
                androidx.compose.runtime.SideEffect { sampling = scene != null }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.matchParentSize().dockSource(scene).background(
                        if (alternate.value) Color(0xff2644f7) else Color(0xffff8b26)
                    ))
                    // The real canvas is hidden. Any observed tint in these
                    // controls must have come from their bounded lens projection.
                    Box(Modifier.matchParentSize().background(Color(0xff777777)))
                    androidx.compose.runtime.CompositionLocalProvider(LocalChromeScene provides scene) {
                        Column(Modifier.align(Alignment.Center).widthIn(max = 320.dp)
                            .fillMaxWidth().padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            GlassSearchField("", {}, "查找文章", Modifier.fillMaxWidth().testTag("optics-search"))
                            GlassTabs(listOf("全部", "热门", "关注"), selection.value, { selection.value = it },
                                modifier = Modifier.testTag("optics-segments"))
                        }
                    }
                }
            }
        }
        val search = compose.onNodeWithTag("optics-search")
        val segments = compose.onNodeWithTag("optics-segments")
        compose.onNodeWithContentDescription("查找文章").assertIsDisplayed()
        compose.onNodeWithText("关注").assertIsDisplayed()
        compose.waitForIdle()
        compose.runOnIdle { assertTrue("GPU sampling unavailable", sampling) }
        val searchBounds = search.fetchSemanticsNode().boundsInRoot
        val segmentBounds = segments.fetchSemanticsNode().boundsInRoot
        val firstSearch = capture("glass-search-warm", search)
        val firstSegments = capture("glass-segments-warm", segments)
        compose.runOnIdle { alternate.value = true }
        val secondSearch = capture("glass-search-cool", search)
        val secondSegments = capture("glass-segments-cool", segments)
        fun changedFraction(a: Bitmap, b: Bitmap): Float {
            var changed = 0
            var total = 0
            // Sample upper shoulders, avoiding the central text and the outer
            // corner's anti-aliased edge. Compare real channel deltas, not white outlines.
            for (x in (a.width / 5)..(a.width * 4 / 5)) for (y in (a.height / 10)..(a.height / 4)) {
                val p = a.getPixel(x, y)
                val q = b.getPixel(x, y)
                val red = kotlin.math.abs(android.graphics.Color.red(p) - android.graphics.Color.red(q))
                val blue = kotlin.math.abs(android.graphics.Color.blue(p) - android.graphics.Color.blue(q))
                if (red + blue > 12) changed++
                total++
            }
            return changed.toFloat() / total.coerceAtLeast(1)
        }
        try {
            val searchChange = changedFraction(firstSearch, secondSearch)
            val segmentsChange = changedFraction(firstSegments, secondSegments)
            stage("search shoulders=$searchChange segment shoulders=$segmentsChange")
            assertTrue("search shoulder lost scene reflection", searchChange > .15f)
            assertTrue("segments shoulder lost scene reflection", segmentsChange > .15f)
        } finally {
            firstSearch.recycle(); secondSearch.recycle(); firstSegments.recycle(); secondSegments.recycle()
        }
        assertEquals(searchBounds, search.fetchSemanticsNode().boundsInRoot)
        assertEquals(segmentBounds, segments.fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText("热门").assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(1, selection.value) }
    }

    @Test fun referenceUsesSiblingHeightAndBlocksBusyTaps() {
        checkDisplay()
        var taps = 0
        val busy = mutableStateOf(false)
        compose.setContent {
            DeepCommunityTheme {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                    val labels = !groupComposerIconOnly(maxWidth.value,
                        androidx.compose.ui.platform.LocalDensity.current.fontScale, false, true)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        GroupActionChip(GroupControl.Calendar, "签到", labels) {}
                        GroupActionChip(GroupControl.Dice, "掷骰子", labels) {}
                        GroupActionChip(GroupControl.Reference, "以图生图", labels, busy.value) { taps++ }
                    }
                }
            }
        }
        fun chip(text: String) = compose.onNode(hasContentDescription(text) or hasText(text))
        val reference = chip("以图生图")
        reference.assertHeightIsAtLeast(44.dp).assertIsEnabled()
        val bounds = reference.fetchSemanticsNode().boundsInRoot
        for (label in listOf("签到", "掷骰子")) {
            val other = chip(label).fetchSemanticsNode().boundsInRoot
            assertEquals(other.height, bounds.height, 1f)
            assertEquals(other.center.y, bounds.center.y, 1f)
        }
        reference.performClick()
        compose.runOnIdle { busy.value = true }
        reference.assertIsNotEnabled().performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, taps) }
    }
}
