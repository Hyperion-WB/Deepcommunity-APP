package top.deepcommunity.app.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import top.deepcommunity.app.core.notification.ConfirmedRead
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.last
import kotlinx.serialization.json.Json
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.WebSocketManager
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.core.network.RequestEpoch
import top.deepcommunity.app.core.network.isCommunityOrigin
import top.deepcommunity.app.data.api.ChatApi
import top.deepcommunity.app.data.api.ChatSocialApi
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.DrawGuessBoardStateDto
import top.deepcommunity.app.data.model.DrawGuessBoardSummaryDto
import top.deepcommunity.app.data.model.DrawGuessCanvasRequest
import top.deepcommunity.app.data.model.DrawGuessCreateBoardRequest
import top.deepcommunity.app.data.model.DrawGuessInputRequest
import top.deepcommunity.app.data.model.DrawGuessNextRoundRequest
import top.deepcommunity.app.data.model.DrawGuessRoundRequest
import top.deepcommunity.app.data.model.DrawGuessStrokeRequest
import top.deepcommunity.app.data.model.DrawPointDto
import top.deepcommunity.app.data.model.ErrorResponse
import top.deepcommunity.app.data.model.FeihuaAnswerRequest
import top.deepcommunity.app.data.model.FeihuaAnswerResponse
import top.deepcommunity.app.data.model.FeihuaStartRequest
import top.deepcommunity.app.data.model.FeihuaStateDto
import top.deepcommunity.app.data.model.FortuneResultDto
import top.deepcommunity.app.data.model.FortuneStatusDto
import top.deepcommunity.app.data.model.GroupApplyRequestDto
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.data.model.GroupDiceReceipt
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.GroupPollCreateRequest
import top.deepcommunity.app.data.model.GroupPollDto
import top.deepcommunity.app.data.model.GroupPollListDto
import top.deepcommunity.app.data.model.GroupPollVoteRequest
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.model.memberConversationRooms
import top.deepcommunity.app.data.model.joinedRoom
import top.deepcommunity.app.data.model.IdiomAnswerRequest
import top.deepcommunity.app.data.model.IdiomAnswerResponse
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.IdiomChallengeImageDto
import top.deepcommunity.app.data.model.IdiomSubmission
import top.deepcommunity.app.data.model.IdiomVerifyRequest
import top.deepcommunity.app.data.model.IdiomVerifyResponse
import top.deepcommunity.app.data.model.KickMemberRequest
import top.deepcommunity.app.data.model.LunchDishCreateRequest
import top.deepcommunity.app.data.model.LunchSpinResponse
import top.deepcommunity.app.data.model.LunchWheelStateDto
import top.deepcommunity.app.data.model.MuteMemberRequest
import top.deepcommunity.app.data.model.OfficialStickerCatalog
import top.deepcommunity.app.data.model.SendMessageRequest
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverMatchRequest
import top.deepcommunity.app.data.model.UndercoverHistoryPageDto
import top.deepcommunity.app.data.model.UndercoverActionRequest
import top.deepcommunity.app.data.model.UndercoverStateDto
import top.deepcommunity.app.data.model.UpdateGroupRoomRequest
import top.deepcommunity.app.data.model.UpdateMemberRoleRequest
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.RequestBody
import okio.BufferedSink
import java.util.concurrent.TimeUnit
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import top.deepcommunity.app.data.model.UploadImageResponse
import top.deepcommunity.app.ui.chat.ChatQueuedMessage
import top.deepcommunity.app.ui.chat.ChatHistoryCursor
import top.deepcommunity.app.ui.chat.ChatHistoryPage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val chatApi: ChatApi,
    private val webSocketManager: WebSocketManager,
    private val json: Json,
    retrofit: Retrofit,
    client: OkHttpClient,
    tokens: TokenManager
) {
    // Inherit the synchronized authenticator only for tagged GETs.
    // Untagged writes still stop at the first 401.
    private val sessionRead = okhttp3.Interceptor { chain ->
        val request = chain.request()
        if (!request.url.isCommunityOrigin()) throw java.io.IOException("会话地址无效")
        if (request.method != "GET") return@Interceptor chain.proceed(request)
        val stamp = tokens.stampRead(request.method, request.header("Authorization"))
            ?: throw java.io.IOException("登录状态已变化")
        chain.proceed(request.newBuilder()
            .tag(RequestEpoch::class.java, RequestEpoch(stamp.generation))
            .header("Authorization", "Bearer " + stamp.token).build())
    }

    // Sending/retrying must never be re-authenticated as a different account.
    private val signedChat by lazy {
        retrofit.newBuilder().client(
            client.newBuilder()
                .apply { interceptors().clear(); networkInterceptors().clear() }
                .addInterceptor(sessionRead)
                .cookieJar(CookieJar.NO_COOKIES)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        ).build().create(SignedChatApi::class.java)
    }

    // Explicit message IDs make a user retry safe. Do not let OkHttp
    // invisibly retry a write when the response may have been lost.
    private val signedMessageChat by lazy {
        retrofit.newBuilder().client(client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE)
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()).build().create(SignedChatApi::class.java)
    }

    private val signedSocial by lazy {
        retrofit.newBuilder().client(client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .addInterceptor(sessionRead)
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()).build().create(ChatSocialApi::class.java)
    }

    internal suspend fun <T> socialRequest(call: suspend ChatSocialApi.() -> Response<T>): Resource<T> =
        signedRequest("会话操作未确认，请核对后重试") { signedSocial.call() }

    private val signedDice by lazy {
        retrofit.newBuilder().client(client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE)
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()).build().create(SignedGroupDiceApi::class.java)
    }

    internal suspend fun sendQueued(convId: String, bearer: String, queued: ChatQueuedMessage): Resource<ChatMessageDto> =
        signedRequest("消息未确认") {
            val body = SendMessageRequest(queued.content, queued.clientId, queued.replyId, queued.strictReply)
            if (queued.group) signedMessageChat.sendGroup(bearer, convId, body)
            else signedMessageChat.sendDirect(bearer, convId, body)
        }

    internal suspend fun uploadArtistReference(bearer: String, roomId: String, body: RequestBody) =
        signedRequest("参考图上传结果未确认") { signedChat.artistReference(bearer, roomId, body) }

    internal suspend fun getGroupGallery(bearer: String, roomId: String, kind: String, cursor: String?,
        author: String?, dayFrom: String?, dayUntil: String?) =
        signedRequest("群图片暂时无法加载") { signedChat.gallery(bearer, roomId, kind, cursor, author, dayFrom, dayUntil) }

    internal suspend fun setGroupGalleryFavorite(bearer: String, roomId: String, messageId: String, desired: Boolean) =
        signedRequest("收藏状态未确认") {
            if (desired) signedChat.favoriteGalleryImage(bearer, roomId, messageId)
            else signedChat.unfavoriteGalleryImage(bearer, roomId, messageId)
        }

    internal suspend fun postShareConversations(bearer: String): Resource<List<ConversationDto>> =
        signedRequest("私聊列表加载失败") { signedChat.conversations(bearer) }

    internal suspend fun postShareGroups(bearer: String): Resource<List<GroupRoomDto>> =
        signedRequest("群聊列表加载失败") { signedChat.groups(bearer) }

    internal suspend fun uploadChatImage(bearer: String, part: MultipartBody.Part): Resource<UploadImageResponse> =
        signedRequest("图片上传失败") { signedChat.uploadImage(bearer, part) }

    /** The server supplies actual membership, even when the caller's site role lists more rooms. */
    internal suspend fun verifyMemberRoom(id: String, bearer: String): Resource<GroupRoomDto?> =
        when (val list = signedRequest("未能验证群成员资格") { signedChat.groups(bearer) }) {
            is Resource.Success -> Resource.Success(joinedRoom(list.data, id))
            is Resource.Error -> list
            Resource.Loading -> Resource.Loading
        }

    internal suspend fun searchMemberRoom(bearer: String, id: String, text: String, sender: String = "",
        kind: String = "all", before: String? = null, around: String? = null, limit: Int, dayFrom: String? = null,
        dayUntil: String? = null, current: () -> Boolean): List<top.deepcommunity.app.data.model.ChatHistoryHit> {
        val proof = verifyMemberRoom(id, bearer)
        if (!current()) throw CancellationException()
        check(proof is Resource.Success && proof.data != null) { "Group membership unavailable" }
        val read = signedChat.searchGroup(bearer, id, text, sender, kind, before, around, limit, dayFrom, dayUntil)
        if (!current()) { read.errorBody()?.close(); throw CancellationException() }
        return read.body()?.takeIf { read.isSuccessful }
            ?: run { read.errorBody()?.close(); error("Group history search unavailable") }
    }

    internal val openedChatConnections get() = webSocketManager.openedConnections

    /** Fixed caller bearer; do not re-authenticate a catch-up page as another account. */
    internal suspend fun chatHistoryPage(id: String, group: Boolean, bearer: String,
                                         cursor: ChatHistoryCursor?, size: Int = 60): ChatHistoryPage<ChatMessageDto>? {
        return try {
            val response = if (group) signedChat.groupHistory(
                bearer, id, size, (cursor as? ChatHistoryCursor.Group)?.value,
                (cursor as? ChatHistoryCursor.GroupLegacy)?.seq
            ) else signedChat.directHistory(bearer, id, size, (cursor as? ChatHistoryCursor.Direct)?.id)
            val rows = response.body()
            if (!response.isSuccessful || rows == null) {
                response.errorBody()?.close()
                return null
            }
            val hasMore = when (response.headers()["X-Has-More"]) {
                "0" -> false
                "1" -> true
                else -> rows.size >= size
            }
            val next = if (!hasMore) null else if (group) {
                response.headers()["X-Next-History-Cursor"]?.takeIf { it.isNotBlank() }
                    ?.let { ChatHistoryCursor.Group(it) }
                    ?: response.headers()["X-Next-Cursor"]?.toLongOrNull()?.let { ChatHistoryCursor.GroupLegacy(it) }
            } else rows.firstOrNull()?.let { ChatHistoryCursor.Direct(it.id) }
            ChatHistoryPage(rows, next, hasMore)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun <T> signedRequest(failure: String, request: suspend () -> Response<T>): Resource<T> =
        try {
            val result = request()
            val body = result.body()
            if (result.isSuccessful && body != null) Resource.Success(body)
            else Resource.Error(parseError(result.errorBody()?.string()) ?: failure, result.code())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Resource.Error(failure)
        }

    // 监听 WebSocket 推送消息
    val incomingRealtime: Flow<String> = webSocketManager.incomingMessages

    // 私聊
    fun getConversations(): Flow<Resource<List<ConversationDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getConversations()
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载会话列表失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun createOrGetConversation(targetUserId: String): Flow<Resource<ConversationDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.createOrGetConversation(targetUserId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("发起会话失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getMessages(convId: String, page: Int = 1, size: Int = 50): Flow<Resource<List<ChatMessageDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getMessages(convId, page, size)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("加载聊天记录失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun recallMessage(msgId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.recallMessage(msgId)
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "撤回失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "撤回异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun getChatUnreadCount(): Flow<Resource<Int>> = flow {
        try {
            val response = chatApi.getChatUnreadCount()
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!.effectiveCount))
            } else {
                emit(Resource.Error("获取未读数失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    private val readEvents = MutableSharedFlow<ConfirmedRead>(extraBufferCapacity = 8)
    internal val confirmedReads = readEvents.asSharedFlow()

    internal suspend fun acknowledgeVisible(id: String, group: Boolean, last: ChatMessageDto): Boolean {
        val response = try {
            if (group) chatApi.markGroupRead(id, last.id) else chatApi.markConversationRead(id)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            return false
        }
        if (!response.isSuccessful || response.body()?.success != true) return false
        readEvents.emit(ConfirmedRead(id, group, last.createdAt))
        return true
    }

    // 群聊
    fun getGroups(): Flow<Resource<List<GroupRoomDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getGroups()
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(memberConversationRooms(response.body()!!)))
            } else {
                emit(Resource.Error("获取群聊失败"))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getGroupMessages(roomId: String, page: Int = 1, size: Int = 50): Flow<Resource<List<ChatMessageDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getGroupMessages(roomId, page, size)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("获取群消息失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun recallGroupMessage(roomId: String, msgId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.recallGroupMessage(roomId, msgId)
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "撤回失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "撤回异常"))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun getArtistProfile(roomId: String): top.deepcommunity.app.data.model.ArtistProfileDto? = try {
        val response = chatApi.getArtistProfile(roomId)
        response.body().takeIf { response.isSuccessful }
    } catch (e: CancellationException) { throw e }
      catch (_: Exception) { null }

    fun getGroupMembers(roomId: String): Flow<Resource<List<GroupMemberDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getGroupMembers(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("获取群成员失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun leaveGroup(roomId: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.leaveGroup(roomId)
            if (response.isSuccessful) {
                emit(Resource.Success(Unit))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "退出群聊失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun kickGroupMember(roomId: String, userId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.kickGroupMember(roomId, KickMemberRequest(userId))
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "移出群聊成功"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "操作失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun updateMemberRole(roomId: String, targetUserId: String, role: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.updateMemberRole(roomId, targetUserId, UpdateMemberRoleRequest(role))
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "设置成功"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "操作失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun updateGroupRoom(roomId: String, name: String?, description: String?, announcement: String?): Flow<Resource<GroupRoomDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.updateGroupRoom(roomId, UpdateGroupRoomRequest(name, description, announcement))
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "更新失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // 表情包
    private val officialStickers = OfficialStickerCache()
    fun getOfficialStickers(): Flow<Resource<OfficialStickerCatalog>> = flow {
        emit(Resource.Loading)
        emit(officialStickers.load {
            chatResource("官方表情暂时无法加载") { chatApi.getOfficialStickers() }.last()
        })
    }.flowOn(Dispatchers.IO)
    fun getAnnouncements(roomId: String) = chatResource("群公告暂时无法加载") { chatApi.getGroupAnnouncements(roomId) }

    fun publishAnnouncement(roomId: String, content: String) =
        chatResource("公告发布失败，请重试") {
            chatApi.publishAnnouncement(roomId, top.deepcommunity.app.data.model.PublishAnnouncementRequest(content))
        }

    fun deleteAnnouncement(roomId: String, id: String) =
        chatResource("公告删除失败，请重试") { chatApi.deleteAnnouncement(roomId, id) }

    fun getRecalledOriginal(roomId: String?, id: String) =
        chatResource("撤回原文已不可用") {
            if (roomId == null) chatApi.getRecalledDirectOriginal(id) else chatApi.getRecalledGroupOriginal(roomId, id)
        }

    fun clearDirectHistory(conversationId: String) =
        chatResource("未能清空私聊记录，请重试") { chatApi.clearDirectHistory(conversationId) }

    suspend fun markAnnouncementRead(roomId: String, id: String): Boolean =
        chatApi.markAnnouncementRead(roomId, id).isSuccessful

    private fun <T> chatResource(default: String, request: suspend () -> retrofit2.Response<T>): Flow<Resource<T>> = flow {
        emit(Resource.Loading)
        try {
            val response = request()
            val result = response.body()
            if (response.isSuccessful && result != null) emit(Resource.Success(result))
            else emit(Resource.Error(parseError(response.errorBody()?.string()) ?: default))
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { emit(Resource.Error(default)) }
    }.flowOn(Dispatchers.IO)

    // 群内摇骰子
    // The endpoint has no idempotency key. Never replay a POST after an ambiguous network outcome.
    internal suspend fun rollDiceOnce(roomId: String, bearer: String): Resource<GroupDiceReceipt> =
        try {
            val response = signedDice.roll(bearer, roomId, DiceOneShotBody)
            val receipt = response.body()
            if (response.isSuccessful && receipt != null) Resource.Success(receipt)
            else Resource.Error(parseError(response.errorBody()?.string()), response.code())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Resource.Error("骰子发送结果未确认")
        }

    // Personalized preflight is bound to the same bearer as the check-in send.
    internal suspend fun groupCheckinStatus(roomId: String, bearer: String): Resource<GroupCheckinStatusDto> =
        signedRequest("群签到状态未能加载") { signedChat.groupCheckinStatus(bearer, roomId) }

    // 禁言与解禁
    fun muteMember(roomId: String, targetUserId: String, durationMinutes: Int = 60): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.muteMember(roomId, targetUserId, MuteMemberRequest(durationMinutes))
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "禁言成功"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "操作失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun unmuteMember(roomId: String, targetUserId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.unmuteMember(roomId, targetUserId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "已解除禁言"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "操作失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // 入群审批
    fun getGroupRequests(roomId: String): Flow<Resource<List<GroupApplyRequestDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getGroupRequests(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error("获取审批列表失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun approveGroupRequest(roomId: String, requestId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.approveGroupRequest(roomId, requestId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "已批准入群"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "操作失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun rejectGroupRequest(roomId: String, requestId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.rejectGroupRequest(roomId, requestId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "已拒绝入群申请"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "操作失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getFortuneStatus(roomId: String): Flow<Resource<FortuneStatusDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getFortuneStatus(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "获取求签状态失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun drawFortune(roomId: String): Flow<Resource<FortuneResultDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.drawFortune(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "求签失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // Never retry a scored submission or a verification attempt at the HTTP
    // transport layer after an ambiguous disconnect. The UI refreshes state
    // and lets the player choose whether to submit again.
    private val idiomMutationApi by lazy {
        retrofit.newBuilder().client(
            client.newBuilder()
                .retryOnConnectionFailure(false)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        ).build().create(ChatApi::class.java)
    }

    fun getIdiomChainState(roomId: String): Flow<Resource<IdiomChainStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getIdiomChainState(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "获取成语接龙状态失败"))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun startIdiomChain(roomId: String): Flow<Resource<IdiomChainStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.startIdiomChain(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "开局失败"))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun answerIdiomChain(roomId: String, request: IdiomAnswerRequest): Flow<IdiomSubmission> = flow {
        emit(IdiomSubmission.Loading)
        try {
            val response = idiomMutationApi.answerIdiomChain(roomId, request)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                emit(IdiomSubmission.Accepted(body))
            } else {
                val retryAfter = response.headers()["Retry-After"]?.trim()?.toIntOrNull()
                emit(IdiomSubmission.Rejected(
                    message = parseError(response.errorBody()?.string()) ?: "接龙提交失败",
                    code = response.code(),
                    retryAfterSeconds = retryAfter,
                    uncertain = response.isSuccessful || response.code() == 408 || response.code() >= 500
                ))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            emit(IdiomSubmission.Rejected("提交结果待确认，请查看最新进度", uncertain = true))
        }
    }.flowOn(Dispatchers.IO)

    fun getIdiomChallenge(roomId: String, gameId: String, challengeId: String): Flow<Resource<IdiomChallengeImageDto>> =
        chatResource("验证图片暂不可用") { chatApi.getIdiomChallenge(roomId, gameId, challengeId) }

    fun verifyIdiomChallenge(roomId: String, request: IdiomVerifyRequest): Flow<Resource<IdiomVerifyResponse>> =
        chatResource("校验暂不可用，冷却结束后仍可继续") { idiomMutationApi.verifyIdiomChallenge(roomId, request) }

    fun endIdiomChain(roomId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.endIdiomChain(roomId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "接龙已结束"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "结束接龙失败"))
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // 飞花令 Feihua
    fun getFeihuaState(roomId: String): Flow<Resource<FeihuaStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getFeihuaState(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "获取飞花令状态失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun startFeihua(roomId: String, flag: String? = null, durationMinutes: Int? = null): Flow<Resource<FeihuaStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.startFeihua(roomId, FeihuaStartRequest(flag = flag?.ifBlank { null }, durationMinutes = durationMinutes))
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "飞花令开局失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun answerFeihua(roomId: String, verse: String, gameId: String? = null): Flow<Resource<FeihuaAnswerResponse>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.answerFeihua(roomId, FeihuaAnswerRequest(verse = verse, gameId = gameId))
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "诗句提交失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun endFeihua(roomId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.endFeihua(roomId)
            if (response.isSuccessful) {
                emit(Resource.Success(response.body()?.message ?: "飞花令已结束"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "结束飞花令失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // 群投票 Group Polls
    fun getGroupPolls(roomId: String): Flow<Resource<List<GroupPollDto>>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getGroupPolls(roomId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!.items))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "获取群投票列表失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun getGroupPollDetail(roomId: String, pollId: String): Flow<Resource<GroupPollDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.getGroupPollDetail(roomId, pollId)
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "获取投票详情失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun createGroupPoll(
        roomId: String,
        title: String,
        options: List<String>,
        isMultiple: Boolean = false,
        maxChoices: Int = 1,
        durationHours: Int = 72
    ): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val req = GroupPollCreateRequest(
                title = title.trim(),
                options = options.map { it.trim() }.filter { it.isNotBlank() },
                isMultiple = isMultiple,
                maxChoices = if (isMultiple) maxChoices else 1,
                durationHours = durationHours
            )
            val response = chatApi.createGroupPoll(roomId, req)
            if (response.isSuccessful) {
                emit(Resource.Success("群投票已成功发起"))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "创建投票失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络异常"))
        }
    }.flowOn(Dispatchers.IO)

    fun voteGroupPoll(roomId: String, pollId: String, optionIds: List<Int>): Flow<Resource<GroupPollDto>> = flow {
        emit(Resource.Loading)
        try {
            val response = chatApi.voteGroupPoll(roomId, pollId, GroupPollVoteRequest(optionIds))
            if (response.isSuccessful && response.body() != null) {
                emit(Resource.Success(response.body()!!))
            } else {
                emit(Resource.Error(parseError(response.errorBody()?.string()) ?: "投票失败"))
            }
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络异常"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 午餐转盘 ----------
    fun getLunchWheel(groupId: String): Flow<Resource<LunchWheelStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.getLunchWheel(groupId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun spinLunchWheel(groupId: String): Flow<Resource<LunchSpinResponse>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.spinLunchWheel(groupId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun addLunchDish(groupId: String, name: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.addLunchDish(groupId, LunchDishCreateRequest(name))
            if (res.isSuccessful) emit(Resource.Success("已添加「$name」"))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun removeLunchDish(groupId: String, dishId: String): Flow<Resource<String>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.removeLunchDish(groupId, dishId)
            if (res.isSuccessful) emit(Resource.Success("已移除菜品"))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 谁是卧底 ----------
    private fun <T : Any> groupGameCall(call: suspend () -> retrofit2.Response<T>): Flow<Resource<T>> = flow {
        emit(Resource.Loading)
        try {
            val response = call()
            val data = response.body()
            if (response.isSuccessful && data != null) emit(Resource.Success(data))
            else emit(Resource.Error(parseError(response.errorBody()?.string()), response.code()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getUndercoverMatch(roomId: String): Flow<Resource<UndercoverMatchDto>> =
        groupGameCall { chatApi.getUndercoverMatch(roomId) }

    fun changeUndercoverMatch(roomId: String, request: UndercoverMatchRequest): Flow<Resource<UndercoverMatchDto>> =
        groupGameCall { chatApi.changeUndercoverMatch(roomId, request) }

    fun getUndercoverHistory(roomId: String, page: Int): Flow<Resource<UndercoverHistoryPageDto>> =
        groupGameCall { chatApi.getUndercoverHistory(roomId, page) }

    fun getUndercoverState(roomId: String, gameId: String? = null): Flow<Resource<UndercoverStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.getUndercoverState(roomId, gameId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string()), res.code()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun undercoverAction(roomId: String, request: UndercoverActionRequest): Flow<Resource<UndercoverStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.undercoverAction(roomId, request)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- 你画我猜 ----------
    fun nextDrawGuessRound(roomId: String, boardId: String, roundId: String, role: String): Flow<Resource<DrawGuessBoardStateDto>> =
        groupGameCall { chatApi.nextDrawGuessRound(roomId, boardId, DrawGuessNextRoundRequest(roundId, role)) }

    fun getDrawGuessBoards(roomId: String): Flow<Resource<List<DrawGuessBoardSummaryDto>>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.getDrawGuessBoards(roomId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!.boards))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun createDrawGuessBoard(roomId: String, category: String? = null, answer: String? = null): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.createDrawGuessBoard(roomId, DrawGuessCreateBoardRequest(category = category, answer = answer))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun getDrawGuessState(roomId: String, boardId: String): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.getDrawGuessState(roomId, boardId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string()), res.code()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun joinDrawGuessBoard(roomId: String, boardId: String): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.joinDrawGuessBoard(roomId, boardId)
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun sendDrawGuessStroke(
        roomId: String,
        boardId: String,
        roundId: String,
        canvasVersion: Int,
        color: String,
        width: Float,
        points: List<DrawPointDto>
    ): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.sendDrawGuessStroke(
                roomId,
                boardId,
                DrawGuessStrokeRequest(roundId, canvasVersion, color, width, points)
            )
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun clearDrawGuessBoard(roomId: String, boardId: String, roundId: String, canvasVersion: Int): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.clearDrawGuessBoard(roomId, boardId, DrawGuessCanvasRequest(roundId, canvasVersion))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun undoDrawGuessBoard(roomId: String, boardId: String, roundId: String, canvasVersion: Int): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.undoDrawGuessBoard(roomId, boardId, DrawGuessCanvasRequest(roundId, canvasVersion))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun requestDrawGuessHint(roomId: String, boardId: String, roundId: String): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.requestDrawGuessHint(roomId, boardId, DrawGuessRoundRequest(roundId))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun revealDrawGuessHint(roomId: String, boardId: String, roundId: String): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.revealDrawGuessHint(roomId, boardId, DrawGuessRoundRequest(roundId))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun submitDrawGuess(roomId: String, boardId: String, roundId: String, text: String): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.submitDrawGuess(roomId, boardId, DrawGuessInputRequest(roundId, text))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    fun endDrawGuessBoard(roomId: String, boardId: String, roundId: String): Flow<Resource<DrawGuessBoardStateDto>> = flow {
        emit(Resource.Loading)
        try {
            val res = chatApi.endDrawGuessBoard(roomId, boardId, DrawGuessRoundRequest(roundId))
            if (res.isSuccessful && res.body() != null) emit(Resource.Success(res.body()!!))
            else emit(Resource.Error(parseError(res.errorBody()?.string())))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "网络错误"))
        }
    }.flowOn(Dispatchers.IO)

    private fun parseError(errorJson: String?): String {
        if (errorJson.isNullOrBlank()) return "请求失败"
        return try {
            val err = json.decodeFromString<ErrorResponse>(errorJson)
            err.detail ?: err.message ?: "操作未成功"
        } catch (_: Exception) {
            "服务开小差了，请稍后再试"
        }
    }
}


private object DiceOneShotBody : RequestBody() {
    override fun contentType(): okhttp3.MediaType? = null
    override fun contentLength(): Long = 0
    override fun isOneShot(): Boolean = true
    override fun writeTo(sink: BufferedSink) = Unit
}

internal interface SignedGroupDiceApi {
    @POST("api/chat/groups/{room_id}/dice")
    suspend fun roll(@Header("Authorization") bearer: String, @Path("room_id") roomId: String,
                     @Body body: RequestBody): Response<GroupDiceReceipt>
}

internal interface SignedChatApi {
    @POST("api/ai/artist/reference")
    suspend fun artistReference(@Header("Authorization") bearer: String, @Query("room_id") roomId: String,
        @Body body: RequestBody): Response<top.deepcommunity.app.data.model.ArtistReferenceReceipt>

    @GET("api/chat/groups/{room_id}/gallery")
    suspend fun gallery(@Header("Authorization") bearer: String, @Path("room_id") roomId: String,
        @Query("kind") kind: String, @Query("cursor") cursor: String?,
        @Query("author") author: String?, @Query("day_from") dayFrom: String?, @Query("day_until") dayUntil: String?,
        @Query("limit") limit: Int = 18): Response<top.deepcommunity.app.data.model.GroupGalleryPage>

    @retrofit2.http.PUT("api/chat/groups/{room_id}/gallery/favorites/{message_id}")
    suspend fun favoriteGalleryImage(@Header("Authorization") bearer: String, @Path("room_id") roomId: String,
        @Path("message_id") messageId: String): Response<top.deepcommunity.app.data.model.GalleryFavoriteReceipt>

    @retrofit2.http.DELETE("api/chat/groups/{room_id}/gallery/favorites/{message_id}")
    suspend fun unfavoriteGalleryImage(@Header("Authorization") bearer: String, @Path("room_id") roomId: String,
        @Path("message_id") messageId: String): Response<top.deepcommunity.app.data.model.GalleryFavoriteReceipt>

    @GET("api/chat/conversations")
    suspend fun conversations(@Header("Authorization") bearer: String): Response<List<ConversationDto>>

    @GET("api/chat/groups")
    suspend fun groups(@Header("Authorization") bearer: String): Response<List<GroupRoomDto>>

    @GET("api/chat/groups/{id}/checkin-status")
    suspend fun groupCheckinStatus(@Header("Authorization") bearer: String, @Path("id") id: String): Response<GroupCheckinStatusDto>

    @GET("api/chat/groups/{id}/messages/search")
    suspend fun searchGroup(@Header("Authorization") bearer: String, @Path("id") id: String,
        @Query("q") text: String, @Query("sender") sender: String, @Query("kind") kind: String,
        @Query("before_id") before: String?, @Query("around_id") around: String?, @Query("limit") limit: Int,
        @Query("day_from") dayFrom: String?, @Query("day_until") dayUntil: String?,
    ): Response<List<top.deepcommunity.app.data.model.ChatHistoryHit>>

    @GET("api/chat/{id}/messages?mark_read=false")
    suspend fun directHistory(@Header("Authorization") bearer: String, @Path("id") id: String,
                              @Query("size") size: Int, @Query("before_message_id") before: String?): Response<List<ChatMessageDto>>

    @GET("api/chat/groups/{id}/messages")
    suspend fun groupHistory(@Header("Authorization") bearer: String, @Path("id") id: String,
                             @Query("size") size: Int, @Query("before_cursor") before: String?,
                             @Query("before_seq_id") beforeSeq: Long?): Response<List<ChatMessageDto>>

    @POST("api/chat/{id}/messages")
    suspend fun sendDirect(@Header("Authorization") bearer: String, @Path("id") id: String,
                           @Body body: SendMessageRequest): Response<ChatMessageDto>

    @POST("api/chat/groups/{id}/messages")
    suspend fun sendGroup(@Header("Authorization") bearer: String, @Path("id") id: String,
                          @Body body: SendMessageRequest): Response<ChatMessageDto>

    @Multipart
    @POST("api/posts/upload-image")
    suspend fun uploadImage(@Header("Authorization") bearer: String,
                            @Part part: MultipartBody.Part): Response<UploadImageResponse>
}
