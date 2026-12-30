package top.deepcommunity.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class CategoryDto(
    val id: Int,
    val name: String,
    val slug: String = "",
    val description: String? = null,
    val icon: String? = null
)

@Immutable
@Serializable
data class PostAuthorDto(
    val id: String? = null,
    val username: String? = null,
    val nickname: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    @SerialName("avatar")
    val avatar: String? = null,
    val level: Int = 1
) {
    val finalAvatarUrl: String?
        get() = avatarUrl?.takeIf { it.isNotBlank() } ?: avatar?.takeIf { it.isNotBlank() }
}

@Immutable
@Serializable
data class PostItemDto(
    val id: String,
    val title: String,
    val summary: String? = null,
    @SerialName("match_snippet") val matchSnippet: String? = null,
    @SerialName("content_md")
    val contentMd: String? = null,
    @SerialName("content_html")
    val contentHtml: String? = null,
    @SerialName("content_type") val contentType: String? = null,
    @SerialName("cover_image")
    val coverImage: String? = null,
    @SerialName("image_urls")
    val imageUrls: List<String>? = null,
    @SerialName("display_image")
    val displayImage: String? = null,
    val tags: List<String> = emptyList(),
    @SerialName("category_id")
    val categoryId: Int? = null,
    @SerialName("category_name")
    val categoryName: String? = null,
    @SerialName("author_id")
    val authorId: String? = null,
    val author: PostAuthorDto? = null,
    @SerialName("author_username")
    val authorUsername: String? = null,
    @SerialName("author_nickname")
    val authorNickname: String? = null,
    @SerialName("author_avatar")
    val authorAvatar: String? = null,
    @SerialName("author_avatar_url")
    val authorAvatarUrl: String? = null,
    @SerialName("author_level")
    val authorLevel: Int = 1,
    @SerialName("view_count")
    val viewCount: Int = 0,
    @SerialName("like_count")
    val likeCount: Int = 0,
    @SerialName("comment_count")
    val commentCount: Int = 0,
    @SerialName("is_pinned")
    val isPinned: Boolean = false,
    @SerialName("is_essence")
    val isEssence: Boolean = false,
    @SerialName("post_type")
    val postType: String = "post",
    @SerialName("is_liked")
    val isLiked: Boolean = false,
    @SerialName("is_collected")
    val isCollected: Boolean = false,
    @SerialName("poll_id")
    val pollId: String? = null,
    @SerialName("created_at")
    val createdAt: String,
    val status: String? = null,
    @SerialName("group_name") val collectionGroupName: String? = null,
    // Detail responses embed the authoritative user-scoped ballot; list rows omit it.
    @SerialName("poll") val embeddedPoll: PollDetailDto? = null,
    @SerialName("last_reply_at") val lastReplyAt: String? = null,
) {
    val finalAvatarUrl: String?
        get() = authorAvatar?.takeIf { it.isNotBlank() }
            ?: authorAvatarUrl?.takeIf { it.isNotBlank() }
            ?: author?.avatarUrl

    val effectiveAuthorId: String?
        get() = authorId ?: author?.id

    val effectiveAuthorUsername: String?
        get() = authorUsername?.takeIf { it.isNotBlank() } ?: author?.username
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class CreatePostRequest(
    val title: String,
    @SerialName("content_md")
    val contentMd: String,
    @SerialName("category_id")
    val categoryId: Int? = null,
    @SerialName("content_type") val contentType: String = "markdown",
    val declaration: String = "",
    val poll: InlinePoll? = null,
    @SerialName("post_type")
    val postType: String = "post",
    val status: String = "published",
    @SerialName("comment_policy")
    val commentPolicy: String? = "open",
    val tags: List<String> = emptyList(),
    @SerialName("image_urls")
    val imageUrls: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val book: BookWritingDraft? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("draft_id") val draftId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("source_type") val sourceType: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("source_note") val sourceNote: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("source_ack") val sourceAck: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("request_id") val requestId: String? = null,
)

// POST /posts and PUT /posts/{id} create the ballot in the same transaction.
@Serializable
data class InlinePoll(
    val title: String,
    val options: List<String>,
    @SerialName("is_multiple") val isMultiple: Boolean,
    @SerialName("max_choices") val maxChoices: Int,
    @SerialName("duration_days") val durationDays: Int
)

@Serializable
data class PollDraft(
    val enabled: Boolean = false,
    val title: String = "",
    val options: List<String> = listOf("", ""),
    @SerialName("is_multiple") val isMultiple: Boolean = false,
    @SerialName("max_choices") val maxChoices: Int = 2,
    @SerialName("duration_days") val durationDays: Int = 7
)

@Serializable
data class VoteReceipt(
    val poll: PollDetailDto,
    val message: String = "投票成功"
)

// 随帖投票
@Serializable
data class PollOptionDto(
    val id: Int,
    @SerialName("option_text")
    val optionText: String,
    @SerialName("vote_count")
    val voteCount: Int = 0,
    val percentage: Float = 0f,
    @SerialName("is_voted")
    val isVoted: Boolean = false
)

@Serializable
data class PollDetailDto(
    val id: String,
    val title: String,
    @SerialName("is_multiple")
    val isMultiple: Boolean = false,
    @SerialName("max_choices")
    val maxChoices: Int = 1,
    @SerialName("is_expired")
    val isExpired: Boolean = false,
    val pending: Boolean = false,
    @SerialName("total_votes")
    val totalVotes: Int = 0,
    @SerialName("has_voted")
    val hasVoted: Boolean = false,
    val options: List<PollOptionDto> = emptyList()
)

@Serializable
data class PollOptionCreateDto(
    @SerialName("option_text")
    val optionText: String
)

@Serializable
data class PollCreateRequest(
    @SerialName("post_id")
    val postId: String,
    val title: String,
    val options: List<PollOptionCreateDto>,
    @SerialName("is_multiple")
    val isMultiple: Boolean = false,
    @SerialName("max_choices")
    val maxChoices: Int = 1,
    @SerialName("expires_in_days")
    val expiresInDays: Int = 7
)

@Serializable
data class PollVoteRequest(
    @SerialName("option_ids")
    val optionIds: List<Int>
)

// 草稿
@Serializable
data class DraftSaved(@SerialName("draft_id") val draftId: String)

@Serializable
data class DraftItemDto(
    val id: String,
    @SerialName("category_id") val categoryId: Int? = null,
    @SerialName("image_urls") val imageUrls: List<String> = emptyList(),
    @SerialName("poll_draft") val pollDraft: PollDraft? = null,
    @SerialName("post_type") val postType: String = "post",
    @SerialName("content_type") val contentType: String = "markdown",
    @SerialName("book_id") val bookId: String? = null,
    val book: BookWritingDraft? = null,
    val declaration: String = "",
    val tags: List<String> = emptyList(),
    val title: String? = null,
    @SerialName("content_md")
    val contentMd: String? = null,
    @SerialName("category_name")
    val categoryName: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("char_count")
    val charCount: Int = 0
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SaveDraftRequest(
    @SerialName("poll_draft") val pollDraft: PollDraft = PollDraft(),
    @SerialName("content_type") val contentType: String = "markdown",
    val declaration: String = "",
    @SerialName("draft_id")
    val draftId: String? = null,
    val title: String = "",
    @SerialName("content_md")
    val contentMd: String = "",
    @SerialName("category_id")
    val categoryId: Int? = null,
    val tags: List<String> = emptyList(),
    @SerialName("image_urls")
    val imageUrls: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val book: BookWritingDraft? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("request_id") val requestId: String? = null,
)

@Immutable
@Serializable
data class CommentDto(
    val id: String,
    @SerialName("post_id")
    val postId: String,
    val content: String,
    @SerialName("parent_id")
    val parentId: String? = null,
    @SerialName("image_url")
    val imageUrl: String? = null,
    @SerialName("image_kind")
    val imageKind: String? = null,
    val author: PostAuthorDto? = null,
    @SerialName("author_username")
    val authorUsername: String? = null,
    @SerialName("author_nickname")
    val authorNickname: String? = null,
    @SerialName("author_avatar")
    val authorAvatar: String? = null,
    @SerialName("author_level")
    val authorLevel: Int? = null,
    @SerialName("is_anonymous")
    val isAnonymous: Boolean = false,
    @SerialName("anonymous_alias")
    val anonymousAlias: String? = null,
    @SerialName("like_count")
    val likeCount: Int = 0,
    @SerialName("is_liked")
    val isLiked: Boolean = false,
    @SerialName("author_id")
    val authorId: String? = null,
    @SerialName("is_accepted")
    val isAccepted: Boolean = false,
    @SerialName("is_featured")
    val isFeatured: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("reply_total") val replyTotal: Int = 0,
    val replies: List<CommentDto> = emptyList(),
    @SerialName("created_at")
    val createdAt: String = ""
) {
    val displayAuthorName: String
        get() = if (isAnonymous) (anonymousAlias ?: "匿名居民")
        else (authorNickname?.ifBlank { null } ?: authorUsername ?: author?.nickname ?: author?.username ?: "社区居民")

    val displayAuthorAvatar: String?
        get() = if (isAnonymous) null else (authorAvatar ?: author?.avatarUrl)

    val effectiveAuthorId: String?
        get() = authorId ?: author?.id

    val effectiveAuthorUsername: String?
        get() = authorUsername?.takeIf { it.isNotBlank() } ?: author?.username
}

@Serializable
data class CommentLocationDto(
    val root: CommentDto,
    @SerialName("has_replies") val hasReplies: Boolean = false
)

@Serializable
data class CreateCommentRequest(
    @SerialName("post_id")
    val postId: String,
    val content: String,
    @SerialName("parent_id")
    val parentId: String? = null,
    @SerialName("reply_to_user_id")
    val replyToUserId: String? = null,
    @SerialName("is_anonymous")
    val isAnonymous: Boolean = false,
    @SerialName("image_url")
    val imageUrl: String? = null,
    @SerialName("image_kind")
    val imageKind: String? = null
)

@Serializable
data class LikeResponse(
    @SerialName("is_liked")
    val isLiked: Boolean = false,
    @SerialName("like_count")
    val likeCount: Int = 0
)

@Serializable
data class CollectResponse(
    @SerialName("is_collected")
    val isCollected: Boolean = false,
    @SerialName("collect_count")
    val collectCount: Int = 0
)

@Serializable
data class UploadImageResponse(
    val url: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null
) {
    val finalUrl: String
        get() = url ?: avatarUrl ?: ""
}

@Serializable
data class NotificationDto(
    val id: String,
    @SerialName("action_type")
    val actionType: String,
    val brief: String,
    @SerialName("target_id")
    val targetId: String? = null,
    @SerialName("comment_id")
    val commentId: String? = null,
    @SerialName("is_read")
    val isRead: Boolean = false,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("group_total") val groupTotal: Int = 1,
    @SerialName("group_unread_count") val groupUnreadCount: Int = if (isRead) 0 else 1,
    @SerialName("sender_username") val senderUsername: String? = null,
    @SerialName("sender_nickname") val senderNickname: String? = null,
    @SerialName("sender_avatar") val senderAvatar: String? = null
) {
    // The server partitions by action, target, local day and (for farm visits) time gap.
    val isStack: Boolean get() = groupTotal > 1
    fun readCopy() = copy(isRead = true, groupUnreadCount = 0)
}

@Serializable
data class NotificationDetailsDto(
    val items: List<NotificationDto>,
    @SerialName("has_more") val hasMore: Boolean = false
)

@Serializable
data class ReadNotificationGroup(@SerialName("anchor_id") val anchorId: String)

@Serializable
data class UnreadCountDto(
    @SerialName("unread_count")
    val unreadCount: Int = 0,
    val count: Int = 0
) {
    val effectiveCount: Int
        get() = if (unreadCount > 0) unreadCount else count
}

@Serializable
data class ReactionToggleRequest(
    @SerialName("target_type")
    val targetType: String = "post",
    @SerialName("target_id")
    val targetId: String,
    val emoji: String
)

@Serializable
data class SystemAnnouncementDto(
    val id: String? = null,
    val content: String = "",
    val title: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class CreateReportRequest(
    @SerialName("target_type")
    val targetType: String,
    @SerialName("target_id")
    val targetId: String,
    @SerialName("reason_type")
    val reasonType: String,
    val description: String
)

@Serializable
data class LeaderboardItemDto(
    val rank: Int = 1,
    @SerialName("user_id")
    val userId: String = "",
    val username: String = "",
    val nickname: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null,
    val level: Int = 1,
    val title: String = "",
    @SerialName("metric_label")
    val metricLabel: String = ""
)

@Serializable
data class LeaderboardsResponse(
    val total: List<LeaderboardItemDto> = emptyList(),
    val early: List<LeaderboardItemDto> = emptyList(),
    val active: List<LeaderboardItemDto> = emptyList()
)

@Serializable
data class PostActionReceipt(val id: String, val status: String)

@Serializable
data class PostReceiptCapability(val supported: Boolean = false)
