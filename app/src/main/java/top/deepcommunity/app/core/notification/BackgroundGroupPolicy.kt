package top.deepcommunity.app.core.notification

import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.GroupRoomDto

internal fun backgroundGroupAction(previous: Int?, count: Int, suppress: Boolean, recentLive: Boolean = false): InboxAction = when {
    count <= 0 || suppress -> InboxAction.CANCEL
    previous == null -> InboxAction.NONE
    count > previous && !recentLive -> InboxAction.ANNOUNCE
    else -> InboxAction.SYNC_ACTIVE
}

/** The room listing carries only a text preview and timestamp. Pick one
 * current member room at most; the worker requests one actual latest row only
 * when the existing count policy has a new announcement. */
internal fun newestBackgroundRoom(rooms: List<GroupRoomDto>, muted: Set<String>): GroupRoomDto? =
    rooms.asSequence().filter { it.isMember && it.id !in muted && it.unreadCount > 0 }
        .mapNotNull { room -> groupInstant(room.lastMessageAt)?.let { room to it } }
        .maxByOrNull { it.second }?.first

private val backgroundPreviewTypes = setOf("text", "image", "sticker", "dice", "post_share", "bot_artist", "checkin")

/** Fail closed for unknown/changed rows, rather than showing a stale preview
 * from the aggregate. History is read-only; this never marks messages read. */
internal fun backgroundGroupPreview(room: GroupRoomDto, row: ChatMessageDto, owner: String): NoticePreview? {
    if (!room.isMember || room.unreadCount <= 0 || row.roomId != room.id || row.conversationId != null ||
        row.senderId == owner || row.isRecalled || row.msgType !in backgroundPreviewTypes) return null
    val instant = groupInstant(row.createdAt) ?: return null
    if (instant != groupInstant(room.lastMessageAt)) return null
    val anchor = NoticeChatAnchor(room.id, row.id, group = true)
    if (!anchor.valid) return null
    return groupNotice(room.name, GroupArrival(room.id, row.id, row.senderId, instant, row.msgType,
        all = false, preview = ArrivalPreview(
            boundedNotice(row.displayName, 36).ifBlank { "群成员" },
            messageNotice(row.msgType, row.content),
            row.senderAvatar?.takeIf { it.length <= 512 }
        )))
}
