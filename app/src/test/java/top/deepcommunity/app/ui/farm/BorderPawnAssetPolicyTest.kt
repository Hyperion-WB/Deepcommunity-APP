package top.deepcommunity.app.ui.farm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class BorderPawnAssetPolicyTest {
    private val root = BorderPawnAssetPolicy.entry.removeSuffix("index.html")

    @Test fun permitsExpectedLocalDocumentsAndSubresourcesOnly() {
        assertEquals("border-pawn/index.html", BorderPawnAssetPolicy.resolve(root + "index.html", "GET", true)?.path)
        assertEquals("text/html", BorderPawnAssetPolicy.resolve(root + "mod-guide.html", "GET", true)?.mime)
        assertEquals("image/webp", BorderPawnAssetPolicy.resolve(root + "assets/shop.webp", "GET", false)?.mime)
        assertEquals("text/javascript", BorderPawnAssetPolicy.resolve(root + "engine.js", "GET", false)?.mime)
        assertNull(BorderPawnAssetPolicy.resolve(root + "engine.js", "GET", true))
        assertEquals("text/javascript", BorderPawnAssetPolicy.resolve(root + "mod-example.js", "GET", false)?.mime)
        for (script in listOf("stall.js", "stall-stock.js", "guest-goods.js", "shop-route-content.js", "shop-route-engine.js", "shop-route-ui.js", "shop-pressure-engine.js", "shop-pressure-ui.js")) {
            assertEquals("text/javascript", BorderPawnAssetPolicy.resolve(root + script, "GET", false)?.mime)
            assertNull(BorderPawnAssetPolicy.resolve(root + script, "GET", true))
        }
        assertNull(BorderPawnAssetPolicy.resolve(root + "example-mod.json", "GET", false))
    }

    @Test fun onlyTrustedGestureMayRequestNativeExitAndItIsNeverServed() {
        val exit = root + "native-exit"
        val localDocument = root + "index.html"
        assertTrue(BorderPawnAssetPolicy.isNativeExit(exit, "GET", true, true, localDocument))
        assertFalse(BorderPawnAssetPolicy.isNativeExit(exit, "GET", true, false, localDocument))
        assertFalse(BorderPawnAssetPolicy.isNativeExit(exit, "GET", false, true, localDocument))
        assertFalse(BorderPawnAssetPolicy.isNativeExit(exit, "POST", true, true, localDocument))
        assertFalse(BorderPawnAssetPolicy.isNativeExit(exit + "?target=farm", "GET", true, true, localDocument))
        assertFalse(BorderPawnAssetPolicy.isNativeExit(exit + "#exit", "GET", true, true, localDocument))
        assertFalse(BorderPawnAssetPolicy.isNativeExit(exit, "GET", true, true, "https://deepcommunity.top/"))
        assertNull(BorderPawnAssetPolicy.resolve(exit, "GET", false))
    }

    @Test fun blocksNonCanonicalRequests() {
        listOf(
            root + "../index.html", root + "%2e%2e/index.html", root + "/index.html",
            root.replace("/border-pawn/", "/recycling-night/") + "index.html",
            root + "index.html?remote=1", root + "unknown.js", root.replace("https:", "http:") + "index.html",
            root.replace(".net/", ".net.evil.test/") + "index.html",
            root.replace(".net/", ".net:443/") + "index.html",
            root.replace("https://", "https://name@") + "index.html",
            "file:///android_asset/border-pawn/index.html", "content://appassets.androidplatform.net/index.html",
        ).forEach { assertNull(it, BorderPawnAssetPolicy.resolve(it, "GET", false)) }
        assertNull(BorderPawnAssetPolicy.resolve(root + "index.html", "POST", true))
    }
}
