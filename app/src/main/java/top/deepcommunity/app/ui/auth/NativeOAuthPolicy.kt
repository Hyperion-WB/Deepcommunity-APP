package top.deepcommunity.app.ui.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

enum class LoginProvider(val wire: String, val label: String) {
    Github("github", "GitHub"), Gitee("gitee", "Gitee")
}

internal const val OAuthReturnScheme = "top.deepcommunity.app.oauth"
private const val OAuthSite = "https://deepcommunity.top"
private val flowPattern = Regex("[A-Za-z0-9_-]{32}")
private val ticketPattern = Regex("[A-Za-z0-9_-]{43}")
private val returnPattern = Regex(
    Regex.escape(OAuthReturnScheme) + "://signin/return\\?flow=([A-Za-z0-9_-]{32})&ticket=([A-Za-z0-9_-]{43})"
)

// These are not data classes: do not print authorization material in toString().
internal class OAuthBrowserReturn(val flow: String, val ticket: String)
internal class OAuthProof(val verifier: String, val challenge: String)

internal fun parseOAuthBrowserReturn(uri: String): OAuthBrowserReturn? =
    returnPattern.matchEntire(uri)?.destructured?.let { (flow, ticket) -> OAuthBrowserReturn(flow, ticket) }

internal fun buildOAuthLaunchUrl(provider: LoginProvider, flow: String): String? =
    if (flowPattern.matches(flow)) "$OAuthSite/api/auth/mobile-oauth/${provider.wire}/launch?flow=$flow" else null

internal fun createOAuthProof(): OAuthProof {
    val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
    val base64 = Base64.getUrlEncoder().withoutPadding()
    val verifier = base64.encodeToString(bytes)
    val challenge = base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
    return OAuthProof(verifier, challenge)
}

internal class PendingOAuth(
    val provider: LoginProvider,
    val flow: String,
    val proof: OAuthProof,
    private val expiresAt: Long
) {
    fun accepts(returned: OAuthBrowserReturn, timestamp: Long): Boolean =
        timestamp < expiresAt && flow == returned.flow && ticketPattern.matches(returned.ticket)
}
