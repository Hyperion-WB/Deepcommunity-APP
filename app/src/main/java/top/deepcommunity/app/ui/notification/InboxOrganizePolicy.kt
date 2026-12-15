package top.deepcommunity.app.ui.notification

/** The server paginates grouped cards before the app filters unread. Never
 * pretend an empty filtered page is an empty category when more pages exist. */
internal fun <T> inboxVisibleRows(rows: List<T>, unreadOnly: Boolean, isRead: (T) -> Boolean): List<T> =
    if (unreadOnly) rows.filterNot(isRead) else rows

internal fun inboxShowsPagination(page: Int, hasMore: Boolean): Boolean = page > 1 || hasMore

internal fun compactInboxCategoryLayout(widthDp: Float, fontScale: Float): Boolean =
    widthDp < 326f || fontScale >= 1.25f

internal data class InboxReadTarget(val id: String, val isGroup: Boolean)

internal fun <T> inboxPageReadTargets(
    rows: List<T>,
    isRead: (T) -> Boolean,
    target: (T) -> InboxReadTarget
): List<InboxReadTarget> = rows.asSequence().filterNot(isRead).map(target).distinctBy { it.id }.toList()
