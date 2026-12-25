package top.deepcommunity.app.ui.chat

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import top.deepcommunity.app.core.common.ARTIST_MESSAGE_TYPE
import top.deepcommunity.app.core.common.parseArtistMessage
import top.deepcommunity.app.data.model.ChatMessageDto

/** Mirrors the member-scoped gallery's ordinary first-party image predicate.
 * A text message containing an uploaded photo counts; emoji, external URLs,
 * sticker uploads and unrelated structured cards do not. */
private val galleryPhotoToken = Regex("""(?<![\w./:%?=#@&-])(?:https?://deepcommunity\.top)?(/uploads/(?!stickers/)[A-Za-z0-9_.\-/]+\.(?:webp|gif|png|jpe?g))(?=$|\s|\?|[<>"'()])""", RegexOption.IGNORE_CASE)

internal fun isGalleryPhotoMessage(type: String, content: String): Boolean =
    type in setOf("text", "image") && galleryPhotoToken.findAll(content.replace("\\n", "\n"))
        .any { galleryImagePath(it.groupValues[1]) != null }

/** Bounded per-conversation invalidation deduplication, not an image cache.
 * The server remains the authority on membership, artist relations and pages. */
internal class GalleryRealtimeChanges(private val limit: Int = 512) {
    private val seen = LinkedHashMap<String, Int>()
    fun clear() = seen.clear()

    fun observe(message: ChatMessageDto): Boolean = when {
        message.isRecalled -> observeRecall(message.id)
        message.msgType == ARTIST_MESSAGE_TYPE -> observeArtist(message.id, message.content)
        isGalleryPhotoMessage(message.msgType, message.content) -> remember(message.id, 0)
        else -> false
    }

    fun observeArtist(id: String, content: String): Boolean {
        val state = parseArtistMessage(content) ?: return false
        // "mine" can contain pending work; result messages and status updates
        // belong to the same gallery but have independent server IDs.
        return remember(id, state.revision)
    }

    fun observeRecall(id: String): Boolean = remember(id, Int.MAX_VALUE)

    private fun remember(id: String, revision: Int): Boolean {
        if (id.isBlank() || revision <= (seen[id] ?: -1)) return false
        seen.remove(id)
        seen[id] = revision
        if (seen.size > limit.coerceAtLeast(1)) seen.remove(seen.keys.first())
        return true
    }
}

internal fun chatBridgeCanRun(active: Boolean, historical: Boolean, status: ChatRealtimeSync, permittedRetry: Boolean): Boolean =
    active && !historical && status != ChatRealtimeSync.Reload &&
        (permittedRetry || (status != ChatRealtimeSync.Continue && status != ChatRealtimeSync.Retry))

/** Leading read, then at most one trailing read for a burst received while
 * fetching. Never cancel an active fetch merely because another image arrives. */
internal suspend fun <T> Flow<T>.collectGalleryRefreshes(waitMillis: Long = 180L, refresh: suspend () -> Unit) {
    conflate().collect {
        if (waitMillis > 0) delay(waitMillis)
        refresh()
    }
}
