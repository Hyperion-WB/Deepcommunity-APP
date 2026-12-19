package top.deepcommunity.app.ui.farm

import java.net.URI

internal object BorderPawnAssetPolicy {
    private const val host = "appassets.androidplatform.net"
    private const val prefix = "/assets/border-pawn/"
    const val entry = "https://$host${prefix}index.html"
    private const val nativeExit = "https://$host${prefix}native-exit"

    private val files = mapOf(
        "index.html" to "text/html",
        "assets/outer-harbor.webp" to "image/webp",
        "shop-sequel-content.js" to "text/javascript",
        "shop-sequel-engine.js" to "text/javascript",
        "android-slot-sync.js" to "text/javascript",
        "mod-guide.html" to "text/html",
        "style.css" to "text/css",
        "mod-guide.css" to "text/css",
        "ui.js" to "text/javascript",
        "engine.js" to "text/javascript",
        "content.js" to "text/javascript",
        "expansion.js" to "text/javascript",
        "mod-guide.js" to "text/javascript",
        "mod-format.js" to "text/javascript",
        "handbook.js" to "text/javascript",
        "stall.js" to "text/javascript",
        "stall-stock.js" to "text/javascript",
        "guest-goods.js" to "text/javascript",
        "night-ui.js" to "text/javascript",
        "shop-ui.js" to "text/javascript",
        "shop-pressure-ui.js" to "text/javascript",
        "shop-pressure-engine.js" to "text/javascript",
        "shop-route-ui.js" to "text/javascript",
        "shop-route-engine.js" to "text/javascript",
        "shop-route-content.js" to "text/javascript",
        "shop-engine.js" to "text/javascript",
        "shop-content.js" to "text/javascript",
        "shop-contracts.js" to "text/javascript",
        "shop-style.css" to "text/css",
        "shop-network-content.js" to "text/javascript",
        "shop-network-engine.js" to "text/javascript",
        "shop-network-ui.js" to "text/javascript",
        "shop-network-style.css" to "text/css",
        "shop-career-engine.js" to "text/javascript",
        "shop-career-ui.js" to "text/javascript",
        "shop-career-style.css" to "text/css",
        "shop-shelf-engine.js" to "text/javascript",
        "shop-shelf-ui.js" to "text/javascript",
        "shop-shelf-style.css" to "text/css",
        "shop-returning-engine.js" to "text/javascript",
        "shop-port-walk.js" to "text/javascript",
        "assets/career-harbor.webp" to "image/webp",
        "night-catalog.js" to "text/javascript",
        "night-season.js" to "text/javascript",
        "night-chapters-a.js" to "text/javascript",
        "night-chapters-b.js" to "text/javascript",
        "night-wares.js" to "text/javascript",
        "handbook.css" to "text/css",
        "mod-example.js" to "text/javascript",
        "assets/shop.webp" to "image/webp",
        "assets/shop-room.webp" to "image/webp",
        "assets/artifacts.webp" to "image/webp",
        "assets/portraits.webp" to "image/webp",
        "assets/districts.webp" to "image/webp",
        "assets/night-props.webp" to "image/webp",
        "assets/basketball-toy.webp" to "image/webp",
        "assets/stall-props.webp" to "image/webp",
        "assets/guest-props.webp" to "image/webp",
        "assets/roam-props-1.webp" to "image/webp",
        "assets/roam-props-2.webp" to "image/webp",
        "assets/roam-props-3.webp" to "image/webp",
        "assets/roam-props-4.webp" to "image/webp",
        "assets/roam-props-5.webp" to "image/webp",
        "assets/roam-props-6.webp" to "image/webp",
    )

    data class Asset(val path: String, val mime: String)

    // Control URL is never a resource: only a real gesture from a trusted local document can leave.
    fun isNativeExit(url: String, method: String, mainFrame: Boolean, gesture: Boolean, source: String?): Boolean =
        url == nativeExit && method == "GET" && mainFrame && gesture &&
            source?.let { resolve(it, "GET", document = true) } != null

    fun resolve(url: String, method: String, document: Boolean): Asset? {
        if (method != "GET") return null
        val uri = try { URI(url) } catch (_: Exception) { return null }
        if (uri.scheme != "https" || uri.rawAuthority != host || uri.rawQuery != null) return null
        val path = uri.rawPath?.takeIf { it.startsWith(prefix) } ?: return null
        val name = path.removePrefix(prefix)
        val mime = files[name] ?: return null
        if (document && mime != "text/html") return null
        return Asset("border-pawn/$name", mime)
    }
}
