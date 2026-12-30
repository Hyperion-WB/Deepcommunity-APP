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
        val originalRequest = chain.request().withSingleDispatchEditorBody()
        if (!originalRequest.url.isCommunityOrigin()) {
            return chain.proceed(originalRequest.newBuilder().removeHeader("Authorization").build())
        }
        val path = originalRequest.url.encodedPath

        // 如果是登录或公开验证码接口，不需要 Authorization 头
        if (path.contains("/api/auth/login") || path.contains("/api/auth/email/code")) {
            return chain.proceed(originalRequest)
        }

        val session = tokenManager.requestSession()
        originalRequest.tag(top.deepcommunity.app.core.media.ArtworkEpoch::class.java)?.let {
            if (tokenManager.artworkSession() != it.session || session?.generation != it.session.generation)
                throw java.io.IOException("图片所属登录会话已变化")
        }
        originalRequest.tag(EditorSession::class.java)?.let {
            if (session == null || session.generation != it.generation)
                throw java.io.IOException("编辑器登录状态已变化，未发送请求")
        }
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
