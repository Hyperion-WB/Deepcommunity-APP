package top.deepcommunity.app.ui.farm

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.core.network.EditorSession
import top.deepcommunity.app.data.api.ScratchApi
import top.deepcommunity.app.data.model.GroupRoomDto

/** Exercises the same native panel used by FarmModule.Scratch with no live wallet. */
class ScratchBatchUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.filesDir, name)
        instrumentation.uiAutomation.takeScreenshot().let { bitmap ->
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }
    }

    @Test fun celestialBatchUsesServerCellsBalanceAndMemberShare() {
        val tiers = listOf(200 to 75, 500 to 45, 2000 to 30, 3000 to 23, 5000 to 15, 20000 to 8)
            .map { (price, limit) -> ScratchTier(price, 12, if (price == 20000) 1000000 else 6000,
                9000, daily_limit = limit) }
        var current = ScratchStatus(1, tiers, 200000, emptyMap(), 0, 160000, 15, 350)
        val member = GroupRoomDto("c0c6f4e1-1600-4db4-b799-452fbd877603", "已加入的测试群", isMember = true)
        val hidden = GroupRoomDto("c0c6f4e1-1600-4db4-b799-452fbd877604", "未加入的测试群", isMember = false)
        var purchases = 0
        var cellsSent = 0
        var reveals = 0
        var shares = 0
        val api = object : ScratchApi {
            override suspend fun scratchStatus(session: EditorSession, batchId: String?) = Response.success(current)
            override suspend fun scratchBuy(session: EditorSession, request: ScratchPurchase): Response<ScratchStatus> {
                purchases++
                assertEquals(20000, request.price)
                assertEquals(5, request.quantity)
                val tickets = List(request.quantity) { index ->
                    ScratchTicket(if (index == 0) request.request_id else "fixture-$index", request.price,
                        listOf(1, 2, 3), List(12) { ScratchCell(57, 123456) }, revealed = false,
                        batch_id = request.request_id, batch_index = index)
                }
                current = current.copy(balance = 100000, spent = 100000, counts = mapOf("20000" to 5),
                    ticket = tickets.first(), pending = tickets.first(),
                    batch = ScratchBatch(request.request_id, request.price, request.quantity, tickets, request.quantity))
                return Response.success(current)
            }
            override suspend fun scratchCells(session: EditorSession, id: String, request: ScratchCells): Response<ScratchCellReply> {
                cellsSent++
                assertEquals(listOf(cellsSent - 1), request.indices)
                val pending = checkNotNull(current.pending)
                assertEquals(id, pending.id)
                val marks = (pending.scratched + request.indices).distinct().sorted()
                val updated = pending.copy(scratched = marks, cells = List(12) { i ->
                    when {
                        i !in marks -> ScratchCell(0, 0)
                        i == 0 -> ScratchCell(1, 40000)
                        else -> ScratchCell(12 + i, 0)
                    }
                })
                current = current.patchCellReply(updated)
                return Response.success(ScratchCellReply(updated))
            }
            override suspend fun scratchReveal(session: EditorSession, id: String): Response<ScratchStatus> =
                error("expected batch reveal")
            override suspend fun scratchRevealBatch(session: EditorSession, id: String): Response<ScratchStatus> {
                reveals++
                val batch = checkNotNull(current.batch)
                assertEquals(batch.id, id)
                val tickets = batch.tickets.mapIndexed { index, ticket ->
                    ticket.copy(revealed = true, net = if (index == 0) 40000 else 0,
                        matches = if (index == 0) 1 else 0,
                        cells = List(12) { i -> ScratchCell(if (i == 0 && index == 0) 1 else 12 + i,
                            if (i == 0 && index == 0) 40000 else 0) }, scratched = (0..11).toList())
                }
                current = current.copy(balance = 140000, pending = null, ticket = tickets.first(),
                    batch = batch.copy(tickets = tickets, remaining = 0), history = tickets)
                return Response.success(current)
            }
            override suspend fun scratchGroups(session: EditorSession) = Response.success(listOf(member, hidden))
            override suspend fun scratchShare(session: EditorSession, id: String, request: ScratchShare): Response<ScratchShareResult> {
                shares++
                assertEquals(current.batch!!.tickets.first().id, id)
                assertEquals(member.id, request.room_id)
                return Response.success(ScratchShareResult("中奖卡片已发送"))
            }
        }
        compose.setContent {
            DeepCommunityTheme {
                val scope = rememberCoroutineScope()
                val controller = remember { ScratchController(api, SavedStateHandle(),
                    { EditorSession(1) }, { "fixture" }, scope, {}) }
                Surface { ScratchPanel(controller) }
            }
        }
        compose.onNodeWithText("20000").performScrollTo().performClick()
        compose.onNodeWithText("5 张").performScrollTo().performClick()
        compose.onNodeWithText("购买 5 张", substring = true).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0, purchases) }
        compose.onNodeWithText("确认购买").performClick()
        compose.waitUntil(30000) {
            compose.onAllNodesWithText("服务器已确认 0 / 12 格").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("57").assertDoesNotExist()
        compose.onNodeWithText("123456").assertDoesNotExist()
        // Android performClick is a physical tap, not a semantics OnClick.
        // One touch paints at most nine of 32 mask bits, below the 16-bit threshold.
        val firstCell = compose.onNodeWithContentDescription("刮开第 1 格").performScrollTo()
        firstCell.performClick()
        compose.runOnIdle { assertEquals(0, cellsSent) }
        compose.onNodeWithText("服务器已确认 0 / 12 格").assertExists()
        firstCell.performTouchInput {
            // Stay in the first cell while sweeping enough horizontal columns to scratch it.
            swipe(Offset(width * .12f, height * .5f), Offset(width * .88f, height * .5f), durationMillis = 350)
        }
        compose.waitUntil(30000) {
            compose.onAllNodesWithText("服务器已确认 1 / 12 格").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("40000").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, cellsSent); assertEquals(100000L, current.balance); assertEquals(0, reveals) }
        // The separately exposed accessibility action must also reveal just its own cell,
        // while preserving the first server-confirmed reward locally.
        compose.onNodeWithContentDescription("刮开第 2 格").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(30000) {
            compose.onAllNodesWithText("服务器已确认 2 / 12 格").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("40000").assertExists()
        compose.onNodeWithText("57").assertDoesNotExist()
        compose.onNodeWithText("123456").assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, cellsSent); assertEquals(100000L, current.balance); assertEquals(0, reveals) }
        compose.onNodeWithText("一键刮开本批剩余 5 张").performScrollTo().performClick()
        compose.waitUntil(30000) {
            compose.onAllNodesWithText("已确认入账 40,000 金币").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("已确认入账 40,000 金币").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("第 1 张").performScrollTo().performClick()
        compose.onNodeWithText("命中 1 格 · 已入账 40000 金币").performScrollTo().assertIsDisplayed()
        capture("scratch-batch.png")
        compose.onNodeWithText("分享到已加入群聊").performScrollTo().performClick()
        compose.onNodeWithText(hidden.name).assertDoesNotExist()
        compose.onNodeWithText(member.name).performScrollTo().performClick()
        compose.onNodeWithText("确认分享").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("中奖卡片已发送").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("中奖卡片已发送").assertExists()
        compose.runOnIdle {
            assertEquals(1, purchases)
            assertEquals(1, reveals)
            assertEquals(1, shares)
            assertEquals(140000L, current.balance)
        }
    }
}
