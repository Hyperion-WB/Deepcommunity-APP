package top.deepcommunity.app.data.repository

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.data.model.safeStickers
import top.deepcommunity.app.core.media.officialArtworkIndex
import java.util.concurrent.TimeUnit

/** Only public series and their image metadata are shared by chat and comments.
 * No account-specific stickers or management flags are retained. */
internal class OfficialStickerCache(private val now: () -> Long = System::nanoTime) {
    private val lock = Mutex()
    private var saved: Resource.Success<OfficialStickerCatalog>? = null
    private var receivedAt = 0L

    suspend fun load(fetch: suspend () -> Resource<OfficialStickerCatalog>): Resource<OfficialStickerCatalog> =
        lock.withLock {
            saved?.let {
                if (now() - receivedAt < TimeUnit.MINUTES.toNanos(5)) return@withLock it
            }
            val result = fetch()
            if (result !is Resource.Success) return@withLock result
            val series = result.data.series.mapNotNull { pack ->
                val items = pack.items.safeStickers()
                if (items.isEmpty() || pack.id.isBlank()) null else pack.copy(items = items)
            }.distinctBy { it.id }
            Resource.Success(OfficialStickerCatalog(series)).also {
                officialArtworkIndex.replace(it.data)
                saved = it
                receivedAt = now()
            }
        }
}
