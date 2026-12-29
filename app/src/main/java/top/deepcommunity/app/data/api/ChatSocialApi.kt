package top.deepcommunity.app.data.api

import retrofit2.Response
import retrofit2.http.*
import top.deepcommunity.app.data.model.*

/** Explicitly signed at the original account/room; never auto-retry a social write. */
internal interface ChatSocialApi {
    @GET("api/chat/groups/{room}/members")
    suspend fun members(@Header("Authorization") bearer: String, @Path("room") room: String): Response<List<GroupMemberDto>>
    @POST("api/chat/groups/{room}/members/{target}/mute")
    suspend fun mute(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("target") target: String, @Body body: MuteMemberRequest): Response<SocialActionReceipt>
    @POST("api/chat/groups/{room}/members/{target}/unmute")
    suspend fun unmute(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("target") target: String): Response<SocialActionReceipt>
    @POST("api/chat/groups/{room}/kick")
    suspend fun kick(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Body body: KickMemberRequest): Response<SocialActionReceipt>
    @POST("api/chat/groups/{room}/members/{target}/role")
    suspend fun role(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("target") target: String, @Body body: UpdateMemberRoleRequest): Response<SocialActionReceipt>
    @POST("api/chat/groups/{room}/messages/{message}/recall")
    suspend fun recallGroup(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("message") message: String): Response<SocialActionReceipt>
    @POST("api/chat/messages/{message}/recall")
    suspend fun recallDirect(@Header("Authorization") bearer: String, @Path("message") message: String): Response<SocialActionReceipt>
    @GET("api/chat/groups/{room}/threads/{message}")
    suspend fun groupThread(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("message") message: String, @Query("cursor") cursor: String?, @Query("latest") latest: Boolean,
        @Query("details") details: Boolean = true, @Query("around_reply") around: String? = null): Response<SocialThreadPage>
    @GET("api/chat/conversations/{room}/threads/{message}")
    suspend fun directThread(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("message") message: String, @Query("cursor") cursor: String?, @Query("latest") latest: Boolean,
        @Query("details") details: Boolean = true): Response<SocialThreadPage>
    @GET("api/chat/groups/{room}/highlights")
    suspend fun highlights(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Query("cursor") cursor: String?, @Query("category") category: String?, @Query("q") query: String): Response<SocialThreadPage>
    @POST("api/chat/groups/{room}/highlights")
    suspend fun batchHighlights(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Body body: HighlightBatch): Response<HighlightReceipt>
    @PUT("api/chat/groups/{room}/highlights/{message}")
    suspend fun feature(@Header("Authorization") bearer: String, @Path("room") room: String, @Path("message") message: String): Response<NotebookWriteReceipt>
    @DELETE("api/chat/groups/{room}/highlights/{message}")
    suspend fun unfeature(@Header("Authorization") bearer: String, @Path("room") room: String, @Path("message") message: String): Response<NotebookWriteReceipt>
    @PATCH("api/chat/groups/{room}/highlights/{message}")
    suspend fun editHighlight(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Path("message") message: String, @Body edit: SocialHighlightEdit): Response<SocialHighlight>
    @POST("api/chat/groups/{room}/thread-metadata")
    suspend fun threadMeta(@Header("Authorization") bearer: String, @Path("room") room: String,
        @Body body: SocialThreadMetaRequest): Response<SocialThreadMetaPage>

    @GET("api/chat/notebook/{scope}/{room}/marks")
    suspend fun marks(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Query("before") before: String?, @Query("focus") focus: String?, @Query("limit") limit: Int = 50): Response<NotebookMarks>
    @PUT("api/chat/notebook/{scope}/{room}/marks/{message}")
    suspend fun mark(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Path("message") message: String, @Body data: NotebookMarkWrite): Response<NotebookWriteReceipt>
    @PUT("api/chat/notebook/{scope}/{room}/marks/{message}/seen")
    suspend fun seen(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Path("message") message: String): Response<NotebookWriteReceipt>
    @GET("api/chat/notebook/{scope}/{room}/draft")
    suspend fun draft(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String): Response<NotebookDraft>
    @PUT("api/chat/notebook/{scope}/{room}/draft")
    suspend fun sync(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Body draft: NotebookDraft): Response<NotebookWriteReceipt>
    @GET("api/chat/notebook/{scope}/{room}/collections")
    suspend fun collections(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String): Response<List<NotebookCollection>>
    @GET("api/chat/notebook/{scope}/{room}/collections/{collection}")
    suspend fun collection(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Path("collection") collection: String): Response<NotebookCollectionDetail>
    @POST("api/chat/notebook/{scope}/{room}/collections")
    suspend fun createCollection(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Body data: NotebookCollectionWrite): Response<NotebookWriteReceipt>
    @DELETE("api/chat/notebook/{scope}/{room}/collections/{collection}")
    suspend fun deleteCollection(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Path("collection") collection: String): Response<NotebookWriteReceipt>
    @GET("api/chat/notebook/{scope}/{room}/events")
    suspend fun events(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String): Response<List<NotebookEvent>>
    @POST("api/chat/notebook/{scope}/{room}/events")
    suspend fun createEvent(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Body data: NotebookEventWrite): Response<NotebookWriteReceipt>
    @PUT("api/chat/notebook/{scope}/{room}/events/{event}")
    suspend fun signup(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Path("event") event: String, @Query("joined") joined: Boolean): Response<NotebookWriteReceipt>
    @DELETE("api/chat/notebook/{scope}/{room}/events/{event}")
    suspend fun deleteEvent(@Header("Authorization") bearer: String, @Path("scope") scope: String, @Path("room") room: String,
        @Path("event") event: String): Response<NotebookWriteReceipt>
    @POST("api/chat/notebook/reminders/claim")
    suspend fun claimReminders(@Header("Authorization") bearer: String): Response<NotebookClaim>
}
