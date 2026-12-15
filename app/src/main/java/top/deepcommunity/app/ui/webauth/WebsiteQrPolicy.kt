package top.deepcommunity.app.ui.webauth

import java.net.URI

internal const val WEBSITE_QR_HOST = "deepcommunity.top"
internal const val WEBSITE_QR_ORIGIN = "https://deepcommunity.top/"
private val scanQuery = Regex("qr_login=([A-Za-z0-9_-]{43})")
private val challengeId = Regex("[A-Za-z0-9_-]{22}")

/** Keep the capability out of accidental diagnostics and UI state. */
internal class WebsiteQrCode(val scanToken: String) {
    override fun toString(): String = "WebsiteQrCode([redacted])"
}

internal fun parseWebsiteQr(raw: String): WebsiteQrCode? {
    if (raw.length > 100) return null
    // QR contents are data, not a destination. Demand the exact first-party
    // desktop login URL including the root path and a single canonical query.
    val url = runCatching { URI(raw) }.getOrNull() ?: return null
    if (url.scheme != "https" || url.rawAuthority != WEBSITE_QR_HOST ||
        url.rawPath != "/" || url.rawFragment != null
    ) return null
    val token = scanQuery.matchEntire(url.rawQuery ?: "")?.groupValues?.getOrNull(1) ?: return null
    return WebsiteQrCode(token)
}

internal fun validWebsiteQrSession(id: String): Boolean = challengeId.matches(id)

internal fun matchesWebsiteQrReview(
    expectedId: String,
    expectedUsername: String,
    receivedId: String,
    receivedUsername: String
): Boolean = validWebsiteQrSession(expectedId) && expectedId == receivedId &&
    expectedUsername.isNotBlank() && expectedUsername == receivedUsername

/** Avoid remote display text reordering the owner/website confirmation fields. */
internal fun cleanQrDisplayName(value: String): String = value
    .filter { !it.isISOControl() && Character.getType(it) != Character.FORMAT.toInt() }
    .trim().take(80)

internal enum class WebsiteQrFailure {
    Invalid, Multiple, Expired, Denied, Conflict, SignedOut, Unavailable, UnknownConfirmation,
    NoCode, UnreadablePhoto, CameraUnavailable, PermissionDenied
}

internal fun websiteQrHttpFailure(code: Int): WebsiteQrFailure = when (code) {
    400, 422 -> WebsiteQrFailure.Invalid
    401 -> WebsiteQrFailure.SignedOut
    403 -> WebsiteQrFailure.Denied
    409 -> WebsiteQrFailure.Conflict
    410 -> WebsiteQrFailure.Expired
    else -> WebsiteQrFailure.Unavailable
}
