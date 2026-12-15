package top.deepcommunity.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ==============================
// 1. 习惯打卡 (Habits)
// ==============================
@Serializable
data class HabitTodayDto(
    val total: Int = 0,
    val completed: Int = 0
)

@Serializable
data class HabitUserDto(
    val id: String = "",
    val username: String = "",
    val nickname: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String? = null
)

@Serializable
data class HabitGoalDto(
    val id: String = "",
    val owner: HabitUserDto = HabitUserDto(),
    val title: String = "",
    val description: String = "",
    val visibility: String = "private",
    @SerialName("current_streak")
    val currentStreak: Int = 0,
    @SerialName("longest_streak")
    val longestStreak: Int = 0,
    @SerialName("checked_in_today")
    val checkedInToday: Boolean = false,
    @SerialName("is_following")
    val isFollowing: Boolean = false,
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class HabitGoalCreateRequest(
    val title: String,
    val description: String = "",
    val visibility: String = "public"
)

@Serializable
data class HabitEntryDto(
    val id: String = "",
    val goal: HabitGoalDto = HabitGoalDto(),
    @SerialName("checkin_date")
    val checkinDate: String = "",
    val content: String = "",
    @SerialName("has_image")
    val hasImage: Boolean = false,
    val liked: Boolean = false,
    @SerialName("like_count")
    val likeCount: Int = 0,
    @SerialName("comment_count")
    val commentCount: Int = 0,
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class HabitLikeResponse(
    val liked: Boolean = false,
    @SerialName("like_count")
    val likeCount: Int = 0
)

@Serializable
data class HabitRankDto(
    val rank: Int = 0,
    val goal: HabitGoalDto = HabitGoalDto()
)

// ==============================
// 2. 社区书架 (Bookshelf)
// ==============================
@Serializable
data class BookItemDto(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("cover_image")
    val coverImage: String? = null,
    val kind: String = "short",
    val completed: Boolean = false,
    @SerialName("author_id")
    val authorId: String = "",
    @SerialName("author_username")
    val authorUsername: String = "",
    @SerialName("author_nickname")
    val authorNickname: String? = null,
    @SerialName("chapter_count")
    val chapterCount: Int = 0,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("latest_title")
    val latestTitle: String? = null,
    @SerialName("latest_post_id")
    val latestPostId: String? = null
)

@Serializable
data class BookListResponse(
    val items: List<BookItemDto> = emptyList(),
    @SerialName("has_more")
    val hasMore: Boolean = false
)

@Serializable
data class BookChapterDto(
    val id: String = "",
    val title: String = "",
    @SerialName("comment_count")
    val commentCount: Int = 0,
    val number: Int = 1
)

@Serializable
data class BookDetailDto(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("cover_image")
    val coverImage: String? = null,
    val kind: String = "short",
    val completed: Boolean = false,
    @SerialName("author_id")
    val authorId: String? = null,
    @SerialName("next_chapter")
    val nextChapter: Int? = null,
    @SerialName("author_username")
    val authorUsername: String = "",
    @SerialName("author_nickname")
    val authorNickname: String? = null,
    @SerialName("chapter_count") val chapterCount: Int = 0,
    val following: Boolean = false,
    val position: BookResumeDto? = null,
    @SerialName("position_revision") val positionRevision: Int? = null,
    val chapters: List<BookChapterDto> = emptyList(),
    @SerialName("bookmark_ids")
    val bookmarkIds: List<String> = emptyList()
)

@Serializable
data class BookResumeDto(
    @SerialName("post_id") val postId: String,
    val number: Int? = null,
    val paragraph: Int? = null,
    val fraction: Int? = null,
    val fingerprint: String? = null,
)

@Serializable
data class BookFollowResponse(val following: Boolean)

@Serializable
data class BookChapterPage(
    val chapters: List<BookChapterDto> = emptyList(),
    @SerialName("bookmark_ids") val bookmarkIds: List<String> = emptyList(),
    val total: Int = 0,
    val page: Int = 1
)

@Serializable
data class BookBookmarkResponse(
    val bookmarked: Boolean = false
)

// ==============================
// 3. 友链导航 (Friend Links)
// ==============================
@Serializable
data class FriendLinkDto(
    val id: String = "",
    @SerialName("site_name")
    val siteName: String = "",
    val url: String = "",
    val description: String = "",
    @SerialName("icon_url")
    val iconUrl: String = "",
    @SerialName("icon_status")
    val iconStatus: String = "",
    @SerialName("click_count")
    val clickCount: Int = 0
)

@Serializable
data class FriendLinkApplyRequest(
    @SerialName("site_name")
    val siteName: String,
    val url: String,
    val description: String = "",
    val contact: String = ""
)

// ==============================
// 4. 反馈与建议 (Feedbacks)
// ==============================
@Serializable
data class FeedbackItemDto(
    val id: String = "",
    @SerialName("feedback_type")
    val feedbackType: String = "feature",
    val title: String = "",
    val content: String = "",
    val status: String = "pending",
    @SerialName("upvotes_count")
    val upvotesCount: Int = 0,
    @SerialName("has_upvoted")
    val hasUpvoted: Boolean = false,
    @SerialName("admin_reply")
    val adminReply: String? = null,
    @SerialName("author_username")
    val authorUsername: String = "",
    @SerialName("author_nickname")
    val authorNickname: String? = null,
    @SerialName("author_level")
    val authorLevel: Int = 1,
    val category: String = "other",
    @SerialName("created_at")
    val createdAt: String = ""
)

@Serializable
data class FeedbackCreateRequest(
    @SerialName("feedback_type")
    val feedbackType: String,
    val title: String,
    val content: String,
    val category: String = "other"
)

@Serializable
data class FeedbackUpvoteResponse(
    @SerialName("upvotes_count")
    val upvotesCount: Int = 0,
    @SerialName("has_upvoted")
    val hasUpvoted: Boolean = false
)

@Serializable
data class FeedbackCommentDto(
    val id: String = "",
    val content: String = "",
    @SerialName("created_at")
    val createdAt: String = "",
    val username: String = "",
    val nickname: String? = null
)

@Serializable
data class FeedbackCommentListResponse(
    val items: List<FeedbackCommentDto> = emptyList(),
    @SerialName("has_more")
    val hasMore: Boolean = false
)

@Serializable
data class FeedbackCommentCreateRequest(
    val content: String
)

// ==============================
// 5. 帮助中心 (Help Center)
// ==============================
@Serializable
data class HelpFolderDto(
    val id: String = "",
    @SerialName("parent_id")
    val parentId: String? = null,
    val title: String = "",
    val status: String = "published"
)

@Serializable
data class HelpGuideSummaryDto(
    val id: String = "",
    @SerialName("folder_id")
    val folderId: String = "",
    val title: String = "",
    val author: String? = null,
    @SerialName("updated_at")
    val updatedAt: String = ""
)

@Serializable
data class HelpCatalogResponse(
    val folders: List<HelpFolderDto> = emptyList(),
    val guides: List<HelpGuideSummaryDto> = emptyList()
)

@Serializable
data class HelpVersionDto(
    val number: Int = 1,
    val title: String = "",
    val body: String = "",
    val status: String = "published"
)

@Serializable
data class HelpGuideDetailDto(
    val id: String = "",
    @SerialName("folder_id")
    val folderId: String = "",
    val published: HelpVersionDto? = null,
    val latest: HelpVersionDto? = null
)

// ==============================
// 6. 社区规范与免责声明 (Rules & Legal)
// ==============================
@Serializable
data class CommunityRulesDto(
    val id: Int = 0,
    val title: String = "社区自治公约",
    val content: String = "",
    val version: String = "v1.0",
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("endorsements_count")
    val endorsementsCount: Int = 0,
    @SerialName("user_endorsed")
    val userEndorsed: Boolean = false
)

@Serializable
data class RuleEndorseRequest(
    val stance: String = "pledge",
    val comment: String = "恪守极客自治公约，共同守护纯粹交流空间"
)

@Serializable
data class RuleEndorseResponse(
    val success: Boolean = false,
    val message: String = "",
    @SerialName("user_endorsed")
    val userEndorsed: Boolean = false,
    @SerialName("endorsements_count")
    val endorsementsCount: Int = 0
)

@Serializable
data class SiteContentDto(
    val key: String = "",
    val title: String = "",
    val content: String = "",
    @SerialName("updated_at")
    val updatedAt: String? = null
)
