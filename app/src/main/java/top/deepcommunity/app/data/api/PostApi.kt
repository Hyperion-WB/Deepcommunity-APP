package top.deepcommunity.app.data.api

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.CollectResponse
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.CommentLocationDto
import top.deepcommunity.app.data.model.CreateCommentRequest
import top.deepcommunity.app.data.model.CreatePostRequest
import top.deepcommunity.app.data.model.CreateReportRequest
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.model.LeaderboardsResponse
import top.deepcommunity.app.data.model.LikeResponse
import top.deepcommunity.app.data.model.PostLikesPageDto
import top.deepcommunity.app.data.model.UnifiedSearchRequest
import top.deepcommunity.app.data.model.UnifiedSearchResponse
import top.deepcommunity.app.data.model.UnifiedMessageContextRow
import top.deepcommunity.app.data.model.MessageResponse
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.data.model.NotificationDetailsDto
import top.deepcommunity.app.data.model.ReadNotificationGroup
import top.deepcommunity.app.data.model.PollCreateRequest
import top.deepcommunity.app.data.model.QaQuestionStateDto
import top.deepcommunity.app.data.model.QaSettleRequest
import top.deepcommunity.app.data.model.PollDetailDto
import top.deepcommunity.app.data.model.PollVoteRequest
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.ReactionBatchDto
import top.deepcommunity.app.data.model.ReactionSummaryDto
import top.deepcommunity.app.data.model.ReactionToggleRequest
import top.deepcommunity.app.data.model.SaveDraftRequest
import top.deepcommunity.app.data.model.DraftSaved
import top.deepcommunity.app.data.model.VoteReceipt
import kotlinx.serialization.json.JsonElement
import top.deepcommunity.app.data.model.UnreadCountDto
import top.deepcommunity.app.data.model.UploadImageResponse

interface PostApi {

    @POST("api/search/unified")
    suspend fun unifiedSearch(@Body request: UnifiedSearchRequest): Response<UnifiedSearchResponse>

    @GET("api/search/message-context")
    suspend fun unifiedMessageContext(
        @Query("kind") kind: String,
        @Query("target_id") targetId: String,
        @Query("message_id") messageId: String
    ): Response<List<UnifiedMessageContextRow>>

    @GET("api/posts")
    suspend fun getPosts(
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 20,
        @Query("sort_by") sortBy: String = "latest",
        @Query("category_id") categoryId: Int? = null,
        @Query("q") query: String? = null,
        @Query("time_range") timeRange: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("compact") compact: Boolean = false
    ): Response<List<PostItemDto>>

    @GET("api/posts/categories")
    suspend fun getCategories(): Response<List<CategoryDto>>

    @GET("api/posts/{id}")
    suspend fun getPostDetail(@Path("id") id: String): Response<PostItemDto>

    @POST("api/posts")
    suspend fun createPost(@Body request: CreatePostRequest): Response<PostItemDto>

    @PUT("api/posts/{id}")
    suspend fun publishDraft(
        @Path("id") id: String,
        @Body request: CreatePostRequest
    ): Response<PostItemDto>

    @GET("api/posts/{id}/likes")
    suspend fun getPostLikes(
        @Path("id") id: String,
        @Query("limit") limit: Int = 10,
        @Query("cursor") cursor: String? = null
    ): Response<PostLikesPageDto>

    @POST("api/posts/{id}/like")
    suspend fun toggleLike(@Path("id") id: String): Response<LikeResponse>

    @POST("api/posts/{id}/collect")
    suspend fun toggleCollect(@Path("id") id: String): Response<CollectResponse>

    @Multipart
    @POST("api/posts/upload-image")
    suspend fun uploadImage(@Part file: MultipartBody.Part): Response<UploadImageResponse>

    // 随帖投票
    @POST("api/polls")
    suspend fun createPoll(@Body request: PollCreateRequest): Response<PollDetailDto>

    @GET("api/polls/post/{post_id}")
    suspend fun getPostPoll(@Path("post_id") postId: String): Response<PollDetailDto>

    @POST("api/polls/{poll_id}/vote")
    suspend fun votePoll(
        @Path("poll_id") pollId: String,
        @Body request: PollVoteRequest
    ): Response<VoteReceipt>

    // 草稿
    @GET("api/posts/drafts")
    suspend fun getDrafts(): Response<List<DraftItemDto>>

    @POST("api/posts/draft/save")
    suspend fun saveDraft(@Body request: SaveDraftRequest): Response<DraftSaved>

    // 评论相关
    @GET("api/comments/post/{post_id}")
    suspend fun getComments(
        @Path("post_id") postId: String,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 20
    ): Response<List<CommentDto>>

    @GET("api/comments/post/{post_id}/locate/{comment_id}")
    suspend fun locateComment(
        @Path("post_id") postId: String,
        @Path("comment_id") commentId: String
    ): Response<CommentLocationDto>

    @GET("api/comments/{id}/replies")
    suspend fun getReplies(@Path("id") id: String): Response<List<CommentDto>>

    @POST("api/comments")
    suspend fun createComment(@Body request: CreateCommentRequest): Response<CommentDto>

    @POST("api/comments/{id}/like")
    suspend fun toggleCommentLike(@Path("id") commentId: String): Response<LikeResponse>

    @DELETE("api/posts/{id}")
    suspend fun removePost(@Path("id") postId: String, @Query("action") action: String): Response<okhttp3.ResponseBody>

    @DELETE("api/comments/{id}")
    suspend fun deleteComment(@Path("id") commentId: String): Response<MessageResponse>

    // 通知
    @GET("api/users/me/notifications")
    suspend fun getNotifications(
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 20,
        @Query("category") category: String? = null
    ): Response<List<NotificationDto>>

    @GET("api/users/me/notifications/{id}/details")
    suspend fun getNotificationDetails(
        @Path("id") anchorId: String,
        @Query("before_id") beforeId: String? = null,
        @Query("size") size: Int = 6
    ): Response<NotificationDetailsDto>

    @PUT("api/users/me/notifications/read-group")
    suspend fun markNotificationGroupRead(@Body group: ReadNotificationGroup): Response<okhttp3.ResponseBody>

    @GET("api/users/me/notifications/unread-count")
    suspend fun getNotificationUnreadCount(@Query("refresh") refresh: Int? = null): Response<UnreadCountDto>

    @PUT("api/users/me/notifications/read")
    suspend fun markAllNotificationsAsRead(): Response<okhttp3.ResponseBody>

    @PUT("api/users/me/notifications/{id}/read")
    suspend fun markSingleNotificationRead(@Path("id") id: String): Response<okhttp3.ResponseBody>

    @DELETE("api/users/me/notifications/{id}")
    suspend fun deleteSingleNotification(@Path("id") id: String): Response<okhttp3.ResponseBody>

    @DELETE("api/users/me/notifications")
    suspend fun clearAllNotifications(): Response<okhttp3.ResponseBody>

    // 表情回应 Reactions
    @POST("api/reactions/toggle")
    suspend fun toggleReaction(@Body request: ReactionToggleRequest): Response<okhttp3.ResponseBody>

    @GET("api/reactions/summary")
    suspend fun getReactionSummary(
        @Query("target_type") targetType: String,
        @Query("target_id") targetId: String
    ): Response<ReactionSummaryDto>

    @GET("api/reactions/batch")
    suspend fun getReactionBatch(
        @Query("target_type") targetType: String,
        @Query("target_ids") targetIds: String
    ): Response<ReactionBatchDto>

    // 全站广播系统公告
    @GET("api/admin/announcement/current")
    suspend fun getCurrentAnnouncement(): Response<JsonElement>

    // 关注博主专属动态流
    @GET("api/posts/feed/following")
    suspend fun getFollowingFeed(
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 20,
        @Query("sort_by") sortBy: String? = null
    ): Response<List<PostItemDto>>

    // 评论采纳为最佳答案
    @PUT("api/comments/{id}/accept")
    suspend fun acceptComment(@Path("id") commentId: String): Response<MessageResponse>

    // 评论作者精选置顶
    @PUT("api/comments/{id}/featured")
    suspend fun featureComment(@Path("id") commentId: String): Response<MessageResponse>

    // 帖子与评论举报
    @POST("api/admin/reports")
    suspend fun createReport(@Body request: CreateReportRequest): Response<MessageResponse>

    // 全站风云榜
    @GET("api/stats/leaderboards")
    suspend fun getLeaderboards(): Response<LeaderboardsResponse>

    // 问答广场悬赏状态与结算
    @GET("api/qa/posts/{post_id}")
    suspend fun getQaQuestionState(@Path("post_id") postId: String): Response<QaQuestionStateDto>

    @POST("api/qa/posts/{post_id}/settle")
    suspend fun settleQaQuestion(
        @Path("post_id") postId: String,
        @Body request: QaSettleRequest
    ): Response<MessageResponse>
}
