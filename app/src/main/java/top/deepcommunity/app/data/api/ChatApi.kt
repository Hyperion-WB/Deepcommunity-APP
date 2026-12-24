package top.deepcommunity.app.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.PUT
import top.deepcommunity.app.data.model.ChatMessageDto
import top.deepcommunity.app.data.model.ChatReadResponse
import top.deepcommunity.app.data.model.ConversationDto
import top.deepcommunity.app.data.model.DrawGuessBoardListDto
import top.deepcommunity.app.data.model.DrawGuessBoardStateDto
import top.deepcommunity.app.data.model.DrawGuessCanvasRequest
import top.deepcommunity.app.data.model.DrawGuessCreateBoardRequest
import top.deepcommunity.app.data.model.DrawGuessInputRequest
import top.deepcommunity.app.data.model.DrawGuessNextRoundRequest
import top.deepcommunity.app.data.model.DrawGuessRoundRequest
import top.deepcommunity.app.data.model.DrawGuessStrokeRequest
import top.deepcommunity.app.data.model.FeihuaAnswerRequest
import top.deepcommunity.app.data.model.FeihuaAnswerResponse
import top.deepcommunity.app.data.model.FeihuaStartRequest
import top.deepcommunity.app.data.model.FeihuaStateDto
import top.deepcommunity.app.data.model.FortuneResultDto
import top.deepcommunity.app.data.model.FortuneStatusDto
import top.deepcommunity.app.data.model.GroupApplyRequestDto
import top.deepcommunity.app.data.model.GroupCheckinStatusDto
import top.deepcommunity.app.data.model.GroupMemberDto
import top.deepcommunity.app.data.model.GroupPollCreateRequest
import top.deepcommunity.app.data.model.GroupPollDto
import top.deepcommunity.app.data.model.GroupPollListDto
import top.deepcommunity.app.data.model.GroupPollVoteRequest
import top.deepcommunity.app.data.model.IdiomAnswerRequest
import top.deepcommunity.app.data.model.IdiomAnswerResponse
import top.deepcommunity.app.data.model.IdiomChainStateDto
import top.deepcommunity.app.data.model.IdiomChallengeImageDto
import top.deepcommunity.app.data.model.IdiomVerifyRequest
import top.deepcommunity.app.data.model.IdiomVerifyResponse
import top.deepcommunity.app.data.model.GroupRoomDto
import top.deepcommunity.app.data.model.KickMemberRequest
import top.deepcommunity.app.data.model.LunchDishCreateRequest
import top.deepcommunity.app.data.model.LunchSpinResponse
import top.deepcommunity.app.data.model.LunchWheelStateDto
import top.deepcommunity.app.data.model.MessageResponse
import top.deepcommunity.app.data.model.MuteMemberRequest
import top.deepcommunity.app.data.model.SendMessageRequest
import top.deepcommunity.app.data.model.UndercoverMatchDto
import top.deepcommunity.app.data.model.UndercoverMatchRequest
import top.deepcommunity.app.data.model.UndercoverHistoryPageDto
import top.deepcommunity.app.data.model.UndercoverActionRequest
import top.deepcommunity.app.data.model.UndercoverStateDto
import top.deepcommunity.app.data.model.UnreadCountDto
import top.deepcommunity.app.data.model.UpdateGroupRoomRequest
import top.deepcommunity.app.data.model.UpdateMemberRoleRequest

interface ChatApi {
    @GET("api/chat/groups/{conversation}/messages/search")
    suspend fun searchRoomHistory(
        @Path("conversation") id: String,
        @Query("q") text: String,
        @Query("sender") sender: String,
        @Query("kind") kind: String,
        @Query("before_id") before: String?,
        @Query("around_id") around: String?,
        @Query("limit") limit: Int,
        @Query("day_from") dayFrom: String? = null,
        @Query("day_until") dayUntil: String? = null
    ): Response<List<top.deepcommunity.app.data.model.ChatHistoryHit>>

    @GET("api/chat/conversations/{conversation}/messages/search")
    suspend fun searchDirectHistory(
        @Path("conversation") id: String,
        @Query("q") text: String,
        @Query("around_id") around: String?,
        @Query("limit") limit: Int
    ): Response<List<top.deepcommunity.app.data.model.ChatHistoryHit>>


    @GET("api/chat/unread-count")
    suspend fun getChatUnreadCount(): Response<UnreadCountDto>

    // 私聊
    @GET("api/chat/conversations")
    suspend fun getConversations(): Response<List<ConversationDto>>

    @POST("api/chat/conversations")
    suspend fun createOrGetConversation(@Query("target_user_id") targetUserId: String): Response<ConversationDto>

    @GET("api/chat/{conv_id}/messages")
    suspend fun getMessages(
        @Path("conv_id") convId: String,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 50,
        @Query("mark_read") markRead: Boolean = false
    ): Response<List<ChatMessageDto>>

    @POST("api/chat/{conv_id}/messages")
    suspend fun sendMessage(
        @Path("conv_id") convId: String,
        @Body request: SendMessageRequest
    ): Response<ChatMessageDto>

    @POST("api/chat/messages/{msg_id}/recall")
    suspend fun recallMessage(@Path("msg_id") msgId: String): Response<MessageResponse>

    @POST("api/chat/conversations/{conv_id}/read")
    suspend fun markConversationRead(@Path("conv_id") convId: String): Response<ChatReadResponse>

    @DELETE("api/chat/conversations/{conv_id}")
    suspend fun deleteConversation(@Path("conv_id") convId: String): Response<MessageResponse>

    // 群聊
    @GET("api/chat/groups")
    suspend fun getGroups(): Response<List<GroupRoomDto>>

    @GET("api/chat/groups/{room_id}/messages")
    suspend fun getGroupMessages(
        @Path("room_id") roomId: String,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 50
    ): Response<List<ChatMessageDto>>

    @POST("api/chat/groups/{room_id}/read")
    suspend fun markGroupRead(
        @Path("room_id") roomId: String,
        @Query("through_message_id") throughId: String
    ): Response<ChatReadResponse>

    @POST("api/chat/groups/{room_id}/messages")
    suspend fun sendGroupMessage(
        @Path("room_id") roomId: String,
        @Body request: SendMessageRequest
    ): Response<ChatMessageDto>

    @POST("api/chat/groups/{room_id}/messages/{msg_id}/recall")
    suspend fun recallGroupMessage(
        @Path("room_id") roomId: String,
        @Path("msg_id") msgId: String
    ): Response<MessageResponse>

    @GET("api/ai/artist/profile")
    suspend fun getArtistProfile(@Query("room_id") roomId: String): Response<top.deepcommunity.app.data.model.ArtistProfileDto>

    @GET("api/chat/groups/{room_id}/members")
    suspend fun getGroupMembers(@Path("room_id") roomId: String): Response<List<GroupMemberDto>>

    @POST("api/chat/groups/{room_id}/kick")
    suspend fun kickGroupMember(
        @Path("room_id") roomId: String,
        @Body request: KickMemberRequest
    ): Response<MessageResponse>

    @POST("api/chat/groups/{room_id}/members/{target_user_id}/role")
    suspend fun updateMemberRole(
        @Path("room_id") roomId: String,
        @Path("target_user_id") targetUserId: String,
        @Body request: UpdateMemberRoleRequest
    ): Response<MessageResponse>

    @PUT("api/chat/groups/{room_id}")
    suspend fun updateGroupRoom(
        @Path("room_id") roomId: String,
        @Body request: UpdateGroupRoomRequest
    ): Response<GroupRoomDto>

    @POST("api/chat/groups/{room_id}/leave")
    suspend fun leaveGroup(@Path("room_id") roomId: String): Response<MessageResponse>

    // 群签到状态
    @GET("api/chat/groups/{room_id}/checkin-status")
    suspend fun getGroupCheckinStatus(@Path("room_id") roomId: String): Response<GroupCheckinStatusDto>

    // 禁言与解禁
    @POST("api/chat/groups/{room_id}/members/{target_user_id}/mute")
    suspend fun muteMember(
        @Path("room_id") roomId: String,
        @Path("target_user_id") targetUserId: String,
        @Body request: MuteMemberRequest
    ): Response<MessageResponse>

    @POST("api/chat/groups/{room_id}/members/{target_user_id}/unmute")
    suspend fun unmuteMember(
        @Path("room_id") roomId: String,
        @Path("target_user_id") targetUserId: String
    ): Response<MessageResponse>

    // 表情包
    @GET("api/stickers/official")
    suspend fun getOfficialStickers(): Response<top.deepcommunity.app.data.model.OfficialStickerCatalog>

    @GET("api/chat/groups/{room_id}/announcements")
    suspend fun getGroupAnnouncements(@Path("room_id") roomId: String): Response<List<top.deepcommunity.app.data.model.GroupAnnouncement>>

    @POST("api/chat/groups/{room_id}/announcements")
    suspend fun publishAnnouncement(
        @Path("room_id") roomId: String,
        @Body request: top.deepcommunity.app.data.model.PublishAnnouncementRequest
    ): Response<top.deepcommunity.app.data.model.GroupAnnouncement>

    @DELETE("api/chat/groups/{room_id}/announcements/{id}")
    suspend fun deleteAnnouncement(
        @Path("room_id") roomId: String,
        @Path("id") announcementId: String
    ): Response<top.deepcommunity.app.data.model.ChatMutationReceipt>

    @GET("api/chat/messages/{id}/original")
    suspend fun getRecalledDirectOriginal(@Path("id") messageId: String): Response<top.deepcommunity.app.data.model.RecalledOriginal>

    @GET("api/chat/groups/{room_id}/messages/{id}/original")
    suspend fun getRecalledGroupOriginal(
        @Path("room_id") roomId: String,
        @Path("id") messageId: String
    ): Response<top.deepcommunity.app.data.model.RecalledOriginal>

    @DELETE("api/chat/conversations/{id}/messages")
    suspend fun clearDirectHistory(@Path("id") conversationId: String): Response<MessageResponse>

    @POST("api/chat/groups/{room_id}/announcements/{id}/read")
    suspend fun markAnnouncementRead(@Path("room_id") roomId: String, @Path("id") announcementId: String): Response<Unit>

    // 入群审批
    @GET("api/chat/groups/{room_id}/requests")
    suspend fun getGroupRequests(@Path("room_id") roomId: String): Response<List<GroupApplyRequestDto>>

    @POST("api/chat/groups/{room_id}/requests/{request_id}/approve")
    suspend fun approveGroupRequest(
        @Path("room_id") roomId: String,
        @Path("request_id") requestId: String
    ): Response<MessageResponse>

    @POST("api/chat/groups/{room_id}/requests/{request_id}/reject")
    suspend fun rejectGroupRequest(
        @Path("room_id") roomId: String,
        @Path("request_id") requestId: String
    ): Response<MessageResponse>

    // 群互动活动：每日求签与成语接龙
    @GET("api/chat/groups/{room_id}/fortune/status")
    suspend fun getFortuneStatus(@Path("room_id") roomId: String): Response<FortuneStatusDto>

    @POST("api/chat/groups/{room_id}/fortune")
    suspend fun drawFortune(@Path("room_id") roomId: String): Response<FortuneResultDto>

    @GET("api/chat/groups/{room_id}/idiom-chain/state")
    suspend fun getIdiomChainState(@Path("room_id") roomId: String): Response<IdiomChainStateDto>

    @POST("api/chat/groups/{room_id}/idiom-chain/start")
    suspend fun startIdiomChain(@Path("room_id") roomId: String): Response<IdiomChainStateDto>

    @POST("api/chat/groups/{room_id}/idiom-chain/answer")
    suspend fun answerIdiomChain(
        @Path("room_id") roomId: String,
        @Body req: IdiomAnswerRequest
    ): Response<IdiomAnswerResponse>

    @GET("api/chat/groups/{room_id}/idiom-chain/challenge")
    suspend fun getIdiomChallenge(
        @Path("room_id") roomId: String,
        @Query("game_id") gameId: String,
        @Query("challenge_id") challengeId: String
    ): Response<IdiomChallengeImageDto>

    @POST("api/chat/groups/{room_id}/idiom-chain/verify")
    suspend fun verifyIdiomChallenge(
        @Path("room_id") roomId: String,
        @Body req: IdiomVerifyRequest
    ): Response<IdiomVerifyResponse>

    @POST("api/chat/groups/{room_id}/idiom-chain/end")
    suspend fun endIdiomChain(@Path("room_id") roomId: String): Response<MessageResponse>

    // 群互动活动：飞花令
    @GET("api/chat/groups/{room_id}/feihua/state")
    suspend fun getFeihuaState(@Path("room_id") roomId: String): Response<FeihuaStateDto>

    @POST("api/chat/groups/{room_id}/feihua/start")
    suspend fun startFeihua(
        @Path("room_id") roomId: String,
        @Body req: FeihuaStartRequest = FeihuaStartRequest()
    ): Response<FeihuaStateDto>

    @POST("api/chat/groups/{room_id}/feihua/answer")
    suspend fun answerFeihua(
        @Path("room_id") roomId: String,
        @Body req: FeihuaAnswerRequest
    ): Response<FeihuaAnswerResponse>

    @POST("api/chat/groups/{room_id}/feihua/end")
    suspend fun endFeihua(@Path("room_id") roomId: String): Response<MessageResponse>

    // 群投票 Group Polls
    @GET("api/chat/groups/{room_id}/polls")
    suspend fun getGroupPolls(@Path("room_id") roomId: String): Response<GroupPollListDto>

    @GET("api/chat/groups/{room_id}/polls/{poll_id}")
    suspend fun getGroupPollDetail(
        @Path("room_id") roomId: String,
        @Path("poll_id") pollId: String
    ): Response<GroupPollDto>

    @POST("api/chat/groups/{room_id}/polls")
    suspend fun createGroupPoll(
        @Path("room_id") roomId: String,
        @Body request: GroupPollCreateRequest
    ): Response<okhttp3.ResponseBody>

    @POST("api/chat/groups/{room_id}/polls/{poll_id}/vote")
    suspend fun voteGroupPoll(
        @Path("room_id") roomId: String,
        @Path("poll_id") pollId: String,
        @Body request: GroupPollVoteRequest
    ): Response<GroupPollDto>

    // 午餐转盘
    @GET("api/food/wheel")
    suspend fun getLunchWheel(@Query("group_id") groupId: String): Response<LunchWheelStateDto>

    @POST("api/food/wheel/spin")
    suspend fun spinLunchWheel(@Query("group_id") groupId: String): Response<LunchSpinResponse>

    @POST("api/food/wheel/group/{group_id}/dishes")
    suspend fun addLunchDish(
        @Path("group_id") groupId: String,
        @Body request: LunchDishCreateRequest
    ): Response<MessageResponse>

    @DELETE("api/food/wheel/group/{group_id}/dishes/{dish_id}")
    suspend fun removeLunchDish(
        @Path("group_id") groupId: String,
        @Path("dish_id") dishId: String
    ): Response<MessageResponse>

    // 谁是卧底
    @GET("api/chat/groups/{room_id}/undercover/match")
    suspend fun getUndercoverMatch(@Path("room_id") roomId: String): Response<UndercoverMatchDto>

    @POST("api/chat/groups/{room_id}/undercover/match")
    suspend fun changeUndercoverMatch(
        @Path("room_id") roomId: String,
        @Body request: UndercoverMatchRequest
    ): Response<UndercoverMatchDto>

    @GET("api/chat/groups/{room_id}/undercover/history")
    suspend fun getUndercoverHistory(
        @Path("room_id") roomId: String,
        @Query("page") page: Int
    ): Response<UndercoverHistoryPageDto>

    @GET("api/chat/groups/{room_id}/undercover/state")
    suspend fun getUndercoverState(
        @Path("room_id") roomId: String,
        @Query("game_id") gameId: String? = null
    ): Response<UndercoverStateDto>

    @POST("api/chat/groups/{room_id}/undercover/action")
    suspend fun undercoverAction(
        @Path("room_id") roomId: String,
        @Body request: UndercoverActionRequest
    ): Response<UndercoverStateDto>

    // 你画我猜
    @GET("api/chat/groups/{room_id}/draw-guess/boards")
    suspend fun getDrawGuessBoards(@Path("room_id") roomId: String): Response<DrawGuessBoardListDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards")
    suspend fun createDrawGuessBoard(
        @Path("room_id") roomId: String,
        @Body request: DrawGuessCreateBoardRequest
    ): Response<DrawGuessBoardStateDto>

    @GET("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/state")
    suspend fun getDrawGuessState(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/join")
    suspend fun joinDrawGuessBoard(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/stroke")
    suspend fun sendDrawGuessStroke(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessStrokeRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/clear")
    suspend fun clearDrawGuessBoard(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessCanvasRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/undo")
    suspend fun undoDrawGuessBoard(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessCanvasRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/hint-request")
    suspend fun requestDrawGuessHint(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessRoundRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/hint-reveal")
    suspend fun revealDrawGuessHint(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessRoundRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/guess")
    suspend fun submitDrawGuess(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessInputRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/next")
    suspend fun nextDrawGuessRound(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessNextRoundRequest
    ): Response<DrawGuessBoardStateDto>

    @POST("api/chat/groups/{room_id}/draw-guess/boards/{board_id}/end")
    suspend fun endDrawGuessBoard(
        @Path("room_id") roomId: String,
        @Path("board_id") boardId: String,
        @Body request: DrawGuessRoundRequest
    ): Response<DrawGuessBoardStateDto>
}
