package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.model.ChatMessageDto

/** Test duplicate receipt state changes through the real keyed lazy renderer.
 * The separate ChatSendReceiptUiTest exercises text entry, composer and send.
 * This fixture focuses only on measured pending/confirmed rows without starting
 * a second software keyboard in the isolated offline emulator.
 */
@RunWith(AndroidJUnit4::class)
class ChatDuplicateReceiptUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun duplicateServerReceiptsAndLegacyAliasesNeverCrashMeasuredTimeline() {
        val queued = ChatQueuedMessage("send-1", "测试内容", null, true)
        val receipt = ChatMessageDto("row-1", senderId = "me", content = queued.content,
            clientMsgId = queued.clientId, createdAt = "2026-12-26T12:00:00Z")
        var state by mutableStateOf(ChatUiState(currentUserId = "me", hasMoreHistory = false,
            queuedMessages = listOf(queued, queued)))
        compose.setContent {
            val projection = state.renderTimeline()
            DeepCommunityTheme {
                LazyColumn(Modifier.height(150.dp)) {
                    chatTimelineItems(projection, message = { Text("已确认：" + it.id) },
                        pending = { Text("待发送：" + it.content) })
                }
            }
        }
        compose.onAllNodesWithText("待发送：测试内容").assertCountEquals(1)
        compose.onNodeWithText("待发送：测试内容").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(messages = listOf(receipt, receipt)) }
        compose.onAllNodesWithText("已确认：row-1").assertCountEquals(1)
        compose.onNodeWithText("已确认：row-1").assertIsDisplayed()
        compose.onNodeWithText("待发送：测试内容").assertDoesNotExist()
        val alias = receipt.copy(id = "row-2")
        compose.runOnIdle {
            state = state.copy(queuedMessages = emptyList(), messages = listOf(receipt, receipt, alias, alias))
        }
        compose.onAllNodesWithText("已确认：row-1").assertCountEquals(1)
        compose.onAllNodesWithText("已确认：row-2").assertCountEquals(1)
        compose.onNodeWithText("已确认：row-1").assertIsDisplayed()
        compose.onNodeWithText("已确认：row-2").assertIsDisplayed()
    }
}
