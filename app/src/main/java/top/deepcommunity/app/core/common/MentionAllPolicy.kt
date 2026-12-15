package top.deepcommunity.app.core.common

internal const val MENTION_ALL_NAME = "全体成员"
internal const val MENTION_ALL_TOKEN = "@全体成员"

internal sealed interface MentionAllStatus {
    data object Hidden : MentionAllStatus
    data object Loading : MentionAllStatus
    data class Available(val remaining: Int, val limit: Int) : MentionAllStatus
    data class Exhausted(val limit: Int) : MentionAllStatus
    data class Unavailable(val message: String, val retryable: Boolean) : MentionAllStatus
}

/** Mirrors site role hints; neither this nor local quota display grants permission.
 * The server must explicitly report can_use and reauthorizes the actual send. */
internal fun mayOfferMentionAll(groupRole: String?, siteRole: String?): Boolean =
    groupRole == "admin" || groupRole == "owner" || siteRole == "admin" || siteRole == "super_admin"

internal fun matchesMentionAllQuery(query: String): Boolean = query.isBlank() ||
    listOf(MENTION_ALL_NAME, "所有人", "everyone", "all").any { it.contains(query, ignoreCase = true) }

internal fun resolveMentionAllQuota(
    eligible: Boolean,
    canUse: Boolean,
    used: Int,
    remaining: Int,
    limit: Int
): MentionAllStatus {
    if (!eligible) return MentionAllStatus.Hidden
    if (limit <= 0 || used < 0 || remaining !in 0..limit ||
        remaining != (limit - used).coerceAtLeast(0) || (canUse && remaining == 0)
    ) return MentionAllStatus.Unavailable("额度状态暂时不可用", retryable = true)

    return when {
        canUse -> MentionAllStatus.Available(remaining, limit)
        remaining == 0 -> MentionAllStatus.Exhausted(limit)
        else -> MentionAllStatus.Unavailable("当前没有 @全体成员 的权限", retryable = false)
    }
}
