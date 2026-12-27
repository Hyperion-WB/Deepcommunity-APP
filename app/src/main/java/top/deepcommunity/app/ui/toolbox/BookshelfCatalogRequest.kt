package top.deepcommunity.app.ui.toolbox

/** Preserve the exact page, query and saved viewport across a failed restoration/retry. */
internal data class BookshelfCatalogRequest(
    val bookId: String,
    val page: Int,
    val query: String,
    val restoreAnchor: Pair<Int, Int>? = null,
) {
    fun scrollAnchor(chapterCount: Int): Pair<Int, Int> {
        val saved = restoreAnchor ?: return 0 to 0
        if (chapterCount <= 0) return 0 to 0
        return saved.first.coerceIn(0, chapterCount - 1) to saved.second.coerceAtLeast(0)
    }
}
