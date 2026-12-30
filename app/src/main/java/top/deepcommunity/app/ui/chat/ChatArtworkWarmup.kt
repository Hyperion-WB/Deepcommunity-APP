package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import top.deepcommunity.app.core.common.ChatContentParser
import top.deepcommunity.app.core.media.WarmNearbyArtwork
import top.deepcommunity.app.core.media.artworkThumbnailUrl

/** Only loaded, unrecalled ordinary photos. Rich cards, artist originals,
 * animated stickers and older pages outside the viewport are not crawled. */
@Composable
internal fun WarmChatImages(timeline: ChatRenderTimeline, state: LazyListState, enabled: Boolean) {
    WarmNearbyArtwork(
        rows = timeline.messages,
        visibleIndices = { state.layoutInfo.visibleItemsInfo.map { it.index } },
        enabled = enabled,
        headerCount = if (timeline.historyHeader) 1 else 0,
        photos = { message ->
            if (message.isRecalled || message.msgType !in setOf("image", "text")) emptyList()
            else ChatContentParser.parse(message.content, message.msgType).imageUrls
                .mapNotNull { raw -> artworkThumbnailUrl(ChatContentParser.toFullImageUrl(raw)) }
        }
    )
}
