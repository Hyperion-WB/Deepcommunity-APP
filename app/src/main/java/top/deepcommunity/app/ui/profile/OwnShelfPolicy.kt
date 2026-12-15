package top.deepcommunity.app.ui.profile

internal const val DEFAULT_COLLECTION_FOLDER = "默认收藏"
internal const val COLLECTION_FOLDER_NAME_MAX = 32
internal const val SERIES_TITLE_MAX = 100
internal const val SERIES_DESCRIPTION_MAX = 500
internal const val SERIES_CHAPTER_LIMIT = 5_000

internal fun String.profileCodePointLength(): Int = codePointCount(0, length)

internal fun folderSupportsPathActions(raw: String): Boolean =
    raw != "." && raw != ".." && '/' !in raw && '\\' !in raw

internal fun normalizedNewFolderName(raw: String): String? {
    val name = raw.trim()
    return name.takeIf {
        it.isNotEmpty() && it != DEFAULT_COLLECTION_FOLDER &&
            it.profileCodePointLength() <= COLLECTION_FOLDER_NAME_MAX &&
            folderSupportsPathActions(it) && it.none { ch -> ch == '<' || ch == '>' || ch < ' ' || ch == '\u007f' }
    }
}

internal fun normalizedSeriesTitle(raw: String): String? =
    raw.trim().takeIf { it.profileCodePointLength() in 2..SERIES_TITLE_MAX }

internal fun <T> reorderedChapter(items: List<T>, from: Int, to: Int): List<T>? {
    if (items.size !in 2..SERIES_CHAPTER_LIMIT || from == to || from !in items.indices || to !in items.indices) {
        return null
    }
    return items.toMutableList().apply { add(to, removeAt(from)) }
}
