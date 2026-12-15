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

    fun validName(value: String): Boolean = value.trim().codePointCount(0, value.trim().length) in 2..50
    fun inviteUsername(input: String) = input.trim().removePrefix("@").trim()
}
