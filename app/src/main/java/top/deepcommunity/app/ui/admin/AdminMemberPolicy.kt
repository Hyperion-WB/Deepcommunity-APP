package top.deepcommunity.app.ui.admin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class AdminMember(
    val id: String,
    val username: String,
    val nickname: String? = null,
    val role: String,
    val status: String,
    val level: Int? = null,
    @SerialName("active_days") val activeDays: Int? = null,
    @SerialName("created_at") val createdAt: String? = null,
    // The site has historically returned email for this role. Deliberately do
    // not deserialize, surface, copy or persist it (nor IP/last login metadata).
)

@Serializable
internal data class AdminMemberIdentity(
    val id: String,
    val role: String,
    @SerialName("must_change_password") val mustChangePassword: Boolean = false,
)

@Serializable internal data class AdminMemberStatusChange(val status: String)
@Serializable internal data class AdminMemberStatusReceipt(val status: String)

internal enum class AdminMemberAction(val wireStatus: String, val title: String, val effect: String) {
    Ban("banned", "封禁账号", "该账号现有登录会话将失效，且会收到站内封禁通知。"),
    Unban("probation", "解除封禁", "解除后恢复为见习会员，不会自动恢复正式会员权限。"),
    Promote("active", "见习转正", "该会员将获得正式会员权限，并收到站内转正通知。");

    val destructive: Boolean get() = this == Ban
}

internal const val MemberAdminPageSize = 20
internal const val AdminMemberQueryLimit = 40
private val memberIdPattern = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

internal fun adminMemberKeyword(raw: String): String? {
    val word = raw.trim().removePrefix("@").trim()
    return word.takeIf { it.length in 2..AdminMemberQueryLimit && it.any(Char::isLetterOrDigit) &&
        it.none { c -> c == '@' || c == '%' || c.isISOControl() } }
}

internal fun AdminMember.isDisplayMatch(query: String): Boolean =
    username.contains(query, ignoreCase = true) || nickname.orEmpty().contains(query, ignoreCase = true)

internal fun adminMemberRoleLabel(role: String): String = when (role) {
    "super_admin" -> "超级管理员"
    "admin" -> "管理员"
    "moderator" -> "版主"
    "auditor" -> "审核员"
    "user" -> "普通成员"
    else -> "其他角色"
}

internal fun adminMemberStatusLabel(status: String): String = when (status) {
    "active" -> "正常"
    "probation" -> "见习"
    "banned" -> "封禁"
    "deactivated" -> "已注销"
    "deleting" -> "注销缓冲期"
    else -> "未知"
}

internal fun permittedMemberActions(actor: String, member: AdminMember): List<AdminMemberAction> {
    if (actor.isBlank() || actor.equals(member.id, ignoreCase = true) || !memberIdPattern.matches(member.id) ||
        member.username.isBlank() || member.role != "user") return emptyList()
    return when (member.status) {
        "active" -> listOf(AdminMemberAction.Ban)
        "probation" -> listOf(AdminMemberAction.Promote, AdminMemberAction.Ban)
        "banned" -> listOf(AdminMemberAction.Unban)
        else -> emptyList()
    }
}

internal fun canConfirmMemberAction(actor: String, member: AdminMember, action: AdminMemberAction, username: String): Boolean =
    username.trim() == member.username && action in permittedMemberActions(actor, member)

internal fun sameMemberActionTarget(expected: AdminMember, latest: AdminMember): Boolean =
    expected.id == latest.id && expected.username == latest.username && expected.role == latest.role &&
        expected.status == latest.status
