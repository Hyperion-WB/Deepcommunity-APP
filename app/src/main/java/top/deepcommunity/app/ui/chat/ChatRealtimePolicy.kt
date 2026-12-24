package top.deepcommunity.app.ui.chat

import top.deepcommunity.app.core.common.ARTIST_MESSAGE_TYPE
import top.deepcommunity.app.core.common.parseArtistMessage

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

enum class ChatRealtimeSync { Idle, Syncing, Continue, Retry, Reload }

internal sealed interface ChatHistoryCursor {
    data class Direct(val id: String) : ChatHistoryCursor
    data class Group(val value: String) : ChatHistoryCursor
    data class GroupLegacy(val seq: Long) : ChatHistoryCursor
}

internal fun olderChatCursor(group: Boolean, id: String, date: String, sequence: Long?): ChatHistoryCursor =
    if (!group) ChatHistoryCursor.Direct(id)
    else ChatHistoryCursor.Group(JsonArray(listOf(JsonPrimitive(date), sequence?.let { JsonPrimitive(it) } ?: JsonNull, JsonPrimitive(id))).toString())

internal data class ChatHistoryPage<T>(val ascending: List<T>, val next: ChatHistoryCursor?, val hasMore: Boolean)

internal sealed interface ChatCatchupStep<out T> {
    data class Complete<T>(val ascending: List<T>) : ChatCatchupStep<T>
    data class More<T>(val resume: ChatCatchupWindow<T>) : ChatCatchupStep<T>
    data object CannotBridge : ChatCatchupStep<Nothing>
}

/**
 * Pages arrive newest window first, each internally ascending. Nothing is
 * appended to the visible transcript until its known boundary is reached.
 */
internal data class ChatCatchupWindow<T>(
    val boundary: String?,
    val cursor: ChatHistoryCursor? = null,
    val chunks: List<List<T>> = emptyList(),
    val checked: Set<ChatHistoryCursor> = emptySet(),
    val seen: Set<String> = emptySet()
) {
    fun advance(page: ChatHistoryPage<T>, id: (T) -> String): ChatCatchupStep<T> {
        val rows = page.ascending.distinctBy(id)
        val boundaryIndex = if (boundary == null) -1 else rows.indexOfFirst { id(it) == boundary }
        if (boundaryIndex >= 0 || (boundary == null && !page.hasMore)) {
            val contiguous = if (boundaryIndex >= 0) rows.drop(boundaryIndex) else rows
            val merged = ((chunks + listOf(contiguous)).asReversed().flatten()).distinctBy(id)
            return ChatCatchupStep.Complete(merged)
        }
        val next = page.next
        if (!page.hasMore || next == null || next == cursor || next in checked ||
            chunks.size >= 15 || rows.none { id(it) !in seen }) return ChatCatchupStep.CannotBridge
        return ChatCatchupStep.More(
            copy(cursor = next, chunks = chunks + listOf(rows),
                checked = checked + next, seen = seen + rows.map(id))
        )
    }
}

internal data class ArtistRealtimeUpdate(val id: String, val content: String)
internal data class ChatRealtimeWire(
    val group: Boolean, val conversation: String, val recallId: String?,
    val artistUpdate: ArtistRealtimeUpdate? = null, val artistFeedback: String? = null
)

internal fun parseChatRealtime(raw: String): ChatRealtimeWire? = try {
    val obj = Json.parseToJsonElement(raw) as? JsonObject
    fun string(key: String) = (obj?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    when (string("type")) {
        "new_msg" -> string("conversation_id")?.let { ChatRealtimeWire(false, it, null) }
        "group_msg" -> string("room_id")?.let { ChatRealtimeWire(true, it, null) }
        "artist_job_update" -> {
            val room=string("room_id")
            val id=string("msg_id")
            val content=string("content")
            if(room!=null && id!=null && content!=null && string("msg_type")==ARTIST_MESSAGE_TYPE &&
                parseArtistMessage(content)!=null) ChatRealtimeWire(true,room,null,ArtistRealtimeUpdate(id,content)) else null
        }
        "artist_feedback" -> string("room_id")?.let { room ->
            string("message")?.takeIf { it.length <= 180 }?.let { ChatRealtimeWire(true,room,null,artistFeedback=it) }
        }
        "recall" -> string("conversation_id")?.let { id -> string("message_id")?.let { ChatRealtimeWire(false, id, it) } }
        "group_recall" -> string("room_id")?.let { id -> string("message_id")?.let { ChatRealtimeWire(true, id, it) } }
        else -> null
    }
} catch (_: IllegalArgumentException) {
    null
}

internal data class ChatOrder(val date: String, val sequence: Long?, val id: String) {
    fun timestamp(): Instant? = runCatching { OffsetDateTime.parse(date).toInstant() }.getOrElse {
        runCatching { LocalDateTime.parse(date).toInstant(ZoneOffset.UTC) }.getOrNull()
    }
}

/** Replace matching rows (including recalls) without emitting another arrival. */
internal fun <T> mergeLiveChat(
    current: List<T>,
    fresh: List<T>,
    order: (T) -> ChatOrder,
    update: (previous: T?, received: T) -> T
): Pair<List<T>, List<T>> {
    if (fresh.isEmpty()) return current to emptyList()
    val rows = current.associateByTo(LinkedHashMap()) { order(it).id }
    val added = ArrayList<T>()
    for (received in fresh) {
        val id = order(received).id
        val before = rows[id]
        val after = update(before, received)
        rows[id] = after
        if (before == null) added += after
    }
    if (added.isEmpty()) return rows.values.toList() to emptyList()
    val ordered = rows.values.map {
        val stamp = order(it)
        Triple(it, stamp, stamp.timestamp())
    }.sortedWith(compareBy<Triple<T, ChatOrder, Instant?>>({ it.third ?: Instant.MIN },
        { if (it.third == null) it.second.date else "" }, { it.second.sequence ?: Long.MIN_VALUE }, { it.second.id }))
    return ordered.map { it.first } to added
}
