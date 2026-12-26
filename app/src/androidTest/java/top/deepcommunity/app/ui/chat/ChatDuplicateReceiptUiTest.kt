package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.deepcommunity.app.core.designsystem.component.GlassComposer
import top.deepcommunity.app.core.designsystem.theme.DeepCommunityTheme
import top.deepcommunity.app.data.model.ChatMessageDto

/** Exercise the real keyed lazy-row renderer on device, without sending any network traffic. */
@RunWith(AndroidJUnit4::class)
class ChatDuplicateReceiptUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun duplicateServerReceiptsAndLegacyAliasesNeverCrashMeasuredTimeline() {
        val queued = ChatQueuedMessage("send-1", "测试内容", null, true)
        val receipt = ChatMessageDto("row-1", senderId = "me", content = queued.content,
            clientMsgId = queued.clientId, createdAt = "2026-12-26T12:00:00Z")
        var state by mutableStateOf(ChatUiState(currentUserId = "me", hasMoreHistory = false))
        var draft by mutableStateOf("")
        compose.setContent {
            val projection = state.renderTimeline()
            DeepCommunityTheme {
                Column {
                    GlassComposer(text = draft, onTextChange = { draft = it }, hint = "发送消息…",
                        panelOpen = false, onPanelChange = {}, onAttach = {}, uploading = false,
                        sending = false, onSend = {
                            state = state.copy(queuedMessages = listOf(queued.copy(content = draft)))
                            draft = ""
                        })
                    LazyColumn(Modifier.height(150.dp)) {
                        chatTimelineItems(projection, message = { Text("已确认：" + it.id) },
                            pending = { Text("待发送：" + it.content) })
                    }
                }
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput(queued.content)
        compose.onNodeWithContentDescription("发送").performClick()
        compose.onNodeWithText("待发送：测试内容").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(messages = listOf(receipt,receipt)) }
        compose.onNodeWithText("已确认：row-1").assertIsDisplayed()
        compose.onNodeWithText("待发送：测试内容").assertDoesNotExist()
        compose.runOnIdle {
            state = state.copy(queuedMessages = emptyList(), messages = listOf(receipt,receipt,receipt.copy(id = "row-2"),receipt.copy(id = "row-2")))
        }
        compose.onNodeWithText("已确认：row-2").assertIsDisplayed()
        compose.onNodeWithText("已确认：row-1").assertIsDisplayed()
    }
}
