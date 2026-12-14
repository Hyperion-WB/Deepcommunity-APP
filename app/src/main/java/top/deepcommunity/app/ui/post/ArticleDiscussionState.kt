package top.deepcommunity.app.ui.post

import top.deepcommunity.app.data.model.CommentDto

/** The post's discussion total counts both root comments and replies. The
 * root-list pagination header must never replace it in either counter. */
internal fun articleDiscussionTotal(publishedTotal: Int, delta: Int = 0): Int =
    (publishedTotal.toLong() + delta).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

/** Server replies are flat under the root. Find either the root or its visible
 * descendant and compare IDs before adding the acknowledged comment. */
internal fun insertAcknowledgedComment(roots: List<CommentDto>, created: CommentDto): List<CommentDto> {
    if (roots.any { root -> root.id == created.id || root.replies.any { it.id == created.id } }) return roots
    val parent = created.parentId ?: return roots + created
    return roots.map { root ->
        if (root.id != parent && root.replies.none { it.id == parent }) root else {
            root.copy(
                replyTotal = articleDiscussionTotal(maxOf(root.replyTotal, root.replies.size), delta = 1),
                replies = root.replies + created
            )
        }
    }
}

/** A GET started before a local POST must not remove a just-acknowledged reply. */
internal fun mergeAcknowledgedReplies(
    before: List<CommentDto>, current: List<CommentDto>, incoming: List<CommentDto>
): List<CommentDto> {
    val beforeIds = before.mapTo(hashSetOf()) { it.id }
    return (incoming + current.filter { it.id !in beforeIds }).distinctBy { it.id }
}

internal fun mergeArticleRoots(
    before: List<CommentDto>, current: List<CommentDto>, incoming: List<CommentDto>
): List<CommentDto> {
    val beforeById = before.associateBy { it.id }
    val currentById = current.associateBy { it.id }
    val fresh = incoming.map { root ->
        val beforeReplies = beforeById[root.id]?.replies.orEmpty()
        val local = currentById[root.id]
        val merged = mergeAcknowledgedReplies(beforeReplies, local?.replies.orEmpty(), root.replies)
        // The server can count our new reply even when its two-row preview
        // doesn't include it. A floor from the local receipt avoids adding it twice.
        val localFloor = if (merged.size > root.replies.size) local?.replyTotal ?: 0 else 0
        root.copy(replies = merged, replyTotal = maxOf(merged.size, root.replyTotal, localFloor))
    }
    return (fresh + current.filter { it.id !in beforeById }).distinctBy { it.id }
}
