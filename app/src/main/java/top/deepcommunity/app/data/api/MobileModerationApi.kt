package top.deepcommunity.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

internal interface MobileModerationApi {
    @GET("api/admin/announcements")
    suspend fun announcements(): Response<List<MobileAnnouncement>>

    @POST("api/admin/announcements")
    suspend fun publish(@Body payload: MobileAnnouncementWrite): Response<MobileAnnouncement>

    @PATCH("api/admin/announcements/{id}/toggle")
    suspend fun toggle(@Path("id") id: Long): Response<AnnouncementToggle>

    @GET("api/admin/users")
    suspend fun recoveryAccounts(
        @Query("status") status: String,
        @Query("search") search: String?,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<List<RecoverableAccount>>

    @GET("api/admin/users/{id}/restore-preview")
    suspend fun previewRestore(@Path("id") id: String): Response<RestoreCounts>

    @POST("api/admin/users/{id}/restore")
    suspend fun restore(@Path("id") id: String): Response<RestoreResult>

    @GET("api/admin/operation-log")
    suspend fun operations(
        @Query("action") action: String?,
        @Query("operator") operator: String?,
        @Query("day_from") from: String?,
        @Query("day_until") until: String?,
        @Query("before_id") beforeId: Long?,
        @Query("size") size: Int,
    ): Response<MobileOpsPage>
}

@Serializable internal data class MobileAnnouncement(
    val id: Long,
    val title: String = "",
    val content: String,
    val level: String,
    @SerialName("is_active") val active: Boolean,
    @SerialName("created_at") val at: String? = null,
)
@Serializable internal data class MobileAnnouncementWrite(
    val title: String,
    val content: String,
    val level: String,
    @SerialName("is_active") val active: Boolean,
)
@Serializable internal data class AnnouncementToggle(@SerialName("is_active") val active: Boolean)
@Serializable internal data class RecoverableAccount(
    val id: String,
    val username: String,
    val nickname: String? = null,
    val status: String,
    @SerialName("purge_after") val purgeAfter: String? = null,
)
@Serializable internal data class RestoreCounts(val published: Int, val scheduled: Int, val draft: Int)
@Serializable internal data class RestoreResult(val success: Boolean, val counts: RestoreCounts)
@Serializable internal data class MobileOpsItem(
    val id: String,
    val operator: String?,
    val action: String,
    @SerialName("created_at") val at: String,
)
@Serializable internal data class MobileOpsPage(
    val items: List<MobileOpsItem>,
    @SerialName("has_more") val hasMore: Boolean,
    val labels: Map<String, String>,
)
