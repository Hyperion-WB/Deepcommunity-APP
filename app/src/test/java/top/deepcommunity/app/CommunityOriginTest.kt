package top.deepcommunity.app

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.deepcommunity.app.core.network.isCommunityOrigin

class CommunityOriginTest {
    @Test fun onlyCanonicalHttpsOriginCanAttachOrRefreshAppCredentials() {
        assertTrue("https://deepcommunity.top/api/stickers".toHttpUrl().isCommunityOrigin())
        assertTrue("https://deepcommunity.top:443/uploads/example.webp".toHttpUrl().isCommunityOrigin())
        listOf(
            "http://deepcommunity.top/uploads/example.webp",
            "https://deepcommunity.top:444/uploads/example.webp",
            "https://www.deepcommunity.top/uploads/example.webp",
            "https://images.example.test/uploads/example.webp",
            "https://deepcommunity.top.example.test/uploads/example.webp",
            "https://user:pass@deepcommunity.top/uploads/example.webp",
        ).forEach { assertFalse(it, it.toHttpUrl().isCommunityOrigin()) }
    }
}
