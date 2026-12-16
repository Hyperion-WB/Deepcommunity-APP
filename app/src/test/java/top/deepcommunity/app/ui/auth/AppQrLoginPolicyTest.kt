package top.deepcommunity.app.ui.auth

import org.junit.Assert.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.Decoder
import org.junit.Test

class AppQrLoginPolicyTest {
    private val scan = "s".repeat(32)
    private val exchange = "x".repeat(32)
    @Test fun officialQrIncludesOnlyScanToken() {
        val challenge = appQrChallenge(scan, exchange, "012345", 120)!!
        assertEquals("https://deepcommunity.top/#qr_app_login=$scan", challenge.qrUrl)
        assertFalse(challenge.qrUrl.contains(exchange))
        assertFalse(challenge.qrUrl.contains(challenge.pairCode))
        assertFalse(challenge.toString().contains(scan))
        assertFalse(challenge.toString().contains(exchange))
    }

    @Test fun generatedQrRoundTripsWithoutPairCodeOrExchangeSecret() {
        val challenge = appQrChallenge(scan, exchange, "012345", 120)!!
        val rendered = QRCodeWriter().encode(challenge.qrUrl, BarcodeFormat.QR_CODE, 1, 1,
            mapOf(EncodeHintType.MARGIN to 4))
        val bounds = rendered.enclosingRectangle
        assertEquals(4, bounds[0])
        assertEquals(4, bounds[1])
        val matrix = BitMatrix(bounds[2], bounds[3])
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (rendered[x + bounds[0], y + bounds[1]]) matrix.set(x, y)
        }
        assertEquals(challenge.qrUrl, Decoder().decode(matrix).text)
    }

    @Test fun malformedChallengeIsRejected() {
        assertNull(appQrChallenge("$scan&extra=1", exchange, "012345", 120))
        assertNull(appQrChallenge(scan, scan, "012345", 120))
        assertNull(appQrChallenge(scan, exchange, "12345", 120))
        assertNull(appQrChallenge(scan, exchange, "012345", 121))
    }

    @Test fun onlyServerConfirmationAllowsExchange() {
        assertEquals(AppQrDecision.WAIT, appQrDecision("pending"))
        assertEquals(AppQrDecision.EXCHANGE, appQrDecision("confirmed"))
        for (status in listOf("consumed", "expired", "cancelled", "scanned", "unknown")) {
            assertEquals(AppQrDecision.END, appQrDecision(status))
        }
    }
}
