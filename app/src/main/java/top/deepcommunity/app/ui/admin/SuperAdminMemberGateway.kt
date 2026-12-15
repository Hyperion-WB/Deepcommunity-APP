package top.deepcommunity.app.ui.admin

import kotlinx.coroutines.CancellationException
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

internal interface SuperAdminMemberApi {
    @GET("api/auth/me")
    suspend fun me(@Header("Authorization") authorization: String): Response<AdminMemberIdentity>

    @GET("api/admin/users")
    suspend fun find(
        @Header("Authorization") authorization: String,
        @Query("search") search: String,
        @Query("role") role: String? = null,
        @Query("status") status: String? = null,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<List<AdminMember>>

    @PUT("api/admin/users/{user_id}/status")
    suspend fun update(
        @Header("Authorization") authorization: String,
        @Path("user_id") id: String,
        @Body body: AdminMemberStatusChange,
    ): Response<AdminMemberStatusReceipt>
}

internal fun pinnedAdminMemberApi(retrofit: Retrofit, http: OkHttpClient): SuperAdminMemberApi =
    retrofit.newBuilder().client(http.newBuilder().apply {
        // Never let a login refresh, redirected host, or reconnect replay a
        // confirmed write as another session. Also remove HTTP URL logging.
        interceptors().clear()
        networkInterceptors().clear()
    }.authenticator(Authenticator.NONE)
        .proxyAuthenticator(Authenticator.NONE)
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .build()).build().create(SuperAdminMemberApi::class.java)

// Not a data class: no accidental printed bearer.
internal class AdminMemberSession(val owner: String, val generation: Long, val authorization: String)

internal enum class AdminMemberFailure {
    SessionChanged, Forbidden, InitialPassword, InvalidSearch, TargetChanged, Throttled, Unavailable, NotConfirmed,
}

internal sealed interface AdminMemberResult<out T> {
    data class Ok<T>(val data: T) : AdminMemberResult<T>
    data class Failed(val failure: AdminMemberFailure) : AdminMemberResult<Nothing>
}

internal data class AdminMemberPage(val rows: List<AdminMember>, val nextOffset: Int?)

internal class SuperAdminMemberGateway(
    private val api: SuperAdminMemberApi,
    private val isCurrent: (AdminMemberSession) -> Boolean,
) {
    suspend fun verify(session: AdminMemberSession): AdminMemberResult<AdminMemberIdentity> =
        call(session) {
            val reply = api.me(session.authorization)
            val identity = reply.body()
            when {
                !isCurrent(session) -> failed(AdminMemberFailure.SessionChanged)
                !reply.isSuccessful || identity == null -> failed(reply.failure())
                identity.id != session.owner -> failed(AdminMemberFailure.SessionChanged)
                identity.role != "super_admin" -> failed(AdminMemberFailure.Forbidden)
                identity.mustChangePassword -> failed(AdminMemberFailure.InitialPassword)
                else -> AdminMemberResult.Ok(identity)
            }
        }

    suspend fun search(
        session: AdminMemberSession, input: String, status: String?, offset: Int,
    ): AdminMemberResult<AdminMemberPage> {
        val query = adminMemberKeyword(input) ?: return failed(AdminMemberFailure.InvalidSearch)
        if (status != null && status !in setOf("active", "probation", "banned")) return failed(AdminMemberFailure.InvalidSearch)
        return when (val verified = verify(session)) {
            is AdminMemberResult.Failed -> verified
            is AdminMemberResult.Ok -> call(session) {
                val start = offset.coerceAtLeast(0)
                val reply = api.find(session.authorization, query, status = status,
                    limit = MemberAdminPageSize + 1, offset = start)
                val found = reply.body()
                if (!reply.isSuccessful || found == null) return@call failed(reply.failure())
                // Server search also matches legacy email. Only show results
                // matching the requested public username/nickname, never mail.
                val rows = found.take(MemberAdminPageSize).filter { it.isDisplayMatch(query) }.distinctBy { it.id }
                val next = if (found.size > MemberAdminPageSize && start <= Int.MAX_VALUE - MemberAdminPageSize) {
                    start + MemberAdminPageSize
                } else null
                AdminMemberResult.Ok(AdminMemberPage(rows, next))
            }
        }
    }

    suspend fun moderate(
        session: AdminMemberSession,
        member: AdminMember,
        action: AdminMemberAction,
        confirmation: String,
    ): AdminMemberResult<AdminMember> {
        if (!canConfirmMemberAction(session.owner, member, action, confirmation)) return failed(AdminMemberFailure.TargetChanged)
        val verified = verify(session)
        if (verified is AdminMemberResult.Failed) return verified
        val latest = call(session) {
            val read = api.find(session.authorization, member.username, role = "user", limit = 50, offset = 0)
            val fresh = read.body()
            if (!read.isSuccessful || fresh == null) return@call failed(read.failure())
            val target = fresh.firstOrNull { it.id == member.id }
            if (target == null || !sameMemberActionTarget(member, target) ||
                !canConfirmMemberAction(session.owner, target, action, confirmation)) failed(AdminMemberFailure.TargetChanged)
            else AdminMemberResult.Ok(target)
        }
        if (latest is AdminMemberResult.Failed) return latest
        return call(session, AdminMemberFailure.NotConfirmed) {
            val response = api.update(session.authorization, member.id, AdminMemberStatusChange(action.wireStatus))
            val status = response.body()?.status
            if (response.code() == 404 || response.code() == 409) response.errorBody()?.close()
            when {
                response.isSuccessful && status == action.wireStatus -> AdminMemberResult.Ok(member.copy(status = status))
                response.code() == 404 || response.code() == 409 -> failed(AdminMemberFailure.TargetChanged)
                else -> failed(response.failure(AdminMemberFailure.NotConfirmed))
            }
        }
    }

    private suspend fun <T> call(
        session: AdminMemberSession,
        fallback: AdminMemberFailure = AdminMemberFailure.Unavailable,
        block: suspend () -> AdminMemberResult<T>,
    ): AdminMemberResult<T> {
        if (!isCurrent(session)) return failed(AdminMemberFailure.SessionChanged)
        return try {
            val result = block()
            if (isCurrent(session)) result else failed(AdminMemberFailure.SessionChanged)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed(if (isCurrent(session)) fallback else AdminMemberFailure.SessionChanged)
        }
    }

    private fun Response<*>.failure(fallback: AdminMemberFailure = AdminMemberFailure.Unavailable): AdminMemberFailure {
        errorBody()?.close()
        return when (code()) {
            401 -> AdminMemberFailure.SessionChanged
            403 -> AdminMemberFailure.Forbidden
            429 -> AdminMemberFailure.Throttled
            else -> fallback
        }
    }

    private fun failed(reason: AdminMemberFailure) = AdminMemberResult.Failed(reason)
}
