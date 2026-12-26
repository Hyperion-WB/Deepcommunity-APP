package top.deepcommunity.app.ui.post

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.collect

/** Owned by the authenticated Main entry. Not written to disk; no body, request,
 * username, draft, reaction, comment, or auth grant can be retained here. */
internal class ArticleReaderHistoryOwner : ViewModel() {
    val positions = ArticleReaderHistory()
}

internal data class ReaderPoint(val index: Int, val offset: Int)
internal class ArticleReaderHistory(private val limit: Int = 16) {
    private class Entry(var point: ReaderPoint = ReaderPoint(0, 0), var owner: Any? = null)
    private val points = LinkedHashMap<String, Entry>(16, .75f, true)
    private var scope: Long? = null

    // Generation increases on session changes. An outgoing screen is not permitted
    // to clear the new scope or write into a later visit of the same article.
    fun read(generation: Long, post: String): ReaderPoint? =
        if (scope == generation) points[post]?.point else null

    fun enter(generation: Long, post: String, visit: Any) {
        if (scope != generation) {
            if (scope?.let { it > generation } == true) return
            points.clear()
            scope = generation
        }
        points.getOrPut(post) { Entry() }.owner = visit
        while (points.size > limit.coerceAtLeast(1)) points.remove(points.keys.first())
    }

    fun record(generation: Long, post: String, visit: Any, point: ReaderPoint) {
        if (scope != generation) return
        val entry = points[post] ?: return
        if (entry.owner === visit && point.index >= 0 && point.offset >= 0) entry.point = point
    }

    fun leave(generation: Long, post: String, visit: Any) {
        if (scope == generation) points[post]?.takeIf { it.owner === visit }?.owner = null
    }
}

@Composable
internal fun rememberAuthorizedReaderScroll(
    history: ArticleReaderHistory?, post: String?, blockCount: Int?,
    generation: Long?, currentGeneration: () -> Long?
): LazyListState {
    if (post == null || blockCount == null) return rememberLazyListState()
    // Explicit comment links and guests retain Navigation's own rotation behavior,
    // without consulting cross-entry history. The detail GET always runs normally.
    val initial = remember(history, post, generation) {
        generation?.let { history?.read(it, post) }
    }
    val endOfBody = blockCount.coerceAtLeast(0) + 1
    val initialIndex = initial?.index?.coerceIn(0, endOfBody) ?: 0
    val scroll = rememberLazyListState(initialIndex, initial?.takeIf { it.index == initialIndex }?.offset ?: 0)
    val visit = remember(generation, post) { Any() }
    if (history != null && generation != null) {
        fun point() = if (scroll.firstVisibleItemIndex > endOfBody) ReaderPoint(endOfBody, 0)
            else ReaderPoint(scroll.firstVisibleItemIndex, scroll.firstVisibleItemScrollOffset)
        DisposableEffect(history, post, generation, visit, endOfBody) {
            history.enter(generation, post, visit)
            onDispose {
                if (currentGeneration() == generation && scroll.layoutInfo.totalItemsCount > 0) {
                    history.record(generation, post, visit, point())
                }
                history.leave(generation, post, visit)
            }
        }
        LaunchedEffect(history, post, generation, visit, endOfBody) {
            snapshotFlow {
                if (scroll.isScrollInProgress || scroll.layoutInfo.totalItemsCount == 0) null else point()
            }.filterNotNull().collect { position ->
                if (currentGeneration() == generation) history.record(generation, post, visit, position)
            }
        }
    }
    return scroll
}
