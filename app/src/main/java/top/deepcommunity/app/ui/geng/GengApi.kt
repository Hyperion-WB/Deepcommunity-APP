package top.deepcommunity.app.ui.geng

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.JsonObject
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.*

interface GengApi {
    @GET("api/geng-brawl/save") suspend fun save(@Header("Authorization") bearer: String): Response<GengSnapshot>
    @POST("api/geng-brawl/action") suspend fun action(@Header("Authorization") bearer: String, @Body body: RequestBody,
        @Query("presentation") presentation: String? = null): Response<GengSnapshot>
    @POST("api/geng-brawl/reconcile") suspend fun reconcile(@Header("Authorization") bearer: String, @Body body: RequestBody): Response<GengSnapshot>
    @GET("api/geng-brawl/replay") suspend fun replay(@Header("Authorization") bearer: String, @Query("revision") revision: Int): Response<GengReplay>
    @GET("api/geng-brawl/mail") suspend fun mail(@Header("Authorization") bearer: String): Response<GengMail>
    @GET("api/geng-brawl/mail/{id}") suspend fun oneMail(@Header("Authorization") bearer: String, @Path("id") id: String): Response<GengMailItem>
    @GET("api/geng-brawl/raid") suspend fun raid(@Header("Authorization") bearer: String): Response<GengRaid>
    @GET("api/geng-brawl/leaderboard") suspend fun leaderboard(@Header("Authorization") bearer: String, @Query("mode") mode: String): Response<GengLeaderboard>
    @POST("api/geng-brawl/mail/{id}/claim") suspend fun claimMail(@Header("Authorization") bearer: String, @Path("id") id: String, @Body body: RequestBody): Response<GengSnapshot>
    @POST("api/geng-brawl/redeem") suspend fun redeem(@Header("Authorization") bearer: String, @Body body: RequestBody): Response<GengSnapshot>
    @POST("api/geng-brawl/leaderboard/visibility") suspend fun visibility(@Header("Authorization") bearer: String, @Body body: RequestBody): Response<GengSnapshot>
    @GET("api/geng-brawl/practice") suspend fun practice(@Header("Authorization") bearer: String, @Query("stage") stage: Int, @Query("meal") meal: String? = null): Response<JsonObject>
}

internal fun JsonObject.gengOneShotBody(): RequestBody {
    val body = toString().toRequestBody("application/json".toMediaType())
    return object : RequestBody() {
        override fun contentType() = body.contentType()
        override fun contentLength() = body.contentLength()
        override fun isOneShot() = true
        override fun writeTo(sink: BufferedSink) = body.writeTo(sink)
    }
}

@Module @InstallIn(SingletonComponent::class)
object GengNetworkModule {
    @Provides @Singleton
    fun provideGengApi(retrofit: Retrofit, client: OkHttpClient): GengApi {
        val pinned = client.newBuilder()
            .apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE)
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .callTimeout(18, TimeUnit.SECONDS)
            .build()
        return retrofit.newBuilder().client(pinned).build().create(GengApi::class.java)
    }
}
