package top.deepcommunity.app.ui.home

import top.deepcommunity.app.data.model.UnifiedMessageContextRow
import top.deepcommunity.app.data.model.UnifiedSearchGroup
import top.deepcommunity.app.data.model.UnifiedSearchHit
import top.deepcommunity.app.data.model.UnifiedSearchResponse

internal val unifiedKinds = linkedMapOf(
    "all" to "全部", "posts" to "文章", "books" to "小说", "users" to "用户",
    "group" to "群聊", "private" to "私聊"
)
private val unifiedUuidPattern = Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
internal fun isUnifiedUuid(value: String) = unifiedUuidPattern.matches(value)
internal fun validUnifiedQuery(value: String): Boolean =
    value.trim().let { it.length in 2..60 && it.none { char -> char.code < 32 } }

data class UnifiedSearchState(
    val query: String = "",
    val kind: String = "all",
    val groups: Map<String, UnifiedSearchGroup> = emptyMap(),
    val page: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val context: UnifiedSearchContext? = null
)

data class UnifiedSearchContext(
    val hit: UnifiedSearchHit,
    val rows: List<UnifiedMessageContextRow> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null
)

internal fun validUnifiedHit(category: String, hit: UnifiedSearchHit): Boolean {
    if (!isUnifiedUuid(hit.id)) return false
    return when (category) {
        "posts" -> hit.target == "post" && hit.targetId == hit.id
        "books" -> hit.target in listOf("book", "post") && hit.targetId == hit.id
        "users" -> hit.target == "user" && hit.targetId.isNotBlank() &&
            hit.targetId.length <= 100 && hit.targetId.none { it.code < 32 }
        "group", "private" -> hit.target == category && isUnifiedUuid(hit.targetId)
        else -> false
    }
}

internal fun mergeUnifiedResult(
    current: UnifiedSearchState,
    requestedPage: Int,
    response: UnifiedSearchResponse
): UnifiedSearchState {
    if (response.page != requestedPage || requestedPage !in 1..10 ||
        (current.kind == "all" && requestedPage != 1)) {
        return current.copy(loading = false, error = "搜索结果已变化，请重新搜索")
    }
    val allowed = if (current.kind == "all") unifiedKinds.keys.filter { it != "all" } else listOf(current.kind)
    val groups = allowed.mapNotNull { kind ->
        val incoming = response.groups[kind] ?: return@mapNotNull null
        val previous = if (requestedPage == 1) emptyList() else current.groups[kind]?.items.orEmpty()
        val rows = (previous + incoming.items.filter { validUnifiedHit(kind, it) })
            .distinctBy { it.target to it.id }
        kind to UnifiedSearchGroup(rows, incoming.hasMore && requestedPage < 10)
    }.toMap()
    return current.copy(groups = groups, page = requestedPage, loading = false, error = null)
}

internal fun exactUnifiedContext(hit: UnifiedSearchHit, rows: List<UnifiedMessageContextRow>): List<UnifiedMessageContextRow>? {
    if (hit.target !in listOf("group", "private") || !validUnifiedHit(hit.target, hit) ||
        rows.size > 21 || rows.any { !isUnifiedUuid(it.id) || it.msgType != "text" } ||
        rows.none { it.id == hit.id }) return null
    return rows.distinctBy { it.id }
}
