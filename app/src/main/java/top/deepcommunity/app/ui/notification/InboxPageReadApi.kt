package top.deepcommunity.app.ui.notification

import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.PUT
import retrofit2.http.Path
import top.deepcommunity.app.data.model.ReadNotificationGroup

@kotlinx.serialization.Serializable
internal data class ArtistNoticeTarget(
    @kotlinx.serialization.SerialName("room_id") val roomId: String,
    @kotlinx.serialization.SerialName("message_id") val messageId: String
)
internal interface InboxPageReadApi {
    @retrofit2.http.GET("api/users/me/notifications/{id}/artist-target")
    suspend fun artistTarget(@Header("Authorization") authorization: String, @Path("id") id: String): Response<ArtistNoticeTarget>

    @PUT("api/users/me/notifications/read-group")
    suspend fun readGroup(
        @Header("Authorization") authorization: String,
        @Body group: ReadNotificationGroup
    ): Response<ResponseBody>

    @PUT("api/users/me/notifications/{id}/read")
    suspend fun readSingle(
        @Header("Authorization") authorization: String,
        @Path("id") id: String
    ): Response<ResponseBody>
}

/** Pin bulk write credentials. A refresh, redirect or rapid logout/login
 * must not replay a user's confirmation under the next account. */
internal fun pinnedInboxPageReadApi(retrofit: Retrofit, http: OkHttpClient): InboxPageReadApi =
    retrofit.newBuilder().client(http.newBuilder().apply {
        interceptors().clear()
        networkInterceptors().clear()
    }.authenticator(Authenticator.NONE).proxyAuthenticator(Authenticator.NONE)
        .cookieJar(CookieJar.NO_COOKIES).retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).build())
        .build().create(InboxPageReadApi::class.java)
