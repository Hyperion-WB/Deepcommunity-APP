package top.deepcommunity.app.core.notification

import java.time.Instant

internal fun unreadLabel(count: Int): String? = when {
    count <= 0 -> null
    count > 99 -> "99+"
    else -> count.toString()
}

/** Prefer the first unread in this page. Older pages remain accessible
 * via the jump-to-unread capsule, without an automatic history download. */
internal fun initialMessageIndex(size: Int, unread: Int): Int? = when {
    size <= 0 -> null
    unread in 1..size -> size - unread
    else -> size - 1
}

/** A successful read only covers this room, up to the displayed message.
 * Never erase a newer message that arrived while the acknowledgement was in flight. */
internal data class ConfirmedRead(val id: String, val group: Boolean, val through: String) {
    fun covers(target: String?, isGroup: Boolean, latest: String?): Boolean {
        if (id != target || group != isGroup) return false
        if (latest.isNullOrBlank() || latest == through) return true
        return runCatching { !Instant.parse(latest).isAfter(Instant.parse(through)) }.getOrDefault(false)
    }
}

internal enum class InboxAction { NONE, CANCEL, SYNC_ACTIVE, ANNOUNCE }

/** IDs are retained only in process for de-duplication, never in a system notification.
 * The server's eligible count (including quiet hours) is authoritative. */
internal class InboxSignals {
    var count: Int? = null
        private set
    private var lastHead: String? = null

    fun observedHead(id: String?) {
        if (!id.isNullOrBlank()) lastHead = id
    }

    fun increased(next: Int) = count?.let { next > it } == true

    fun accept(next: Int, newHead: String? = null): InboxAction {
        val previous = count
        val incoming = increased(next) && !newHead.isNullOrBlank() && newHead != lastHead
        count = next.coerceAtLeast(0)
        observedHead(newHead)
        return when {
            next <= 0 -> if (previous == 0) InboxAction.NONE else InboxAction.CANCEL
            incoming -> InboxAction.ANNOUNCE
            previous == next -> InboxAction.NONE
            else -> InboxAction.SYNC_ACTIVE
        }
    }
}
