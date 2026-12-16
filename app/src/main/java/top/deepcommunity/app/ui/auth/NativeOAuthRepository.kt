package top.deepcommunity.app.ui.auth

import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Authenticator
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import top.deepcommunity.app.core.common.Constants
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.PersistentCookieJar
import top.deepcommunity.app.data.model.LoginResponse
import top.deepcommunity.app.data.model.UserDto
import top.deepcommunity.app.data.repository.AuthRepository

@Serializable internal class NativeOAuthProviders(val github: Boolean = false, val gitee: Boolean = false)
@Serializable internal class AppQrLoginAvailability(val enabled: Boolean = false)
@Serializable internal class NativeOAuthStart(val challenge: String, val client: String)
@Serializable internal class NativeOAuthStarted(@SerialName("flow_id") val flow: String, @SerialName("expires_in") val expirySeconds: Int)
@Serializable internal class NativeOAuthExchange(@SerialName("flow_id") val flow: String, val ticket: String, val verifier: String)

internal interface NativeOAuthApi {
    @GET("api/auth/mobile-oauth/providers")
    suspend fun providers(): Response<NativeOAuthProviders>

    @GET("api/auth/app-qr/enabled")
    suspend fun qrEnabled(): Response<AppQrLoginAvailability>

    @POST("api/auth/mobile-oauth/{provider}/start")
    suspend fun start(@Path("provider") provider: String, @Body body: NativeOAuthStart): Response<NativeOAuthStarted>

    @POST("api/auth/mobile-oauth/exchange")
    suspend fun exchange(@Body body: NativeOAuthExchange): Response<LoginResponse>

    @GET("api/auth/me")
    suspend fun profile(@Header("Authorization") bearer: String): Response<UserDto>
}

@Singleton
class NativeOAuthRepository @Inject constructor(
    retrofit: Retrofit, client: OkHttpClient,
    private val cookies: PersistentCookieJar,
    private val auth: AuthRepository
) {
    // Never use the browser cookie jar, follow a redirect, or attach an old
    // native session. The candidate access/refresh pair stays in memory until /me verifies it.
    private val publicApi = retrofit.newBuilder().client(
        client.newBuilder().apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE).followRedirects(false).followSslRedirects(false)
            .cookieJar(CookieJar.NO_COOKIES).build()
    ).build().create(NativeOAuthApi::class.java)

    internal suspend fun qrAvailable(): Boolean = safe { publicApi.qrEnabled().successful()?.enabled } == true

    internal suspend fun available(): Set<LoginProvider> {
        val features = safe { publicApi.providers().successful() } ?: return emptySet()
        return buildSet {
            if (features.github) add(LoginProvider.Github)
            if (features.gitee) add(LoginProvider.Gitee)
        }
    }

    internal suspend fun start(provider: LoginProvider, proof: OAuthProof, pkg: String): NativeOAuthStarted? =
        safe { publicApi.start(provider.wire, NativeOAuthStart(proof.challenge, pkg)).successful() }

    internal suspend fun exchange(pending: PendingOAuth, returned: OAuthBrowserReturn): Resource<UserDto> {
        if (auth.isLoggedIn.value) return Resource.Error("当前已有登录会话")
        val response = safe { publicApi.exchange(
            NativeOAuthExchange(pending.flow, returned.ticket, pending.proof.verifier)
        ).successful() } ?: return Resource.Error("授权未兑换成功，请重新发起")
        return completeLogin(response)
    }

    internal suspend fun completeLogin(response: LoginResponse): Resource<UserDto> {
        val token = response.accessToken
        if (auth.isLoggedIn.value || token.isBlank() || !response.tokenType.equals("bearer", ignoreCase = true))
            return Resource.Error("当前无法接收此登录会话")
        val refresh = response.refreshToken?.takeIf { it.isNotBlank() } ?: return Resource.Error("未收到可用的刷新凭据，请重新发起")
        val expires = safe { tokenExpiryMillis(refresh) } ?: return Resource.Error("刷新凭据格式无效，请重新发起")
        val user = safe { publicApi.profile("Bearer $token").successful() }
            ?: return Resource.Error("未能验证登录身份，请重新发起")
        if (auth.isLoggedIn.value) return Resource.Error("当前登录会话已变化")
        // Expiry decides only how long to retain the cookie, not identity. /me
        // above verified the access token directly with the community server.
        val origin = Constants.BASE_URL.toHttpUrl()
        val cookie = safe {
            Cookie.Builder().name("refresh_token").value(refresh).hostOnlyDomain(origin.host)
                .path("/api/auth").secure().httpOnly().expiresAt(expires).build()
        } ?: return Resource.Error("登录会话格式无效，请重新发起")
        cookies.saveFromResponse(origin, listOf(cookie))
        return if (auth.installExternalSession(token, user)) Resource.Success(user)
            else Resource.Error("当前登录会话已变化")
    }

    private fun tokenExpiryMillis(refresh: String): Long? {
        if (refresh.length > 8192) return null
        val parts = refresh.split('.')
        if (parts.size != 3) return null
        val payload = Base64.getUrlDecoder().decode(parts[1]).toString(Charsets.UTF_8)
        val exp = Json.parseToJsonElement(payload).jsonObject["exp"]?.jsonPrimitive?.longOrNull ?: return null
        val expires = Math.multiplyExact(exp, 1_000L)
        return expires.takeIf { it > System.currentTimeMillis() }
    }

    private fun <T> Response<T>.successful(): T? {
        if (isSuccessful) return body()
        errorBody()?.close()
        return null
    }

    private inline fun <T> safe(action: () -> T): T? = try { action() }
    catch (e: CancellationException) { throw e }
    catch (_: Exception) { null }
}
