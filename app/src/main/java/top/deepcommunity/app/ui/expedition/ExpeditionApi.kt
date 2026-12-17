package top.deepcommunity.app.ui.expedition

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import top.deepcommunity.app.data.model.GroupRoomDto
import javax.inject.Singleton

interface ExpeditionApi {
    @GET("api/farm-expedition/state")
    suspend fun state(@Header("Authorization") bearer: String): Response<ExpeditionProfile>
    @POST("api/farm-expedition/draw")
    suspend fun draw(@Header("Authorization") bearer: String, @Body request: ExpeditionDrawRequest): Response<ExpeditionProfile>
    @POST("api/farm-expedition/redeem")
    suspend fun redeem(@Header("Authorization") bearer: String, @Body request: ExpeditionRedeemRequest): Response<ExpeditionProfile>
    @POST("api/farm-expedition/claim")
    suspend fun claim(@Header("Authorization") bearer: String, @Body request: ExpeditionClaimRequest): Response<ExpeditionProfile>
    @POST("api/farm-expedition/start")
    suspend fun start(@Header("Authorization") bearer: String, @Body request: ExpeditionStartRequest): Response<ExpeditionProfile>
    @POST("api/farm-expedition/move")
    suspend fun move(@Header("Authorization") bearer: String, @Body request: ExpeditionMoveRequest): Response<ExpeditionProfile>
    @GET("api/farm-expedition/leaderboard")
    suspend fun leaderboard(@Header("Authorization") bearer: String, @Query("group_id") groupId: String?): Response<ExpeditionLeaderboard>
    @GET("api/farm-expedition/replay/{replayId}")
    suspend fun replay(@Header("Authorization") bearer: String, @Path("replayId") replayId: String,
        @Query("group_id") groupId: String?): Response<ExpeditionReplay>
    @GET("api/chat/groups")
    suspend fun groups(@Header("Authorization") bearer: String): Response<List<GroupRoomDto>>
}

@Module
@InstallIn(SingletonComponent::class)
object ExpeditionNetworkModule {
    @Provides @Singleton
    fun provideExpeditionApi(retrofit: Retrofit, client: OkHttpClient): ExpeditionApi {
        // Like the queued-chat transport: a mutation must never switch to the
        // current user's bearer after a logout/login or follow a redirect.
        val signed = client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE)
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false)
            .build()
        return retrofit.newBuilder().client(signed).build().create(ExpeditionApi::class.java)
    }
}
