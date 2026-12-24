package top.deepcommunity.app.ui.auth

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

internal enum class RegistrationBusy { Loading, Challenge, Sending, Submitting }

internal data class RegistrationUiState(
    val started: Boolean = false,
    val emailConfig: RegistrationEmailConfig? = null,
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirmation: String = "",
    val inviteCode: String = "",
    val answer: String = "",
    val emailCode: String = "",
    val image: Bitmap? = null,
    val challengeSeconds: Int = 0,
    val proofSeconds: Int = 0,
    val cooldownSeconds: Int = 0,
    val agreed: Boolean = false,
    val busy: RegistrationBusy? = null,
    val notice: String? = null,
    val error: String? = null,
    val accountCreated: Boolean = false
) {
    val mutable: Boolean get() = busy == null && !accountCreated
    val hasProof: Boolean get() = proofSeconds > 0
}

@HiltViewModel
class RegistrationViewModel @Inject constructor(
    private val repository: RegistrationRepository
) : ViewModel() {
    private val _state = MutableStateFlow(RegistrationUiState())
    internal val state = _state.asStateFlow()
    private var request: Job? = null
    private var clock: Job? = null
    private var tokenGeneration = 0

    private var challengeId: String? = null
    private var challengeDeadline = 0L
    private var proof: String? = null
    private var proofEmail: String? = null
    private var proofDeadline = 0L
    private var resendDeadline = 0L

    private fun remaining(deadline: Long): Int =
        ((deadline - SystemClock.elapsedRealtime() + 999L).coerceAtLeast(0) / 1000L).toInt()

    internal fun open() {
        if (_state.value.started) return
        _state.value = RegistrationUiState(started = true)
        clock = viewModelScope.launch {
            while (true) {
                updateClock()
                delay(1000L)
            }
        }
        loadConfig()
    }

    internal fun close() {
        ++tokenGeneration
        request?.cancel()
        clock?.cancel()
        request = null
        clock = null
        challengeId = null
        proof = null
        proofEmail = null
        challengeDeadline = 0L
        proofDeadline = 0L
        resendDeadline = 0L
        // No password, code, challenge or proof persisted when the dialog closes.
        _state.value = RegistrationUiState()
    }

    private fun updateClock() {
        val challenge = remaining(challengeDeadline)
        val otp = remaining(proofDeadline)
        if (challenge == 0 && challengeId != null) clearChallenge()
        if (otp == 0 && proof != null) {
            clearProof()
            _state.update { it.copy(error = "邮箱验证已过期，请重新获取图形和邮箱验证码") }
        }
        _state.update {
            it.copy(challengeSeconds = challenge, proofSeconds = otp, cooldownSeconds = remaining(resendDeadline))
        }
    }

    private fun clearChallenge() {
        challengeId = null
        challengeDeadline = 0L
        _state.update { it.copy(answer = "", image = null, challengeSeconds = 0) }
    }

    private fun clearProof() {
        proof = null
        proofEmail = null
        proofDeadline = 0L
        _state.update { it.copy(emailCode = "", proofSeconds = 0) }
    }

    private fun error(message: String) {
        _state.update { it.copy(error = message) }
    }

    private fun launch(kind: RegistrationBusy, block: suspend (generation: Int) -> Unit) {
        if (!_state.value.started || !_state.value.mutable) return
        val generation = ++tokenGeneration
        _state.update { it.copy(busy = kind, error = null, notice = null) }
        request = viewModelScope.launch {
            try {
                block(generation)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RegistrationFailure) {
                if (generation == tokenGeneration) {
                    if (e.retrySeconds > 0) {
                        resendDeadline = SystemClock.elapsedRealtime() + e.retrySeconds * 1000L
                        updateClock()
                    }
                    error(e.detail)
                }
            } finally {
                if (generation == tokenGeneration) _state.update { it.copy(busy = null) }
            }
        }
    }

    internal fun loadConfig() = launch(RegistrationBusy.Loading) { generation ->
        val config = repository.emailConfig()
        if (generation == tokenGeneration) {
            _state.update { it.copy(emailConfig = config) }
            fetchChallenge(generation)
        }
    }

    private suspend fun fetchChallenge(generation: Int) {
        clearChallenge()
        val value = repository.challenge()
        if (generation != tokenGeneration) return
        // Accept only bounded first-party inline PNG data; never load another URL.
        val prefix = "data:image/png;base64,"
        if (!value.id.matches(registrationIdPattern) || value.expiresIn !in 1..600 ||
            !value.image.startsWith(prefix) || value.image.length !in (prefix.length + 1)..131072) {
            throw RegistrationFailure("图形验证码无效，请刷新重试")
        }
        val bitmap = runCatching {
            val bytes = Base64.decode(value.image.substring(prefix.length), Base64.NO_WRAP)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            require(bounds.outWidth in 1..1024 && bounds.outHeight in 1..512 && bounds.outMimeType == "image/png")
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull() ?: throw RegistrationFailure("图形验证码显示失败，请刷新")
        challengeId = value.id
        challengeDeadline = SystemClock.elapsedRealtime() + value.expiresIn * 1000L
        _state.update { it.copy(image = bitmap, answer = "", challengeSeconds = remaining(challengeDeadline)) }
    }

    internal fun refreshCaptcha() = launch(RegistrationBusy.Challenge) { generation ->
        fetchChallenge(generation)
    }

    internal fun prepareResend() {
        if (!_state.value.mutable || remaining(resendDeadline) != 0) return
        clearProof()
        refreshCaptcha()
    }

    internal fun username(value: String) = edit { it.copy(username = value.take(32)) }
    internal fun password(value: String) = edit { it.copy(password = value.take(64)) }
    internal fun confirmation(value: String) = edit { it.copy(confirmation = value.take(64)) }
    internal fun invite(value: String) = edit { it.copy(inviteCode = value.take(128)) }
    internal fun answer(value: String) = edit { it.copy(answer = value.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' }.take(5).uppercase(Locale.ROOT)) }
    internal fun code(value: String) = edit { it.copy(emailCode = value.filter { ch -> ch in '0'..'9' }.take(6)) }
    internal fun agreed(value: Boolean) = edit { it.copy(agreed = value) }

    internal fun email(value: String) {
        if (!_state.value.mutable) return
        val trimmed = value.take(254)
        if (proofEmail != null && proofEmail != registrationEmail(trimmed)) clearProof()
        edit { it.copy(email = trimmed) }
    }

    private fun edit(block: (RegistrationUiState) -> RegistrationUiState) {
        if (_state.value.mutable) _state.update { block(it).copy(error = null) }
    }

    internal fun sendCode() {
        val ui = _state.value
        if (!ui.mutable || ui.emailConfig?.configured != true || remaining(resendDeadline) > 0) return
        val email = registrationEmail(ui.email)
        if (!registrationEmailValid(email)) { error("请先填写有效邮箱"); return }
        val token = challengeId?.takeIf { remaining(challengeDeadline) > 0 }
            ?.let { registrationChallengeToken(it, ui.answer) }
        if (token == null) { error("请完成 5 位图形验证码"); return }
        launch(RegistrationBusy.Sending) { generation ->
            // The server may have consumed this challenge even on a failed response.
            clearChallenge()
            clearProof()
            try {
                val result = repository.sendCode(RegistrationEmailRequest(email, captchaToken = token))
                if (generation != tokenGeneration) return@launch
                if (!result.proof.matches(registrationProofPattern) || result.expiresIn !in 1..86400) {
                    throw RegistrationFailure("邮箱验证凭证缺失或失效，请重新获取")
                }
                proof = result.proof
                proofEmail = email
                proofDeadline = SystemClock.elapsedRealtime() + result.expiresIn * 1000L
                resendDeadline = SystemClock.elapsedRealtime() + result.cooldown.coerceIn(1, 3600) * 1000L
                _state.update { it.copy(notice = "邮箱验证码已发送，请查收邮件（含垃圾邮件箱）") }
                updateClock()
            } catch (e: RegistrationFailure) {
                // Re-enter through a fresh challenge, never resubmit credentials automatically.
                throw e
            }
        }
    }

    internal fun register() {
        val ui = _state.value
        val config = ui.emailConfig ?: return
        if (!ui.mutable) return
        if (!ui.agreed) { error("请阅读并同意社区公约与隐私政策"); return }
        registrationFieldError(ui.username, ui.email, ui.password, ui.confirmation)?.let { error(it); return }
        val email = registrationEmail(ui.email)
        val useOtp = config.required || ui.emailCode.isNotBlank() || proof != null
        val token = if (useOtp) {
            if (remaining(proofDeadline) > 0) registrationOtpToken(proof, proofEmail, email, ui.emailCode) else null
        } else {
            challengeId?.takeIf { remaining(challengeDeadline) > 0 }?.let { registrationChallengeToken(it, ui.answer) }
        }
        if (token == null) {
            error(if (useOtp) "请先完成图形验证并获取 6 位邮箱验证码" else "请完成 5 位图形验证码")
            return
        }
        val requestData = RegistrationRequest(
            username = ui.username.trim(), email = email, password = ui.password,
            inviteCode = ui.inviteCode.trim().takeIf { it.isNotEmpty() },
            emailCode = ui.emailCode.trim().takeIf { useOtp }, captchaToken = token
        )
        launch(RegistrationBusy.Submitting) { generation ->
            if (!useOtp) clearChallenge()
            try {
                repository.register(requestData)
                if (generation == tokenGeneration) {
                    clearChallenge()
                    clearProof()
                    _state.update { it.copy(accountCreated = true, notice = "账号已创建") }
                }
            } catch (e: RegistrationFailure) {
                if (generation != tokenGeneration) return@launch
                if (e.proofExpired || e.code == 0) clearProof()
                if (e.code == 0) throw RegistrationFailure("注册结果未确认，请先尝试登录，不要重复提交")
                throw e
            }
        }
    }

    /** Keep success consumable across a configuration change during the request. */
    internal fun consumeAccount(): Pair<String, String>? {
        val ui = _state.value
        if (!ui.accountCreated) return null
        val result = ui.username.trim() to ui.password
        close()
        return result
    }
}
