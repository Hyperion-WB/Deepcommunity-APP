package top.deepcommunity.app.ui.chat

internal const val GROUP_BADGE_NAME_LIMIT = 32

private fun isGroupBadgeManager(role: String?): Boolean = role == "owner" || role == "admin"

/** The intersection of server permissions to read and to modify another member's badges.
 * Website staff 'admin' can grant/revoke but cannot read another person's badge IDs
 * without a group role. The legacy 'root' role alone can read, but cannot mutate. */
internal fun canManageGroupMemberBadges(groupRole: String?, siteRole: String?): Boolean =
    isGroupBadgeManager(groupRole) || siteRole == "super_admin"

internal fun canGrantOwnGroupBadge(groupRole: String?, siteRole: String?, isMember: Boolean): Boolean =
    isMember && (canManageGroupMemberBadges(groupRole, siteRole) || siteRole == "admin")

internal fun validGroupBadgeName(raw: String): String? = raw.trim().takeIf {
    it.isNotEmpty() && it.codePointCount(0, it.length) <= GROUP_BADGE_NAME_LIMIT &&
        it.none { ch -> ch < ' ' || ch == '\u007f' }
}
