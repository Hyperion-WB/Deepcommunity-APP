package top.deepcommunity.app.ui.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class DiscoverGroup(
    val id: String,
    val name: String,
    val description: String? = null,
    @SerialName("is_public") val public: Boolean = false,
    @SerialName("is_member") val member: Boolean = false,
    @SerialName("my_role") val myRole: String? = null,
    @SerialName("creator_id") val creatorId: String? = null,
    @SerialName("has_pending_apply") val pending: Boolean = false,
    @SerialName("member_count") val memberCount: Int = 0,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
internal data class GroupQuota(
    @SerialName("can_create_public") val canCreatePublic: Boolean = false,
    @SerialName("public_created_count") val publicCount: Int = 0,
    @SerialName("public_max_limit") val publicLimit: Int = 0,
    @SerialName("private_created_count") val privateCount: Int = 0,
    @SerialName("private_max_limit") val privateLimit: Int = 0,
    @SerialName("user_role") val role: String = "",
) {
    fun canCreate(public: Boolean) =
        if (public) canCreatePublic && publicCount < publicLimit else privateCount < privateLimit
}

internal enum class GroupEntry { Open, Request, Pending, Join, Hidden }

internal object GroupLifecyclePolicy {
    fun canDiscover(room: DiscoverGroup) = room.member || room.public

    private fun superAdminMember(room: DiscoverGroup, role: String?) = room.member && role == "super_admin"

    fun entry(room: DiscoverGroup, role: String?): GroupEntry = when {
        room.member -> GroupEntry.Open
        !canDiscover(room) -> GroupEntry.Hidden
        role == "super_admin" -> GroupEntry.Join
        room.pending -> GroupEntry.Pending
        else -> GroupEntry.Request
    }

    fun canInvite(room: DiscoverGroup, role: String?) =
        superAdminMember(room, role) || room.member && room.myRole in setOf("owner", "admin")

    fun canTransfer(room: DiscoverGroup, role: String?) =
        superAdminMember(room, role) || room.member && room.myRole == "owner"

    fun canDissolve(room: DiscoverGroup, role: String?, actor: String?) =
        canTransfer(room, role) || actor != null && room.creatorId == actor

    fun canEdit(room: DiscoverGroup, role: String?) =
        room.member && (room.myRole in setOf("owner", "admin") || role in setOf("admin", "super_admin"))

    fun canChangeAvatar(room: DiscoverGroup, role: String?) =
        room.member && (room.myRole == "owner" || role in setOf("admin", "super_admin"))

    fun validName(value: String): Boolean = value.trim().codePointCount(0, value.trim().length) in 2..50
    fun inviteUsername(input: String) = input.trim().removePrefix("@").trim()
}

internal enum class GroupManagementAction(val title: String) {
    Details("编辑群资料"), Avatar("设置群头像"), Invite("邀请成员"), Transfer("转让群主"), Dissolve("解散群聊")
}

internal fun groupManagementActions(role: String?, siteRole: String?, isCreator: Boolean = false): Set<GroupManagementAction> {
    // A caller must already hold a joined-room proof. The lifecycle editor re-fetches it
    // before exposing or performing a privileged action.
    val room = DiscoverGroup("", "", member = true, myRole = role, creatorId = if (isCreator) "actor" else null)
    return buildSet {
        if (GroupLifecyclePolicy.canEdit(room, siteRole)) add(GroupManagementAction.Details)
        if (GroupLifecyclePolicy.canChangeAvatar(room, siteRole)) add(GroupManagementAction.Avatar)
        if (GroupLifecyclePolicy.canInvite(room, siteRole)) add(GroupManagementAction.Invite)
        if (GroupLifecyclePolicy.canTransfer(room, siteRole)) add(GroupManagementAction.Transfer)
        if (GroupLifecyclePolicy.canDissolve(room, siteRole, "actor")) add(GroupManagementAction.Dissolve)
    }
}

internal fun matchingGroupMembers(members: List<top.deepcommunity.app.data.model.GroupMemberDto>, query: String): List<top.deepcommunity.app.data.model.GroupMemberDto> {
    val term = query.trim().removePrefix("@").trim()
    return members.distinctBy { it.userId }.filter {
        term.isEmpty() || it.displayName.contains(term, ignoreCase = true) || it.username.contains(term, ignoreCase = true)
    }.sortedWith(compareBy { when (it.role) { "owner" -> 0; "admin" -> 1; else -> 2 } })
}

/** The existing image-upload endpoint returns site-owned upload paths. Never send arbitrary
 * remote URLs or local content provider references to the room update endpoint. */
internal fun safeUploadedGroupAvatar(value: String): Boolean {
    val raw = value.trim()
    if (raw.isEmpty() || raw.length > 2048 || '\\' in raw) return false
    val uri = runCatching { java.net.URI(raw) }.getOrNull() ?: return false
    val base = java.net.URI(top.deepcommunity.app.core.common.Constants.BASE_URL)
    if (uri.isAbsolute && (uri.scheme != base.scheme || uri.host != base.host || uri.port != base.port || uri.userInfo != null)) return false
    if (!uri.isAbsolute && uri.rawAuthority != null) return false
    val path = uri.path ?: return false
    return path.startsWith("/uploads/") && path.length > "/uploads/".length &&
        path.split('/').none { it == "." || it == ".." } && uri.rawQuery == null && uri.rawFragment == null
}
