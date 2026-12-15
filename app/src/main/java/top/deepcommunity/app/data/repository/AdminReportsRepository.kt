package top.deepcommunity.app.data.repository

import kotlinx.coroutines.CancellationException
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import top.deepcommunity.app.core.common.Resource
import top.deepcommunity.app.core.network.AuthInterceptor
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.AdminReportsApi
import top.deepcommunity.app.data.model.AdminReportDto
import top.deepcommunity.app.data.model.REPORT_PAGE_SIZE
import top.deepcommunity.app.data.model.ReportDecisionPrompt
import top.deepcommunity.app.data.model.ReportPermission
import top.deepcommunity.app.data.model.ReportQueue
import top.deepcommunity.app.data.model.reportPermission
import javax.inject.Inject

class AdminReportsRepository @Inject constructor(
    retrofit: Retrofit,
    private val tokens: TokenManager,
    private val auth: AuthRepository
) {
    // Reasons are query parameters on the server. Suppress URL logging in
    // this client and bind each request to an explicit account bearer.
    private val client = (retrofit.callFactory() as OkHttpClient).newBuilder()
        .authenticator(Authenticator.NONE)
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .cache(null)
        .apply { interceptors().removeAll { it is HttpLoggingInterceptor || it is AuthInterceptor } }
        .build()
    private val api = retrofit.newBuilder().client(client).build().create(AdminReportsApi::class.java)
    internal val generation get() = tokens.chatSessionGeneration

    internal fun permission(account: String?, epoch: Long): ReportPermission {
        if (account == null || !tokens.isLoggedIn.value || generation.value != epoch) return ReportPermission.Denied
        val user = auth.getSavedUser()?.takeIf { it.id == account } ?: return ReportPermission.Denied
        return reportPermission(user.role)
    }

    internal suspend fun page(account: String?, epoch: Long, queue: ReportQueue, offset: Int) =
        request(account, epoch, "暂时无法载入举报列表") { bearer ->
            api.page(bearer, queue.wire, REPORT_PAGE_SIZE + 1, offset)
        }

    internal suspend fun detail(account: String?, epoch: Long, id: Long): Resource<AdminReportDto> =
        request(account, epoch, "暂时无法载入举报详情") { bearer -> api.detail(bearer, id) }

    internal suspend fun pending(account: String?, epoch: Long) =
        request(account, epoch, "暂时无法取得待处理数量") { bearer -> api.pendingCount(bearer) }

    internal suspend fun decide(account: String?, epoch: Long, prompt: ReportDecisionPrompt) =
        request(account, epoch, "暂未确认处置结果，请刷新详情核对", decision = true) { bearer ->
            api.decide(bearer, prompt.reportId, prompt.action.wire, prompt.reason)
        }

    private suspend fun <T> request(
        account: String?, epoch: Long, fallback: String, decision: Boolean = false, fetch: suspend (String) -> Response<T>
    ): Resource<T> {
        val before = permission(account, epoch)
        if (before == ReportPermission.Denied || (decision && before != ReportPermission.Decide)) {
            return Resource.Error("当前账号没有此管理权限", 403)
        }
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return Resource.Error("请重新登录", 401)
        if (permission(account, epoch) != before) return Resource.Error("账号或权限已变更，请重新进入", 403)
        return try {
            val result = fetch("Bearer $token")
            if (permission(account, epoch) == ReportPermission.Denied) {
                return Resource.Error("账号已切换，请重新进入", 403)
            }
            val body = result.body()
            if (result.isSuccessful && body != null) Resource.Success(body)
            else {
                result.errorBody()?.close()
                Resource.Error(when (result.code()) {
                    401 -> "登录已失效，请重新登录"
                    403 -> "当前账号没有此管理权限"
                    404 -> "该举报记录已不存在"
                    429 -> "操作过于频繁，请稍后重试"
                    else -> fallback
                }, result.code())
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Resource.Error(fallback) }
    }
}
