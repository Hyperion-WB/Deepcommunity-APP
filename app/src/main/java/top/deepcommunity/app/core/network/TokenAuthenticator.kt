package top.deepcommunity.app.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import top.deepcommunity.app.core.common.Constants
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class TokenAuthenticator @Inject constructor(
    private val tokenManager: TokenManager,
    private val cookieJar: PersistentCookieJar,
    private val okHttpClientProvider: Provider<OkHttpClient>
) : Authenticator {

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        val originalRequest = response.request
        if (!originalRequest.url.isCommunityOrigin()) return null
        val path = originalRequest.url.encodedPath
        if (path == "/api/auth/login" || path == "/api/auth/refresh") return null
        val stamp = tokenManager.requestSession() ?: return null
        val alreadyRetried = generateSequence(response.priorResponse) { it.priorResponse }.any { it.code == 401 }
        when (retry401(originalRequest.tag(RequestEpoch::class.java), originalRequest.header("Authorization"), stamp, alreadyRetried)) {
            Retry401.STOP -> return null
            Retry401.USE_ROTATED_TOKEN -> return originalRequest.newBuilder()
                .header("Authorization", "Bearer ${stamp.token}").build()
            Retry401.REFRESH -> Unit
        }

        val endpoint = (Constants.BASE_URL + "api/auth/refresh").toHttpUrl()
        var cookies = emptyList<Cookie>()
        if (!tokenManager.ifCurrent(stamp) { cookies = cookieJar.loadForRequest(endpoint) }) return null
        // A refresh reply belongs to the originating login, not whichever account is
        // current when a delayed response arrives. Defer cookie changes until then.
        val client = okHttpClientProvider.get().newBuilder().apply { interceptors().clear() }
            .authenticator(Authenticator.NONE).cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false).build()
        val request = Request.Builder().url(endpoint)
            .apply { if (cookies.isNotEmpty()) header("Cookie", cookies.joinToString("; ") { it.name + "=" + it.value }) }
            .post("{}".toRequestBody("application/json".toMediaTypeOrNull())).build()
        return try {
            client.newCall(request).execute().use { refreshed ->
                if (!refreshed.isSuccessful) {
                    // 429, 5xx, connection errors and malformed success bodies are not
                    // proof of revocation. Keep the session; no immediate retry loop.
                    if (refreshDefinitivelyDenied(refreshed.code)) tokenManager.ifCurrent(stamp) {
                        cookieJar.clearAllCookies()
                        tokenManager.clearAll()
                    }
                    return null
                }
                val body = refreshed.body?.string() ?: return null
                val token = Json.parseToJsonElement(body).jsonObject["access_token"]?.jsonPrimitive?.content
                    ?.takeIf { it.isNotBlank() && it != "null" } ?: return null
                if (!tokenManager.ifCurrent(stamp) {
                    val rotated = Cookie.parseAll(endpoint, refreshed.headers)
                    if (rotated.isNotEmpty()) cookieJar.saveFromResponse(endpoint, rotated)
                    tokenManager.setRefreshedToken(token)
                }) return null
                originalRequest.newBuilder().header("Authorization", "Bearer $token").build()
            }
        } catch (_: Exception) {
            null
        }
    }
}
