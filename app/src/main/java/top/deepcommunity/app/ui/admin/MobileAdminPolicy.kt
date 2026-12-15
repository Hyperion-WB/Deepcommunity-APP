package top.deepcommunity.app.ui.admin

internal enum class MobileAdminScope { Admin, Super }

internal fun mobileAdminScope(role: String?): MobileAdminScope? = when (role) {
    "admin" -> MobileAdminScope.Admin
    "super_admin" -> MobileAdminScope.Super
    else -> null
}

internal fun mobileAdminAllows(scope: MobileAdminScope?, superOnly: Boolean): Boolean =
    if (superOnly) scope == MobileAdminScope.Super else scope != null
