package top.deepcommunity.app.ui.chat

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/** All scroll decisions use the same measured lazy generation, not a transient
 * canScrollForward=false while the dialog/keyboard changes available height. */
internal fun LazyListState.isMeasuredTail(edge: ChatTimelineEdge): Boolean {
    val measured = layoutInfo
    return isMeasuredChatTail(edge, measured.totalItemsCount,
        measured.visibleItemsInfo.lastOrNull()?.key as? String, canScrollForward)
}

internal fun followMeasuredChatArrival(
    list: LazyListState,
    edge: ChatTimelineEdge,
    previousTailKey: String?,
    overlayBlocked: Boolean,
): Boolean {
    val measured = list.layoutInfo
    val oldTail = measured.visibleItemsInfo.lastOrNull { it.key == previousTailKey }
    return shouldFollowChatArrival(
        scrolling = list.isScrollInProgress,
        atPhysicalEnd = list.isMeasuredTail(edge),
        oldTailKey = previousTailKey,
        renderedOldTailEnd = oldTail?.let { it.offset + it.size },
        viewportContentEnd = measured.viewportEndOffset - measured.afterContentPadding,
        layoutEmpty = measured.totalItemsCount == 0,
        overlayBlocked = overlayBlocked,
    )
}

internal fun sampleChatViewport(
    list: LazyListState,
    edge: ChatTimelineEdge,
    timelineStable: Boolean,
    overlayBlocked: Boolean,
): ChatViewportSample {
    val layout = list.layoutInfo
    val stable = timelineStable && !overlayBlocked && layout.totalItemsCount == edge.renderedCount
    return ChatViewportSample(
        measuredHeight = layout.viewportSize.height,
        renderedCount = layout.totalItemsCount,
        tailKey = edge.tailKey.takeIf { stable },
        atEnd = stable && list.isMeasuredTail(edge),
        scrolling = list.isScrollInProgress,
        overlayBlocked = overlayBlocked,
    )
}

internal data class ChatReadingPosition(val key: String, val scrollOffset: Int)

internal sealed interface ChatModalRestore {
    data object None : ChatModalRestore
    data object Tail : ChatModalRestore
    data class Reading(val positions: List<ChatReadingPosition>) : ChatModalRestore
}

/**
 * A group sheet temporarily owns the screen and IME. Preserve the exact
 * pre-open reading key and offset (not a numeric index that moves under a
 * prepend), and don't issue any automatic scrolling while its anchors settle.
 * Messages continue arriving; a truly pinned tail follows once on dismissal.
 */
internal class ChatModalScrollBoundary(
    private val list: LazyListState,
    private val edge: () -> ChatTimelineEdge,
    private val indexOf: (String) -> Int?,
) {
    var blocked by mutableStateOf(false)
        private set
    private var shown = false
    private var restore: ChatModalRestore = ChatModalRestore.None

    fun begin() {
        if (blocked) return
        val layout = list.layoutInfo
        val atTail = !list.isScrollInProgress && list.isMeasuredTail(edge())
        restore = if (atTail) ChatModalRestore.Tail else {
            val first = list.firstVisibleItemIndex
            // Keep fallback visible keys too: moderation can remove the
            // first row, and pagination can remove the history header.
            val positions = layout.visibleItemsInfo.asSequence().filter { it.index >= first }
                .take(3).mapNotNull { info ->
                    val key = info.key as? String ?: return@mapNotNull null
                    ChatReadingPosition(key, if (info.index == first) list.firstVisibleItemScrollOffset else -info.offset)
                }.toList()
            if (positions.isEmpty()) ChatModalRestore.None else ChatModalRestore.Reading(positions)
        }
        blocked = true
    }

    fun onVisible() {
        begin()
        shown = true
    }

    val canFinish: Boolean get() = shown && blocked
    val openingWithoutWindow: Boolean get() = blocked && !shown

    fun restoreOnce() {
        when (val intent = restore) {
            ChatModalRestore.None -> Unit
            ChatModalRestore.Tail -> {
                val target = edge()
                if (target.renderedCount > 0 && !list.isMeasuredTail(target))
                    list.requestScrollToItem(target.renderedCount - 1)
            }
            is ChatModalRestore.Reading -> {
                val target = intent.positions.firstNotNullOfOrNull { position ->
                    indexOf(position.key)?.let { position to it }
                }
                if (target != null) {
                    val (position, index) = target
                    val samePosition = (list.firstVisibleItemIndex == index &&
                        list.firstVisibleItemScrollOffset == position.scrollOffset &&
                        list.layoutInfo.visibleItemsInfo.any { it.index == index && it.key == position.key }) ||
                        list.layoutInfo.visibleItemsInfo.any { it.key == position.key && it.offset == -position.scrollOffset }
                    if (!samePosition) list.requestScrollToItem(index, position.scrollOffset)
                }
            }
        }
    }

    fun finish() {
        restore = ChatModalRestore.None
        shown = false
        blocked = false
    }
}

@Composable
internal fun rememberChatModalScrollBoundary(
    resetKey: Any,
    visible: Boolean,
    listState: LazyListState,
    edge: () -> ChatTimelineEdge,
    indexOf: (String) -> Int?,
): ChatModalScrollBoundary {
    val latestEdge by rememberUpdatedState(edge)
    val latestIndex by rememberUpdatedState(indexOf)
    val boundary = remember(listState, resetKey) {
        ChatModalScrollBoundary(listState, { latestEdge() }, { latestIndex(it) })
    }
    // A revoked room/access check or an immediate cancellation can abort the
    // synchronous open intent before any window mounts. Never strand the lock.
    // A real sheet appearing cancels this fallback; handoffs use canFinish.
    LaunchedEffect(boundary, visible, boundary.blocked) {
        if (!visible && boundary.openingWithoutWindow) {
            delay(400)
            if (boundary.openingWithoutWindow) {
                boundary.restoreOnce()
                withFrameNanos { }
                withFrameNanos { }
                boundary.finish()
            }
        }
    }
    LaunchedEffect(boundary, visible) {
        if (visible) {
            boundary.onVisible()
            // Don't let an already running list animation/fling race with the
            // group sheet entrance and IME transfer.
            listState.stopScroll(MutatePriority.PreventUserInput)
        } else if (boundary.canFinish) {
            // A sheet-to-sheet handoff can change visibility twice in a
            // frame. The effect is cancelled if the next sheet appears.
            withFrameNanos { }
            withFrameNanos { }
            boundary.restoreOnce()
            // requestScrollToItem schedules a measure. Keep the read/arrival
            // guard through that measure so a stale tail can't clear the badge.
            withFrameNanos { }
            withFrameNanos { }
            boundary.finish()
        }
    }
    return boundary
}
