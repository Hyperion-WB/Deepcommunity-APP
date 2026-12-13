package top.deepcommunity.app

import org.junit.Assert.*
import org.junit.Test
import top.deepcommunity.app.ui.common.WebFallbackPolicy

class WebFallbackPolicyTest {
    @Test fun onlyOfficialHttpsOriginCanCarryTheAppSession() {
        listOf(
            "http://deepcommunity.top/?tab=farm",
            "https://deepcommunity.top.example.test/",
            "https://deepcommunity.top@example.test/",
            "https://someone@deepcommunity.top/",
            "https://deepcommunity.top:444/",
            "javascript:void(0)",
            "file:///android_asset/page.html"
        ).forEach { assertNull(it, WebFallbackPolicy.firstParty(it)) }
        assertNotNull(WebFallbackPolicy.firstParty("https://deepcommunity.top/?tab=farm"))
        assertNotNull(WebFallbackPolicy.firstParty("https://deepcommunity.top/?post=123&comment=456"))
    }

    @Test fun credentialsAndBootstrapCannotBecomeDestinations() {
        listOf(
            "https://deepcommunity.top/?%61ccess_token=example",
            "https://deepcommunity.top/#github_auth=1&access_token=example",
            "https://deepcommunity.top/?refresh_token=example",
            WebFallbackPolicy.bootstrapUrl
        ).forEach {
            assertNull(it, WebFallbackPolicy.firstParty(it))
            assertNull(it, WebFallbackPolicy.external(it))
        }
        assertNotNull(WebFallbackPolicy.external("https://example.test/"))
        assertFalse(WebFallbackPolicy.isShortSession("not-a-jwt</script>"))
        assertTrue(WebFallbackPolicy.isShortSession("header_123.payload_123.signature_123"))
    }
}
