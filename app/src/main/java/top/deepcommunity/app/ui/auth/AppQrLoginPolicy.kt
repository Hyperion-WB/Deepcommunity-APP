package top.deepcommunity.app.ui.auth

internal const val APP_QR_ORIGIN = "https://deepcommunity.top"
private val qrTokenPattern = Regex("[A-Za-z0-9_-]{16,128}")
private val qrPairCodePattern = Regex("[0-9]{6}")

internal class AppQrChallenge(
    val scanToken: String,
    val exchangeToken: String,
    val pairCode: String,
    val expiresIn: Int,
) {
    val qrUrl: String get() = "$APP_QR_ORIGIN/#qr_app_login=$scanToken"
    override fun toString() = "AppQrChallenge([redacted])"
}

internal fun appQrChallenge(scan: String, exchange: String, code: String, expires: Int): AppQrChallenge? {
    if (!qrTokenPattern.matches(scan) || !qrTokenPattern.matches(exchange) || scan == exchange ||
        !qrPairCodePattern.matches(code) || expires !in 1..120) return null
    return AppQrChallenge(scan, exchange, code, expires)
}

internal enum class AppQrDecision { WAIT, EXCHANGE, END }
internal fun appQrDecision(status: String): AppQrDecision = when (status) {
    "pending" -> AppQrDecision.WAIT
    "confirmed" -> AppQrDecision.EXCHANGE
    else -> AppQrDecision.END
}
