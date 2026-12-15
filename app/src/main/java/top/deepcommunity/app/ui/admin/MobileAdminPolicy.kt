package top.deepcommunity.app.ui.admin

internal enum class MobileAdminScope { Admin, Super }

internal fun mobileAdminScope(role: String?): MobileAdminScope? = when (role) {
    "admin" -> MobileAdminScope.Admin
    "super_admin" -> MobileAdminScope.Super
    else -> null
}

internal fun mobileAdminAllows(scope: MobileAdminScope?, superOnly: Boolean): Boolean =
    if (superOnly) scope == MobileAdminScope.Super else scope != null

internal data class VerifiedMobileAdmin(val scope: MobileAdminScope, val generation: Long)

/** Do not resize the open menu on late authorization or carry a choice into another account. */
internal fun showWorkbenchInSettingsMenu(
    openedWith: VerifiedMobileAdmin?,
    verifiedNow: VerifiedMobileAdmin?,
): Boolean = openedWith != null && openedWith == verifiedNow
