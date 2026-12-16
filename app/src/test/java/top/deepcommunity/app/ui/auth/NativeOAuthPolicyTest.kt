package top.deepcommunity.app.ui.auth

import java.security.MessageDigest
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeOAuthPolicyTest {
    private val flow = "A".repeat(32)
    private val ticket = "B".repeat(43)
    private val callback = "$OAuthReturnScheme://signin/return?flow=$flow&ticket=$ticket"

    @Test fun onlyTheExactCallbackAndTwoOpaqueParametersAreAccepted() {
        val result = parseOAuthBrowserReturn(callback)
        assertEquals(flow, result?.flow)
        assertEquals(ticket, result?.ticket)
        for (bad in listOf(callback + "&access_token=x", callback + "#f", callback.replace("/return", "/other"),
            callback.replace("://signin", "://attacker@signin"),
            callback.replace("://signin", "://signin:444"),
            callback.replace("ticket=$ticket", "ticket=B"),
            callback.replace("$OAuthReturnScheme:", "https:"))) assertNull(parseOAuthBrowserReturn(bad))
    }

    @Test fun providerLaunchAlwaysUsesFixedCommunityHttpsOrigin() {
        assertEquals("https://deepcommunity.top/api/auth/mobile-oauth/github/launch?flow=$flow",
            buildOAuthLaunchUrl(LoginProvider.Github, flow))
        assertTrue(buildOAuthLaunchUrl(LoginProvider.Gitee, flow)!!.contains("/gitee/launch"))
        assertNull(buildOAuthLaunchUrl(LoginProvider.Gitee, "$flow&url=https://attacker.invalid/"))
    }

    @Test fun proofUsesRandomUnpaddedVerifierAndSha256() {
        val proof = createOAuthProof()
        val expected = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(MessageDigest.getInstance("SHA-256").digest(proof.verifier.toByteArray(Charsets.US_ASCII)))
        assertEquals(43, proof.verifier.length)
        assertEquals(expected, proof.challenge)
        assertNotEquals(proof.verifier, createOAuthProof().verifier)
    }

    @Test fun expiredOrOtherFlowCannotRedeemLocally() {
        val pending = PendingOAuth(LoginProvider.Github, flow, createOAuthProof(), 900)
        val returned = parseOAuthBrowserReturn(callback)
        assertNotNull(returned)
        assertTrue(pending.accepts(returned!!, 899))
        assertFalse(pending.accepts(returned, 900))
        assertFalse(pending.accepts(OAuthBrowserReturn("C".repeat(32), ticket), 100))
        assertFalse(pending.accepts(OAuthBrowserReturn(flow, "bad"), 100))
    }
}
