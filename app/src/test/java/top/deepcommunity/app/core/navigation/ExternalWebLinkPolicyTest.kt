package top.deepcommunity.app.core.navigation

import org.junit.Assert.*
import org.junit.Test

class ExternalWebLinkPolicyTest {
    @Test fun onlyHttpAndHttpsWithExactAuthority() {
        val accepted = externalWebLink("HTTPS://Example.com:8443/post?q=1")!!
        assertEquals("https://example.com:8443", accepted.origin)
        assertTrue(accepted.destination.startsWith("https://"))
        assertNotEquals(externalWebLink("https://child.example.com")!!.origin, accepted.origin)
        assertEquals("http://example.com", externalWebLink("http://example.com")!!.origin)
    }

    @Test fun rejectsAmbiguousOrUnsafeTargets() {
        val bad = listOf("intent://example.com", "javascript:alert(1)", "file:///etc/somewhere",
            "https://someone@example.com", "https://example.com%40evil.test", "https://example.com\\evil",
            "https://example.com\n", "https://example.com:/", "https://example.com:99999",
            "https://example.com.evil\u202E.example", "//example.com", "https:///example.com")
        for (link in bad) assertNull(link, externalWebLink(link))
        assertNull(externalWebLink("www.example.com"))
        assertEquals("https://www.example.com", externalWebLink("www.example.com", true)?.origin)
        for (input in listOf("mailto:hello@example.com", "//example.com", "javascript:1")) {
            assertNull(input, externalWebLink(input, true))
        }
    }

    @Test fun optOutOnlyAppliesToSuccessfulExplicitHttpsContinue() {
        val https = externalWebLink("https://example.com")!!
        assertFalse(shouldRememberExternalSite(https, checked = true, launched = false))
        assertFalse(shouldRememberExternalSite(https, checked = false, launched = true))
        assertTrue(shouldRememberExternalSite(https, checked = true, launched = true))
        val http = externalWebLink("http://example.com")!!
        assertFalse(shouldRememberExternalSite(http, checked = true, launched = true))
    }
}
