package top.deepcommunity.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.*
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.api.ChatApi
import java.util.UUID

internal val identityFields = linkedMapOf(
    "avatar" to "头像", "username" to "用户名", "level" to "社区等级",
    "joined" to "入站日期", "title" to "当前称号", "medal" to "佩戴勋章", "frame" to "佩戴头像框"
)
internal val identityArtCodes = setOf(
    "standard","ink_mist","blueprint","porcelain","bamboo","neon","amber","nebula","aurora",
    "dragon","obsidian","celestial","festival_newyear","festival_valentine","festival_aprilfool",
    "festival_labor","festival_children","festival_halloween","festival_singles","festival_xmas_eve",
    "festival_christmas","festival_spring","festival_lantern","festival_dragonboat","festival_qixi",
    "festival_midautumn","festival_double_ninth","festival_winter_solstice","festival_laba",
    "festival_spring_eve","festival_lichun","festival_qingming"
)
internal fun identityArtPath(code: String): String = "file:///android_asset/identity-cards/" +
    (code.takeIf { it in identityArtCodes } ?: "standard") + ".svg"
internal fun normalizedIdentityFields(fields: Collection<String>): List<String> =
    identityFields.keys.filter { it in fields }

@Serializable internal data class IdentityStatusDto(val enabled: Boolean = false)
@Serializable internal data class IdentityMedalDto(val code: String = "", val name: String = "", val icon: String = "")
@Serializable internal data class IdentityProfileDto(
    val name: String = "", val username: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val level: Int? = null, @SerialName("joined_on") val joinedOn: String? = null,
    val title: String? = null, val medal: IdentityMedalDto? = null,
    @SerialName("frame_code") val frameCode: String? = null,
)
@Serializable internal data class IdentityItemDto(
    val code: String, val name: String, val tier: String = "", val price: Long = 0,
    val owned: Boolean = false, val eligible: Boolean = false,
    val requirement: String = "", val category: String = "",
    @SerialName("window_start") val windowStart: String? = null,
    @SerialName("window_end") val windowEnd: String? = null,
)
@Serializable internal data class IdentityCatalogDto(
    val items: List<IdentityItemDto> = emptyList(), val coins: Long = 0,
    @SerialName("background_code") val backgroundCode: String = "standard",
    val fields: List<String> = emptyList(), val profile: IdentityProfileDto = IdentityProfileDto(),
    @SerialName("server_now") val serverNow: String = "",
)
@Serializable internal data class IdentityPreferenceDto(val code: String, val fields: List<String>)
@Serializable internal data class IdentityShareRequest(
    val scope: String, val fields: List<String>,
    @SerialName("room_id") val roomId: String? = null,
    @SerialName("request_id") val requestId: String,
    @SerialName("expected_background_code") val expectedBackgroundCode: String,
)
@Serializable internal data class IdentityShareResponse(@SerialName("draft_id") val draftId: String? = null)
@Serializable internal data class IdentityShareHistoryDto(val items: List<IdentityShareRecord> = emptyList())
@Serializable internal data class IdentityShareRecord(
    val id: String, val scope: String, @SerialName("created_at") val createdAt: String = "",
    @SerialName("revoked_at") val revokedAt: String? = null,
    @SerialName("background_code") val backgroundCode: String? = null, val name: String? = null,
)
internal interface IdentityStudioApi {
    @GET("api/identity-cards/status") suspend fun status(): Response<IdentityStatusDto>
    @GET("api/identity-cards/me") suspend fun me(): Response<IdentityCatalogDto>
    @POST("api/identity-cards/purchase") suspend fun purchase(@Body body: IdentityPreferenceDto): Response<IdentityCatalogDto>
    @PUT("api/identity-cards/preference") suspend fun preference(@Body body: IdentityPreferenceDto): Response<IdentityCatalogDto>
    @POST("api/identity-cards/share") suspend fun share(@Body body: IdentityShareRequest): Response<IdentityShareResponse>
    @GET("api/identity-cards/shares") suspend fun history(): Response<IdentityShareHistoryDto>
    @DELETE("api/identity-cards/share/{id}") suspend fun revoke(@Path("id") id: String): Response<kotlinx.serialization.json.JsonElement>
}
internal fun mayEquipIdentity(item: IdentityItemDto): Boolean =
    when (item.category) {
        "festival" -> item.eligible
        "standard" -> true
        "paid" -> item.owned
        else -> false
    }
internal fun mayBuyIdentity(item: IdentityItemDto, coins: Long): Boolean =
    item.category == "paid" && !item.owned && item.eligible && item.price >= 0 && coins >= item.price

internal data class IdentityGroup(val id: String, val name: String)
internal data class IdentityStudioState(
    val enabled: Boolean = false, val open: Boolean = false,
    val data: IdentityCatalogDto? = null, val selected: String = "", val fields: List<String> = emptyList(),
    val busy: Boolean = false, val fresh: Boolean = false, val message: String? = null,
    val groups: List<IdentityGroup>? = null, val groupsLoading: Boolean = false,
    val history: List<IdentityShareRecord>? = null, val historyLoading: Boolean = false,
    val recentDraftId: String? = null,
) {
    val selectedItem: IdentityItemDto? get() = data?.items?.firstOrNull { it.code == selected }
    val canShare: Boolean get() = fresh && !busy && selected == data?.backgroundCode &&
        selectedItem?.let(::mayEquipIdentity) == true
}
@HiltViewModel
class IdentityCardStudioViewModel @Inject constructor(
    retrofit: Retrofit, private val chatApi: ChatApi, private val tokenManager: TokenManager
) : ViewModel() {
    private val api = retrofit.create(IdentityStudioApi::class.java)
    private val _state = MutableStateFlow(IdentityStudioState())
    internal val state = _state.asStateFlow()
    private var gateInFlight = false
    private var version = 0L
    private val shareAttempts = IdentityShareAttempts()
    private val generation get() = tokenManager.chatSessionGeneration.value
    private fun live(gen: Long) = tokenManager.isLoggedIn.value && generation == gen
    private fun valid(gen: Long, ver: Long) = live(gen) && version == ver && _state.value.open

    init {
        viewModelScope.launch {
            tokenManager.chatSessionGeneration.drop(1).collect {
                version += 1
                shareAttempts.clear()
                _state.value = IdentityStudioState()
            }
        }
    }

    fun checkGate() {
        if (gateInFlight || !tokenManager.isLoggedIn.value) return
        gateInFlight = true
        val gen = generation
        viewModelScope.launch {
            try {
                val response = api.status()
                if (!live(gen)) return@launch
                if (response.isSuccessful && response.body()?.enabled == true) {
                    _state.update { it.copy(enabled = true) }
                } else if (response.isSuccessful || response.code() == 403 || response.code() == 404) disable()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* A failed gate read is not a server denial. */ }
            finally { gateInFlight = false }
        }
    }

    private fun disable() {
        version += 1
        _state.value = IdentityStudioState()
    }
    fun open() {
        if (!_state.value.enabled || !tokenManager.isLoggedIn.value) return
        version += 1
        _state.value = IdentityStudioState(enabled = true, open = true, recentDraftId = _state.value.recentDraftId)
        refresh()
    }
    fun close() {
        if (_state.value.busy) return
        version += 1
        _state.value = IdentityStudioState(enabled = _state.value.enabled, recentDraftId = _state.value.recentDraftId)
        // Keep an ambiguous share request ID across close/reopen for safe retries in this session.
    }
    private fun applyCatalog(data: IdentityCatalogDto, msg: String? = null) {
        _state.update { it.copy(data = data, selected = data.backgroundCode, fields = normalizedIdentityFields(data.fields),
            fresh = true, busy = false, message = msg) }
    }
    private fun failed(message: String) {
        _state.update { it.copy(busy = false, fresh = false, message = message) }
        checkGate()
    }
    fun refresh() {
        if (!_state.value.open || _state.value.busy) return
        _state.update { it.copy(busy = true, fresh = false, message = null) }
        val gen = generation
        val ver = version
        viewModelScope.launch {
            try {
                val r = api.me()
                if (!valid(gen, ver)) return@launch
                if (r.isSuccessful && r.body() != null) applyCatalog(r.body()!!)
                else if (r.code() == 404) disable()
                else failed("无法读取身份卡，请刷新后重试")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(gen, ver)) failed("网络暂不可用，请重试") }
        }
    }
    fun select(code: String) {
        if (!_state.value.busy && _state.value.data?.items?.any { it.code == code } == true)
            _state.update { it.copy(selected = code, message = null) }
    }
    fun toggleField(field: String) {
        if (field !in identityFields || !_state.value.fresh || _state.value.busy) return
        _state.update { old -> old.copy(fields = normalizedIdentityFields(
            if (field in old.fields) old.fields - field else old.fields + field
        )) }
    }
    fun save(buy: Boolean) {
        val s = _state.value
        val item = s.selectedItem ?: return
        if (!s.fresh || s.busy || !s.open || !s.enabled) return
        if (buy && !mayBuyIdentity(item, s.data?.coins ?: 0L) || !buy && !mayEquipIdentity(item)) return
        val request = IdentityPreferenceDto(item.code, normalizedIdentityFields(s.fields))
        val gen = generation
        val ver = version
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                // Recheck a confirmed purchase against the server price and balance immediately before writing.
                val latest = api.me()
                if (!valid(gen, ver)) return@launch
                val catalog = latest.body()?.takeIf { latest.isSuccessful }
                val current = catalog?.items?.firstOrNull { it.code == item.code }
                val purchasable = current != null && catalog != null &&
                    current.price == item.price && mayBuyIdentity(current, catalog.coins)
                if (catalog == null || current == null || (buy && !purchasable) || (!buy && !mayEquipIdentity(current))) {
                    if (catalog != null) applyCatalog(catalog, "价格、余额或资格已变化，请重新确认")
                    else failed("无法核对最新价格或资格，请刷新后重试")
                    return@launch
                }
                val r = if (buy) api.purchase(request) else api.preference(request)
                if (!valid(gen, ver)) return@launch
                if (r.isSuccessful && r.body() != null) applyCatalog(r.body()!!, if (buy) "已购买并使用" else "身份卡设置已保存")
                else failed("操作未确认，刷新核对后再试")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(gen, ver)) failed("操作结果未确认，请刷新核对") }
        }
    }
    fun loadGroups() {
        if (!_state.value.canShare || _state.value.groupsLoading) return
        _state.update { it.copy(groupsLoading = true, groups = null, message = null) }
        val gen = generation
        val ver = version
        viewModelScope.launch {
            try {
                val r = chatApi.getGroups()
                if (!valid(gen, ver)) return@launch
                _state.update { it.copy(groupsLoading = false,
                    groups = if (r.isSuccessful) r.body().orEmpty().filter { g -> g.isMember }.map { g -> IdentityGroup(g.id, g.name) } else null,
                    message = if (r.isSuccessful) null else "无法加载已加入群聊") }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(gen, ver)) _state.update { it.copy(groupsLoading = false, message = "无法加载已加入群聊") } }
        }
    }
    fun share(scope: String, roomId: String? = null) {
        val s = _state.value
        if (!s.canShare || scope !in setOf("group", "post")) return
        if (scope == "group" && (roomId == null || s.groups?.any { it.id == roomId } != true)) return
        val fields = normalizedIdentityFields(s.fields)
        // A timeout may follow a committed share. Same intent uses the same idempotency key.
        val key = listOf(scope, roomId.orEmpty(), s.selected, fields.joinToString(",")).joinToString("|")
        val reqId = shareAttempts.idFor(key) ?: run {
            _state.update { it.copy(message = "有多笔分享待核对，请从分享记录查看或重试原目标") }
            return
        }
        val gen = generation
        val ver = version
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val r = api.share(IdentityShareRequest(scope, fields, roomId, reqId, s.selected))
                if (!valid(gen, ver)) return@launch
                if (r.isSuccessful && (scope != "post" || !r.body()?.draftId.isNullOrBlank())) {
                    shareAttempts.complete(key)
                    _state.update { it.copy(busy = false, groups = null, history = null,
                        recentDraftId = if (scope == "post") r.body()?.draftId else it.recentDraftId,
                        message = if (scope == "post") "已创建私人帖子草稿，可在发帖页草稿箱查看，未自动发布" else "身份卡已发送到群聊") }
                } else {
                    if (identityShareDefinitelyRejected(r.code())) shareAttempts.complete(key)
                    _state.update { it.copy(busy = false, fresh = it.fresh && r.code() != 409, message =
                        if (r.code() == 409) "身份卡状态已变化，请刷新预览后重试；已发出的分享可在记录查看"
                        else "分享结果未确认，可重试并核对同一次操作") }
                    checkGate()
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(gen, ver)) _state.update { it.copy(busy = false, message = "分享结果待确认，重试会核对同一次操作") } }
        }
    }
    fun loadHistory() {
        if (!_state.value.open || _state.value.historyLoading) return
        _state.update { it.copy(historyLoading = true, message = null) }
        val gen = generation
        val ver = version
        viewModelScope.launch {
            try {
                val r = api.history()
                if (!valid(gen, ver)) return@launch
                _state.update { it.copy(historyLoading = false, history = if (r.isSuccessful) r.body()?.items.orEmpty() else null,
                    message = if (r.isSuccessful) null else "分享记录暂不可读取") }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(gen, ver)) _state.update { it.copy(historyLoading = false, message = "分享记录暂不可读取") } }
        }
    }
    fun revoke(id: String) {
        if (_state.value.busy || _state.value.history?.any { it.id == id && it.revokedAt == null } != true) return
        val gen = generation
        val ver = version
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val r = api.revoke(id)
                if (!valid(gen, ver)) return@launch
                _state.update { it.copy(busy = false, message = if (r.isSuccessful) "身份卡已撤回" else "撤回未确认，请重试") }
                if (r.isSuccessful) loadHistory()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(gen, ver)) _state.update { it.copy(busy = false, message = "撤回结果待确认，请刷新记录") } }
        }
    }
}


internal fun identityShareDefinitelyRejected(status: Int): Boolean =
    status in 400..499 && status !in setOf(408, 429)

internal class IdentityShareAttempts(private val limit: Int = 12) {
    private val ids = mutableMapOf<String, String>()
    fun idFor(key: String): String? = ids[key] ?: if (ids.size < limit) {
        UUID.randomUUID().toString().also { ids[key] = it }
    } else null
    fun complete(key: String) { ids.remove(key) }
    fun clear() { ids.clear() }
}
