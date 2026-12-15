package top.deepcommunity.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

internal interface GroupBadgesApi {
    @GET("api/chat/groups/{roomId}/members/{userId}/special-badges")
    suspend fun memberBadges(@Path("roomId") roomId: String, @Path("userId") userId: String): Response<MemberBadgesDto>

    @POST("api/chat/groups/{roomId}/members/{userId}/special-badges")
    suspend fun grant(
        @Path("roomId") roomId: String, @Path("userId") userId: String, @Body body: GrantGroupBadge,
    ): Response<GrantBadgeReply>

    @DELETE("api/chat/groups/{roomId}/special-badges/{badgeId}")
    suspend fun revoke(@Path("roomId") roomId: String, @Path("badgeId") badgeId: String): Response<RevokeBadgeReply>

    @PUT("api/chat/groups/{roomId}/me/badge")
    suspend fun wear(@Path("roomId") roomId: String, @Body body: WearGroupBadge): Response<WearBadgeReply>
}

@Serializable
internal data class GroupBadgeDto(val id: String, val name: String, val worn: Boolean = false)

@Serializable
internal data class MemberBadgesDto(
    val items: List<GroupBadgeDto>,
    val wearing: String? = null,
    @SerialName("group_level") val groupLevel: Int,
    @SerialName("level_badge_name") val levelBadgeName: String,
)

@Serializable internal data class GrantGroupBadge(val name: String)
@Serializable internal data class WearGroupBadge(@SerialName("special_id") val specialId: String?)
@Serializable internal data class GrantBadgeReply(val ok: Boolean, val name: String, val created: Boolean)
@Serializable internal data class RevokeBadgeReply(val ok: Boolean)
@Serializable internal data class WearBadgeReply(
    val ok: Boolean,
    @SerialName("special_badge_name") val specialBadgeName: String?,
    @SerialName("badge_name") val badgeName: String,
)
