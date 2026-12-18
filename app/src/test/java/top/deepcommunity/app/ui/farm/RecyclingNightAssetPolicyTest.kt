package top.deepcommunity.app.ui.farm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecyclingNightAssetPolicyTest {
    private val root = RecyclingNightAssetPolicy.entry.removeSuffix("index.html")

    @Test fun permitsExpectedLocalDocumentsAndSubresourcesOnly() {
        assertEquals("recycling-night/index.html", RecyclingNightAssetPolicy.resolve(root + "index.html", "GET", true)?.path)
        assertEquals("text/html", RecyclingNightAssetPolicy.resolve(root + "mod-guide.html", "GET", true)?.mime)
        assertEquals("image/svg+xml", RecyclingNightAssetPolicy.resolve(root + "assets/machines.svg#press", "GET", false)?.mime)
        assertEquals("text/javascript", RecyclingNightAssetPolicy.resolve(root + "engine.js", "GET", false)?.mime)
        assertNull(RecyclingNightAssetPolicy.resolve(root + "engine.js", "GET", true))
    }

    @Test fun blocksNonCanonicalRequests() {
        listOf(
            root + "../index.html", root + "%2e%2e/index.html", root + "/index.html",
            root + "index.html?remote=1", root + "unknown.js", root.replace("https:", "http:") + "index.html",
            root.replace(".net/", ".net.evil.test/") + "index.html",
            root.replace(".net/", ".net:443/") + "index.html",
            root.replace("https://", "https://name@") + "index.html",
            "file:///android_asset/recycling-night/index.html", "content://appassets.androidplatform.net/index.html",
        ).forEach { assertNull(it, RecyclingNightAssetPolicy.resolve(it, "GET", false)) }
        assertNull(RecyclingNightAssetPolicy.resolve(root + "index.html", "POST", true))
    }
}
