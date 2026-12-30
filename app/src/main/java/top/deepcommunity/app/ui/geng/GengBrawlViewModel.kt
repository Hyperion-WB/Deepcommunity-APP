package top.deepcommunity.app.ui.geng

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import top.deepcommunity.app.core.network.awaitValidatedNetwork
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import retrofit2.Response
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository
import java.util.UUID

data class GengBrawlUiState(
    val accountId: String? = null,
    val sessionResolved: Boolean = false,
    val requiresSignIn: Boolean = false,
    val snapshot: GengSnapshot? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val pending: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val receipt: List<GengRecruitResult>? = null,
    val mail: GengMail? = null,
    val raid: GengRaid? = null,
    val leaderboard: GengLeaderboard? = null,
    val practice: JsonObject? = null,
    val socialLoading: Boolean = false,
    val socialError: String? = null,
    val practiceLoading: Boolean = false,
    val practiceError: String? = null,
    val battle: JsonObject? = null,
    val pendingReconcile: Boolean = false,
)

@HiltViewModel
class GengBrawlViewModel @Inject constructor(
    private val api: GengApi,
    private val auth: AuthRepository,
    private val tokens: TokenManager,
    private val json: Json,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val mutable = MutableStateFlow(GengBrawlUiState())
    val state = mutable.asStateFlow()
    internal var workspace by mutableStateOf(GengWorkspaceUi())
        private set
    private val prefs = context.getSharedPreferences("geng_pending_recruit_v1", Context.MODE_PRIVATE)
    private var pending: GengPendingMutation? = null
    private var currentGeneration: Long? = null
    private var writeJob: Job? = null
    private var recoveryJob: Job? = null
    private var recoveryAttempt: Pair<Long, GengPendingMutation>? = null
    private var readJob: Job? = null
    private var lastSnapshotAt: Long? = null
    private var extraJob: Job? = null
    private var raidJob: Job? = null
    private var practiceJob: Job? = null
    private data class Session(val owner: String, val generation: Long, val bearer: String)

    init {
        viewModelScope.launch {
            combine(tokens.isLoggedIn, tokens.chatSessionGeneration) { signedIn, generation -> signedIn to generation }
                .collect { refresh() }
        }
    }

    private fun session(): Session? {
        val owner = auth.getSavedUser()?.id?.takeIf { tokens.isLoggedIn.value }
        val generation = tokens.chatSessionGeneration.value
        if (mutable.value.accountId != owner || currentGeneration != generation) {
            recoveryJob?.cancel(); writeJob?.cancel(); readJob?.cancel(); extraJob?.cancel(); practiceJob?.cancel(); raidJob?.cancel()
            pending = owner?.let {
                try {
                    prefs.getString(it, null)?.let { text -> json.decodeFromString(GengPendingMutation.serializer(), text) }
                        ?.takeIf(GengPendingMutation::isRestorable)
                } catch (_: Exception) { null }
            }
            lastSnapshotAt = null
            recoveryAttempt = null
            workspace = GengWorkspaceUi()
            currentGeneration = generation
            mutable.value = GengBrawlUiState(accountId = owner, sessionResolved = true, pending = pending != null,
                pendingReconcile = pending?.canReconcile() == true,
                error = if (pending != null) "上次操作待核对，请先处理后再继续。" else null)
        }
        val token = tokens.getAccessToken()
        if (owner == null || token.isNullOrBlank()) {
            val signedIn = tokens.isLoggedIn.value
            val detail = if (signedIn) "登录状态暂时无法读取；请返回社区重新登录，再打开游戏。" else null
            mutable.value = mutable.value.copy(snapshot = null, loading = false, sessionResolved = true, requiresSignIn = true, error = detail)
            return null
        }
        if (!mutable.value.sessionResolved) mutable.value = mutable.value.copy(sessionResolved = true)
        return Session(owner, generation, "Bearer $token").also { current ->
            pending?.takeIf { it.canReconcile() && !mutable.value.busy && recoveryAttempt == null }
                ?.let { scheduleRecovery(current, it) }
        }
    }

    private fun matches(s: Session): Boolean =
        tokens.isLoggedIn.value && tokens.chatSessionGeneration.value == s.generation &&
            auth.getSavedUser()?.id == s.owner && mutable.value.accountId == s.owner

    fun refresh(force: Boolean = true) = refreshInternal(force)

    /** Request only the full battle when the user explicitly opens it. Do not reload the whole save. */
    fun loadRecentBattle() {
        val s = ready() ?: return
        val snapshot = mutable.value.snapshot ?: return
        mutable.value = mutable.value.copy(loading = true, error = null)
        readJob = viewModelScope.launch {
            val result = try { api.replay(s.bearer, snapshot.revision) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (!matches(s)) return@launch
            val replay = result?.takeIf { it.isSuccessful }?.body()?.takeIf {
                it.revision == snapshot.revision && it.battle.value("mode") == "story" &&
                    it.battle.rows("frames").isNotEmpty() && mutable.value.snapshot?.revision == it.revision
            }
            mutable.value = mutable.value.copy(loading = false,
                battle = replay?.battle ?: mutable.value.battle,
                error = if (replay == null) "战报暂时无法读取或已更新，请同步云存档后查看最新一场。" else null)
        }
    }

    private fun refreshInternal(force: Boolean) {
        val s = session() ?: return
        val old = mutable.value
        if (old.busy || old.loading) return
        if (!force && old.snapshot != null && old.error == null &&
            lastSnapshotAt?.let { SystemClock.elapsedRealtime() - it < 5_000 } == true
        ) return
        mutable.value = old.copy(loading = true, error = if (old.pending) old.error else null)
        readJob = viewModelScope.launch {
            val res = try { api.save(s.bearer) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (!matches(s)) return@launch
            val snapshot = res?.takeIf { it.isSuccessful }?.body()?.takeIf { it.validResponse() &&
                it.revision >= (mutable.value.snapshot?.revision ?: 0) }
            if (snapshot != null) lastSnapshotAt = SystemClock.elapsedRealtime()
            mutable.value = mutable.value.copy(
                loading = false,
                snapshot = if (res?.code() == 401 || res?.code() == 403) null else snapshot ?: mutable.value.snapshot,
                requiresSignIn = res?.code() == 401 || res?.code() == 403,
                battle = if (snapshot != null && snapshot.revision != mutable.value.snapshot?.revision) null else mutable.value.battle,
                error = when {
                    res?.code() == 401 || res?.code() == 403 -> "社区登录已失效或无法访问游戏。请返回社区重新登录。"
                    pending != null -> "有操作待核对，请先处理后再继续。"
                    res?.code() == 404 -> "当前服务器没有开放摸鱼大作战。"
                    res?.code() == 429 -> "请求太频繁，请稍后再试。"
                    res?.isSuccessful == true && snapshot == null -> "存档格式暂时无法读取，请更新 APP 后重试。"
                    snapshot == null -> "云存档读取失败；请检查网络后重试。"
                    else -> null
                },
            )
        }
    }

    fun clearError() { if (pending == null) mutable.value = mutable.value.copy(error = null) }
    fun dismissReceipt() { mutable.value = mutable.value.copy(receipt = null) }

    fun recruit(count: Int) {
        val s = ready(allowReceipt = true) ?: return
        val req = mutable.value.snapshot?.recruitMutation(count) ?: return
        persistAndSubmit(s, req)
    }

    fun deferRecovery() { recoveryJob?.cancel() }

    fun retryPending() {
        val s = session() ?: return
        recoveryJob?.cancel()
        val old = mutable.value
        if (old.busy || old.loading) return
        val req = pending ?: return
        if (req.canReconcile()) reconcilePending(s, req) else submit(s, req)
    }
    fun retry() = retryPending()

    /** Query/fence the exact gameplay request without executing it again.
     * Even a failed or malformed reconciliation keeps the persisted UUID untouched. */
    private fun reconcilePending(s: Session, req: GengPendingMutation) {
        if (!req.canReconcile() || pending != req) return
        mutable.value = mutable.value.copy(busy = true, pending = true, pendingReconcile = true,
            error = null, message = null, battle = null)
        writeJob = viewModelScope.launch {
            if (!matches(s)) return@launch
            val res = try { api.reconcile(s.bearer, req.wire().gengOneShotBody()) }
            catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (!matches(s) || pending != req) return@launch
            val result = res?.takeIf { it.isSuccessful }?.body()?.takeIf { it.validReconciliation(req) }
            if (result == null) {
                mutable.value = mutable.value.copy(busy = false, pending = true,
                    error = if (res?.code() in setOf(401, 403)) "登录状态不可用，请返回社区登录后核对；旧请求仍保留。"
                    else "本次核对暂未成功，原请求仍保留。请稍后再核对，未重新提交游戏操作。")
                return@launch
            }
            val receipt = if (result.settlement == "settled") req.ownReceipt(result) else null
            lastSnapshotAt = SystemClock.elapsedRealtime()
            complete(s, req)
            mutable.value = mutable.value.copy(
                snapshot = result.takeIf { it.revision >= (mutable.value.snapshot?.revision ?: 0) } ?: mutable.value.snapshot,
                busy = false, pending = false, pendingReconcile = false, error = null,
                // Never resume continuous combat from a partial reconciliation summary.
                battle = null, receipt = receipt,
                message = when (result.settlement) {
                    "settled" -> "已核对：这次操作已结算，已同步云存档，不会重复扣除。"
                    "not_settled" -> "已核对：这次操作未结算，旧请求已失效。可确认后重新操作。"
                    else -> "已核对：云端进度已更新，无法保留原结算明细。请确认当前账本后继续。"
                },
            )
        }
    }

    private fun ready(allowReceipt: Boolean = true): Session? {
        val s = session() ?: return null
        val old = mutable.value
        return s.takeIf { old.snapshot != null && !old.busy && !old.loading && !old.pending && !old.requiresSignIn && (allowReceipt || old.receipt == null) }
    }

    fun action(type: String, fields: JsonObject = buildJsonObject {}) = submitAction(type, fields, false)

    // The Web API projects summaries only for ordinary story wins. The route
    // travels with the persisted UUID so reconnects request the same projection.
    fun battleSummary(fields: JsonObject) {
        if (fields.value("mode") != "story") return
        submitAction("battle", fields, true)
    }

    private fun submitAction(type: String, fields: JsonObject, summary: Boolean) {
        // Recruitment always enters through its price/availability/receipt gate.
        if (type == "recruit" || type.length !in 1..36) return
        val s = ready() ?: return
        val snapshot = mutable.value.snapshot ?: return
        if (!snapshot.view.allowsExpansionAction(type, fields)) {
            mutable.value = mutable.value.copy(error =
                if (snapshot.view.offlineAuto.flag("active")) "离线推进正在执行，请先结算或停止"
                else "远征中的伙伴需先回来领奖，再安排上阵或重铸。")
            return
        }
        persistAndSubmit(s, newRequest(if (summary) "action_summary" else "action", buildJsonObject {
            fields.filterKeys { it !in setOf("type", "request_id", "revision") }.forEach { (k, v) -> put(k,v) }
            put("type",type)
        }))
    }

    fun claimMail(id: String) {
        if (runCatching { UUID.fromString(id) }.isFailure) return
        val s = ready() ?: return
        persistAndSubmit(s, newRequest("mail", buildJsonObject {}, id))
    }

    fun redeem(code: String) {
        if (code.trim().length !in 1..24) return
        val s = ready() ?: return
        persistAndSubmit(s, newRequest("redeem", buildJsonObject { put("code", code.trim()) }))
    }

    fun setLeaderboardVisibility(enabled: Boolean) {
        val s = ready() ?: return
        persistAndSubmit(s, newRequest("visibility", buildJsonObject { put("enabled",enabled) }))
    }

    private fun newRequest(route: String, body: JsonObject, mailId: String? = null) =
        GengPendingMutation(requireNotNull(mutable.value.snapshot).revision, UUID.randomUUID().toString(), route, body, mailId = mailId)

    private fun persistAndSubmit(s: Session, req: GengPendingMutation) {
        if (!prefs.edit().putString(s.owner, json.encodeToString(GengPendingMutation.serializer(), req)).commit()) {
            mutable.value = mutable.value.copy(error = "无法暂存请求，未向服务器发送。")
            return
        }
        submit(s, req)
    }

    private fun submit(s: Session, req: GengPendingMutation) {
        pending = req
        mutable.value = mutable.value.copy(busy = true, pending = true, pendingReconcile = req.canReconcile(),
            error = null, message = null, battle = null)
        writeJob = viewModelScope.launch {
            if (!matches(s)) return@launch
            val res = try {
                val body = req.wire().gengOneShotBody()
                when (req.route) {
                    "action" -> api.action(s.bearer, body)
                    "action_summary" -> api.action(s.bearer, body, presentation = "summary")
                    "mail" -> api.claimMail(s.bearer, requireNotNull(req.mailId), body)
                    "redeem" -> api.redeem(s.bearer, body)
                    "visibility" -> api.visibility(s.bearer, body)
                    else -> null
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (!matches(s) || pending != req) return@launch
            val result = res?.takeIf { it.isSuccessful }?.body()?.takeIf { it.validResponse(req.revision) }
            if (result != null) {
                lastSnapshotAt = SystemClock.elapsedRealtime()
                complete(s, req)
                val receipt = req.ownReceipt(result)
                mutable.value = mutable.value.copy(
                    snapshot = result.takeIf { it.revision >= (mutable.value.snapshot?.revision ?: 0) } ?: mutable.value.snapshot,
                    receipt = receipt, busy = false, pending = false, pendingReconcile = false, battle = result.battle,
                    mail = if (req.route == "mail") null else mutable.value.mail,
                    leaderboard = if (req.route == "visibility") null else mutable.value.leaderboard,
                    message = if (req.count != null && receipt == null)
                        "云端已完成该次招募；有更新的招募结果，请在角色册中查看。"
                    else result.message ?: "已同步云存档。",
                )
                return@launch
            }
            val status = res?.code()
            // Auth/rate limits and server/network errors do not prove the old attempt
            // was rejected: keep UUID and revision intact. No background resubmission.
            val definitive = status in setOf(400, 404, 409, 413, 422)
            if (definitive) complete(s, req)
            mutable.value = mutable.value.copy(busy = false, pending = !definitive,
                pendingReconcile = !definitive && req.canReconcile(), error = when {
                !definitive && req.canReconcile() -> "结果待核对。核对只查询并封存旧请求，不会再次执行。"
                !definitive -> "结果待核对。若重连，将使用原请求编号，避免重复领取或扣除。"
                status == 409 -> "存档或请求状态已更新。先同步云存档，不会自动再执行。"
                status == 404 && req.route in setOf("action", "action_summary") -> "服务器尚未开启摸鱼大作战。"
                else -> readError(res) ?: "服务器未接受这次操作，请检查条件。"
            })
            if (!definitive && req.canReconcile() && (status == null || (status != null && status in 500..599))) {
                scheduleRecovery(s, req)
            }
            if (status == 409) {
                // Retire the stale revision; require an explicit refresh before a new action.
                mutable.value = mutable.value.copy(snapshot = null)
            }
        }
    }

    // One reconnect check for this exact gameplay request. This endpoint reads/fences the
    // original UUID; never call submit(), never resume battles, never auto-retry mail or redeem.
    private fun scheduleRecovery(s: Session, req: GengPendingMutation) {
        val key = s.generation to req
        if (key == recoveryAttempt) return
        recoveryAttempt = key
        recoveryJob?.cancel()
        recoveryJob = viewModelScope.launch {
            delay(1_000)
            if (!awaitValidatedNetwork(context)) return@launch
            mutable.subscriptionCount.first { it > 0 }
            state.first { !it.loading && !it.busy || !matches(s) || pending != req }
            if (matches(s) && pending == req && req.canReconcile() && !mutable.value.requiresSignIn)
                reconcilePending(s, req)
        }
    }

    private fun complete(s: Session, req: GengPendingMutation) {
        pending = null
        prefs.edit().remove(s.owner).commit()
    }

    private fun readError(res: Response<*>?): String? = try {
        val obj = res?.errorBody()?.use { json.parseToJsonElement(it.string()) } as? JsonObject
        val detail = obj?.get("detail") ?: obj?.get("message")
        val value = if (detail is JsonObject) detail["message"] else detail
        (value as? kotlinx.serialization.json.JsonPrimitive)?.content?.take(180)
    } catch (_: Exception) { null }

    // The combat tab only needs the boss status; don't fetch mailbox and rankings after each fight.
    fun refreshRaid() {
        val s = session() ?: return
        raidJob?.cancel()
        raidJob = viewModelScope.launch {
            val result = read { api.raid(s.bearer).body() }
            if (matches(s) && result != null) mutable.value = mutable.value.copy(raid = result)
        }
    }

    fun loadSocial(mode: String = "story", mailId: String? = null) {
        if (mode !in setOf("story", "tower", "raid")) return
        val s = session() ?: return
        extraJob?.cancel()
        raidJob?.cancel()
        mutable.value = mutable.value.copy(socialLoading = true, socialError = null)
        extraJob = viewModelScope.launch {
            val (mail, raid, ranking) = kotlinx.coroutines.coroutineScope {
                val mail = async {
                    kotlinx.coroutines.coroutineScope {
                        val inbox = async { read { api.mail(s.bearer).body() } }
                        val direct = mailId?.takeIf { runCatching { UUID.fromString(it) }.isSuccess }?.let { target ->
                            async { read { api.oneMail(s.bearer, target).body() } }
                        }
                        val list = inbox.await()
                        val item = direct?.await()
                        if (item != null) GengMail(listOf(item) + list?.items.orEmpty().filter { it.id != item.id })
                        else list
                    }
                }
                val raid = async { read { api.raid(s.bearer).body() } }
                val ranking = async { read { api.leaderboard(s.bearer,mode).body() } }
                Triple(mail.await(), raid.await(), ranking.await())
            }
            if (matches(s)) mutable.value = mutable.value.copy(mail = mail ?: mutable.value.mail, raid = raid ?: mutable.value.raid, leaderboard = ranking ?: mutable.value.leaderboard,
                socialLoading = false, socialError = if (mail == null || raid == null || ranking == null) "部分数据未能加载。" else null)
        }
    }

    fun practice(stage: Int, meal: String? = null) {
        if (stage !in 10..90 || meal !in setOf(null,"shield","ward","haste")) return
        val s = session() ?: return
        practiceJob?.cancel()
        mutable.value = mutable.value.copy(practiceLoading = true, practiceError = null, practice = null)
        practiceJob = viewModelScope.launch {
            val practice = read { api.practice(s.bearer,stage,meal).body() }
            if (matches(s)) mutable.value = mutable.value.copy(practice = practice, practiceLoading = false,
                practiceError = if (practice == null) "演练加载失败，请重试。" else null)
        }
    }

    private suspend fun <T> read(get: suspend () -> T?): T? =
        try { get() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
}
