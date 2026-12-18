package top.deepcommunity.app.data.repository

internal const val OWN_POSTS_PAGE_SIZE = 7

internal data class OwnPostsPage<T>(
    val items: List<T>,
    val pageCount: Int?,
    val hasNext: Boolean,
)

/** New servers send total/page headers. Older servers return the whole list,
 * so slice an oversized response without hiding the rest of the published posts. */
internal fun <T> resolveOwnPostsPage(
    rows: List<T>, page: Int, size: Int,
    totalHeader: String?, pageHeader: String?, sizeHeader: String?,
): OwnPostsPage<T> {
    require(page >= 1 && size > 0)
    val total = totalHeader?.toIntOrNull()?.takeIf { it >= 0 &&
        pageHeader?.toIntOrNull() == page && sizeHeader?.toIntOrNull() == size }
        ?: rows.size.takeIf { it > size }
    val pageCount = total?.let { ((it.toLong() + size - 1) / size).toInt().coerceAtLeast(1) }
    val items = if (rows.size > size) {
        val start = ((page.toLong() - 1L) * size).coerceAtMost(rows.size.toLong()).toInt()
        rows.subList(start, (start.toLong() + size).coerceAtMost(rows.size.toLong()).toInt()).toList()
    } else rows
    return OwnPostsPage(items, pageCount, pageCount?.let { page < it } ?: (items.size == size))
}
