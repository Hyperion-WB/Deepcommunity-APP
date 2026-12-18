package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupDiceReceipt

internal sealed interface GroupDiceOutcome {
    data class Visible(val row: ChatMessageDto) : GroupDiceOutcome
    data class Rejected(val reason: String) : GroupDiceOutcome
    /** A valid receipt proves persistence even if the timeline read was unavailable. */
    data class AwaitingHistory(val accepted: Boolean) : GroupDiceOutcome
    data object StaleSession : GroupDiceOutcome
}

internal fun exactGroupDiceRow(
    rows: List<ChatMessageDto>, receipt: GroupDiceReceipt, roomId: String, accountId: String,
): ChatMessageDto? {
    if (!validGroupDiceReceipt(receipt)) return null
    return rows.firstOrNull { row ->
        row.id == receipt.messageId && row.roomId == roomId && row.conversationId == null &&
            row.senderId == accountId && row.msgType == "dice" &&
            (row.isRecalled || ChatContentParser.parse(row.content, row.msgType).dicePoints == receipt.points)
    }
}

private fun validGroupDiceReceipt(receipt: GroupDiceReceipt): Boolean =
    receipt.ok && receipt.points?.let { it in 1..6 } == true &&
        receipt.messageId?.let { it.isNotBlank() && it.length <= 64 } == true

/** One POST per explicit tap. Any non-definitive result can only lead to read-only reconciliation. */
internal suspend fun submitGroupDice(
    roomId: String,
    accountId: String,
    stillCurrent: () -> Boolean,
    postOnce: suspend () -> Resource<GroupDiceReceipt>,
    existing: () -> List<ChatMessageDto>,
    readLatest: suspend () -> List<ChatMessageDto>?,
): GroupDiceOutcome {
    if (!stillCurrent()) return GroupDiceOutcome.StaleSession
    val result = postOnce()
    if (!stillCurrent()) return GroupDiceOutcome.StaleSession
    if (result is Resource.Error && result.code in setOf(401, 403, 404, 422)) {
        return GroupDiceOutcome.Rejected(result.message)
    }
    val receipt = (result as? Resource.Success)?.data
        ?.takeIf(::validGroupDiceReceipt)
        ?: return GroupDiceOutcome.AwaitingHistory(accepted = false)
    exactGroupDiceRow(existing(), receipt, roomId, accountId)?.let { return GroupDiceOutcome.Visible(it) }
    val latest = readLatest()
    if (!stillCurrent()) return GroupDiceOutcome.StaleSession
    val exact = exactGroupDiceRow(existing(), receipt, roomId, accountId)
        ?: exactGroupDiceRow(latest.orEmpty(), receipt, roomId, accountId)
    return if (exact != null) GroupDiceOutcome.Visible(exact) else GroupDiceOutcome.AwaitingHistory(accepted = true)
}
