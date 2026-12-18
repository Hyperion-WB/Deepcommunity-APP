package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupDiceReceipt

class GroupDiceSubmissionTest {
    private val wire = """{"ok":true,"points":4,"msg_id":"dice-1","exp_gained":2,"group_exp":17,"group_level":1,"level_up":false,"daily_exp_left":15}"""
    private val receipt = Json { ignoreUnknownKeys = true }.decodeFromString<GroupDiceReceipt>(wire)
    private val row = ChatMessageDto(id = "dice-1", roomId = "room", senderId = "account",
        content = """{"points":4}""", msgType = "dice", createdAt = "2026-12-18T10:00:00Z", seqId = 9)

    @Test fun receiptDecodesActualServerShapeAndDisplaysPersistedRowAfterOnePost() = runBlocking {
        assertEquals(GroupDiceReceipt(ok = true, points = 4, messageId = "dice-1"), receipt)
        var posts = 0
        var reads = 0
        val outcome = submitGroupDice("room", "account", { true },
            postOnce = { posts++; Resource.Success(receipt) },
            existing = { emptyList() }, readLatest = { reads++; listOf(row) })
        assertEquals(1, posts)
        assertEquals(1, reads)
        assertEquals(GroupDiceOutcome.Visible(row), outcome)
    }

    @Test fun existingRealtimeRowDoesNotTriggerDuplicateRead() = runBlocking {
        val outcome = submitGroupDice("room", "account", { true }, { Resource.Success(receipt) },
            { listOf(row) }, { error("exact row is already in timeline") })
        assertEquals(GroupDiceOutcome.Visible(row), outcome)
    }

    @Test fun initiatedRollDoesNotAcceptOtherAccountRoomOrContent() {
        val bad = listOf(row.copy(id = "dice-2"), row.copy(roomId = "other"),
            row.copy(senderId = "other"), row.copy(conversationId = "private"),
            row.copy(msgType = "text"), row.copy(content = """{"points":5}"""))
        assertNull(exactGroupDiceRow(bad, receipt, "room", "account"))
        assertEquals(row.copy(isRecalled = true), exactGroupDiceRow(listOf(row.copy(isRecalled = true)), receipt, "room", "account"))
    }

    @Test fun acknowledgedButNotYetVisibleNeverResends() = runBlocking {
        var posts = 0
        val outcome = submitGroupDice("room", "account", { true },
            { posts++; Resource.Success(receipt) }, { emptyList() }, { null })
        assertEquals(1, posts)
        assertEquals(GroupDiceOutcome.AwaitingHistory(accepted = true), outcome)
    }

    @Test fun ambiguousFailureIsNotRejectionOrAutomaticRetry() = runBlocking {
        var posts = 0
        val captured = submitGroupDice("room", "account", { true }, {
            posts++
            Resource.Error("socket disconnected", 502)
        }, { emptyList() }, { error("without a receipt do not match another roll") })
        assertEquals(1, posts)
        assertEquals(GroupDiceOutcome.AwaitingHistory(accepted = false), captured)
        val forbidden = submitGroupDice("room", "account", { true }, { Resource.Error("禁言中",403) },
            { emptyList() }, { error("definitive refusal needs no read") })
        assertEquals(GroupDiceOutcome.Rejected("禁言中"), forbidden)
    }

    @Test fun changingAccountDuringPostOrReadDiscardsReceipt() = runBlocking {
        var current = true
        val afterPost = submitGroupDice("room", "account", { current },
            { current = false; Resource.Success(receipt) }, { emptyList() }, { error("obsolete account") })
        assertEquals(GroupDiceOutcome.StaleSession, afterPost)
        current = true
        val afterRead = submitGroupDice("room", "account", { current },
            { Resource.Success(receipt) }, { emptyList() }, { current = false; listOf(row) })
        assertEquals(GroupDiceOutcome.StaleSession, afterRead)
    }
}
