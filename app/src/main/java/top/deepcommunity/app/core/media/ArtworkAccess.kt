package top.deepcommunity.app.core.media

import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.designsystem.component.publicFrameArtwork
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import java.util.concurrent.TimeUnit

/** This is a permission set for anonymous static files, not a download queue.
 * Personal stickers use the same upload directory: matching a path alone proves nothing. */
internal class OfficialArtworkIndex(private val now: () -> Long = System::nanoTime) {
    private data class Index(val at: Long, val urls: Set<String>)
    @Volatile private var index: Index? = null

    fun replace(catalog: OfficialStickerCatalog) {
        val urls = HashSet<String>()
        catalog.series.asSequence().flatMap { it.items.asSequence() }.take(3000).forEach { item ->
            if (officialPath.matches(item.url)) {
                urls += Constants.BASE_URL.trimEnd('/') + item.url
                item.thumbUrl?.takeIf(officialPath::matches)?.let { urls += Constants.BASE_URL.trimEnd('/') + it }
            }
        }
        index = Index(now(), urls)
    }

    fun contains(url: String): Boolean = index?.let {
        now() - it.at in 0L until TimeUnit.MINUTES.toNanos(5) && url in it.urls
    } ?: false

    private companion object {
        val officialPath = Regex("""/uploads/stickers/[A-Za-z0-9_-]{1,120}\.(?:gif|png|webp|jpe?g)""", RegexOption.IGNORE_CASE)
    }
}

internal val officialArtworkIndex = OfficialArtworkIndex()
internal enum class ArtworkAccess { PACKAGED, ANONYMOUS, SESSION_AVATAR, SESSION_MEDIA, UNCACHED }

private val packageAsset = Regex("""file:///android_asset/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\.[A-Za-z0-9]+""")
private val uploadedFace = Regex("""(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\.(?:png|webp|jpe?g|gif)""", RegexOption.IGNORE_CASE)

/** Do not canonicalize unknown URLs into an allow-listed path. User queries/headers,
 * private chat/gallery/AI results and arbitrary content/file URIs must remain isolated. */
internal fun artworkAccess(
    url: String, hasHeaders: Boolean, avatarFace: Boolean, signedIn: Boolean,
    official: OfficialArtworkIndex = officialArtworkIndex, sessionMedia: Boolean = false
): ArtworkAccess {
    if (hasHeaders) return ArtworkAccess.UNCACHED
    if (packageAsset.matches(url)) return ArtworkAccess.PACKAGED
    if (url in publicFrameArtwork || official.contains(url) || publicTravelPreview(url)) return ArtworkAccess.ANONYMOUS
    val prefix = Constants.BASE_URL + "uploads/"
    if (avatarFace && signedIn && url.startsWith(prefix) && uploadedFace.matches(url.removePrefix(prefix)))
        return ArtworkAccess.SESSION_AVATAR
    if (sessionMedia && signedIn && sessionMediaUrl(url)) return ArtworkAccess.SESSION_MEDIA
    return ArtworkAccess.UNCACHED
}

/** Only explicitly selected community uploads and the exact bounded thumbnail
 * endpoint qualify. Raw third-party URLs, signed queries, gallery APIs, originals
 * from the travel/artist endpoints, and arbitrary authenticated resources do not. */
internal fun sessionMediaUrl(url: String): Boolean {
    val origin = Constants.BASE_URL.trimEnd('/')
    val path = url.removePrefix(origin)
    if (path == url) return false
    fun validUpload(value: String): Boolean =
        value.startsWith("/uploads/") && value.length <= 512 &&
            uploadedFace.matches(value.removePrefix("/uploads/")) &&
            !value.startsWith("/uploads/draw/", true) &&
            !value.startsWith("/uploads/stickers/", true)
    if (validUpload(path)) return true
    val size = listOf(320, 640, 960).firstOrNull { path.endsWith("&w=$it&private=true") } ?: return false
    val encoded = path.removePrefix("/api/users/avatar?path=").removeSuffix("&w=$size&private=true")
    if (path != "/api/users/avatar?path=" + encoded + "&w=$size&private=true") return false
    val decoded = runCatching { java.net.URLDecoder.decode(encoded, "UTF-8") }.getOrNull() ?: return false
    return validUpload(decoded) && java.net.URLEncoder.encode(decoded, "UTF-8") == encoded
}

/** Public Nginx static assets, never the collectible original or arbitrary travel/API URL. */
private val travelPreviewPath = Regex("[a-z0-9-]{1,32}-(?:sm|preview)\\.webp")
internal fun publicTravelPreview(url: String): Boolean {
    val prefix = Constants.BASE_URL + "assets/travel/"
    return url.startsWith(prefix) && travelPreviewPath.matches(url.removePrefix(prefix))
}

/** Message and gallery authority travels with the visible item, not just the upload URL. */
internal fun cacheableChatPhoto(messageType: String?): Boolean = messageType == "text" || messageType == "image"
internal fun cacheableGalleryPhoto(kind: String?): Boolean = kind == "chat"
