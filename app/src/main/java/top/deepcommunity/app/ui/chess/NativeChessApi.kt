package top.deepcommunity.app.ui.chess

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.JsonObject
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.*

internal interface NativeChessApi {
    @GET("api/minigames/chess/boards") suspend fun boards(@Header("Authorization") token: String): Response<JsonObject>
    @GET("api/battles/me") suspend fun mine(@Header("Authorization") token: String): Response<JsonObject>
    @GET("api/battles/search-users") suspend fun users(@Header("Authorization") token: String, @Query("q") q: String): Response<JsonObject>
    @POST("api/battles") suspend fun invite(@Header("Authorization") token: String, @Body body: JsonObject): Response<JsonObject>
    @GET("api/battles/matchmaking/{code}") suspend fun queue(@Header("Authorization") token: String, @Path("code") code: String): Response<JsonObject>
    @POST("api/battles/matchmaking/{code}") suspend fun join(@Header("Authorization") token: String, @Path("code") code: String): Response<JsonObject>
    @DELETE("api/battles/matchmaking/{code}") suspend fun leave(@Header("Authorization") token: String, @Path("code") code: String): Response<JsonObject>
    @GET("api/battles/{id}?include_moves=false") suspend fun match(@Header("Authorization") token: String, @Path("id") id: String): Response<JsonObject>
    @POST("api/battles/{id}/presence") suspend fun presence(@Header("Authorization") token: String, @Path("id") id: String): Response<JsonObject>
    @POST("api/battles/{id}/{verb}") suspend fun control(@Header("Authorization") token: String, @Path("id") id: String, @Path("verb") verb: String): Response<JsonObject>
    @POST("api/battles/{id}/move") suspend fun move(@Header("Authorization") token: String, @Path("id") id: String, @Body body: JsonObject): Response<JsonObject>
    @POST("api/battles/{id}/draw") suspend fun draw(@Header("Authorization") token: String, @Path("id") id: String, @Body body: JsonObject): Response<JsonObject>
}

@Module @InstallIn(SingletonComponent::class)
internal object NativeChessNetworkModule {
    @Provides @Singleton fun chessApi(retrofit: Retrofit, client: OkHttpClient): NativeChessApi {
        val pinned = client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE).cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build()
        return retrofit.newBuilder().client(pinned).build().create(NativeChessApi::class.java)
    }
}
