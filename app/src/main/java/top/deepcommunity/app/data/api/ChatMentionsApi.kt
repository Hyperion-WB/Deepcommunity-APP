package top.deepcommunity.app.data.api

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.data.model.ChatMention
import top.deepcommunity.app.data.model.MentionAllQuota

internal interface ChatMentionsApi {
    @GET("api/chat/mentions")
    suspend fun mentions(
        @Query("limit") limit: Int,
        @Query("days") days: Int
    ): Response<List<ChatMention>>

    @GET("api/chat/groups/{room_id}/messages/search")
    suspend fun context(
        @Path("room_id") roomId: String,
        @Query("around_id") messageId: String
    ): Response<List<ChatMention>>

    @GET("api/chat/groups/{room_id}/mention-all-quota")
    suspend fun allQuota(@Path("room_id") roomId: String): Response<MentionAllQuota>
}
