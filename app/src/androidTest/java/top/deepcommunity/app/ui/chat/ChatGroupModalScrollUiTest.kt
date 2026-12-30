package top.deepcommunity.app.ui.chat

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import top.deepcommunity.app.core.designsystem.component.GlassBottomSheet
import top.deepcommunity.app.core.designsystem.component.GlassIconButton
import top.deepcommunity.app.core.designsystem.component.GlyphTextButton
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme

/**
 * Runs the actual native group-sheet window, measured lazy-list and ChatScreen
 * scroll-boundary helpers with a synthetic incoming-message stream. The tall
 * remeasure deliberately clamps the history list to a false physical end.
 */
class ChatGroupModalScrollUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private class Fixture {
        var rows by mutableStateOf((0..9).map { "消息 $it" })
        var height by mutableIntStateOf(180)
        var visible by mutableStateOf(false)
        var arrivals by mutableIntStateOf(0)
        var unread by mutableIntStateOf(0)
        var processed by mutableIntStateOf(0)
        var resizeRequests = 0
        var arrivalRequests = 0
        private var previousTail: String? = null
        lateinit var list: LazyListState
        lateinit var boundary: ChatModalScrollBoundary
        lateinit var scope: CoroutineScope

        fun edge() = ChatTimelineEdge(rows.size, rows.lastOrNull())
        fun append() {
            previousTail = rows.lastOrNull()
            rows = rows + "新消息 ${arrivals + 1}"
            arrivals++
        }

        @OptIn(ExperimentalMaterial3Api::class)
        @Composable
        fun Render() {
            val state = rememberLazyListState()
            val modal = rememberChatModalScrollBoundary("fixture", visible, state, ::edge) { key ->
                rows.indexOf(key).takeIf { it >= 0 }
            }
            val coroutineScope = rememberCoroutineScope()
            SideEffect { list = state; boundary = modal; scope = coroutineScope }
            LaunchedEffect(arrivals) {
                if (arrivals > 0) {
                    val now = edge()
                    if (followMeasuredChatArrival(state, now, previousTail, modal.blocked)) {
                        arrivalRequests++
                        state.requestScrollToItem(now.renderedCount - 1)
                        unread = 0
                    } else unread++
                    processed = arrivals
                }
            }
            LaunchedEffect(state, modal) {
                val anchor = ChatViewportAnchor()
                snapshotFlow {
                    sampleChatViewport(state, edge(), timelineStable = true, overlayBlocked = modal.blocked)
                }.collect { frame ->
                    if (anchor.update(frame) && !modal.blocked && !state.isScrollInProgress) {
                        resizeRequests++
                        state.requestScrollToItem(frame.renderedCount - 1)
                    }
                }
            }
            val atTail by remember(state, modal) {
                derivedStateOf { !modal.blocked && !state.isScrollInProgress && state.isMeasuredTail(edge()) }
            }
            LaunchedEffect(atTail) { if (atTail && !modal.blocked) unread = 0 }
            Column {
                GlassIconButton(onClick = { modal.begin(); visible = true }) {
                    Icon(Icons.Default.Group, "群信息")
                }
                LazyColumn(Modifier.fillMaxWidth().height(height.dp).testTag("modal-chat-timeline"), state = state) {
                    items(rows, key = { it }) { row -> Text(row, Modifier.fillMaxWidth().height(48.dp)) }
                }
                Text("新消息提示 $unread")
            }
            if (visible) GlassBottomSheet(onDismissRequest = { visible = false }) {
                Column(Modifier.fillMaxWidth().height(160.dp)) {
                    Text("群管理测试")
                    GlyphTextButton(onClick = { visible = false }) { Text("关闭群管理") }
                }
            }
        }
    }

    private fun mount() = Fixture().also { fixture ->
        compose.setContent { DeepCommunityTheme { fixture.Render() } }
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val picture = instrumentation.uiAutomation.takeScreenshot()
        try {
            File(instrumentation.targetContext.filesDir, name).outputStream().use {
                assertTrue(picture.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { picture.recycle() }
    }

    @Test fun readingHistorySurvivesOpeningGroupManagementAndArrivals() {
        val f = mount()
        compose.runOnIdle { f.scope.launch { f.list.scrollToItem(3, 11) } }
        compose.waitUntil(10_000) { f.list.firstVisibleItemIndex == 3 && f.list.firstVisibleItemScrollOffset == 11 }
        compose.onNodeWithContentDescription("群信息").performClick()
        compose.onNodeWithText("群管理测试").assertIsDisplayed()
        compose.runOnIdle { assertTrue(f.boundary.blocked); f.height = 680 }
        // A 480dp timeline fits in this temporarily enlarged viewport.
        compose.waitUntil(10_000) { !f.list.canScrollForward }
        compose.runOnIdle { f.append() }
        compose.waitUntil(10_000) { f.processed == 1 }
        compose.runOnIdle { f.append() }
        compose.waitUntil(10_000) { f.processed == 2 }
        compose.runOnIdle {
            assertEquals(2, f.unread)
            assertEquals(0, f.arrivalRequests)
            assertEquals(0, f.resizeRequests)
            f.height = 180
        }
        screenshot("group-scroll-open.png")
        compose.onNodeWithText("关闭群管理").performClick()
        compose.waitUntil(10_000) { !f.boundary.blocked && f.list.firstVisibleItemIndex == 3 &&
            f.list.firstVisibleItemScrollOffset == 11 }
        compose.onNodeWithText("新消息提示 2").assertExists()
        screenshot("group-scroll-closed.png")
        compose.runOnIdle {
            assertTrue(f.list.canScrollForward)
            assertEquals(2, f.unread)
            assertEquals(0, f.arrivalRequests)
        }
    }

    @Test fun pinnedTailFollowsOnceAfterGroupWindowCloses() {
        val f = mount()
        compose.runOnIdle { f.scope.launch { f.list.scrollToItem(f.rows.lastIndex) } }
        compose.waitUntil(10_000) { f.list.isMeasuredTail(f.edge()) }
        compose.onNodeWithContentDescription("群信息").performClick()
        compose.onNodeWithText("群管理测试").assertIsDisplayed()
        compose.runOnIdle { f.height = 140; f.append() }
        compose.waitUntil(10_000) { f.processed == 1 }
        compose.runOnIdle {
            assertTrue(f.boundary.blocked)
            assertEquals(1, f.unread)
            assertEquals(0, f.arrivalRequests)
            f.height = 180
        }
        compose.onNodeWithText("关闭群管理").performClick()
        compose.waitUntil(10_000) { !f.boundary.blocked && f.list.isMeasuredTail(f.edge()) && f.unread == 0 }
        compose.onNodeWithText("新消息 1").assertIsDisplayed()
    }
}
