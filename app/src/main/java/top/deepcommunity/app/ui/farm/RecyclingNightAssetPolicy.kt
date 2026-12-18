package top.deepcommunity.app.ui.farm

import java.net.URI

internal object RecyclingNightAssetPolicy {
    private const val host = "appassets.androidplatform.net"
    private const val prefix = "/assets/recycling-night/"
    const val entry = "https://$host${prefix}index.html"

    private val files = mapOf(
        "index.html" to "text/html",
        "mod-guide.html" to "text/html",
        "ui.js" to "text/javascript",
        "engine.js" to "text/javascript",
        "content.js" to "text/javascript",
        "campaign-data.js" to "text/javascript",
        "campaign-puzzles.js" to "text/javascript",
        "handbook.js" to "text/javascript",
        "mod-guide.js" to "text/javascript",
        "mod-format.js" to "text/javascript",
        "styles.css" to "text/css",
        "handbook.css" to "text/css",
        "android.css" to "text/css",
        "mod-guide.css" to "text/css",
        "assets/yard.webp" to "image/webp",
        "assets/chapters.webp" to "image/webp",
        "assets/machines.svg" to "image/svg+xml",
        "example-mod.json" to "application/json",
    )

    data class Asset(val path: String, val mime: String)

    fun resolve(url: String, method: String, document: Boolean): Asset? {
        if (method != "GET") return null
        val uri = try { URI(url) } catch (_: Exception) { return null }
        if (uri.scheme != "https" || uri.rawAuthority != host || uri.rawQuery != null) return null
        val path = uri.rawPath?.takeIf { it.startsWith(prefix) } ?: return null
        val name = path.removePrefix(prefix)
        val mime = files[name] ?: return null
        if (document && mime != "text/html") return null
        return Asset("recycling-night/$name", mime)
    }
}
