package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.data.model.ChatMessageDto

/** Exercise the real keyed lazy-row renderer on device, without sending any network traffic. */
@RunWith(AndroidJUnit4::class)
class ChatSendReceiptUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pendingAndConfirmedSwapInOneMeasuredListWhileTheDiskAckIsOutstanding() {
        val queued = ChatQueuedMessage("send-1", "测试内容", null, true)
        val receipt = ChatMessageDto("row-1", senderId = "me", content = queued.content,
            clientMsgId = queued.clientId, createdAt = "2026-12-26T12:00:00Z")
        var state by mutableStateOf(ChatUiState(currentUserId = "me", hasMoreHistory = false))
        compose.setContent {
            val projection = state.renderTimeline()
            Column {
                Button(onClick = { state = state.copy(queuedMessages = listOf(queued)) }) { Text("发送") }
                LazyColumn(Modifier.height(220.dp)) {
                    chatTimelineItems(projection, message = { Text("已确认：" + it.id) },
                        pending = { Text("待发送：" + it.clientId) })
                }
            }
        }
        compose.onNodeWithText("发送").performClick()
        compose.onNodeWithText("待发送：send-1").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(messages = listOf(receipt)) }
        compose.onNodeWithText("已确认：row-1").assertIsDisplayed()
        compose.onNodeWithText("待发送：send-1").assertDoesNotExist()
        compose.runOnIdle {
            state = state.copy(queuedMessages = emptyList(), messages = listOf(receipt, receipt.copy(id = "row-2")))
        }
        compose.onNodeWithText("已确认：row-2").assertIsDisplayed()
        compose.onNodeWithText("已确认：row-1").assertIsDisplayed()
    }
}
