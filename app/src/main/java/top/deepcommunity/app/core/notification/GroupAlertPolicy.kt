package top.deepcommunity.app.core.notification

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import top.deepcommunity.app.data.model.UserNoticePreferences

/** Optional bounded content is used only in process for a verified live notification. */
internal data class GroupArrival(
    val room: String,
    val id: String,
    val sender: String,
    val sentAt: Instant,
    val kind: String,
    val all: Boolean,
    val preview: ArrivalPreview? = null
)

internal sealed interface GroupSignal {
    data class Arrived(val arrival: GroupArrival) : GroupSignal
    data class Mention(val id: String) : GroupSignal
    data class Recalled(val room: String, val id: String) : GroupSignal
    data class Removed(val room: String) : GroupSignal
}

/** Realtime specifies a UTC offset. History/read responses also accept legacy timezone-less UTC. */
internal fun groupInstant(value: String?): Instant? {
    if (value.isNullOrBlank()) return null
    val timestamp = value.trim().replace(' ', 'T')
    return runCatching { Instant.parse(timestamp) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(timestamp).toInstant(ZoneOffset.UTC) }.getOrNull()
}

internal fun groupSignal(raw: String, includePreview: Boolean = false): GroupSignal? {
    if (raw.length > 96_000) return null
    val payload = try {
        Json.parseToJsonElement(raw) as? JsonObject
    } catch (_: IllegalArgumentException) { null } ?: return null
    fun string(key: String): String? = (payload[key] as? JsonPrimitive)?.takeIf { it.isString }
        ?.content?.takeIf { it.isNotBlank() && it.length <= 80 }
    fun flag(key: String) = (payload[key] as? JsonPrimitive)?.booleanOrNull == true
    val room = string("room_id") ?: return null
    return when (string("type")) {
        "group_msg" -> {
            val kind = string("msg_type") ?: return null
            // Same activity-card exclusions as the site's group unread endpoint.
            if (flag("is_recalled") || kind == "chain" || kind == "poll" || kind == "fortune" ||
                kind == "feihua" || kind == "group_announcement") return null
            val sent = groupInstant(string("created_at")) ?: return null
            val preview = if (includePreview) {
                fun value(key: String): String? = (payload[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
                val sender = boundedNotice(value("sender_nickname"), 36)
                    .ifBlank { boundedNotice(value("sender_username"), 36) }
                    .ifBlank { "群成员" }
                ArrivalPreview(sender, messageNotice(kind, value("content")), value("sender_avatar")?.takeIf { it.length <= 512 })
            } else null
            GroupSignal.Arrived(GroupArrival(room, string("msg_id") ?: return null,
                string("sender_id") ?: return null, sent, kind, flag("is_mention_all"), preview))
        }
        // The site sends per-recipient mention frames in addition to group_msg.
        "mention", "mention_all" -> string("msg_id")?.let { GroupSignal.Mention(it) }
        "group_recall" -> string("message_id")?.let { GroupSignal.Recalled(room, it) }
        "group_closed", "group_kicked", "group_left" -> GroupSignal.Removed(room)
        else -> null
    }
}

internal fun UserNoticePreferences?.quietAt(clock: LocalTime): Boolean {
    if (this?.quiet != true) return false
    val begins = runCatching { LocalTime.parse(start) }.getOrNull() ?: return true
    val ends = runCatching { LocalTime.parse(end) }.getOrNull() ?: return true
    return if (begins < ends) clock >= begins && clock < ends else clock >= begins || clock < ends
}

internal data class GroupUnreadAlert(val count: Int, val action: InboxAction, val preview: NoticePreview? = null)

/** De-duplicate per account/connection lifetime. Acknowledgements are monotonically
 * scoped to the room and timestamp, so an older read cannot dismiss newer alerts. */
internal class GroupAlertSignals {
    private val seen = linkedSetOf<String>()
    private val mentions = linkedSetOf<String>()
    private val pending = linkedMapOf<String, GroupArrival>()
    private val recalled = linkedSetOf<String>()
    private val removed = linkedSetOf<String>()
    private data class Displayed(val last: GroupArrival, val count: Int)
    private val visible = linkedMapOf<String, Displayed>()
    private val reads = linkedMapOf<String, Instant>()

    private fun <T> MutableSet<T>.retainRecent(value: T): Boolean {
        if (!add(value)) return false
        if (size > 512) remove(first())
        return true
    }

    fun queue(signal: GroupSignal): Boolean = when (signal) {
        is GroupSignal.Arrived -> {
            val message = signal.arrival
            if (!seen.retainRecent(message.id)) false
            else {
                removed.remove(message.room)
                pending[message.id] = message
                if (pending.size > 128) pending.remove(pending.keys.first())
                true
            }
        }
        is GroupSignal.Mention -> { mentions.retainRecent(signal.id); false }
        is GroupSignal.Recalled -> {
            recalled.retainRecent(signal.id)
            pending.remove(signal.id)
            visible.entries.removeAll { it.key == signal.room && it.value.last.id == signal.id }
        }
        is GroupSignal.Removed -> {
            removed.retainRecent(signal.room)
            pending.entries.removeAll { it.value.room == signal.room }
            visible.remove(signal.room) != null
        }
    }

    fun begin(): List<GroupArrival> = pending.values.toList().also { pending.clear() }

    fun reconcile(
        batch: List<GroupArrival>,
        groups: Map<String, Int>,
        muted: Set<String>,
        user: String,
        quiet: Boolean,
        prefs: UserNoticePreferences?,
        focused: String?,
        roomNames: Map<String, String> = emptyMap()
    ): GroupUnreadAlert {
        fun unread(room: String) = (groups[room] ?: 0) > 0 && room !in muted
        if (quiet) visible.clear()
        else {
            visible.entries.removeAll { !unread(it.key) }
            visible.replaceAll { room, mark -> mark.copy(count = groups[room] ?: 0) }
        }
        val eligible = batch.filter { message ->
            !quiet && message.sender != user && message.room != focused && unread(message.room) &&
                message.id !in recalled && message.room !in removed &&
                (reads[message.room]?.let(message.sentAt::isAfter) ?: true) &&
                (prefs?.mentions != false || (!message.all && message.id !in mentions)) &&
                (prefs?.farm != false || !message.kind.startsWith("farm_"))
        }
        eligible.forEach {
            val last = visible[it.room]?.last
            if (last == null || !it.sentAt.isBefore(last.sentAt)) {
                // Never retain message bodies after issuing the corresponding notification.
                visible[it.room] = Displayed(it.copy(preview = null), groups[it.room] ?: 0)
            }
        }
        val latest = eligible.maxByOrNull { it.sentAt }
        return GroupUnreadAlert(count, when {
            count == 0 -> InboxAction.CANCEL
            eligible.isNotEmpty() -> InboxAction.ANNOUNCE
            else -> InboxAction.SYNC_ACTIVE
        }, latest?.let { groupNotice(roomNames[it.room], it) })
    }

    fun confirmed(read: ConfirmedRead): Boolean {
        if (!read.group) return false
        val time = groupInstant(read.through) ?: return false
        if (reads[read.id]?.isAfter(time) != true) reads[read.id] = time
        if (reads.size > 128) reads.remove(reads.keys.first())
        val prior = visible[read.id] ?: return false
        if (prior.last.sentAt.isAfter(time)) return false
        visible.remove(read.id)
        return true
    }

    fun stillVisible(anchor: NoticeChatAnchor): Boolean =
        anchor.group && anchor.message != null && visible[anchor.conversation]?.last?.id == anchor.message

    val count: Int get() = visible.values.sumOf { it.count.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
