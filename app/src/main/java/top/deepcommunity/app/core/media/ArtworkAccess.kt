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
internal enum class ArtworkAccess { PACKAGED, ANONYMOUS, SESSION_AVATAR, UNCACHED }

private val packageAsset = Regex("""file:///android_asset/(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\.[A-Za-z0-9]+""")
private val uploadedFace = Regex("""(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\.(?:png|webp|jpe?g|gif)""", RegexOption.IGNORE_CASE)

/** Do not canonicalize unknown URLs into an allow-listed path. User queries/headers,
 * private chat/gallery/AI results and arbitrary content/file URIs must remain isolated. */
internal fun artworkAccess(
    url: String, hasHeaders: Boolean, avatarFace: Boolean, signedIn: Boolean,
    official: OfficialArtworkIndex = officialArtworkIndex
): ArtworkAccess {
    if (hasHeaders) return ArtworkAccess.UNCACHED
    if (packageAsset.matches(url)) return ArtworkAccess.PACKAGED
    if (url in publicFrameArtwork || official.contains(url)) return ArtworkAccess.ANONYMOUS
    val prefix = Constants.BASE_URL + "uploads/"
    if (avatarFace && signedIn && url.startsWith(prefix) && uploadedFace.matches(url.removePrefix(prefix)))
        return ArtworkAccess.SESSION_AVATAR
    return ArtworkAccess.UNCACHED
}
