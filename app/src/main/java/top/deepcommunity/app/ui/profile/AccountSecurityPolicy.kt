package top.deepcommunity.app.ui.profile

internal fun validNewPassword(value: String): Boolean =
    value.length in 8..64 && value.all { it in '!'..'~' } &&
        value.any { it in 'A'..'Z' || it in 'a'..'z' } && value.any { it in '0'..'9' }

private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
internal fun validSecurityEmail(value: String): Boolean = value.length <= 254 && emailPattern.matches(value)
internal fun mayBindSecurityEmail(email: String, code: String, recipient: String?): Boolean =
    validSecurityEmail(email) && recipient != null && recipient == email &&
        code.length == 6 && code.all { it in '0'..'9' }

internal fun mayDeactivateSecurityAccount(input: String, username: String, external: Boolean): Boolean =
    if (external) username.isNotBlank() && input.trim().equals(username, ignoreCase = true) else input.isNotBlank()

internal fun canSelfDeactivate(role: String?): Boolean = !role.orEmpty().lowercase().let {
    it == "super_admin" || it == "admin" || it == "moderator" || it == "auditor"
}
