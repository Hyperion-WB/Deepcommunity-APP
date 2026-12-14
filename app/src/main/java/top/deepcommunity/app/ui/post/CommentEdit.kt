package top.deepcommunity.app.ui.post

// Header, lazy article blocks, gallery/poll/actions, then a separate comment heading.
internal fun commentHeadingIndex(blockCount: Int) = blockCount + 2

internal data class CommentEdit(val text: String, val cursor: Int)

/** TextFieldValue selections are UTF-16 offsets and may be backwards. */
internal fun insertCommentEmoji(text: String, start: Int, end: Int, emoji: String): CommentEdit {
    val first = minOf(start, end).coerceIn(0, text.length)
    val last = maxOf(start, end).coerceIn(first, text.length)
    return CommentEdit(text.replaceRange(first, last, emoji), first + emoji.length)
}
