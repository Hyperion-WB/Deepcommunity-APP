package top.deepcommunity.app.ui.post

import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.CommentLocationDto

data class CommentAnchorState(
    val targetId: String,
    val rootId: String? = null,
    val locating: Boolean = true,
    val hasUnloadedReplies: Boolean = false,
    val unavailable: Boolean = false
) {
    val retryable: Boolean get() = !locating && rootId == null && !unavailable
}

internal fun commentAnchorUnavailable(code: Int?): Boolean =
    code in listOf(400, 401, 403, 404, 410, 422)

/** The authenticated locate response must contain this article's exact visible
 * target. A deleted root is valid only as the holder of a surviving reply. */
internal fun exactPostComment(postId: String, targetId: String, location: CommentLocationDto): CommentDto? {
    val root = location.root
    if (root.postId != postId || root.parentId != null) return null
    return if (root.id == targetId) root.takeUnless { it.isDeleted }
    else root.replies.firstOrNull {
        it.id == targetId && !it.isDeleted && it.parentId != null && it.postId == postId
    }
}

internal fun injectAnchoredComment(
    roots: List<CommentDto>, locatedRoot: CommentDto, target: CommentDto, pageRoot: CommentDto? = null
): List<CommentDto> {
    val at = roots.indexOfFirst { it.id == locatedRoot.id }
    val existing = roots.getOrNull(at)
    val pageRow = pageRoot ?: existing
    // A newer locate tombstone must not reveal the older prefetched root body.
    val base = if (locatedRoot.isDeleted && pageRow?.isDeleted == false)
        locatedRoot.copy(replies = pageRow.replies, replyTotal = pageRow.replyTotal)
    else pageRow ?: locatedRoot
    val canonicalReplies = base.replies.filter { it.postId == base.postId && it.parentId != null && !it.isDeleted }
    val replies = (canonicalReplies + listOfNotNull(target.takeIf { it.id != base.id })).distinctBy { it.id }
    val merged = base.copy(replies = replies, replyTotal = maxOf(base.replyTotal, replies.size))
    return if (at < 0) listOf(merged) + roots
    else roots.mapIndexed { index, row -> if (index == at) merged else row }
}

/** Render the exact deep reply without composing all of the hundreds that may
 * precede it. Preserve normal preview / load-more order for every other reply. */
internal fun previewAnchoredReplies(replies: List<CommentDto>, shown: Int, targetId: String?): List<CommentDto> {
    val preview = replies.take(shown)
    if (targetId == null || preview.any { it.id == targetId }) return preview
    return preview + listOfNotNull(replies.firstOrNull { it.id == targetId && !it.isDeleted })
}
