package top.deepcommunity.app.ui.toolbox

internal const val ReaderCatalogPageSize = 40

internal data class ReaderCatalogRequest(
    val page: Int = 1,
    val query: String = "",
    val bookmarksOnly: Boolean = false,
    val around: Boolean = true,
    val requestId: Int = 0,
) {
    fun search(term: String, marks: Boolean) =
        copy(page = 1, query = term.trim().take(60), bookmarksOnly = marks,
            around = term.isBlank() && !marks, requestId = requestId + 1)

    fun browse(page: Int) = copy(page = page.coerceAtLeast(1), around = false, requestId = requestId + 1)
    fun locate() = copy(page = 1, query = "", bookmarksOnly = false, around = true, requestId = requestId + 1)
}

internal fun readerCatalogPageCount(total: Int): Int =
    ((total.coerceAtLeast(0).toLong() + ReaderCatalogPageSize - 1) / ReaderCatalogPageSize).toInt().coerceAtLeast(1)
