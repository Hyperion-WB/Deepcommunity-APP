package top.deepcommunity.app.ui.chat

import java.time.Instant
import java.util.UUID
import top.deepcommunity.app.data.model.ChatMessageDto

/** PostgreSQL timestamps have microsecond precision. Advance the exclusive key
 * by one microsecond so the normal read-only history endpoint includes the row. */
internal fun inclusiveMentionCursor(id: String, time: String): ChatHistoryCursor? = runCatching {
    require(UUID.fromString(id).toString().equals(id, ignoreCase = true))
    olderChatCursor(true, id, Instant.parse(time).plusNanos(1_000).toString(), null)
}.getOrNull()

internal fun exactMentionInPage(
    rows: List<ChatMessageDto>, roomId: String, id: String,
    recalls: Set<Pair<Boolean, String>> = emptySet(),
): Boolean = (true to id) !in recalls && rows.any {
    it.id == id && it.roomId == roomId && it.conversationId == null && !it.isRecalled
}
