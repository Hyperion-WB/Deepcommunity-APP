package top.deepcommunity.app.ui.chat

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import top.deepcommunity.app.data.model.GroupAnnouncement

internal const val ANNOUNCEMENT_LIMIT = 2000

internal fun canManageGroupAnnouncements(role: String?, siteRole: String?): Boolean =
    role in listOf("owner", "admin") || siteRole in listOf("super_admin", "admin")

internal fun normalizeAnnouncementDraft(input: String): String? =
    input.trim().takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= ANNOUNCEMENT_LIMIT }

internal fun pinnedGroupAnnouncement(items: List<GroupAnnouncement>): GroupAnnouncement? =
    items.firstOrNull { !it.isRead }

internal fun updateAnnouncementRead(items: List<GroupAnnouncement>, id: String): List<GroupAnnouncement> =
    items.map { if (it.id == id) it.copy(isRead = true) else it }

internal fun prependAnnouncement(items: List<GroupAnnouncement>, announcement: GroupAnnouncement): List<GroupAnnouncement> =
    listOf(announcement) + items.filterNot { it.id == announcement.id }

internal fun announcementRoomFromFrame(raw: String): String? {
    if (!raw.contains("group_announcement")) return null
    return runCatching {
        val value = Json.parseToJsonElement(raw).jsonObject
        val kind = value["type"]?.jsonPrimitive?.contentOrNull
        if (kind == "group_announcement" || kind == "group_announcement_deleted")
            value["room_id"]?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull?.takeIf { it.isNotBlank() }
        else null
    }.getOrNull()
}
