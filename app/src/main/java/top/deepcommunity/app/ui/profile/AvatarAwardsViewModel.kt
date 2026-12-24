package top.deepcommunity.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import top.deepcommunity.app.core.designsystem.component.avatarFrameArtUrl
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository
import java.time.Instant

@Serializable
internal data class AvatarFrameItem(
    val code: String, val name: String, val rarity: String = "", val price: Long = 0,
    val condition: String = "", val category: String = "", val eligible: Boolean = false,
    val owned: Boolean = false,
    @SerialName("window_start") val windowStart: String? = null,
    @SerialName("window_end") val windowEnd: String? = null,
)
@Serializable
internal data class AvatarFrameCatalog(
    val items: List<AvatarFrameItem> = emptyList(), val coins: Long = 0,
    val equipped: String? = null,
    @SerialName("equipped_expires_at") val equippedExpires: String? = null,
    @SerialName("server_now") val serverNow: String = "",
    @SerialName("founding_note") val foundingNote: String? = null,
)
@Serializable internal data class FrameLookupRequest(val usernames: List<String>)
@Serializable internal data class FrameCodeRequest(val code: String? = null)
@Serializable internal data class FrameEquipment(val code: String, @SerialName("expires_at") val expiresAt: String? = null)
@Serializable
internal data class FrameLookupResult(
    val enabled: Boolean = false, val frames: Map<String, FrameEquipment> = emptyMap(),
    @SerialName("server_now") val serverNow: String = "",
)
@Serializable internal data class FrameUnlockResult(val owned: Boolean = false, val code: String = "", val coins: Long = 0, val charged: Long = 0)
@Serializable
internal data class FrameEquipResult(
    val equipped: String? = null,
    @SerialName("equipped_expires_at") val expiresAt: String? = null,
    @SerialName("server_now") val serverNow: String = "",
)
@Serializable
internal data class AvatarAwardMedal(
    val code: String, val name: String, val icon: String = "", val category: String = "",
)
@Serializable
internal data class AvatarAwardMedals(
    val available: List<AvatarAwardMedal> = emptyList(), val equipped: List<AvatarAwardMedal> = emptyList(),
)
@Serializable internal data class MedalEquipRequest(val codes: List<String>)
@Serializable internal data class MedalEquipResult(val equipped: List<AvatarAwardMedal> = emptyList())

internal interface AvatarAwardsApi {
    @POST("api/avatar-frames/lookup") suspend fun lookup(@Body request: FrameLookupRequest): Response<FrameLookupResult>
    @GET("api/avatar-frames/me") suspend fun frames(): Response<AvatarFrameCatalog>
    @POST("api/avatar-frames/unlock") suspend fun unlock(@Body request: FrameCodeRequest): Response<FrameUnlockResult>
    @PUT("api/avatar-frames/equip") suspend fun equipFrame(@Body request: FrameCodeRequest): Response<FrameEquipResult>
    @GET("api/achievements/me/medals") suspend fun medals(): Response<AvatarAwardMedals>
    @PUT("api/achievements/me/medals") suspend fun equipMedal(@Body request: MedalEquipRequest): Response<MedalEquipResult>
}

/** Eligibility/ownership/price are always obtained from the server; local checks only disable impossible UI actions. */
internal fun mayEquipFrame(item: AvatarFrameItem): Boolean =
    item.eligible && avatarFrameArtUrl(item.code) != null && when (item.category) {
        "festival" -> true
        "annual", "founder", "direct", "achievement" -> item.owned
        else -> false
    }

internal fun mayUnlockFrame(item: AvatarFrameItem, coins: Long): Boolean =
    !item.owned && item.eligible && avatarFrameArtUrl(item.code) != null &&
        when (item.category) {
            "founder" -> item.price == 0L
            "direct", "achievement" -> item.price > 0 && coins >= item.price
            else -> false
        }

/** Expiring festival frames fail closed if server timestamps are invalid. */
internal fun verifiedFrame(code: String?, expires: String?, serverNow: String): String? {
    if (code == null || avatarFrameArtUrl(code) == null) return null
    if (expires == null) return code.takeUnless { it.startsWith("festival_") }
    return code.takeIf {
        runCatching { Instant.parse(expires).isAfter(Instant.parse(serverNow)) }.getOrDefault(false)
    }
}

internal enum class AwardPanel { Frames, Medals }
internal data class AvatarAwardsState(
    val frameEnabled: Boolean = false, val profileFrame: String? = null,
    val panel: AwardPanel? = null, val frames: AvatarFrameCatalog? = null,
    val medals: AvatarAwardMedals? = null, val wornMedal: AvatarAwardMedal? = null,
    val busy: Boolean = false, val message: String? = null,
)

@HiltViewModel
class AvatarAwardsViewModel @Inject constructor(
    retrofit: Retrofit, private val tokens: TokenManager, private val auth: AuthRepository,
) : ViewModel() {
    private val api = retrofit.create(AvatarAwardsApi::class.java)
    private val _state = MutableStateFlow(AvatarAwardsState())
    internal val state = _state.asStateFlow()
    private var version = 0L
    private var lookupBusy = false
    private var lookupRevision = 0L
    private val initialGeneration = tokens.chatSessionGeneration.value
    private val accountId = auth.getSavedUser()?.id
    private val username = auth.getSavedUser()?.username
    private fun live(): Boolean = accountId != null && tokens.isLoggedIn.value &&
        tokens.chatSessionGeneration.value == initialGeneration && auth.getSavedUser()?.id == accountId
    private fun valid(ver: Long, panel: AwardPanel): Boolean =
        live() && ver == version && _state.value.panel == panel

    init {
        viewModelScope.launch {
            tokens.chatSessionGeneration.collect {
                if (!live()) {
                    version += 1
                    lookupRevision += 1
                    _state.value = AvatarAwardsState()
                }
            }
        }
    }

    fun checkProfile() {
        val name = username ?: return
        if (!live() || lookupBusy || _state.value.busy) return
        lookupBusy = true
        val rev = ++lookupRevision
        viewModelScope.launch {
            try {
                val result = api.lookup(FrameLookupRequest(listOf(name)))
                if (!live() || rev != lookupRevision) return@launch
                val body = result.body().takeIf { result.isSuccessful }
                val active = body?.frames?.get(name)
                val frame = if (body?.enabled == true) active?.let {
                    verifiedFrame(it.code, it.expiresAt, body.serverNow)
                } else null
                _state.update {
                    if (body?.enabled != true)
                        it.copy(frameEnabled = false, profileFrame = null, frames = null,
                            message = if (it.panel == AwardPanel.Frames) "头像框尚未开放或暂时无法确认状态" else it.message)
                    else it.copy(frameEnabled = true, profileFrame = frame)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (live() && rev == lookupRevision) _state.update {
                    it.copy(frameEnabled = false, profileFrame = null, frames = null)
                }
            } finally { lookupBusy = false }
        }
    }

    fun openFrames() {
        if (!live() || !_state.value.frameEnabled || _state.value.busy) return
        open(AwardPanel.Frames)
    }

    fun openMedals() {
        if (live() && !_state.value.busy) open(AwardPanel.Medals)
    }

    private fun open(panel: AwardPanel) {
        version += 1
        if (panel == AwardPanel.Frames) lookupRevision += 1
        _state.update { it.copy(panel = panel, message = null, frames = null, medals = null) }
        refresh()
    }

    fun close() {
        if (_state.value.busy) return
        version += 1
        _state.update { it.copy(panel = null, frames = null, medals = null, message = null) }
    }

    fun refresh() {
        val panel = _state.value.panel ?: return
        if (!live() || _state.value.busy) return
        val ver = version
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try { readPanel(panel, ver) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(ver, panel)) invalidatePanel(panel, "加载失败，请重试") }
            finally { if (valid(ver, panel)) _state.update { it.copy(busy = false) } }
        }
    }

    private fun invalidatePanel(panel: AwardPanel, message: String) {
        _state.update { if (panel == AwardPanel.Frames)
            it.copy(frames = null, profileFrame = null, message = message)
        else it.copy(medals = null, wornMedal = null, message = message) }
    }

    private suspend fun readPanel(panel: AwardPanel, ver: Long) {
        if (panel == AwardPanel.Frames) {
            val response = api.frames()
            if (!valid(ver, panel)) return
            val catalog = response.body().takeIf { response.isSuccessful }
            if (catalog == null) {
                invalidatePanel(panel, if (response.code() == 403) "头像框功能暂未开放或当前账号不可用" else "头像框读取失败，请重试")
                if (response.code() == 403) _state.update { it.copy(frameEnabled = false) }
                return
            }
            lookupRevision += 1
            _state.update { it.copy(frameEnabled = true, frames = catalog,
                profileFrame = verifiedFrame(catalog.equipped, catalog.equippedExpires, catalog.serverNow)) }
        } else {
            val response = api.medals()
            if (!valid(ver, panel)) return
            val data = response.body().takeIf { response.isSuccessful }
            if (data == null) invalidatePanel(panel, "勋章读取失败，请重试")
            else _state.update { it.copy(medals = data, wornMedal = data.equipped.firstOrNull()?.takeUnless { medal ->
                medal.code == "birthday_today" || medal.code.startsWith("festival_") || medal.code.startsWith("farm_rank_")
            }) }
        }
    }

    fun unlock(code: String) {
        val data = _state.value.frames ?: return
        val item = data.items.firstOrNull { it.code == code } ?: return
        if (!mayUnlockFrame(item, data.coins)) return
        mutate(AwardPanel.Frames) { api.unlock(FrameCodeRequest(code)).let { it.isSuccessful && it.body()?.owned == true } }
    }

    fun equipFrame(code: String?) {
        val data = _state.value.frames ?: return
        if (code == data.equipped) return
        if (code != null && data.items.none { it.code == code && mayEquipFrame(it) }) return
        mutate(AwardPanel.Frames) { api.equipFrame(FrameCodeRequest(code)).isSuccessful }
    }

    fun equipMedal(code: String?) {
        val data = _state.value.medals ?: return
        if (code == data.equipped.firstOrNull()?.code) return
        if (code != null && data.available.none { it.code == code }) return
        mutate(AwardPanel.Medals) { api.equipMedal(MedalEquipRequest(listOfNotNull(code))).isSuccessful }
    }

    private fun mutate(panel: AwardPanel, operation: suspend () -> Boolean) {
        if (!live() || _state.value.panel != panel || _state.value.busy) return
        val ver = version
        // Never auto-repeat a purchase or equipment request. On weak network,
        // remove local actions and read the server inventory to confirm outcome.
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            var result = false
            try { result = operation() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Result uncertain; reconcile through GET below. */ }
            if (!valid(ver, panel)) return@launch
            invalidatePanel(panel, if (result) "正在核对最新状态…" else "操作未确认，正在核对服务器状态…")
            try {
                readPanel(panel, ver)
                if (valid(ver, panel) &&
                    ((panel == AwardPanel.Frames && _state.value.frames != null) ||
                     (panel == AwardPanel.Medals && _state.value.medals != null))) {
                    _state.update { it.copy(message = if (result) "已同步" else "请以当前服务器状态为准，没有自动重复提交") }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { if (valid(ver, panel)) invalidatePanel(panel, "状态待确认，请重新加载；不会自动重复操作") }
            finally { if (valid(ver, panel)) _state.update { it.copy(busy = false) } }
        }
    }
}
