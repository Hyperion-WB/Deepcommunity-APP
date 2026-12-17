package top.deepcommunity.app.ui.expedition

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository
import java.util.UUID
import javax.inject.Inject

data class ExpeditionUiState(
    val ownerId: String? = null,
    val profile: ExpeditionProfile? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val unavailable: Boolean = false,
    val deck: List<String> = emptyList(),
    val receipt: ExpeditionReceipt? = null,
    val pendingDrawCount: Int? = null,
    val pendingRedeemCardId: String? = null,
    val pendingPermit: Boolean = false,
    val pendingPool: String? = null,
    val pendingPaidItem: Boolean = false,
    val groups: List<ExpeditionGroup> = emptyList(),
    val groupsError: String? = null,
    val leaderboard: ExpeditionLeaderboard? = null,
    val leaderboardLoading: Boolean = false,
    val leaderboardError: String? = null,
    val replay: ExpeditionReplay? = null,
    val replayLoading: Boolean = false,
    val replayError: String? = null,
)

internal fun expeditionCanShakeDraw(current: ExpeditionUiState, acceptedPrice: Int): Boolean {
    val snapshot = current.profile ?: return false
    return acceptedPrice > 0 && snapshot.draw.cost == acceptedPrice && snapshot.coins >= acceptedPrice &&
        !current.busy && !current.loading && !current.unavailable && current.error == null && current.receipt == null &&
        current.pendingDrawCount == null && current.pendingPool == null && !current.pendingPermit &&
        !current.pendingPaidItem && current.pendingRedeemCardId == null
}

@HiltViewModel
class ExpeditionViewModel @Inject constructor(
    private val api: ExpeditionApi,
    private val auth: AuthRepository,
    private val tokens: TokenManager,
    private val disk: ExpeditionDeviceStore,
) : ViewModel() {
    private data class Session(val owner: String, val generation: Long, val bearer: String)
    private val mutable = MutableStateFlow(ExpeditionUiState())
    val ui = mutable.asStateFlow()
    val ownerId: String? get() = if (auth.isLoggedIn.value) auth.getSavedUser()?.id?.takeIf(String::isNotBlank) else null
    private var generation = tokens.chatSessionGeneration.value
    private var lastSync: Long? = null
    private var lastGroupLoad: Long? = null
    private var loadJob: Job? = null
    private var mutateJob: Job? = null
    private var rankJob: Job? = null
    private var replayJob: Job? = null
    private var groupsJob: Job? = null
    private var rankRequest = 0L
    private var replayRequest = 0L
    private val attempts = LinkedHashMap<String,String>()

    init {
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect { value ->
                if (value != generation) alignOwner()
            }
        }
        refresh()
    }

    private fun alignOwner(): Session? {
        val owner = ownerId
        val currentGeneration = tokens.chatSessionGeneration.value
        if (mutable.value.ownerId != owner || generation != currentGeneration) {
            generation = currentGeneration
            loadJob?.cancel(); mutateJob?.cancel(); rankJob?.cancel(); replayJob?.cancel(); groupsJob?.cancel()
            loadJob = null; mutateJob = null; rankJob = null; replayJob = null; groupsJob = null
            rankRequest++; replayRequest++
            lastSync = null; lastGroupLoad = null; attempts.clear()
            mutable.value = ExpeditionUiState(ownerId = owner)
        }
        val token = tokens.getAccessToken()
        if (owner == null || token.isNullOrBlank() || currentGeneration != tokens.chatSessionGeneration.value ||
            owner != ownerId) return null
        return Session(owner, currentGeneration, "Bearer $token")
    }

    private fun current(session: Session): Boolean =
        tokens.chatSessionGeneration.value == session.generation &&
            mutable.value.ownerId == session.owner && ownerId == session.owner

    private fun setError(value: String?) { mutable.update { it.copy(error = value) } }
    fun clearError() = setError(null)
    fun clearReceipt() { mutable.update { it.copy(receipt = null) } }

    fun refreshIfStale() {
        if (alignOwner() == null) {
            setError("请登录深度社区后再开始菜园远征")
            return
        }
        if (lastSync?.let { SystemClock.elapsedRealtime() - it < 20_000 } != true) refresh()
    }

    fun refresh() {
        val session = alignOwner() ?: run { setError("请登录深度社区后再开始菜园远征"); return }
        if (mutateJob?.isActive == true || loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            mutable.update { it.copy(loading = true, error = null) }
            try {
                val local = withContext(Dispatchers.IO) {
                    Pair(
                        disk.deck(session.owner),
                        listOf("draw", "redeem", "permit", "pool", "paidItem").associateWith { disk.pending(session.owner, it) }
                    )
                }
                if (!current(session)) return@launch
                val response = api.state(session.bearer)
                if (!current(session)) return@launch
                val result = response.body()
                if (!response.isSuccessful || result == null || !validProfile(result)) {
                    when {
                        response.code() in setOf(404, 405, 501) -> mutable.update {
                            it.copy(profile = null, receipt = null, unavailable = true,
                                error = "服务器尚未上线菜园远征，更新服务后再来")
                        }
                        response.code() == 401 -> setError("账号登录已失效，请重新登录或从菜园重新打开")
                        else -> setError(message(response, "无法读取远征档案，请重试"))
                    }
                } else {
                    val deck = (local.first ?: result.starterDeck).filter { it in result.collection }.distinct().take(8)
                    mutable.update { it.copy(profile = result, deck = deck, unavailable = false,
                        pendingDrawCount = local.second["draw"]?.key?.toIntOrNull(),
                        pendingRedeemCardId = local.second["redeem"]?.key,
                        pendingPermit = local.second["permit"] != null,
                        pendingPool = local.second["pool"]?.key, pendingPaidItem = local.second["paidItem"] != null) }
                    lastSync = SystemClock.elapsedRealtime()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (current(session)) setError("无法读取远征进度，请检查连接后重试")
            } finally {
                if (current(session)) mutable.update { it.copy(loading = false) }
            }
        }
    }

    fun updateDeck(next: List<String>) {
        val session = alignOwner() ?: return
        val data = mutable.value
        val profile = data.profile ?: return
        if (data.busy || next.size > 8 || next.distinct().size != next.size ||
            !profile.collection.containsAll(next) || next.any { id -> profile.cards.none { it.id == id } }) return
        disk.writeDeck(session.owner, next)
        mutable.update { it.copy(deck = next.toList()) }
    }

    fun restoreDeck() { mutable.value.profile?.starterDeck?.let(::updateDeck) }

    fun draw(count: Int, expectedCost: Int) {
        val session = alignOwner() ?: return
        val state = mutable.value
        val profile = state.profile ?: return
        val total = expeditionQuote(profile.draw.cost, count)
        if (total == null || expectedCost != total) { setError("报价已更新，请重新确认"); return }
        val pending = state.pendingDrawCount
        if (pending != null && pending != count) { setError("请先确认上次抽卡结果，再开启新抽卡"); return }
        if (pending == null && profile.coins < total) { setError("菜园金币不足，仍可免费闯关"); return }
        mutate(session, "draw", count.toString(), "draw", expectedDrawCount = count) { id ->
            api.draw(session.bearer, ExpeditionDrawRequest(id, count, total))
        }
    }

    fun shakeDraw(acceptedPrice: Int) {
        alignOwner() ?: return
        if (!expeditionCanShakeDraw(mutable.value, acceptedPrice)) return
        // The concurrent quote is validated atomically by the server using this exact price.
        draw(1, acceptedPrice)
    }

    fun redeemPool(pool: String, expectedCost: Int) {
        val session = alignOwner() ?: return
        val data = mutable.value
        val profile = data.profile ?: return
        if (pool !in setOf("standard", "collector") || expectedCost <= 0 || expectedCost != profile.redeemPools[pool]) {
            setError("兑换价格已更新，请刷新补给站"); return
        }
        val pending = data.pendingPool
        if (pending != null && pending != pool) { setError("请先核对上次兑换"); return }
        if (pending == null && profile.shards < expectedCost) { setError("碎片不足"); return }
        mutate(session, "pool", pool, "redeem", showReceipt = true) { id ->
            api.redeem(session.bearer, ExpeditionRedeemRequest(id, pool = pool, expectedCost = expectedCost))
        }
    }

    fun redeem(cardId: String) {
        val session = alignOwner() ?: return
        val data = mutable.value
        val profile = data.profile ?: return
        val card = profile.cards.firstOrNull { it.id == cardId } ?: return
        val old = data.pendingRedeemCardId
        if (old != null && old != cardId) { setError("请先确认上次兑换结果"); return }
        val cost = card.redeemCost ?: profile.redemptionCosts[card.rarity]
        if (old == null && (cardId in profile.collection || cost == null || cost <= 0 || cost > profile.shards)) {
            setError("这张卡已经拥有，或当前碎片不足"); return
        }
        mutate(session, "redeem", cardId, "redeem") { id -> api.redeem(session.bearer, ExpeditionRedeemRequest(id, cardId)) }
    }

    fun claim(milestoneId: String) {
        val session = alignOwner() ?: return
        if (mutable.value.profile?.milestones?.none { it.id == milestoneId && it.eligible && !it.claimed } != false) return
        mutate(session, null, "claim:$milestoneId", "claim") { id -> api.claim(session.bearer, ExpeditionClaimRequest(id, milestoneId)) }
    }

    fun start(stageId: String, weekly: Boolean = false, replace: Boolean = false, capacityPermit: Boolean = false) =
        startInternal(stageId, weekly, replace, capacityPermit, null)

    fun startQuick(stageId: String, deck: List<String>) = startInternal(stageId, false, false, false, deck.toList())

    private fun startInternal(stageId: String, weekly: Boolean, replace: Boolean, capacityPermit: Boolean, quickDeck: List<String>?) {
        val session = alignOwner() ?: return
        val data = mutable.value
        val profile = data.profile ?: return
        if (weekly && stageId != profile.weekly.stageId || !weekly && !profile.isUnlocked(stageId)) {
            setError("关卡暂不可进入，请刷新进度"); return
        }
        val active = profile.runFor(weekly)?.takeIf {
            it.state.status == "playing" && (!weekly || it.weekKey == profile.weekly.key)
        }
        if (active != null && !replace) { setError("请先继续现有进度，或确认重开"); return }
        if (quickDeck != null && !expeditionFreeDeck(profile, quickDeck)) {
            setError("免费速开需要 8 张已收集且未超出上限的牌"); return
        }
        val deck = if (weekly) profile.weekly.deck else quickDeck ?: data.deck
        if (deck.size != 8 || deck.toSet().size != 8 || !weekly && !profile.collection.containsAll(deck)) {
            setError("请先配置 8 张不同的已收集卡牌"); return
        }
        if (!weekly && (data.pendingPermit || data.pendingPaidItem)) {
            setError("请先核对上一次金币操作"); return
        }
        val budget = profile.deckBudget
        val points = budget?.total(deck, profile.cards.associateBy { it.id })
        if (!weekly && budget != null && points != null) {
            if (points > budget.expanded) { setError("牌组超过 ${budget.expanded} 点，请调整卡牌"); return }
            if (points > budget.base) {
                if (!capacityPermit) { setError("此牌组须确认扩容后才能开局"); return }
                if (profile.coins < budget.permitCost) { setError("菜园金币不足，无法扩容"); return }
                submitPermit(session, ExpeditionPermitStart(stageId, deck.toList(), replace))
                return
            }
        }
        if (capacityPermit) { setError("牌组已调整，本次无需扩容，请重新开局"); return }
        val key = "start:$stageId:$weekly:$replace:${deck.joinToString(",")}"
        mutate(session, null, key, "start") { id -> api.start(session.bearer, ExpeditionStartRequest(id, stageId, deck, weekly, replace)) }
    }

    fun retryPermit() {
        val session = alignOwner() ?: return
        if (!mutable.value.pendingPermit || mutable.value.busy || mutable.value.loading) return
        viewModelScope.launch {
            val previous = runCatching { withContext(Dispatchers.IO) { disk.pending(session.owner, "permit") } }
                .getOrNull()
            if (!current(session)) return@launch
            val original = previous?.key?.let { runCatching { Json.decodeFromString<ExpeditionPermitStart>(it) }.getOrNull() }
            if (original == null) { setError("未能恢复扩容记录，请刷新远征档案"); return@launch }
            submitPermit(session, original)
        }
    }

    private fun submitPermit(session: Session, original: ExpeditionPermitStart) {
        mutate(session, "permit", Json.encodeToString(original), "start") { id ->
            api.start(session.bearer, ExpeditionStartRequest(
                id, original.stageId, original.deck, false, original.replace, capacityPermit = true
            ))
        }
    }

    fun move(run: ExpeditionRun, plays: List<String>, item: String? = null, expectedItemCost: Int? = null) {
        val session = alignOwner() ?: return
        val profile = mutable.value.profile ?: return
        val active = profile.runFor(run.weekly)
        if (active == null || active.id != run.id || active.revision != run.revision ||
            active.weekly && active.weekKey != profile.weekly.key) { setError("回合已更新，请刷新后重试"); return }
        if (validateExpeditionTurn(active.state, plays, profile.cards.associateBy { it.id }) == null) {
            setError("此出牌顺序无效，请检查行动力和手牌"); return
        }
        val duel = active.state.duel
        if (item != null && (active.weekly || duel == null || duel.itemUsed != null || duel.items.none { it.id == item })) {
            setError("战术道具不可用，请刷新后重试"); return
        }
        val offer = duel?.items?.firstOrNull { it.id == item }
        if (!active.weekly && mutable.value.pendingPaidItem) { setError("请先核对上一次道具使用"); return }
        if (offer != null && offer.cost > 0) {
            if (active.weekly || expectedItemCost != offer.cost || profile.coins < offer.cost) {
                setError("道具报价已变化或金币不足，请重新确认"); return
            }
            submitPaidItem(session, ExpeditionPaidItem(run.stageId, run.id, run.revision, plays.toList(), offer.id, offer.cost))
            return
        }
        val selection = plays.toList()
        val itemKey = item?.let { ":item:$it" }.orEmpty()
        mutate(session, null, "move:${run.id}:${run.revision}:${selection.joinToString(",")}$itemKey", "move") { id ->
            api.move(session.bearer, ExpeditionMoveRequest(id, run.id, run.revision, selection, item))
        }
    }

    fun retryPaidItem() {
        val session = alignOwner() ?: return
        if (!mutable.value.pendingPaidItem || mutable.value.busy || mutable.value.loading) return
        viewModelScope.launch {
            val previous = runCatching { withContext(Dispatchers.IO) { disk.pending(session.owner, "paidItem") } }.getOrNull()
            if (!current(session)) return@launch
            val original = previous?.key?.let { runCatching { Json.decodeFromString<ExpeditionPaidItem>(it) }.getOrNull() }
            if (original == null) { setError("未能恢复道具记录，请刷新远征档案"); return@launch }
            submitPaidItem(session, original)
        }
    }

    private fun submitPaidItem(session: Session, original: ExpeditionPaidItem) {
        mutate(session, "paidItem", Json.encodeToString(original), "move") { id ->
            api.move(session.bearer, ExpeditionMoveRequest(
                id, original.runId, original.revision, original.plays, original.item, original.cost
            ))
        }
    }

    private fun mutate(
        session: Session, persistentFamily: String?, key: String, eventType: String, expectedDrawCount: Int? = null,
        showReceipt: Boolean = false, request: suspend (String) -> Response<ExpeditionProfile>
    ) {
        if (mutable.value.busy || mutable.value.loading || mutable.value.unavailable || !current(session)) return
        mutable.update { it.copy(busy = true, error = null) }
        mutateJob = viewModelScope.launch {
            try {
                val pending = persistentFamily?.let { family ->
                    withContext(Dispatchers.IO) { disk.reserve(session.owner, family, key) }
                }
                if (!current(session)) return@launch
                if (persistentFamily != null && pending == null) {
                    setError("另有一笔操作等待确认，请刷新远征档案"); return@launch
                }
                if (pending != null) publishPending(persistentFamily, pending.key)
                val actionId = pending?.actionId ?: attempts.getOrPut(key) { UUID.randomUUID().toString() }
                if (attempts.size > 64) attempts.remove(attempts.keys.first())
                val response = request(actionId)
                if (!current(session)) return@launch
                val result = response.body()
                val receipt = result?.event
                if (!response.isSuccessful || result == null) {
                    if (response.code() in setOf(400, 409, 422)) {
                        if (pending != null && persistentFamily != null) {
                            withContext(Dispatchers.IO) { disk.release(session.owner, persistentFamily, pending) }
                            if (!current(session)) return@launch
                            publishPending(persistentFamily, null)
                        } else attempts.remove(key)
                    }
                    val fallback = if (response.code() == 401) "登录已失效，请重新登录后继续" else
                        "操作未确认，请刷新状态后重试；相同操作不会重复扣款"
                    setError(message(response, fallback))
                } else if (!validProfile(result) || receipt?.type != eventType ||
                    expectedDrawCount != null && (receipt.drawItems().size != expectedDrawCount || receipt.coinsSpent <= 0 ||
                    receipt.drawItems().any { item -> result.cards.none { it.id == item.cardId } })) {
                    setError("服务器未返回完整结果，请刷新后确认；相同操作不会重复扣款")
                } else {
                    if (pending != null && persistentFamily != null) {
                        withContext(Dispatchers.IO) { disk.release(session.owner, persistentFamily, pending) }
                        if (!current(session)) return@launch
                        publishPending(persistentFamily, null)
                    } else attempts.remove(key)
                    mutable.update { it.copy(profile = result, receipt = receipt.takeIf { accepted -> accepted.type == "draw" || showReceipt },
                        deck = it.deck.filter { cardId -> cardId in result.collection }) }
                    lastSync = SystemClock.elapsedRealtime()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (current(session)) setError("操作尚未确认。请重试同一操作，已提交的请求不会重复扣款")
            } finally {
                if (current(session)) mutable.update { it.copy(busy = false) }
            }
        }
    }

    private fun publishPending(family: String?, key: String?) {
        when (family) {
            "draw" -> mutable.update { it.copy(pendingDrawCount = key?.toIntOrNull()) }
            "redeem" -> mutable.update { it.copy(pendingRedeemCardId = key) }
            "permit" -> mutable.update { it.copy(pendingPermit = key != null) }
            "pool" -> mutable.update { it.copy(pendingPool = key) }
            "paidItem" -> mutable.update { it.copy(pendingPaidItem = key != null) }
        }
    }

    fun loadLeaderboard(groupId: String?) {
        val session = alignOwner() ?: return
        if (mutable.value.profile == null) return
        loadGroups(session)
        val index = ++rankRequest
        rankJob?.cancel()
        rankJob = viewModelScope.launch {
            mutable.update { it.copy(leaderboard = null, leaderboardLoading = true, leaderboardError = null) }
            try {
                val response = api.leaderboard(session.bearer, groupId)
                if (index != rankRequest || !current(session)) return@launch
                val data = response.body()?.takeIf { response.isSuccessful && it.groupId == groupId }
                mutable.update { it.copy(leaderboard = data,
                    leaderboardError = if (data == null) message(response, "读取排行失败，请重试") else null) }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                if (index == rankRequest && current(session)) mutable.update { it.copy(leaderboardError = "读取排行失败，请重试") }
            } finally {
                if (index == rankRequest && current(session)) mutable.update { it.copy(leaderboardLoading = false) }
            }
        }
    }

    private fun loadGroups(session: Session) {
        if (groupsJob?.isActive == true || lastGroupLoad?.let { SystemClock.elapsedRealtime() - it < 60_000 } == true) return
        groupsJob = viewModelScope.launch {
            try {
                val response = api.groups(session.bearer)
                val rooms = response.body()?.takeIf { response.isSuccessful }
                if (current(session) && rooms != null) {
                    mutable.update { it.copy(groups = rooms.filter { room -> room.isMember }.map { room ->
                        ExpeditionGroup(room.id, room.name)
                    }.distinctBy { group -> group.id }, groupsError = null) }
                    lastGroupLoad = SystemClock.elapsedRealtime()
                } else if (current(session)) mutable.update { it.copy(groupsError = "无法读取已加入群聊") }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                if (current(session)) mutable.update { it.copy(groupsError = "无法读取已加入群聊") }
            }
        }
    }

    fun loadReplay(replayId: String, groupId: String?) {
        val session = alignOwner() ?: return
        if (mutable.value.leaderboard?.takeIf { it.groupId == groupId }?.entries?.none { it.replayId == replayId } != false) return
        val index = ++replayRequest
        replayJob?.cancel()
        replayJob = viewModelScope.launch {
            mutable.update { it.copy(replay = null, replayLoading = true, replayError = null) }
            try {
                val response = api.replay(session.bearer, replayId, groupId)
                if (index != replayRequest || !current(session)) return@launch
                val data = response.body()?.takeIf { response.isSuccessful }
                mutable.update { it.copy(replay = data, replayError = if (data == null) message(response, "没有可查看的回放") else null) }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) {
                if (index == replayRequest && current(session)) mutable.update { it.copy(replayError = "无法读取回放，请重试") }
            } finally {
                if (index == replayRequest && current(session)) mutable.update { it.copy(replayLoading = false) }
            }
        }
    }

    fun closeReplay() {
        replayRequest++
        replayJob?.cancel()
        mutable.update { it.copy(replay = null, replayLoading = false, replayError = null) }
    }

    private fun validProfile(profile: ExpeditionProfile): Boolean =
        profile.coins >= 0 && profile.shards >= 0 && profile.draw.cost > 0 && profile.draw.guarantee > 0 &&
            profile.pity in 0 until profile.draw.guarantee && profile.cards.isNotEmpty() && profile.stages.isNotEmpty() &&
            profile.starterDeck.size == 8

    private fun message(response: Response<*>, fallback: String): String =
        runCatching {
            val raw = response.errorBody()?.string() ?: return@runCatching null
            val part = (Json.parseToJsonElement(raw) as? JsonObject)?.get("detail") as? JsonPrimitive
            part?.contentOrNull?.takeIf { it.isNotBlank() && it.length <= 180 }
        }.getOrNull() ?: fallback
}
