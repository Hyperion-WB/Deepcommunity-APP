package top.deepcommunity.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository

internal data class AdminMemberUi(
    val generation: Long = Long.MIN_VALUE,
    val identity: AdminMemberIdentity? = null,
    val loading: Boolean = true,
    val rows: List<AdminMember> = emptyList(),
    val query: String? = null,
    val status: String? = null,
    val nextOffset: Int? = null,
    val failedOffset: Int? = null,
    val failure: AdminMemberFailure? = null,
    val notice: String? = null,
    val mustRefresh: Boolean = false,
)

@HiltViewModel
class SuperAdminToolsViewModel @Inject constructor(
    retrofit: Retrofit,
    http: OkHttpClient,
    private val tokens: TokenManager,
    private val auth: AuthRepository,
) : ViewModel() {
    internal val generation = tokens.chatSessionGeneration
    private var work: Job? = null
    private var task = 0L
    private val gateway = SuperAdminMemberGateway(pinnedAdminMemberApi(retrofit, http), ::isCurrent)
    private val _state = MutableStateFlow(AdminMemberUi())
    internal val state = _state.asStateFlow()

    private fun isCurrent(session: AdminMemberSession): Boolean =
        tokens.isLoggedIn.value && generation.value == session.generation &&
            auth.getSavedUser()?.id == session.owner

    private fun session(): AdminMemberSession? {
        val stamp = generation.value
        if (!tokens.isLoggedIn.value) return null
        val owner = auth.getSavedUser()?.id ?: return null
        val token = tokens.getAccessToken()?.takeIf { it.isNotBlank() } ?: return null
        return AdminMemberSession(owner, stamp, "Bearer $token").takeIf(::isCurrent)
    }

    internal fun enter() {
        ++task
        work?.cancel()
        _state.value = AdminMemberUi(generation = generation.value)
        val session = session()
        if (session == null) { fail(AdminMemberFailure.SessionChanged); return }
        run(session) {
            when (val result = gateway.verify(session)) {
                is AdminMemberResult.Failed -> fail(result.failure)
                is AdminMemberResult.Ok -> _state.value = _state.value.copy(identity = result.data)
            }
        }
    }

    internal fun search(input: String, status: String?) {
        val previous = _state.value
        if (previous.loading || previous.identity == null) return
        val query = adminMemberKeyword(input)
        if (query == null) {
            _state.value = previous.copy(failure = AdminMemberFailure.InvalidSearch, notice = null)
            return
        }
        _state.value = previous.copy(rows = emptyList(), query = query, status = status, nextOffset = null,
            failedOffset = null, notice = null, mustRefresh = false)
        load(query, status, 0)
    }

    internal fun loadMore() {
        val current = _state.value
        val query = current.query ?: return
        val offset = current.failedOffset ?: current.nextOffset ?: return
        if (!current.loading && current.identity != null) load(query, current.status, offset)
    }

    internal fun refresh() {
        val current = _state.value
        val query = current.query ?: return
        if (!current.loading && current.identity != null) load(query, current.status, 0)
    }

    private fun load(query: String, filter: String?, offset: Int) {
        val session = verifiedSession() ?: return
        run(session) {
            when (val result = gateway.search(session, query, filter, offset)) {
                is AdminMemberResult.Failed -> {
                    fail(result.failure)
                    if (_state.value.identity != null) _state.value = _state.value.copy(failedOffset = offset)
                }
                is AdminMemberResult.Ok -> _state.value = _state.value.let { current ->
                    val rows = if (offset == 0) result.data.rows else (current.rows + result.data.rows).distinctBy { it.id }
                    current.copy(rows = rows, nextOffset = result.data.nextOffset, failedOffset = null, mustRefresh = false)
                }
            }
        }
    }

    internal fun moderate(previous: AdminMember, action: AdminMemberAction, confirmation: String) {
        val current = _state.value
        if (current.loading || current.mustRefresh || current.rows.none { sameMemberActionTarget(previous, it) }) return
        val session = verifiedSession() ?: return
        if (!canConfirmMemberAction(session.owner, previous, action, confirmation)) return
        run(session) {
            when (val result = gateway.moderate(session, previous, action, confirmation)) {
                is AdminMemberResult.Failed -> {
                    fail(result.failure)
                    if (_state.value.identity != null) _state.value = _state.value.copy(mustRefresh = true)
                }
                is AdminMemberResult.Ok -> _state.value = _state.value.let { state ->
                    state.copy(rows = state.rows.map { if (it.id == previous.id) result.data else it },
                        notice = "@${previous.username} · ${adminMemberStatusLabel(result.data.status)}")
                }
            }
        }
    }

    private fun verifiedSession(): AdminMemberSession? {
        val session = session()
        val current = _state.value
        if (session == null || current.identity?.id != session.owner || current.generation != session.generation) {
            fail(AdminMemberFailure.SessionChanged)
            return null
        }
        return session
    }

    private fun fail(reason: AdminMemberFailure) {
        val locked = reason in setOf(
            AdminMemberFailure.Forbidden, AdminMemberFailure.SessionChanged, AdminMemberFailure.InitialPassword,
        )
        _state.value = if (locked) AdminMemberUi(generation = generation.value, loading = false, failure = reason)
        else _state.value.copy(loading = false, failure = reason, notice = null)
    }

    private fun run(
        session: AdminMemberSession,
        block: suspend () -> Unit,
    ) {
        val sequence = ++task
        _state.value = _state.value.copy(loading = true, failure = null, notice = null)
        work = viewModelScope.launch {
            try {
                if (isCurrent(session) && sequence == task) block()
            } catch (cancel: CancellationException) {
                throw cancel
            } finally {
                if (sequence == task) {
                    if (isCurrent(session)) _state.value = _state.value.copy(loading = false)
                    else fail(AdminMemberFailure.SessionChanged)
                }
            }
        }
    }
}
