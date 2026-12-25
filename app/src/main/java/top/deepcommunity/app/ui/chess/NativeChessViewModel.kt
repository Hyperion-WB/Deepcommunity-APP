package top.deepcommunity.app.ui.chess

import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import retrofit2.Response
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository

internal data class NativeChessState(
    val owner: String? = null, val kind: ChessKind = ChessKind.Xiangqi,
    val selected: NativeChessMatch? = null, val items: List<NativeChessMatch> = emptyList(),
    val queue: String = "idle", val users: List<JsonObject> = emptyList(),
    val standings: JsonObject? = null,
    val busy: Boolean = false, val stale: Boolean = false, val error: String? = null,
)

@HiltViewModel
internal class NativeChessViewModel @Inject constructor(
    private val api: NativeChessApi, private val auth: AuthRepository, private val tokens: TokenManager,
) : ViewModel() {
    private data class Session(val owner: String, val generation: Long, val bearer: String)
    private val mutable = MutableStateFlow(NativeChessState())
    val state = mutable.asStateFlow()
    internal var workspace by mutableStateOf(ChessWorkspaceUi())
        private set
    private var initialLink: String? = null
    internal fun consumeInitialLink(id: String): Boolean {
        if (initialLink == id) return false
        initialLink = id
        return true
    }
    private var generation: Long? = null
    private var job: Job? = null
    private var activeId: String? = null
    private var lastPresence = -30_000L

    init {
        viewModelScope.launch { tokens.chatSessionGeneration.collect { session() } }
    }

    private fun session(): Session? {
        val gen = tokens.chatSessionGeneration.value
        val owner = auth.getSavedUser()?.id?.takeIf { tokens.isLoggedIn.value }
        if (generation != gen || mutable.value.owner != owner) {
            job?.cancel(); job = null; activeId = null; lastPresence = -30_000L
            workspace = ChessWorkspaceUi()
            generation = gen; mutable.value = NativeChessState(owner = owner)
        }
        val token = tokens.getAccessToken()
        if (owner == null || token.isNullOrBlank()) return null
        return Session(owner, gen, "Bearer $token")
    }

    private fun current(s: Session) = tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == s.generation &&
        auth.getSavedUser()?.id == s.owner && mutable.value.owner == s.owner

    private fun call(write: Boolean = false, quiet: Boolean = false,
        block: suspend (Session) -> Unit,
    ) {
        val session = session() ?: run {
            mutable.value = mutable.value.copy(error = "请先登录社区。"); return
        }
        if (job?.isActive == true) {
            if (!write || mutable.value.busy) return
            job?.cancel()
        }
        if (!quiet) mutable.value = mutable.value.copy(busy = true, error = null)
        job = viewModelScope.launch {
            try { block(session) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (current(session)) mutable.value = mutable.value.copy(
                    stale = true,
                    error = if (write && e !is ChessApiFailure)
                        "操作结果待核对。先同步棋局，请勿重复提交。"
                    else (e as? ChessApiFailure)?.message ?: "连接中断，棋盘暂时只读。"
                )
            } finally { if (current(session) && !quiet) mutable.value = mutable.value.copy(busy = false) }
        }
    }

    private class ChessApiFailure(message: String) : Exception(message)
    private fun Response<JsonObject>.required(): JsonObject = if (isSuccessful) {
        body() ?: throw ChessApiFailure("服务器回包为空，请刷新。")
    } else {
        val message = errorBody()?.use { body ->
            try { (Json.parseToJsonElement(body.string().take(800)) as? JsonObject)?.str("detail")?.take(100) }
            catch (_: Exception) { null }
        } ?: when (code()) {
            401 -> "登录已过期，请重新登录。"
            403 -> "你无权操作该棋局。"
            404 -> "棋局或对战服务不可用。"
            409 -> "棋局状态已变化，请刷新。"
            429 -> "请求过于频繁，请稍后重试。"
            else -> "服务器未完成请求，请刷新。"
        }
        throw ChessApiFailure(message)
    }

    fun kind(value: ChessKind) {
        session() ?: return
        if (mutable.value.kind == value || mutable.value.busy || mutable.value.queue == "searching") return
        job?.cancel(); job = null
        activeId = null
        workspace.clearMatch()
        mutable.value = mutable.value.copy(kind = value, selected = null, queue = "idle", users = emptyList())
        refresh()
    }

    fun closeMatch() {
        if (mutable.value.busy) return
        job?.cancel(); job = null; activeId = null
        workspace.clearMatch()
        mutable.value = mutable.value.copy(selected = null, error = null, stale = false)
        refresh()
    }

    fun open(id: String) {
        session() ?: return
        if (!validChessId(id) || mutable.value.busy) return
        job?.cancel(); job = null; activeId = id
        mutable.value = mutable.value.copy(selected = null, stale = false)
        refresh()
    }

    fun refresh() = refresh(quiet = false)
    internal fun refresh(quiet: Boolean) = call(quiet = quiet) { s ->
        val id = activeId
        if (id != null) {
            val time = SystemClock.elapsedRealtime()
            val snapshot = if (mutable.value.selected?.status == "playing" && time - lastPresence >= 28_000L) {
                api.presence(s.bearer, id).required().also { lastPresence = time }
            } else api.match(s.bearer, id).required()
            applyMatch(s, snapshot, id)
            return@call
        }
        val info = api.mine(s.bearer).required()
        val queue = api.queue(s.bearer, mutable.value.kind.code).required()
        if (!current(s)) return@call
        val items = info.objects("items").mapNotNull { it.nativeMatch() }.filter { it.contains(s.owner) }
        mutable.value = mutable.value.copy(items = items, stale = false, error = null)
        applyQueue(s, queue)
    }

    fun standings() = call { s ->
        val value = api.boards(s.bearer).required()
        if (current(s)) mutable.value = mutable.value.copy(standings = value)
    }

    fun closeStandings() { mutable.value = mutable.value.copy(standings = null) }

    fun search(query: String) = call { s ->
        val q = query.trim().take(64)
        if (q.isEmpty()) { if (current(s)) mutable.value = mutable.value.copy(users = emptyList()); return@call }
        val result = api.users(s.bearer, q).required()
        if (current(s)) mutable.value = mutable.value.copy(users = result.objects("items")
            .filter { validChessId(it.str("user_id")) && it.str("user_id") != s.owner }.take(20))
    }

    fun invite(target: String) = call(write = true) { s ->
        if (!validChessId(target) || target == s.owner || mutable.value.stale) return@call
        val response = api.invite(s.bearer, buildJsonObject {
            put("game_code", mutable.value.kind.code); put("invitee_id", target)
        }).required()
        val id = response.str("match_id")?.takeIf(::validChessId) ?: throw ChessApiFailure("邀请状态未能确认，请刷新。")
        if (!current(s)) return@call
        activeId = id
        applyMatch(s, api.match(s.bearer, id).required(), id)
    }

    fun queue(join: Boolean) = call(write = true) { s ->
        if (mutable.value.stale) return@call
        val code = mutable.value.kind.code
        val reply = if (join) api.join(s.bearer, code).required() else api.leave(s.bearer, code).required()
        applyQueue(s, reply)
    }

    private fun applyQueue(s: Session, response: JsonObject) {
        if (!current(s)) return
        val found = response.obj("match")?.nativeMatch()?.takeIf { it.contains(s.owner) }
        val status = response.str("status")?.takeIf { it in setOf("idle", "searching", "matched") }
            ?: throw ChessApiFailure("匹配状态未能确认，请刷新。")
        mutable.value = mutable.value.copy(queue = status, stale = false, error = null)
        if (found != null) { activeId = found.id; applyMatch(s, response.obj("match")!!, found.id) }
    }

    private fun applyMatch(s: Session, data: JsonObject, id: String) {
        if (!current(s) || activeId != id) return
        val next = data.nativeMatch()?.takeIf { it.id == id && it.contains(s.owner) }
            ?: throw ChessApiFailure("对局状态不可用，请刷新。")
        val old = mutable.value.selected?.takeIf { it.id == id } ?: mutable.value.items.firstOrNull { it.id == id }
        if (old != null && next.sequence < old.sequence) return
        val named = next.copy(inviterName = next.inviterName ?: old?.inviterName,
            inviteeName = next.inviteeName ?: old?.inviteeName)
        mutable.value = mutable.value.copy(selected = named, kind = next.kind, stale = false, error = null)
    }

    fun move(to: ChessPoint, from: ChessPoint?) = call(write = true) { s ->
        if (mutable.value.stale) return@call
        val game = mutable.value.selected ?: return@call
        val body = game.moveBody(s.owner, to, from) ?: return@call
        applyMatch(s, api.move(s.bearer, game.id, body).required(), game.id)
    }

    fun control(verb: String) = call(write = true) { s ->
        val game = mutable.value.selected ?: return@call
        if (mutable.value.stale) return@call
        val permitted = when (verb) {
            "accept", "decline" -> game.status == "pending" && s.owner == game.invitee
            "cancel" -> game.status == "pending" && s.owner == game.inviter
            "resign" -> game.status == "playing" && game.contains(s.owner)
            else -> false
        }
        if (!permitted) return@call
        val reply = api.control(s.bearer, game.id, verb).required()
        val authoritative = if (verb == "decline" || verb == "cancel") api.match(s.bearer, game.id).required() else reply
        applyMatch(s, authoritative, game.id)
    }

    fun draw(verb: String) = call(write = true) { s ->
        val game = mutable.value.selected ?: return@call
        if (mutable.value.stale || game.status != "playing" || !game.contains(s.owner)) return@call
        val offer = game.drawOffer
        val offerId = offer?.str("id")?.takeIf(::validChessId)
        if (verb == "offer") { if (offer != null) return@call }
        else if (verb !in setOf("accept", "decline") || offerId == null ||
            offer?.str("offered_by") == s.owner || offer?.integer("expected_seq") != game.sequence) return@call
        val reply = api.draw(s.bearer, game.id, buildJsonObject {
            put("action", verb); put("expected_seq", game.sequence)
            if (offerId != null) put("offer_id", offerId)
        }).required()
        applyMatch(s, reply, game.id)
    }
}
