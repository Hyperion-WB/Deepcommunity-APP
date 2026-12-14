package top.deepcommunity.app.data.api

import okhttp3.MultipartBody
import okhttp3.RequestBody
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
import top.deepcommunity.app.data.model.BookBookmarkResponse
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.BookListResponse
import top.deepcommunity.app.data.model.CommunityRulesDto
import top.deepcommunity.app.data.model.FeedbackCommentCreateRequest
import top.deepcommunity.app.data.model.FeedbackCommentDto
import top.deepcommunity.app.data.model.FeedbackCommentListResponse
import top.deepcommunity.app.data.model.FeedbackCreateRequest
import top.deepcommunity.app.data.model.FeedbackItemDto
import top.deepcommunity.app.data.model.FeedbackUpvoteResponse
import top.deepcommunity.app.data.model.FriendLinkApplyRequest
import top.deepcommunity.app.data.model.FriendLinkDto
import top.deepcommunity.app.data.model.HabitEntryDto
import top.deepcommunity.app.data.model.HabitGoalCreateRequest
import top.deepcommunity.app.data.model.HabitGoalDto
import top.deepcommunity.app.data.model.HabitLikeResponse
import top.deepcommunity.app.data.model.HabitRankDto
import top.deepcommunity.app.data.model.HabitTodayDto
import top.deepcommunity.app.data.model.HelpCatalogResponse
import top.deepcommunity.app.data.model.HelpGuideDetailDto
import top.deepcommunity.app.data.model.RuleEndorseRequest
import top.deepcommunity.app.data.model.RuleEndorseResponse
import top.deepcommunity.app.data.model.SiteContentDto

/**
 * 社区百宝箱原生 API 接口（习惯打卡、社区书架、友链、反馈、帮助中心、社区规范）
 */
interface CommunityApi {

    // 习惯打卡
    @GET("api/habits/today")
    suspend fun getHabitToday(): Response<HabitTodayDto>

    @GET("api/habits/goals")
    suspend fun getMyHabitGoals(): Response<List<HabitGoalDto>>

    @POST("api/habits/goals")
    suspend fun createHabitGoal(@Body request: HabitGoalCreateRequest): Response<HabitGoalDto>

    @GET("api/habits/feed")
    suspend fun getHabitFeed(
        @Query("scope") scope: String = "public",
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 20
    ): Response<List<HabitEntryDto>>

    @Multipart
    @POST("api/habits/goals/{goal_id}/checkins")
    suspend fun createHabitCheckin(
        @Path("goal_id") goalId: String,
        @Part("content") content: RequestBody,
        @Part image: MultipartBody.Part? = null
    ): Response<HabitEntryDto>

    @PUT("api/habits/checkins/{checkin_id}/like")
    suspend fun likeHabitCheckin(@Path("checkin_id") checkinId: String): Response<HabitLikeResponse>

    @DELETE("api/habits/checkins/{checkin_id}/like")
    suspend fun unlikeHabitCheckin(@Path("checkin_id") checkinId: String): Response<HabitLikeResponse>

    @GET("api/habits/leaderboard")
    suspend fun getHabitLeaderboard(): Response<List<HabitRankDto>>

    // 社区书架
    @GET("api/books")
    suspend fun getBooks(
        @Query("kind") kind: String = "all",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 24,
        @Query("q") query: String = ""
    ): Response<BookListResponse>

    @GET("api/books/following")
    suspend fun getFollowedBooks(@Query("page") page: Int, @Query("q") query: String): Response<BookListResponse>

    @GET("api/books/{book_id}")
    suspend fun getBookDetail(@Path("book_id") bookId: String, @Query("window_size") size: Int = 40): Response<BookDetailDto>

    @GET("api/books/{book_id}/chapters")
    suspend fun bookChapters(
        @Path("book_id") bookId: String, @Query("page") page: Int, @Query("q") q: String,
        @Query("size") size: Int = 40
    ): Response<top.deepcommunity.app.data.model.BookChapterPage>

    @PUT("api/books/{book_id}/follow")
    suspend fun followBook(@Path("book_id") bookId: String): Response<top.deepcommunity.app.data.model.BookFollowResponse>

    @DELETE("api/books/{book_id}/follow")
    suspend fun unfollowBook(@Path("book_id") bookId: String): Response<top.deepcommunity.app.data.model.BookFollowResponse>

    @PUT("api/books/{book_id}/bookmarks/{post_id}")
    suspend fun addBookBookmark(
        @Path("book_id") bookId: String,
        @Path("post_id") postId: String
    ): Response<BookBookmarkResponse>

    @DELETE("api/books/{book_id}/bookmarks/{post_id}")
    suspend fun removeBookBookmark(
        @Path("book_id") bookId: String,
        @Path("post_id") postId: String
    ): Response<BookBookmarkResponse>

    // 友链导航
    @GET("api/links")
    suspend fun getFriendLinks(): Response<List<FriendLinkDto>>

    @POST("api/links/apply")
    suspend fun applyFriendLink(@Body request: FriendLinkApplyRequest): Response<FriendLinkDto>

    // 反馈建议
    @GET("api/feedbacks")
    suspend fun getFeedbacks(
        @Query("feedback_type") feedbackType: String? = null,
        @Query("sort_by") sortBy: String = "hot",
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 30
    ): Response<List<FeedbackItemDto>>

    @POST("api/feedbacks")
    suspend fun createFeedback(@Body request: FeedbackCreateRequest): Response<FeedbackItemDto>

    @POST("api/feedbacks/{feedback_id}/upvote")
    suspend fun upvoteFeedback(@Path("feedback_id") feedbackId: String): Response<FeedbackUpvoteResponse>

    @GET("api/feedbacks/{feedback_id}/comments")
    suspend fun getFeedbackComments(
        @Path("feedback_id") feedbackId: String,
        @Query("page") page: Int = 1
    ): Response<FeedbackCommentListResponse>

    @POST("api/feedbacks/{feedback_id}/comments")
    suspend fun addFeedbackComment(
        @Path("feedback_id") feedbackId: String,
        @Body request: FeedbackCommentCreateRequest
    ): Response<FeedbackCommentDto>

    // 帮助中心
    @GET("api/help/catalog")
    suspend fun getHelpCatalog(): Response<HelpCatalogResponse>

    @GET("api/help/guides/{guide_id}")
    suspend fun getHelpGuideDetail(@Path("guide_id") guideId: String): Response<HelpGuideDetailDto>

    // 社区规范与免责声明
    @GET("api/rules")
    suspend fun getCommunityRules(): Response<CommunityRulesDto>

    @POST("api/rules/endorse")
    suspend fun endorseCommunityRules(@Body request: RuleEndorseRequest = RuleEndorseRequest()): Response<RuleEndorseResponse>

    @DELETE("api/rules/endorse")
    suspend fun revokeRuleEndorsement(): Response<RuleEndorseResponse>

    @GET("api/site-contents/{key}")
    suspend fun getSiteContent(@Path("key") key: String): Response<SiteContentDto>
}
