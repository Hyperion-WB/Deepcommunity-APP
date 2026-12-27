package top.deepcommunity.app.ui.auth

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import top.deepcommunity.app.data.model.LoginResponse

internal interface RegistrationApi {
    @GET("api/auth/email/enabled")
    @Headers("Cache-Control: no-store")
    suspend fun emailConfig(): Response<RegistrationEmailConfig>

    @POST("api/auth/register/captcha")
    @Headers("Cache-Control: no-store")
    suspend fun challenge(): Response<RegistrationChallengeResponse>

    @POST("api/auth/email/code")
    @Headers("Cache-Control: no-store")
    suspend fun sendCode(@Body request: RegistrationEmailRequest): Response<RegistrationEmailResponse>

    @POST("api/auth/password/forgot")
    @Headers("Cache-Control: no-store")
    suspend fun forgot(@Body request: Map<String, String>): Response<RegistrationEmailResponse>

    @POST("api/auth/password/reset")
    @Headers("Cache-Control: no-store")
    suspend fun reset(@Body request: Map<String, String>): Response<top.deepcommunity.app.data.model.MessageResponse>

    @POST("api/auth/register")
    @Headers("Cache-Control: no-store")
    suspend fun register(@Body request: RegistrationRequest): Response<LoginResponse>
}

internal class RegistrationFailure(
    val detail: String,
    val code: Int = 0,
    val proofExpired: Boolean = false,
    val retrySeconds: Int = 0
) : Exception(detail)

@Singleton
class RegistrationRepository @Inject constructor(retrofit: Retrofit, client: OkHttpClient) {
    // Registration is explicitly public. No old native access token/cookies, auth
    // retries or redirects can travel with the challenge, email or password.
    // After successful creation the ordinary login flow installs the verified session.
    private val api = retrofit.newBuilder().client(
        client.newBuilder().apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE)
            .followRedirects(false).followSslRedirects(false)
            .cookieJar(CookieJar.NO_COOKIES)
            .retryOnConnectionFailure(false)
            .build()
    ).build().create(RegistrationApi::class.java)

    internal suspend fun forgot(email: String) = checked { api.forgot(mapOf("email" to email)) }
    internal suspend fun reset(email: String, code: String, password: String) = checked {
        api.reset(mapOf("email" to email, "code" to code, "new_password" to password))
    }

    internal suspend fun emailConfig(): RegistrationEmailConfig = checked { api.emailConfig() }
    internal suspend fun challenge(): RegistrationChallengeResponse = checked { api.challenge() }
    internal suspend fun sendCode(request: RegistrationEmailRequest): RegistrationEmailResponse = checked { api.sendCode(request) }
    internal suspend fun register(request: RegistrationRequest): LoginResponse = checked { api.register(request) }

    private suspend fun <T> checked(call: suspend () -> Response<T>): T {
        try {
            val response = call()
            if (response.isSuccessful) {
                return response.body() ?: throw RegistrationFailure("服务器响应不完整，请稍后重试")
            }
            val fallback = when (response.code()) {
                429 -> "请求过于频繁，请稍后重试"
                503 -> "验证服务暂不可用，请稍后重试"
                404, 405 -> "此网站版本暂不支持该操作，请使用网页版"
                else -> "操作失败（${response.code()}）"
            }
            // FastAPI can return either a string or a validation-error array.
            // Never echo validation input, credentials, headers or raw error text.
            val detail = runCatching {
                val raw = response.errorBody()?.use { body ->
                    val source = body.source()
                    if (source.request(8193L)) null else source.readUtf8()
                }
                val parsed = raw?.let { Json.parseToJsonElement(it) } as? JsonObject
                when (val value = parsed?.get("detail")) {
                    is JsonPrimitive -> value.takeIf { it.isString }?.content
                    is JsonArray -> value.mapNotNull { (it as? JsonObject)?.get("msg") as? JsonPrimitive }
                        .filter { it.isString }.take(2).joinToString("；") { it.content }
                    else -> null
                }
            }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }?.take(200) ?: fallback
            throw RegistrationFailure(
                detail = if (response.headers()["X-Captcha-Required"] == "1")
                    "需要网站人机验证，请在社区网站选择登录 → 找回密码。" else detail,
                code = response.code(),
                proofExpired = response.headers()["X-Registration-Proof-Expired"] == "1",
                retrySeconds = registrationRetrySeconds(response.headers()["Retry-After"], detail)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: RegistrationFailure) {
            throw e
        } catch (_: Exception) {
            throw RegistrationFailure("网络异常或服务器响应未确认，请检查网络后重试")
        }
    }
}
