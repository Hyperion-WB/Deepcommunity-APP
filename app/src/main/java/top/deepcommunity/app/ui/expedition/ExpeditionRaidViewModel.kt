package top.deepcommunity.app.ui.expedition

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import top.deepcommunity.app.core.network.TokenManager
import top.deepcommunity.app.data.repository.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton

@Serializable data class ExpeditionRaidCycle(
    val id: String, @SerialName("starts_at") val startsAt: Long, @SerialName("ends_at") val endsAt: Long,
    val hp: Long, @SerialName("max_hp") val maxHp: Long, val status: String,
)
@Serializable data class ExpeditionRaidRun(
    val id: String, val revision: Int, val state: ExpeditionTurn, @SerialName("raid_damage") val damage: Int,
)
@Serializable data class ExpeditionRaidToday(
    @SerialName("can_start") val canStart: Boolean, @SerialName("day_key") val dayKey: String,
    val run: ExpeditionRaidRun? = null,
)
@Serializable data class ExpeditionRaidReward(
    @SerialName("cycle_id") val cycleId: String, val damage: Long, val coins: Int,
    @SerialName("earned_at") val earnedAt: Long,
)
@Serializable data class ExpeditionRaidSnapshot(
    val cycle: ExpeditionRaidCycle, @SerialName("server_time") val serverTime: Long,
    val stage: ExpeditionStage, val today: ExpeditionRaidToday, val eligible: Boolean,
    @SerialName("my_damage") val myDamage: Long, @SerialName("projected_reward") val projectedReward: Int,
    val coins: Long? = null,
    @SerialName("last_reward") val lastReward: ExpeditionRaidReward? = null,
) {
    internal fun dayKey(): String = today.dayKey
}
@Serializable data class ExpeditionRaidStart(
    @SerialName("action_id") val actionId: String,
    @SerialName("cycle_id") val cycleId: String, @SerialName("day_key") val dayKey: String,
)
@Serializable internal data class ExpeditionRaidCommand(
    val cycle: String, val day: String, val run: String? = null, val revision: Int = 0,
    val plays: List<String> = emptyList(), val item: String? = null,
) {
    fun current(snapshot: ExpeditionRaidSnapshot): Boolean {
        if (snapshot.cycle.id != cycle || snapshot.dayKey() != day) return false
        return if (run == null) snapshot.today.canStart
        else snapshot.today.run?.let { it.id == run && it.revision == revision && it.state.status == "playing" } == true &&
            snapshot.cycle.status == "active"
    }
}
interface ExpeditionRaidApi {
    @GET("api/farm-expedition/raid")
    suspend fun state(@Header("Authorization") bearer: String): Response<ExpeditionRaidSnapshot>
    @POST("api/farm-expedition/raid/start")
    suspend fun start(@Header("Authorization") bearer: String, @Body request: ExpeditionRaidStart): Response<ExpeditionRaidSnapshot>
    @POST("api/farm-expedition/raid/move")
    suspend fun move(@Header("Authorization") bearer: String, @Body request: ExpeditionMoveRequest): Response<ExpeditionRaidSnapshot>
}

@Module
@InstallIn(SingletonComponent::class)
object ExpeditionRaidNetworkModule {
    @Provides @Singleton
    fun raidApi(retrofit: Retrofit, client: OkHttpClient): ExpeditionRaidApi {
        val pinned = client.newBuilder().apply { interceptors().clear(); networkInterceptors().clear() }
            .authenticator(Authenticator.NONE).cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false).build()
        return retrofit.newBuilder().client(pinned).build().create(ExpeditionRaidApi::class.java)
    }
}

internal data class ExpeditionRaidUi(
    val snapshot: ExpeditionRaidSnapshot? = null, val busy: Boolean = false,
    val loading: Boolean = false, val error: String? = null, val pending: ExpeditionPending? = null,
    val generation: Long = Long.MIN_VALUE,
)

@HiltViewModel
class ExpeditionRaidViewModel @Inject constructor(
    private val api: ExpeditionRaidApi, private val auth: AuthRepository, private val tokens: TokenManager,
    private val disk: ExpeditionDeviceStore,
) : ViewModel() {
    private data class Session(val owner: String, val generation: Long, val bearer: String)
    private val mutable = MutableStateFlow(ExpeditionRaidUi())
    internal val ui = mutable.asStateFlow()
    private var read: Job? = null
    private var write: Job? = null
    private var lastRead: Long? = null
    private var owner: String? = null
    private val family = "raid-command-v1"
    private fun currentOwner() = if (auth.isLoggedIn.value) auth.getSavedUser()?.id?.takeIf(String::isNotBlank) else null
    init { viewModelScope.launch { tokens.chatSessionGeneration.collect { session() } } }

    private fun session(): Session? {
        val account = currentOwner()
        val gen = tokens.chatSessionGeneration.value
        if (owner != account || mutable.value.generation != gen) {
            read?.cancel(); write?.cancel()
            read = null; write = null; lastRead = null
            owner = account
            mutable.value = ExpeditionRaidUi(generation = gen)
        }
        val token = tokens.getAccessToken()
        if (token.isNullOrBlank() || gen != tokens.chatSessionGeneration.value || account != currentOwner()) return null
        return account?.let { Session(it, gen, "Bearer $token") }
    }

    private fun current(s: Session) = tokens.chatSessionGeneration.value == s.generation && currentOwner() == s.owner

    internal fun refresh(force: Boolean = false) {
        val s = session() ?: run {
            mutable.update { it.copy(error = "请先登录深度社区。") }; return
        }
        if (read?.isActive == true || write?.isActive == true) return
        if (!force && lastRead?.let { SystemClock.elapsedRealtime() - it < 20_000L } == true) return
        lastRead = SystemClock.elapsedRealtime()
        read = viewModelScope.launch {
            mutable.update { it.copy(loading = true) }
            try {
                var ledger = withContext(Dispatchers.IO) { disk.pending(s.owner, family) }
                if (!current(s)) return@launch
                val response = api.state(s.bearer)
                if (!current(s)) return@launch
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    val old = ledger
                    if (old != null && !Json.decodeFromString<ExpeditionRaidCommand>(old.key).current(body)) {
                        withContext(Dispatchers.IO) { disk.release(s.owner, family, old) }
                        ledger = null
                    }
                    if (current(s)) mutable.update { it.copy(snapshot = body, pending = ledger, error = null) }
                } else if (current(s)) {
                    mutable.update { it.copy(
                        pending = ledger, snapshot = if (response.code() in listOf(401, 403, 404, 405)) null else it.snapshot,
                        error = when (response.code()) {
                            401, 403 -> "当前登录状态无法查看全服首领。"
                            404, 405 -> "当前服务暂未开放全服首领。"
                            else -> "没能刷新全服首领，请稍后重试。"
                        },
                    ) }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (current(s)) mutable.update { it.copy(error = "没能刷新全服首领，请稍后重试。") }
            } finally {
                if (current(s)) mutable.update { it.copy(loading = false) }
            }
        }
    }

    internal fun start(expected: ExpeditionRaidSnapshot) {
        mutate(expected, ExpeditionRaidCommand(expected.cycle.id, expected.dayKey()))
    }
    internal fun move(expected: ExpeditionRaidSnapshot, plays: List<String>, item: String?) {
        val run = expected.today.run ?: return
        mutate(expected, ExpeditionRaidCommand(expected.cycle.id, expected.dayKey(), run.id, run.revision, plays, item))
    }
    internal fun retry(expected: ExpeditionRaidSnapshot) {
        val ledger = mutable.value.pending ?: return
        val command = runCatching { Json.decodeFromString<ExpeditionRaidCommand>(ledger.key) }.getOrNull() ?: return
        mutate(expected, command)
    }

    private fun mutate(expected: ExpeditionRaidSnapshot, command: ExpeditionRaidCommand) {
        val s = session() ?: return
        if (mutable.value.snapshot !== expected || !command.current(expected) || write?.isActive == true || read?.isActive == true) return
        write = viewModelScope.launch {
            mutable.update { it.copy(busy = true, error = null) }
            var needsRefresh = false
            try {
                val ledger = withContext(Dispatchers.IO) {
                    disk.reserve(s.owner, family, Json.encodeToString(ExpeditionRaidCommand.serializer(), command))
                }
                if (!current(s)) return@launch
                if (ledger == null) {
                    needsRefresh = true
                    return@launch
                }
                mutable.update { it.copy(pending = ledger) }
                val response = if (command.run == null)
                    api.start(s.bearer, ExpeditionRaidStart(ledger.actionId, command.cycle, command.day))
                else api.move(s.bearer, ExpeditionMoveRequest(ledger.actionId, command.run, command.revision, command.plays, command.item))
                if (!current(s)) return@launch
                val body = response.body()
                when {
                    response.isSuccessful && body != null -> {
                        withContext(Dispatchers.IO) { disk.release(s.owner, family, ledger) }
                        if (current(s)) mutable.update { it.copy(snapshot = body, pending = null, error = null) }
                    }
                    response.code() in listOf(400, 401, 403, 404, 409, 422) -> {
                        withContext(Dispatchers.IO) { disk.release(s.owner, family, ledger) }
                        if (current(s)) mutable.update { it.copy(pending = null, error = "这次操作未被接受，正在同步首领挑战。") }
                        needsRefresh = true
                    }
                    else -> mutable.update { it.copy(error = "还没确认结果，可以安全重试原操作。") }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (current(s)) mutable.update { it.copy(error = "还没确认结果，请刷新进度或重试原操作。") }
            } finally {
                if (current(s)) {
                    mutable.update { it.copy(busy = false) }
                    if (needsRefresh) { write = null; refresh(force = true) }
                }
            }
        }
    }
}
