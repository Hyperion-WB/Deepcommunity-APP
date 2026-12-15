package top.deepcommunity.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

@Serializable
internal class WebsiteQrScanRequest(@SerialName("scan_token") val scanToken: String)

@Serializable
internal class WebsiteQrScanResponse(@SerialName("session_id") val sessionId: String)

@Serializable
internal class WebsiteQrSessionRequest(@SerialName("session_id") val sessionId: String)

@Serializable
internal class WebsiteQrScanInfo(
    @SerialName("session_id") val sessionId: String,
    val username: String,
    val nickname: String
)

@Serializable
internal class WebsiteQrConfirmResponse(val status: String)

internal interface WebsiteQrApi {
    @POST("api/auth/qr/scan")
    suspend fun scan(
        @Header("Authorization") bearer: String,
        @Body payload: WebsiteQrScanRequest
    ): Response<WebsiteQrScanResponse>

    @GET("api/auth/qr/scan-info")
    suspend fun review(
        @Header("Authorization") bearer: String,
        @Query("session_id") sessionId: String
    ): Response<WebsiteQrScanInfo>

    @POST("api/auth/qr/confirm")
    suspend fun confirm(
        @Header("Authorization") bearer: String,
        @Body payload: WebsiteQrSessionRequest
    ): Response<WebsiteQrConfirmResponse>
}
