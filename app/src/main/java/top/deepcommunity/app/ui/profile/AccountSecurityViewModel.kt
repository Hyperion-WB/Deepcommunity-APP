package top.deepcommunity.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository

@Serializable
internal data class SecurityIdentity(
    val id: String,
    val username: String,
    val email: String? = null,
    val role: String? = null,
    @SerialName("register_channel") val channel: String? = null,
) {
    val externalAccount: Boolean get() = channel.equals("github", true) || channel.equals("gitee", true)
}
@Serializable private class ChangePasswordBody(
    @SerialName("old_password") val old: String,
    @SerialName("new_password") val new: String
)
@Serializable private class EmailCodeBody(val email: String, val purpose: String = "bind_email")
@Serializable private class BindEmailBody(val email: String, val code: String)
@Serializable private class DeactivateBody(
    val password: String? = null, @SerialName("confirm_username") val username: String? = null
)
@Serializable private class SecurityReceipt(
    val email: String? = null, @SerialName("cooldown_seconds") val cooldown: Int? = null
)
private interface AccountSecurityApi {
    @GET("api/auth/me") suspend fun me(@Header("Authorization") auth: String): Response<SecurityIdentity>
    @PUT("api/users/me/password") suspend fun password(@Header("Authorization") auth: String, @Body change: ChangePasswordBody): Response<SecurityReceipt>
    @POST("api/auth/email/code") suspend fun sendCode(@Header("Authorization") auth: String, @Body target: EmailCodeBody): Response<SecurityReceipt>
    @POST("api/users/me/email/bind") suspend fun bind(@Header("Authorization") auth: String, @Body change: BindEmailBody): Response<SecurityReceipt>
    @POST("api/users/me/deactivate") suspend fun deactivate(@Header("Authorization") auth: String, @Body confirm: DeactivateBody): Response<SecurityReceipt>
}

internal data class SecurityUi(
    val identity: SecurityIdentity? = null,
    val working: Boolean = false,
    val message: String? = null,
    val error: Boolean = false,
    val sentTo: String? = null,
    val cooldownUntil: Long = 0L,
    val signedOut: Boolean = false,
)

@HiltViewModel
class AccountSecurityViewModel @Inject constructor(
    retrofit: Retrofit,
    client: OkHttpClient,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
) : ViewModel() {
    // Explicit bearer and no retries through the global auth interceptor: a
    // password/email/destructive request must never switch to a new account.
    private val api = retrofit.newBuilder().client(client.newBuilder()
        .apply { interceptors().clear() }
        .authenticator(Authenticator.NONE).cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build())
        .build().create(AccountSecurityApi::class.java)
    private val _state = MutableStateFlow(SecurityUi())
    internal val state = _state.asStateFlow()
    internal val generation = tokens.chatSessionGeneration
    private class Session(val owner: String, val generation: Long, val bearer: String)

    private fun session(): Session? {
        val version = generation.value
        if (!tokens.isLoggedIn.value) return null
        val user = auth.getSavedUser()?.id ?: return null
        val bearer = tokens.getAccessToken()?.takeIf(String::isNotBlank) ?: return null
        if (generation.value != version || !tokens.isLoggedIn.value) return null
        return Session(user, version, "Bearer $bearer")
    }

    private fun current(session: Session) =
        generation.value == session.generation && tokens.isLoggedIn.value && auth.getSavedUser()?.id == session.owner

    private fun update(message: String, error: Boolean = false) {
        _state.value = _state.value.copy(message = message, error = error)
    }

    internal fun reload() {
        if (_state.value.working) return
        _state.value = SecurityUi()
        run(verifiedIdentity = false, fallback = "暂时无法读取账号信息") { session ->
            val r = api.me(session.bearer)
            if (!current(session)) return@run
            val identity = r.body()?.takeIf { r.isSuccessful && it.id == session.owner }
            if (identity == null) {
                r.errorBody()?.close()
                update("暂时无法读取账号信息，请重试", true)
            } else _state.value = _state.value.copy(identity = identity)
        }
    }

    internal fun changePassword(old: String, new: String, confirmation: String) {
        if (old.isEmpty() || !validNewPassword(new) || confirmation != new) {
            update("请填原密码。新密码须为 8–64 位可见英文字符，含字母和数字，两次一致。", true)
            return
        }
        run(fallback = "修改结果未确认，请检查账号状态后再重试") { s ->
            val r = api.password(s.bearer, ChangePasswordBody(old, new))
            if (!current(s)) return@run
            if (r.isSuccessful) completeSignOut("密码已更新，请用新密码登录")
            else fail(r, "未能修改密码，请核对原密码")
        }
    }

    internal fun sendEmailCode(emailInput: String) {
        val email = emailInput.trim()
        if (!validSecurityEmail(email)) { update("请输入有效邮箱", true); return }
        if (_state.value.cooldownUntil > android.os.SystemClock.elapsedRealtime()) return
        run(fallback = "未确认验证码是否发送，请稍后重试") { s ->
            val r = api.sendCode(s.bearer, EmailCodeBody(email))
            if (!current(s)) return@run
            if (r.isSuccessful) {
                val cooldown = (r.body()?.cooldown ?: 60).coerceIn(1, 600)
                _state.value = _state.value.copy(
                    sentTo = email, cooldownUntil = android.os.SystemClock.elapsedRealtime() + cooldown * 1000L
                )
                update("验证码已发到新邮箱")
            } else fail(r, "验证码未发送")
        }
    }

    internal fun bindEmail(emailInput: String, codeInput: String) {
        val email = emailInput.trim()
        val code = codeInput.trim()
        if (!mayBindSecurityEmail(email, code, _state.value.sentTo)) {
            update("请先向当前的新邮箱发验证码，再输入 6 位数字", true)
            return
        }
        run(fallback = "邮箱更新结果未确认，请重新打开账号安全核对") { s ->
            val r = api.bind(s.bearer, BindEmailBody(email, code))
            if (!current(s)) return@run
            if (r.isSuccessful) {
                _state.value = _state.value.copy(identity = _state.value.identity?.copy(email = r.body()?.email ?: email),
                    sentTo = null, cooldownUntil = 0)
                update("邮箱已更新")
            } else fail(r, "未能更新邮箱，请核对验证码")
        }
    }

    internal fun deactivate(confirm: String) {
        val identity = _state.value.identity ?: return
        if (!canSelfDeactivate(identity.role)) { update("管理账号不能自助注销，请联系超级管理员", true); return }
        if (!mayDeactivateSecurityAccount(confirm, identity.username, identity.externalAccount)) {
            update(if (identity.externalAccount) "输入的用户名不匹配" else "请输入原登录密码", true)
            return
        }
        run(fallback = "注销结果未确认，请先核对账号状态，不要重复提交") { s ->
            val body = if (identity.externalAccount) DeactivateBody(username = confirm.trim())
                else DeactivateBody(password = confirm)
            val r = api.deactivate(s.bearer, body)
            if (!current(s)) return@run
            if (r.isSuccessful) completeSignOut("账号已进入 10 天注销缓冲期")
            else fail(r, "账号未注销，请核对确认信息")
        }
    }

    private fun fail(response: Response<*>, fallback: String) {
        response.errorBody()?.close()
        update(when (response.code()) {
            401 -> "登录状态或凭据无效，请核对后重试"
            429 -> "操作太频繁，请稍后再试"
            403 -> "当前账号不能执行这项操作"
            else -> fallback
        }, true)
    }

    private suspend fun completeSignOut(message: String) {
        auth.logout().collect { }
        _state.value = SecurityUi(message = message, signedOut = true)
    }

    private fun run(verifiedIdentity: Boolean = true, fallback: String, block: suspend (Session) -> Unit) {
        if (_state.value.working) return
        val s = session()
        if (s == null || verifiedIdentity && _state.value.identity?.id != s.owner) {
            _state.value = SecurityUi(message = "登录状态变化，请重新登录", error = true)
            return
        }
        _state.value = _state.value.copy(working = true, message = null, error = false)
        viewModelScope.launch {
            try { block(s) }
            catch (c: CancellationException) { throw c }
            catch (_: Exception) { if (current(s)) update(fallback, true) }
            finally { _state.value = _state.value.copy(working = false) }
        }
    }
}
