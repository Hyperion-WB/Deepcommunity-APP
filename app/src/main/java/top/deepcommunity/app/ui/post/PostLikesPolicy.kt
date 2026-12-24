package top.deepcommunity.app.ui.post

import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.PostLikerDto
import top.deepcommunity.app.data.model.PostLikesPageDto

data class PostLikesState(
    val rows: List<PostLikerDto> = emptyList(),
    val nextCursor: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false
)

internal fun canViewPostLikes(viewerId: String?, post: PostItemDto?): Boolean =
    !viewerId.isNullOrBlank() && post != null && viewerId == post.effectiveAuthorId &&
        post.status == "published" && post.postType != "food_topic"

internal fun appendPostLikes(
    current: PostLikesState,
    requestedCursor: String?,
    page: PostLikesPageDto
): PostLikesState {
    val cursor = page.nextCursor?.takeIf {
        page.hasMore && it.isNotBlank() && it.length <= 128 && it != requestedCursor
    }
    val rows = (current.rows + page.items.filter { it.username.isNotBlank() }).distinctBy { it.username }
    val invalidCursor = page.hasMore && cursor == null
    return current.copy(
        rows = rows,
        nextCursor = cursor,
        loading = false,
        loaded = true,
        error = if (invalidCursor) "分页暂不可用，请重新打开点赞列表" else null
    )
}
