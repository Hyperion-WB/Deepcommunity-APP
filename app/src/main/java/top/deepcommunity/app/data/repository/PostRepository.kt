package top.deepcommunity.app.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.data.api.PostApi
import top.deepcommunity.app.data.model.CategoryDto
import top.deepcommunity.app.data.model.CollectResponse
import top.deepcommunity.app.data.model.CommentDto
import top.deepcommunity.app.data.model.CommentLocationDto
import top.deepcommunity.app.data.model.CreateCommentRequest
import top.deepcommunity.app.data.model.CreatePostRequest
import top.deepcommunity.app.data.model.CreateReportRequest
import top.deepcommunity.app.data.model.DraftItemDto
import top.deepcommunity.app.data.model.ErrorResponse
import top.deepcommunity.app.data.model.LeaderboardsResponse
import top.deepcommunity.app.data.model.LikeResponse
import top.deepcommunity.app.data.model.PostLikesPageDto
import top.deepcommunity.app.data.model.UnifiedSearchRequest
import top.deepcommunity.app.data.model.UnifiedSearchResponse
import top.deepcommunity.app.data.model.UnifiedMessageContextRow
import top.deepcommunity.app.data.model.NotificationDto
import top.deepcommunity.app.data.model.PollCreateRequest
import top.deepcommunity.app.data.model.PollDetailDto
import top.deepcommunity.app.data.model.PollOptionCreateDto
import top.deepcommunity.app.data.model.PollVoteRequest
import top.deepcommunity.app.data.model.PostItemDto
import top.deepcommunity.app.data.model.QaQuestionStateDto
import top.deepcommunity.app.data.model.QaSettleRequest
import top.deepcommunity.app.data.model.ReactionBatchDto
import top.deepcommunity.app.data.model.ReactionSummaryDto
import top.deepcommunity.app.data.model.ReactionToggleRequest
import top.deepcommunity.app.data.model.SaveDraftRequest
import top.deepcommunity.app.data.model.DraftSaved
import top.deepcommunity.app.data.model.VoteReceipt
import top.deepcommunity.app.data.model.SystemAnnouncementDto
import top.deepcommunity.app.data.model.decodeSystemAnnouncement
import javax.inject.Inject
import javax.inject.Singleton

data class ResultPage<T>(val items: List<T>, val total: Int?, val hasMore: Boolean)
data class HomeFeedPage(val rows: List<PostItemDto>, val hasMore: Boolean, val nextCursor: String?)

@Singleton
class PostRepository @Inject constructor(
    private val postApi: PostApi,
    private val json: Json
) {
    fun getCategories(): Flow<Resource<List<CategoryDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getCategories()
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载分类失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    private fun <T> page(
        page: Int,
        size: Int,
        totalHeader: String,
        moreHeader: String,
        fetch: suspend () -> retrofit2.Response<List<T>>
    ): Flow<Resource<ResultPage<T>>> = flow {
        emit(Resource.Loading)
        val result = try {
            val response = fetch()
            val items = response.body()
            if (response.isSuccessful && items != null) {
                val total = response.headers()[totalHeader]?.toIntOrNull()
                val more = when (response.headers()[moreHeader]) {
                    "1" -> true
                    "0" -> false
                    else -> if (total != null) page * size < total else items.size >= size
                }
                Resource.Success(ResultPage(items, total, more))
            } else Resource.Error(parseError(response.errorBody()?.string()))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "加载失败")
        }
        emit(result)
    }.flowOn(Dispatchers.IO)

    fun discover(page: Int, categoryId: Int?, query: String?, sort: String, range: String?) =
        page(page, 20, "X-Total-Count", "X-Has-More") {
            postApi.getPosts(page, 20, sort, categoryId, query, range)
        }

    /** Feed cursors are supplied by the server. Keep the snapshot and criteria together. */
    fun homeFeedPage(page: Int, size: Int, following: Boolean, sort: String,
        categoryId: Int?, query: String?, cursor: String?): Flow<Resource<HomeFeedPage>> = flow {
        emit(Resource.Loading)
        val result = try {
            val response = if (following) postApi.getFollowingFeed(page, size, sort.ifBlank { null })
                else postApi.getPosts(page, size, sort, categoryId, query, cursor = cursor, compact = sort == "recent_replies")
            val rows = response.body()
            if (response.isSuccessful && rows != null) {
                val more = when (response.headers()["X-Has-More"]) {
                    "1" -> true; "0" -> false; else -> rows.size >= size
                }
                Resource.Success(HomeFeedPage(rows, more, response.headers()["X-Next-Cursor"]?.takeIf { it.isNotBlank() }))
            } else Resource.Error(parseError(response.errorBody()?.string()))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { Resource.Error(e.localizedMessage ?: "加载动态失败") }
        emit(result)
    }.flowOn(Dispatchers.IO)

    fun getPosts(
        page: Int = 1,
        size: Int = 20,
        sortBy: String = "latest",
        categoryId: Int? = null,
        query: String? = null
    ): Flow<Resource<List<PostItemDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getPosts(
                page = page,
                size = size,
                sortBy = sortBy,
                categoryId = categoryId,
                query = query
            )
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "加载动态失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun getPostDetail(id: String): Flow<Resource<PostItemDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getPostDetail(id)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "获取文章详情失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun unifiedSearch(query: String, kind: String, page: Int): Flow<Resource<UnifiedSearchResponse>> =
        scopedSearch { postApi.unifiedSearch(UnifiedSearchRequest(query, kind, page)) }

    fun unifiedMessageContext(kind: String, targetId: String, messageId: String): Flow<Resource<List<UnifiedMessageContextRow>>> =
        scopedSearch { postApi.unifiedMessageContext(kind, targetId, messageId) }

    private fun <T> scopedSearch(fetch: suspend () -> retrofit2.Response<T>): Flow<Resource<T>> = flow {
        emit(Resource.Loading)
        val result = try {
            val response = fetch()
            val body = response.body()
            if (response.isSuccessful && body != null) Resource.Success(body)
            else Resource.Error(when (response.code()) {
                401, 403, 404 -> "内容不可用或已删除"
                422 -> "请输入至少两个有效字符"
                429 -> "搜索较繁忙，请稍后重试"
                503 -> "搜索暂不可用，请缩小关键词后重试"
                else -> "加载失败，请重试"
            }, code = response.code())
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Resource.Error("网络异常，请重试")
        }
        emit(result)
    }.flowOn(Dispatchers.IO)

    fun getPostLikes(postId: String, cursor: String? = null): Flow<Resource<PostLikesPageDto>> = flow {
        emit(Resource.Loading)
        val result = try {
            val response = postApi.getPostLikes(postId, 10, cursor)
            val body = response.body()
            if (response.isSuccessful && body != null) Resource.Success(body)
            else Resource.Error(
                if (response.code() in listOf(401, 403, 404)) "当前无法查看此文章的点赞列表" else "加载点赞列表失败",
                code = response.code()
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Resource.Error("网络异常，请重试")
        }
        emit(result)
    }.flowOn(Dispatchers.IO)

    fun toggleLike(postId: String): Flow<Resource<LikeResponse>> = flow {
        try {
            val response = postApi.toggleLike(postId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "操作失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun toggleCollect(postId: String): Flow<Resource<CollectResponse>> = flow {
        try {
            val response = postApi.toggleCollect(postId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "操作失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun createPost(request: CreatePostRequest, draftId: String? = null): Flow<Resource<PostItemDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = if (request.book != null || draftId == null) postApi.createPost(request)
                           else postApi.publishDraft(draftId, request)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "发布失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun uploadImage(filePart: okhttp3.MultipartBody.Part): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.uploadImage(filePart)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!.finalUrl))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "上传图片失败"))
        }
    }.flowOn(Dispatchers.IO)

    // 随帖投票
    fun getPostPoll(postId: String): Flow<Resource<PollDetailDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getPostPoll(postId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("暂无投票或加载失败"))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "加载投票失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun createPoll(
        postId: String,
        title: String,
        options: List<String>,
        isMultiple: Boolean = false,
        maxChoices: Int = 1
    ): Flow<Resource<PollDetailDto>> = flow {
        emit(Resource.Loading)
        try {
            val req = PollCreateRequest(
                postId = postId,
                title = title,
                options = options.map { PollOptionCreateDto(optionText = it.trim()) },
                isMultiple = isMultiple,
                maxChoices = if (isMultiple) maxChoices else 1
            )
            val response = postApi.createPoll(req)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "创建投票失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun votePoll(pollId: String, optionIds: List<Int>): Flow<Resource<VoteReceipt>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.votePoll(pollId, PollVoteRequest(optionIds))
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "投票失败"))
        }
    }.flowOn(Dispatchers.IO)

    // 草稿
    fun getDrafts(): Flow<Resource<List<DraftItemDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getDrafts()
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载草稿失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun saveDraft(request: SaveDraftRequest): Flow<Resource<DraftSaved>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.saveDraft(request)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "保存草稿失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun toggleCommentLike(commentId: String): Flow<Resource<LikeResponse>> = flow {
        try {
            val response = postApi.toggleCommentLike(commentId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "操作失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun removePost(postId: String, permanently: Boolean): Flow<Resource<Unit>> = flow {
        val result = try {
            val response = postApi.removePost(postId, if (permanently) "delete" else "draft")
            if (response.isSuccessful) Resource.Success(Unit)
            else Resource.Error(parseError(response.errorBody()?.string()))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            Resource.Error("未能确认操作结果，请刷新帖子后核对。")
        }
        emit(result)
    }.flowOn(Dispatchers.IO)

    fun deleteComment(commentId: String): Flow<Resource<Unit>> = flow {
        try {
            val response = postApi.deleteComment(commentId)
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "删除失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun getComments(postId: String, page: Int = 1, size: Int = 20) =
        page(page, size, "X-Comments-Total", "X-Comments-Has-More") {
            postApi.getComments(postId, page, size)
        }

    fun locateComment(postId: String, commentId: String): Flow<Resource<CommentLocationDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.locateComment(postId, commentId)
            val location = response.body()
            if (response.isSuccessful && location != null) emit(Resource.Success(location))
            else emit(Resource.Error("未能定位评论", response.code()))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            emit(Resource.Error("网络暂时无法访问，稍后重试"))
        }
    }.flowOn(Dispatchers.IO)

    fun getReplies(id: String): Flow<Resource<List<CommentDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getReplies(id)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else emit(Resource.Error(parseError(response.errorBody()?.string())))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "加载回复失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun createComment(request: CreateCommentRequest): Flow<Resource<CommentDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.createComment(request)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "发表评论失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun getNotifications(page: Int = 1, size: Int = 20): Flow<Resource<List<NotificationDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getNotifications(page, size)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "加载通知失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun markAllNotificationsAsRead(): Flow<Resource<Unit>> = flow {
        try {
            val response = postApi.markAllNotificationsAsRead()
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error("标记已读失败"))
            }
        } catch (_: Exception) {
            emit(Resource.Error("标记失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun markNotificationGroupRead(id: String): Flow<Resource<Unit>> = flow {
        val response = try {
            postApi.markNotificationGroupRead(top.deepcommunity.app.data.model.ReadNotificationGroup(id))
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            emit(Resource.Error("网络异常，请重试"))
            return@flow
        }
        response.body()?.close()
        if (response.isSuccessful) emit(Resource.Success(Unit))
        else emit(Resource.Error(if (response.code() == 409) "通知已变化，请刷新" else "整组标记失败"))
    }.flowOn(Dispatchers.IO)

    fun markSingleNotificationRead(id: String): Flow<Resource<Unit>> = flow {
        try {
            val response = postApi.markSingleNotificationRead(id)
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error("标记已读失败"))
            }
        } catch (_: Exception) {
            emit(Resource.Error("网络异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun deleteSingleNotification(id: String): Flow<Resource<Unit>> = flow {
        try {
            val response = postApi.deleteSingleNotification(id)
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error("删除通知失败"))
            }
        } catch (_: Exception) {
            emit(Resource.Error("删除异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun clearAllNotifications(): Flow<Resource<Unit>> = flow {
        try {
            val response = postApi.clearAllNotifications()
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error("清空通知失败"))
            }
        } catch (_: Exception) {
            emit(Resource.Error("清空异常"))
        }
    }.flowOn(Dispatchers.IO)

    // 表情回应 Reactions
    fun toggleReaction(targetType: String, targetId: String, emoji: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.toggleReaction(ReactionToggleRequest(targetType, targetId, emoji))
            if (response.isSuccessful) {
                emit(Resource.Success("已更新回应"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "操作失败"))
        }
    }.flowOn(Dispatchers.IO)

    fun getReactionSummary(targetType: String, targetId: String): Flow<Resource<ReactionSummaryDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getReactionSummary(targetType, targetId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载表情回应失败"))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "加载表情回应网络异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun getReactionBatch(targetType: String, targetIds: List<String>): Flow<Resource<ReactionBatchDto>> = flow {
        emit(Resource.Loading)
        try {
            if (targetIds.isEmpty()) {
                emit(Resource.Success(ReactionBatchDto()))
                return@flow
            }
            val idsStr = targetIds.joinToString(",")
            val response = postApi.getReactionBatch(targetType, idsStr)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Success(ReactionBatchDto()))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Success(ReactionBatchDto()))
        }
    }.flowOn(Dispatchers.IO)

    // 全局系统公告
    fun getCurrentAnnouncement(): Flow<Resource<SystemAnnouncementDto?>> = flow {
        emit(Resource.Loading)
        val outcome = try {
            val response = postApi.getCurrentAnnouncement()
            if (response.isSuccessful) Resource.Success(json.decodeSystemAnnouncement(response.body()))
            else {
                response.errorBody()?.close()
                Resource.Error("暂时无法读取公告")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            Resource.Error("暂时无法读取公告")
        }
        emit(outcome)
    }.flowOn(Dispatchers.IO)

    // 关注作者动态流
    fun getFollowingFeed(page: Int = 1, size: Int = 20): Flow<Resource<List<PostItemDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getFollowingFeed(page, size)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载关注动态失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // 采纳最佳答案
    fun acceptComment(commentId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.acceptComment(commentId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "已采纳为最佳答案"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "操作失败"))
        }
    }.flowOn(Dispatchers.IO)

    // 精选置顶评论
    fun featureComment(commentId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.featureComment(commentId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "已精选置顶评论"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "操作失败"))
        }
    }.flowOn(Dispatchers.IO)

    // 举报
    fun createReport(targetType: String, targetId: String, reasonType: String, detail: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.createReport(CreateReportRequest(targetType, targetId, reasonType, detail))
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "举报已提交审核"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "提交举报失败"))
        }
    }.flowOn(Dispatchers.IO)

    // 全站榜单
    fun getLeaderboards(): Flow<Resource<LeaderboardsResponse>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getLeaderboards()
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载榜单失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getQaQuestionState(postId: String): Flow<Resource<QaQuestionStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.getQaQuestionState(postId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("获取问答状态失败"))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun settleQaQuestion(postId: String, commentIds: List<String>): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = postApi.settleQaQuestion(postId, QaSettleRequest(commentIds))
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "问答悬赏结算成功"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string())))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "结算失败"))
        }
    }.flowOn(Dispatchers.IO)

    private fun parseError(errorBody: String?): String {
        return try {
            if (!errorBody.isNullOrBlank()) {
                json.decodeFromString<ErrorResponse>(errorBody).detail ?: "服务开小差了"
            } else "服务开小差了"
        } catch (_: Exception) {
            "服务开小差了"
        }
    }
}
