package top.deepcommunity.app.data.model

/** Folder names belong to the signed-in user's collection namespace. */
data class ArticleCollectionFolder(val name: String, val count: Int)
data class ArticleCollectionTarget(val folder: String?)
data class ArticleCollectionPickerState(
    val folders: List<ArticleCollectionFolder> = emptyList(),
    val currentFolder: String? = null,
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val uncertain: ArticleCollectionTarget? = null,
    val error: String? = null,
)

internal const val ARTICLE_DEFAULT_FOLDER = "默认收藏"
internal fun validArticleFolder(name: String): Boolean =
    name.isNotBlank() && name == name.trim() && name.codePointCount(0, name.length) <= 32 &&
        name.none { it.isISOControl() }

internal fun articleFolders(rows: List<ArticleCollectionFolder>): List<ArticleCollectionFolder> {
    val valid = rows.filter { validArticleFolder(it.name) }.distinctBy { it.name }
    return listOf(valid.firstOrNull { it.name == ARTICLE_DEFAULT_FOLDER }
        ?: ArticleCollectionFolder(ARTICLE_DEFAULT_FOLDER, 0)) +
        valid.filterNot { it.name == ARTICLE_DEFAULT_FOLDER }
}

internal fun ArticleCollectionPickerState.permits(target: ArticleCollectionTarget): Boolean =
    loaded && !loading && !saving && uncertain == null && error == null &&
        target.folder != currentFolder &&
        (target.folder == null || folders.any { it.name == target.folder })

internal data class ArticleCollectionSnapshot(val folders: List<ArticleCollectionFolder>, val currentFolder: String?)
internal data class ArticleCollectionMembership(val folder: String?)
internal sealed interface ArticleCollectionWrite {
    data class Confirmed(val folder: String?) : ArticleCollectionWrite
    data class Unconfirmed(val observed: ArticleCollectionMembership?, val message: String) : ArticleCollectionWrite
    data class Rejected(val message: String) : ArticleCollectionWrite
    data object SessionEnded : ArticleCollectionWrite
}

internal fun confirmedArticleCollection(target: ArticleCollectionTarget, collected: Boolean, group: String?): Boolean =
    if (target.folder == null) !collected else collected && target.folder == group
