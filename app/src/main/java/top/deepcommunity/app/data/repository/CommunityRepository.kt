package top.deepcommunity.app.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.api.CommunityApi
import top.deepcommunity.app.data.model.BookDetailDto
import top.deepcommunity.app.data.model.BookListResponse
import top.deepcommunity.app.data.model.CommunityRulesDto
import top.deepcommunity.app.data.model.ErrorResponse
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
import top.deepcommunity.app.data.model.RuleEndorseResponse
import top.deepcommunity.app.data.model.SiteContentDto
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 社区百宝箱原生数据仓库
 */
@Singleton
class CommunityRepository @Inject constructor(
    private val communityApi: CommunityApi,
    private val json: Json
) {
    private fun parseError(errorJson: String?): String {
        if (errorJson.isNullOrBlank()) return "请求失败"
        return try {
            val err = json.decodeFromString<ErrorResponse>(errorJson)
            err.detail ?: err.message ?: "操作未成功"
        } catch (_: Exception) {
            "请求未成功，请稍后重试"
        }
    }

    // ---------- 习惯打卡 ----------
    fun getHabitToday(): Flow<Resource<HabitTodayDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getHabitToday()
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getMyHabitGoals(): Flow<Resource<List<HabitGoalDto>>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getMyHabitGoals()
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun createHabitGoal(title: String, description: String, visibility: String): Flow<Resource<HabitGoalDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.createHabitGoal(HabitGoalCreateRequest(title, description, visibility))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getHabitFeed(scope: String = "public"): Flow<Resource<List<HabitEntryDto>>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getHabitFeed(scope = scope)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun checkInHabit(goalId: String, content: String): Flow<Resource<HabitEntryDto>> = flow {
        emit(Resource.Loading)
        try {
            val body = content.toRequestBody("text/plain".toMediaTypeOrNull())
            val res = communityApi.createHabitCheckin(goalId, body, null)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun toggleHabitLike(checkinId: String, currentlyLiked: Boolean): Flow<Resource<HabitLikeResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = if (currentlyLiked) {
                communityApi.unlikeHabitCheckin(checkinId)
            } else {
                communityApi.likeHabitCheckin(checkinId)
            }
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getHabitLeaderboard(): Flow<Resource<List<HabitRankDto>>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getHabitLeaderboard()
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 社区书架 ----------
    fun getBooks(kind: String = "all", page: Int = 1, query: String = ""): Flow<Resource<BookListResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = if (kind == "following") communityApi.getFollowedBooks(page, query) else communityApi.getBooks(kind = kind, page = page, query = query)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getBookDetail(bookId: String): Flow<Resource<BookDetailDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getBookDetail(bookId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getBookChapters(bookId: String, page: Int, query: String): Flow<Resource<top.deepcommunity.app.data.model.BookChapterPage>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.bookChapters(bookId, page, query)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { emit(Resource.Error(e.localizedMessage ?: "目录未能加载")) }
    }.flowOn(Dispatchers.IO)

    fun setBookFollowing(bookId: String, following: Boolean): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading)
        try {
            val res = if (following) communityApi.followBook(bookId) else communityApi.unfollowBook(bookId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!.following))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { emit(Resource.Error(e.localizedMessage ?: "追更设置未保存")) }
    }.flowOn(Dispatchers.IO)

    fun toggleBookmark(bookId: String, postId: String, bookmarked: Boolean): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading)
        try {
            val res = if (bookmarked) {
                communityApi.removeBookBookmark(bookId, postId)
            } else {
                communityApi.addBookBookmark(bookId, postId)
            }
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!.bookmarked))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 友链导航 ----------
    fun getFriendLinks(): Flow<Resource<List<FriendLinkDto>>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getFriendLinks()
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun applyFriendLink(siteName: String, url: String, description: String, contact: String): Flow<Resource<FriendLinkDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.applyFriendLink(FriendLinkApplyRequest(siteName, url, description, contact))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 反馈与建议 ----------
    fun getFeedbacks(type: String? = null, sortBy: String = "hot", page: Int = 1): Flow<Resource<List<FeedbackItemDto>>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getFeedbacks(feedbackType = type, sortBy = sortBy, page = page)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun createFeedback(type: String, title: String, content: String): Flow<Resource<FeedbackItemDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.createFeedback(FeedbackCreateRequest(type, title, content))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun upvoteFeedback(feedbackId: String): Flow<Resource<FeedbackUpvoteResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.upvoteFeedback(feedbackId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getFeedbackComments(feedbackId: String, page: Int = 1): Flow<Resource<FeedbackCommentListResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getFeedbackComments(feedbackId, page)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun addFeedbackComment(feedbackId: String, content: String): Flow<Resource<FeedbackCommentDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.addFeedbackComment(feedbackId, FeedbackCommentCreateRequest(content))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 帮助中心 ----------
    fun getHelpCatalog(): Flow<Resource<HelpCatalogResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getHelpCatalog()
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getHelpGuideDetail(guideId: String): Flow<Resource<HelpGuideDetailDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getHelpGuideDetail(guideId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 社区规范与免责声明 ----------
    fun getCommunityRules(): Flow<Resource<CommunityRulesDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getCommunityRules()
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun endorseRules(endorsed: Boolean): Flow<Resource<RuleEndorseResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = if (endorsed) {
                communityApi.revokeRuleEndorsement()
            } else {
                communityApi.endorseCommunityRules()
            }
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getLegalDisclaimer(): Flow<Resource<SiteContentDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = communityApi.getSiteContent("legal")
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)
}
