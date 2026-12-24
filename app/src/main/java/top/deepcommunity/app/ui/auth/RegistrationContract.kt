package top.deepcommunity.app.ui.auth

import java.util.Locale
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class RegistrationEmailConfig(
    val configured: Boolean,
    val required: Boolean
)

@Serializable
internal data class RegistrationChallengeResponse(
    @SerialName("challenge_id") val id: String,
    val image: String,
    @SerialName("expires_in") val expiresIn: Int
)

@Serializable
internal data class RegistrationEmailRequest(
    val email: String,
    val purpose: String = "register",
    @SerialName("captcha_token") val captchaToken: String
)

@Serializable
internal data class RegistrationEmailResponse(
    val message: String = "",
    @SerialName("registration_proof") val proof: String = "",
    @SerialName("cooldown_seconds") val cooldown: Int = 60,
    @SerialName("expires_in") val expiresIn: Int = 0
)

@Serializable
internal data class RegistrationRequest(
    val username: String,
    val email: String,
    val password: String,
    @SerialName("invite_code") val inviteCode: String? = null,
    @SerialName("email_code") val emailCode: String? = null,
    @SerialName("captcha_token") val captchaToken: String
)

internal val registrationIdPattern = Regex("[A-Za-z0-9_-]{43}")
internal val registrationProofPattern = Regex("local-proof\\.[A-Za-z0-9_-]{43}")
private val answerPattern = Regex("[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{5}")
private val usernamePattern = Regex("[a-zA-Z0-9_\\u4e00-\\u9fa5]{3,32}")
private val emailPattern = Regex("[^\\s@]{1,128}@[^\\s@]{1,128}\\.[^\\s@]{1,64}")

internal fun registrationEmail(raw: String): String = raw.trim().lowercase(Locale.ROOT)
internal fun registrationEmailValid(raw: String): Boolean = registrationEmail(raw).matches(emailPattern)
internal fun registrationChallengeToken(id: String, raw: String): String? {
    val answer = raw.trim().uppercase(Locale.ROOT)
    return if (id.matches(registrationIdPattern) && answer.matches(answerPattern))
        "local.$id.$answer" else null
}
internal fun registrationOtpToken(proof: String?, proofEmail: String?, email: String, code: String): String? =
    proof?.takeIf { it.matches(registrationProofPattern) && proofEmail == registrationEmail(email) &&
        code.trim().matches(Regex("[0-9]{6}")) }

internal fun registrationFieldError(username: String, email: String, password: String, confirm: String): String? = when {
    !username.trim().matches(usernamePattern) -> "用户名需为 3～32 位中文、英文字母、数字或下划线"
    !registrationEmailValid(email) -> "请输入有效的邮箱地址"
    password.length !in 8..64 -> "密码需为 8～64 位字符"
    password.any { it !in '!'..'~' } -> "密码仅支持不含空格的英文、数字及英文符号"
    !password.any { it in 'a'..'z' || it in 'A'..'Z' } || !password.any { it in '0'..'9' } -> "密码需要同时包含字母和数字"
    password != confirm -> "两次输入的密码不一致"
    listOf(username.trim(), registrationEmail(email).substringBefore('@')).any {
        it.length >= 3 && password.contains(it, ignoreCase = true)
    } -> "密码不能包含用户名或邮箱前缀"
    else -> null
}

/** The server controls the resend limit; local elapsed time only avoids accidental retries. */
internal fun registrationRetrySeconds(header: String?, message: String): Int =
    (header?.toIntOrNull() ?: Regex("(\\d+)\\s*秒").find(message)?.groupValues?.get(1)?.toIntOrNull() ?: 0)
        .coerceIn(0, 3600)
