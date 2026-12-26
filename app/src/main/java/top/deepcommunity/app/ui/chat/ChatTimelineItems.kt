package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import top.deepcommunity.app.data.model.ChatMessageDto

/** Each measure receives a matched pair of immutable confirmed and outgoing rows. */
internal fun LazyListScope.chatTimelineItems(
    timeline: ChatRenderTimeline,
    message: @Composable LazyItemScope.(ChatMessageDto) -> Unit,
    pending: @Composable LazyItemScope.(ChatQueuedMessage) -> Unit,
) {
    items(timeline.messages, key = timeline::messageKey, contentType = { it.msgType }, itemContent = message)
    items(timeline.queued, key = { pendingTimelineKey(it.clientId) }, contentType = { "outbox" }, itemContent = pending)
}
