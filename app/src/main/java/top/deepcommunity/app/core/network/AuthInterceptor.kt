package top.deepcommunity.app.core.network

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenManager: TokenManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        if (!originalRequest.url.isCommunityOrigin()) {
            return chain.proceed(originalRequest.newBuilder().removeHeader("Authorization").build())
        }
        val path = originalRequest.url.encodedPath

        // 如果是登录或公开验证码接口，不需要 Authorization 头
        if (path.contains("/api/auth/login") || path.contains("/api/auth/email/code")) {
            return chain.proceed(originalRequest)
        }

        val session = tokenManager.requestSession()
        return if (session != null) {
            val authenticatedRequest = originalRequest.newBuilder()
                .tag(RequestEpoch::class.java, RequestEpoch(session.generation))
                .header("Authorization", "Bearer ${session.token}")
                .build()
            chain.proceed(authenticatedRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }
}
